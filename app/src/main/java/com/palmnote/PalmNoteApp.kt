package com.palmnote

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.palmnote.data.LifeDataSeeder
import com.palmnote.data.DemoDataSeeder
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.AppIconManager
import com.palmnote.data.backup.BackupManager
import com.palmnote.data.db.entity.AccountBook
import com.palmnote.data.db.entity.CategoryConfig
import com.palmnote.data.db.entity.Wallet
import com.palmnote.data.worker.BudgetAlertWorker
import com.palmnote.data.worker.LifeDailyCheckWorker
import com.palmnote.data.backup.AutoBackupScheduler
import com.palmnote.domain.repository.AccountBookRepository
import com.palmnote.domain.repository.WalletRepository
import com.palmnote.ui.notification.NotificationHelper
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import java.util.Calendar
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltAndroidApp
class PalmNoteApp : Application(), Configuration.Provider {

    @Inject lateinit var preferencesManager: PreferencesManager
    @Inject lateinit var walletRepository: WalletRepository
    @Inject lateinit var accountBookRepository: AccountBookRepository
    @Inject lateinit var lifeDataSeeder: LifeDataSeeder
    @Inject lateinit var demoDataSeeder: DemoDataSeeder
    @Inject lateinit var database: AppDatabase
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var autoBackupScheduler: AutoBackupScheduler
    @Inject lateinit var recurringTransferRepository: com.palmnote.domain.repository.RecurringTransferRepository
    /**
     * 事件消费者（`TriggerEventConsumer` / `WidgetRefreshConsumer`）**必须被请求**才会启动 ——
     * 它们是在 `EventStarter` 的 `init` 里订阅的，而 Hilt 只在有人注入时才构造 `@Singleton`。
     * 此前没人注入它 → 整条事件链**静默失效**（连"存钱达标 → 完成 + 提醒"都是空转）。
     * 这里只为触发构造，字段本身不使用；`EventStarterWiringTest` 会守住这条接线。
     */
    @Inject lateinit var eventStarter: com.palmnote.data.event.EventStarter
    @Inject @JvmSuppressWildcards lateinit var cachedCategoryConfigs: StateFlow<List<CategoryConfig>>
    @Inject @JvmSuppressWildcards lateinit var cachedWallets: StateFlow<List<Wallet>>
    @Inject @JvmSuppressWildcards lateinit var cachedAccountBooks: StateFlow<List<AccountBook>>

    companion object {
        lateinit var instance: PalmNoteApp
            private set
        var cachedStartPage: String = "dashboard"
        var pendingNavigation: String? = null

        /** 小组件点事件 → 深链到该记录详情（MainActivity 写入，LifeNavHost 消费后清空）。 */
        var pendingLifeDetailItemId: Long? = null

        /** 小组件页脚 → 深链到完整清单（LifeFullListMode 的 route 值：AGENDA 等）。 */
        var pendingLifeListMode: String? = null

        // 记一笔的来源账本：BillScreen FAB 设置，AddBill 的 resetForm 消费（跨 VM 实例传递，
        // 因为 BillScreen 与 AddBillScreen 的 BillViewModel 分属不同 backStackEntry）
        var pendingAddBillBookId: Long? = null
        private const val MAX_CRASH_LOG_CHARS = 100_000
        // 崩溃日志最多保留份数，超出按文件名时间戳删除最旧，避免 cacheDir 只增不减
        private const val MAX_CRASH_LOG_FILES = 10
        private const val REDACT_MARKER = "[REDACTED]"
        private val SENSITIVE_KEYWORDS = listOf(
            "password", "passwordEncrypted", "secret", "token", "credential",
            "pin", "ciphertext", "wrappedkey", "db_key", "vaultkey"
        )
    }

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        instance = this
        com.palmnote.ui.widget.WidgetUpdateHelper.init(this)
        installCrashHandler()
        try {
            com.palmnote.data.db.EncryptedOpenHelperFactory.ensureLibraryLoaded()
        } catch (_: UnsatisfiedLinkError) {
            android.util.Log.e("PalmNote", "sqlcipher native library load failed")
        }
        // 语言以系统真源为准，启动时**不反向覆盖**（细节见 LanguageHelper.syncStoredLanguageFromSystem）：
        // 只把系统真源同步回 DataStore 供设置页显示；持久化由系统（13+ LocaleManager /
        // 12- AppCompat autoStoreLocales）负责，此前每次冷启动 setApplicationLocales
        // 会把用户在系统设置里改的语言清掉（realme「改了还是英文」的根因）。
        applicationScope.launch {
            com.palmnote.ui.settings.LanguageHelper.syncStoredLanguageFromSystem(preferencesManager)
        }
        restoreAppIconStyle()
        NotificationHelper.createChannels(this)
        // 冷启动最贵的单项是 SQLCipher **首次开库**（密钥派生 + 解密 schema，真机实测
        // 700~750ms，见 2026-10-18 的 logcat：getWritableDatabase 上 4 个线程等 747ms）。
        // 这里先于一切把它踢起来，让这段时间与 Activity 创建、DataStore 读取重叠，
        // 而不是排在上面的配置读取之后。幂等：后续任何一次库访问都复用同一次打开。
        applicationScope.launch { database.openHelper.writableDatabase }
        applicationScope.launch {
            // 异步读取启动页配置，避免在 Application.onCreate 主线程同步阻塞 DataStore
            cachedStartPage = preferencesManager.defaultStartPage.first()
            // 点通知的默认入口：此前 show() 没有 contentIntent —— 提醒点下去什么都不发生。
            // core 的 NotificationHelper 不认识 MainActivity，所以由 app 层注入一个「打开应用」。
            com.palmnote.ui.notification.NotificationHelper.appEntryIntent = { ctx ->
                android.app.PendingIntent.getActivity(
                    ctx,
                    7_400_001,
                    android.content.Intent(ctx, MainActivity::class.java),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
            }
            database.openHelper.writableDatabase
            walletRepository.initDefaultWallets()
            accountBookRepository.initDefaultBooks()
            scheduleDailyCheck()
            scheduleBudgetAlertCheck()
            scheduleRecurringTransferCheck()
            // 冷启动立即补跑一次到期周期转账（WorkManager 每日兜底）
            runCatching { recurringTransferRepository.processDue() }
                .onFailure { android.util.Log.e("PalmNote", "recurring transfer catch-up failed", it) }
            // 自动备份按用户偏好重建（开关/频率/约束都存在 DataStore，改设置后由设置侧再调一次 sync）
            autoBackupScheduler.sync()
            // 旧版本把备份写在应用专属外部存储（可被文件管理器读取），迁移到内部存储后旧文件不再外露
            BackupManager.migrateLegacyExternalBackups(this@PalmNoteApp)
            lifeDataSeeder.seedIfEmpty()
            // 演示数据同样在**启动时**保证最新：模板播完后调用；改过示例内容（SEED_VERSION +1）
            // 即自动重播种，不必等用户进生活页、也不必手动开关演示模式。
            demoDataSeeder.ensureSeeded(preferencesManager)
            // 恢复备份成功后进程重启：恢复窗口内的 Widget 广播被抑制过，
            // 这里补一次全量刷新，让桌面小组件立即显示恢复后的数据
            val justRestored = getSharedPreferences("restore_flags", MODE_PRIVATE)
                .getBoolean("just_restored", false)
            if (justRestored) {
                getSharedPreferences("restore_flags", MODE_PRIVATE).edit().clear().apply()
                com.palmnote.ui.widget.WidgetUpdateHelper.refreshAllWidgets()
            }
            preferencesManager.categoryColorOverrides.first().let {
                com.palmnote.ui.theme.ColorResolver.loadOverrides(it)
            }
            preferencesManager.presetCategoryOverrides.first().let {
                com.palmnote.ui.theme.ColorResolver.loadPresetColorOverrides(it)
            }
        }
    }

    /** 对崩溃堆栈做脱敏：过滤敏感关键字匹配的行内容并限制长度，避免用户导出日志时泄露密钥/口令类信息 */
    private fun sanitizeStackTrace(throwable: Throwable): String {
        val raw = android.util.Log.getStackTraceString(throwable)
        val lines = raw.lineSequence().map { line ->
            if (SENSITIVE_KEYWORDS.any { line.contains(it, ignoreCase = true) }) REDACT_MARKER else line
        }.toList()
        return lines.joinToString("\n").take(MAX_CRASH_LOG_CHARS)
    }

    private fun installCrashHandler() {
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                // 记录本地崩溃日志，便于用户导出反馈（内容已脱敏）
                val logFile = File(cacheDir, "crash_${System.currentTimeMillis()}.log")
                logFile.writeText(
                    "${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())}\n" +
                        "Thread: ${thread.name}\n" +
                        sanitizeStackTrace(throwable)
                )
                pruneCrashLogs()
                android.util.Log.e("PalmNote", "Uncaught exception", throwable)
            } catch (_: Exception) {
            }
            defaultCrashHandler?.uncaughtException(thread, throwable)
        }
    }

    /** 崩溃日志只保留最近 MAX_CRASH_LOG_FILES 份，超出按时间（文件名时间戳）删除最旧的，避免只增不减。 */
    private fun pruneCrashLogs() {
        val logs = cacheDir.listFiles { file ->
            file.isFile && file.name.startsWith("crash_") && file.name.endsWith(".log")
        } ?: return
        if (logs.size <= MAX_CRASH_LOG_FILES) return
        logs.sortedByDescending { it.name }.drop(MAX_CRASH_LOG_FILES).forEach { it.delete() }
    }

    private val defaultCrashHandler = Thread.getDefaultUncaughtExceptionHandler()

    /** 每日检查任务重建入口：恢复失败等不重启进程的场景需要立即恢复被取消的任务。 */
    fun scheduleDailyCheck() {
        applicationScope.launch {
            val hour = preferencesManager.dailyReminderHour.first()
            val minute = preferencesManager.dailyReminderMinute.first()
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (target.before(now)) target.add(Calendar.DAY_OF_YEAR, 1)
            val initialDelay = target.timeInMillis - now.timeInMillis
            val request = PeriodicWorkRequestBuilder<LifeDailyCheckWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(this@PalmNoteApp).enqueueUniquePeriodicWork(
                LifeDailyCheckWorker.UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.REPLACE, request
            )
        }
    }

    /**
     * 预算通知的每日检查：独立周期任务，不受「记账提醒时间」影响。
     *
     * 固定每天跑一次即可——预算跨越阈值的那一刻往往发生在保存账单之后，
     * 那条路径由 [com.palmnote.data.notify.BudgetAlertNotifier] 即时检查，
     * 这里兜住「不记账、只是时间推进到了新的一期」的情况。
     */
    private fun scheduleBudgetAlertCheck() {
        applicationScope.launch {
            // 不带 initialDelay 时首次执行约在入队 24h 后：当天新建的预算、或新装首日
            // 从没记过账，都会一整天没人检查。先给一小时的兜底，之后仍按 24h 周期。
            val request = PeriodicWorkRequestBuilder<BudgetAlertWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(1, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(this@PalmNoteApp).enqueueUniquePeriodicWork(
                BudgetAlertWorker.UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request
            )
        }
    }
    
    private fun scheduleRecurringTransferCheck() {
        applicationScope.launch {
            com.palmnote.data.worker.RecurringTransferWorker.schedule(this@PalmNoteApp)
        }
    }

    private fun restoreAppIconStyle() {
        applicationScope.launch {
            val style = preferencesManager.appIconStyle.first()
            if (!AppIconManager.apply(this@PalmNoteApp, style)) {
                android.util.Log.w("PalmNote", "Failed to restore icon style: $style")
            }
        }
    }
}
