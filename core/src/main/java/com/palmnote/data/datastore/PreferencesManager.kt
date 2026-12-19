package com.palmnote.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.palmnote.ui.dashboard.DashboardCardConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "palmnote_preferences")

@Singleton
class PreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @com.palmnote.di.ApplicationScope private val scope: CoroutineScope
) {
    /** DataStore 内存缓存：Eagerly 启动，进程活着就常驻 */
    private val prefsState: StateFlow<Preferences> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .stateIn(scope, SharingStarted.Eagerly, emptyPreferences())

    /** DataStore 读取统一兜底：损坏/IO 异常时回退空偏好，避免崩溃 */
    private val prefsFlow: Flow<Preferences> = context.dataStore.data.catch { emit(emptyPreferences()) }
    companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        const val THEME_MODE_SYSTEM = "SYSTEM"

        /** 启动窗口用的主题模式同步镜像（SharedPreferences，见 [themeModeForSplash]）。 */
        private const val THEME_MIRROR_PREFS = "palmnote_theme_mirror"
        private const val KEY_THEME_MODE_MIRROR = "theme_mode"
        val DEFAULT_BILL_TYPE = stringPreferencesKey("default_bill_type")
        val BUDGET_REMINDER_ENABLED = booleanPreferencesKey("budget_reminder_enabled")
        /** v21：预算通知（系统通知栏），与首页预警卡分开——预警卡是页内提示，这个开关只管通知。 */
        val BUDGET_NOTIFY_ENABLED = booleanPreferencesKey("budget_notify_enabled")
        /**
         * 预算通知去重账本：JSON `{ "预算id:本期开始": 严重度 }`。
         * 同一期同一严重度只提醒一次，跨期或升级（达阈值→超支）才再提醒。
         */
        val BUDGET_ALERT_NOTIFIED = stringPreferencesKey("budget_alert_notified")
        val ASSET_VIEW_MODE = booleanPreferencesKey("asset_view_mode")
        val DASHBOARD_CARD_CONFIGS = stringPreferencesKey("dashboard_card_configs")
        /**
         * 全 App 唯一演示开关的存储键。**键名沿用历史 `life_demo_mode` 永不改**——
         * 改键会让老用户「已关闭演示」的状态丢失，升级后演示复活、示例数据凭空重现。
         * API 层已改名 [demoMode]（见下）。
         */
        val LIFE_DEMO_MODE = booleanPreferencesKey("life_demo_mode")
        val LIFE_LAST_TEMPLATE_ID = longPreferencesKey("life_last_template_id")
        val LIFE_DEMO_SEEDED = booleanPreferencesKey("life_demo_seeded")
        val LIFE_DEMO_SEED_VERSION = intPreferencesKey("life_demo_seed_version")

        /**
         * 示例数据上次播种的**本地日期**（`LocalDate.toEpochDay()`）。
         *
         * 示例行的日期是「相对播种当天」算出来的（见 LifeDemoSeeder：`iso(0)` = 播种日）。
         * 只按版本号重播的话，隔一天「今天」就没有任何示例行 —— 首页三分类全 0、
         * 今日安排空，看起来像数据丢了。所以要按**日期**再重锚一次。
         */
        val LIFE_DEMO_SEED_DAY = longPreferencesKey("life_demo_seed_day")
        val WEALTH_DEMO_SEEDED = booleanPreferencesKey("wealth_demo_seeded")
        val WEALTH_DEMO_SEED_VERSION = intPreferencesKey("wealth_demo_seed_version")

        /**
         * 播种演示数据时的应用**语言码**（`zh` / `en`）：演示内容是**存库的文案**，
         * 切语言后要整批重播（见 DemoDataSeeder）。只记语言码不记完整 locale——
         * 文案只分中英两套，记 `en-US` 会与 `en` 判成"语言变了"而白重播。
         */
        val DEMO_SEED_LANGUAGE = stringPreferencesKey("demo_seed_language")
        val LIFE_FOCUS_TIMER_START_AT = longPreferencesKey("life_focus_timer_start_at")
        val LIFE_FOCUS_TIMER_ACCUM_MS = longPreferencesKey("life_focus_timer_accum_ms")

        /** 计时归属的条目 id（0 = 旧版遗留/无归属）：会话必须记回开始计时的那条记录。 */
        val LIFE_FOCUS_TIMER_ITEM_ID = longPreferencesKey("life_focus_timer_item_id")
        val LIFE_CALENDAR_SELECTED_DATE = longPreferencesKey("life_calendar_selected_date")
        val CALENDAR_SYNC_ENABLED = booleanPreferencesKey("calendar_sync_enabled")
        val DEFAULT_START_PAGE = stringPreferencesKey("default_start_page")
        val LANGUAGE = stringPreferencesKey("language")

        /** 每日小票的纸面样式：明细流水 / 分类汇总（账单页点日期行弹出的小票）。 */
        const val RECEIPT_STYLE_DETAIL = "detail"
        const val RECEIPT_STYLE_SUMMARY = "summary"
        val RECEIPT_STYLE = stringPreferencesKey("receipt_style")

        /**
         * 旧版语言方案的一次性迁移标记（v1.4.1 前：语言存 DataStore 且启动时手动恢复）。
         * 迁移完成后语言持久化归系统/AppCompat 管（见 LanguageHelper），此键只防重复回灌。
         */
        val LANGUAGE_MIGRATED = booleanPreferencesKey("language_migrated")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val ENCRYPTED_PIN = stringPreferencesKey("encrypted_pin")

        /**
         * 统一的「提前几天提醒」。
         *
         * 原先生日 / 纪念日 / 保质期各有一个，设置页因此出现三行几乎一样的条目（用户分不清谁是谁）。
         * 合并之后**旧键仍然要读**（见 [resolveReminderAdvanceDays]）：旧值是用户一格格点出来的，
         * 不能让升级把它悄悄变回默认值。
         */
        val REMINDER_ADVANCE_DAYS = intPreferencesKey("reminder_advance_days")

        /** 提前天数的默认值。 */
        const val DEFAULT_REMINDER_ADVANCE_DAYS = 3

        /** 合并前的旧键，**只读不写**。键名取自 v1.4.0 发布版，不能改（改了就读不到存量用户的值）。 */
        val LEGACY_BIRTHDAY_ADVANCE_DAYS = intPreferencesKey("birthday_reminder_advance_days")
        val LEGACY_ANNIVERSARY_ADVANCE_DAYS = intPreferencesKey("anniversary_reminder_advance_days")
        val LEGACY_ASSET_EXPIRY_ADVANCE_DAYS = intPreferencesKey("asset_expiry_reminder_advance_days")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val BILL_REMINDER_ENABLED = booleanPreferencesKey("bill_reminder_enabled")
        val ASSET_EXPIRY_REMINDER_ENABLED = booleanPreferencesKey("asset_expiry_reminder_enabled")
        val DAILY_REMINDER_HOUR = intPreferencesKey("daily_reminder_hour")
        val DAILY_REMINDER_MINUTE = intPreferencesKey("daily_reminder_minute")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ASSET_PANEL_EXPANDED = booleanPreferencesKey("asset_panel_expanded")

        /** GitHub 版本更新检查：默认关闭自动检查；间隔 1/7/30 天；发现新版本默认弹窗提醒。 */
        val UPDATE_AUTO_CHECK = booleanPreferencesKey("update_auto_check")
        val UPDATE_CHECK_INTERVAL_DAYS = intPreferencesKey("update_check_interval_days")
        val LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        val IGNORED_UPDATE_VERSION = stringPreferencesKey("ignored_update_version")
        const val DEFAULT_UPDATE_INTERVAL_DAYS = 7

        /** 多币种：本位币（默认 CNY）、锁定标记；汇率自动更新默认关闭，间隔 1/7/30 天。 */
        val BASE_CURRENCY = stringPreferencesKey("base_currency")
        /** 添加账户页外露的 4 个常用账户预设 id（逗号分隔）。 */
        val WALLET_QUICK_PRESET_IDS = stringPreferencesKey("wallet_quick_preset_ids")
        const val DEFAULT_WALLET_QUICK_PRESET_IDS = "cash,wechat,alipay,debit_card"
        val BASE_CURRENCY_LOCKED = booleanPreferencesKey("base_currency_locked")
        val EXCHANGE_RATE_AUTO_UPDATE = booleanPreferencesKey("exchange_rate_auto_update")
        val EXCHANGE_RATE_UPDATE_INTERVAL_DAYS = intPreferencesKey("exchange_rate_update_interval_days")
        val LAST_EXCHANGE_RATE_UPDATE_AT = longPreferencesKey("last_exchange_rate_update_at")
        val EXCHANGE_RATE_AUTO_DIRECTION_FIXED = booleanPreferencesKey("exchange_rate_auto_direction_fixed")
        val EXCHANGE_RATE_ANCHOR_MIGRATED = booleanPreferencesKey("exchange_rate_anchor_migrated")
        const val DEFAULT_EXCHANGE_RATE_INTERVAL_DAYS = 1

        /**
         * 网格视图物品卡样式（全局一套，切换即生效）：
         * - [ASSET_GRID_STYLE_SMALL] 小图 · 浅底面板（沿用旧值 "small"）
         * - [ASSET_GRID_STYLE_SMALL_LINE] 小图 · 无面板（**默认**，见 [DEFAULT_ASSET_GRID_STYLE]）
         * - [ASSET_GRID_STYLE_LARGE] 大图（沿用旧值 "large"）
         * - [ASSET_GRID_STYLE_LARGE_ADAPTIVE] 大图 · 自适应比例（内嵌圆角封面，高度随原图）
         * - [ASSET_GRID_STYLE_LARGE_IMMERSIVE] 沉浸大图（图上覆字）
         * 旧版本存下的 "small"/"large" 直接对应前两套样式，无需迁移。
         */
        const val ASSET_GRID_STYLE_SMALL = "small"
        const val ASSET_GRID_STYLE_SMALL_LINE = "small_line"
        const val ASSET_GRID_STYLE_LARGE = "large"
        const val ASSET_GRID_STYLE_LARGE_ADAPTIVE = "large_adaptive"
        const val ASSET_GRID_STYLE_LARGE_IMMERSIVE = "large_immersive"

        /**
         * 网格卡片样式的缺省值：**小图 · 无面板**（2026-12 用户定稿，不再用浅底面板那一档）。
         * 只有本地没写过这个键时才生效；老用户已选的样式不受影响。
         */
        const val DEFAULT_ASSET_GRID_STYLE = ASSET_GRID_STYLE_SMALL_LINE
        val ASSET_GRID_CARD_STYLE = stringPreferencesKey("asset_grid_card_style")

        /** 列表视图物品卡样式：[ASSET_LIST_STYLE_SMALL] 横向小图（默认）/ [ASSET_LIST_STYLE_LARGE] 左大图横卡。 */
        const val ASSET_LIST_STYLE_SMALL = "small"
        const val ASSET_LIST_STYLE_LARGE = "large"
        val ASSET_LIST_CARD_STYLE = stringPreferencesKey("asset_list_card_style")
        val PROFILE_NICKNAME = stringPreferencesKey("profile_nickname")
        val PROFILE_SIGNATURE = stringPreferencesKey("profile_signature")
        val PROFILE_AVATAR = stringPreferencesKey("profile_avatar")
        val PROFILE_AVATAR_PATH = stringPreferencesKey("profile_avatar_path")
        val CATEGORY_COLOR_OVERRIDES = stringPreferencesKey("category_color_overrides")
        val PRESET_CATEGORY_OVERRIDES = stringPreferencesKey("preset_category_overrides")
        val VAULT_SALT = stringPreferencesKey("vault_salt")
        val VAULT_KEY_WRAP = stringPreferencesKey("vault_key_wrap")
        val VAULT_KDF_ITERATIONS = intPreferencesKey("vault_kdf_iterations")
        val VAULT_REQUIRE_AUTH = booleanPreferencesKey("vault_require_auth")
        val VAULT_BIO_ENABLED = booleanPreferencesKey("vault_bio_enabled")
        val VAULT_BIO_KEY_WRAP = stringPreferencesKey("vault_bio_key_wrap")
        val VAULT_NO_LOCK = booleanPreferencesKey("vault_no_lock")
        val VAULT_NO_LOCK_BANNER_DISMISSED = booleanPreferencesKey("vault_no_lock_banner_dismissed")
        val AUTO_LOCK_MODE = stringPreferencesKey("auto_lock_mode")
        val AUTO_LOCK_TIMEOUT_MINUTES = intPreferencesKey("auto_lock_timeout_minutes")
        val VAULT_CARD_IDENTITY = stringPreferencesKey("vault_card_identity")
        val APP_ICON_STYLE = stringPreferencesKey("app_icon_style")
        val THEME_COLOR = stringPreferencesKey("theme_color")
        val WALLPAPER_STYLE = stringPreferencesKey("wallpaper_style")
        val WALLPAPER_BLUR = floatPreferencesKey("wallpaper_blur")
        val WALLPAPER_OPACITY = floatPreferencesKey("wallpaper_opacity")
        val WALLPAPER_CUSTOM_URI = stringPreferencesKey("wallpaper_custom_uri")
        val WALLPAPER_CUSTOM_COLOR = stringPreferencesKey("wallpaper_custom_color")
        val WALLPAPER_CUSTOM_GEN = intPreferencesKey("wallpaper_custom_gen")
        /**
         * 首页预算卡支出列下方那一行显示什么：true = 较上期同期的环比，false = 剩余 / 超出金额。
         *
         * 默认 false（显示剩余）：环比要等上期有记账才出现，新用户第一次看到的是空白，
         * 而「还剩多少」任何时候都算得出。键名固定，改名会让老用户的开关重置。
         */
        val BUDGET_CARD_TREND = booleanPreferencesKey("budget_card_trend")
        val DASHBOARD_MESSAGE_MODE = booleanPreferencesKey("dashboard_message_mode")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_INTERVAL_DAYS = intPreferencesKey("auto_backup_interval_days")
        val AUTO_BACKUP_KEEP_COUNT = intPreferencesKey("auto_backup_keep_count")
        val AUTO_BACKUP_LAST_ERROR_AT = longPreferencesKey("auto_backup_last_error_at")
        val AUTO_BACKUP_LAST_ERROR_MSG = stringPreferencesKey("auto_backup_last_error_msg")
        // 非敏感痕迹位：用户设置过备份密码。备份密码本体绑定设备 Keystore、不随快照走，
        // 重装/换机后「记住」失效并静默退回明文——靠这一位随快照恢复，把静默降级变成显式提示
        val BACKUP_PASSWORD_EVER_SET = booleanPreferencesKey("backup_password_ever_set")

        const val AUTO_LOCK_MODE_IMMEDIATE = "immediate"
        const val AUTO_LOCK_MODE_SYSTEM = "system"
        const val AUTO_LOCK_MODE_TIMEOUT = "timeout"
        const val DEFAULT_AUTO_LOCK_TIMEOUT_MINUTES = 5

        const val APP_ICON_WHITE_CYAN = "white_cyan"
        const val APP_ICON_BLACK_WHITE = "black_white"
        const val APP_ICON_WHITE_BLACK = "white_black"
        const val APP_ICON_CYAN_WHITE = "cyan_white"

        // 旧版图标别名（对应 alias 已从 Manifest 移除），仅为老用户升级后归一化保留
        const val APP_ICON_WHITE_GREEN_LEGACY = "white_green"
        // 「绿白」已下线并入白青（2026-12）：老用户归一化到白青，桌面图标由同一个 alias 承接、不会消失
        const val APP_ICON_GREEN_WHITE_LEGACY = "green_white"
        const val DEFAULT_APP_ICON_STYLE = APP_ICON_CYAN_WHITE
        const val DEFAULT_THEME_COLOR = "cyan"
        const val DEFAULT_WALLPAPER_STYLE = "none"
        const val DEFAULT_WALLPAPER_BLUR = 0f
        const val DEFAULT_WALLPAPER_OPACITY = 1f
        const val DEFAULT_WALLPAPER_CUSTOM_COLOR = "#FFFFFF"

        /** 自定义壁纸的「第几张」：每选一次新图 +1，是解码结果的失效凭据（见 setWallpaperCustomUri）。 */
        const val DEFAULT_WALLPAPER_CUSTOM_GEN = 0
        const val DEFAULT_WIDGET_OPACITY = 1f

        /** 下界 0.2：最透的一档，再低整卡就快看不见了。语义是**不透明度**（1 = 完全不透明）。 */
        const val MIN_WIDGET_OPACITY = 0.2f

        // ========== 自动备份 ==========
        const val DEFAULT_AUTO_BACKUP_INTERVAL_DAYS = 1
        const val DEFAULT_AUTO_BACKUP_KEEP_COUNT = 7

        /** 频率上界：超过一周的间隔在"记录类 App"场景里已失去备份意义，且容易被用户误设。 */
        const val MAX_AUTO_BACKUP_INTERVAL_DAYS = 7

        /** 频率可选项（天）。 */
        val AUTO_BACKUP_INTERVAL_OPTIONS = listOf(1, 3, 7)

        /** 本机备份保留份数可选项。份数越多占用越大，交给用户按存储情况决定。 */
        val AUTO_BACKUP_KEEP_OPTIONS = listOf(3, 7, 15, 30)
    }

    val themeMode: Flow<String> = prefsFlow.map { it[THEME_MODE] ?: "SYSTEM" }
    val defaultBillType: Flow<String> = prefsFlow.map { it[DEFAULT_BILL_TYPE] ?: "EXPENSE" }
    val budgetReminderEnabled: Flow<Boolean> = prefsFlow.map { it[BUDGET_REMINDER_ENABLED] ?: true }
    /** 预算系统通知开关（默认开）。 */
    val budgetNotifyEnabled: Flow<Boolean> = prefsFlow.map { it[BUDGET_NOTIFY_ENABLED] ?: true }
    val assetViewMode: Flow<Boolean> = prefsFlow.map { it[ASSET_VIEW_MODE] ?: false }

    /** 预算卡第三行：true = 较上月环比，false = 剩余 / 超出金额（默认）。 */
    val budgetCardTrend: Flow<Boolean> = prefsFlow.map { it[BUDGET_CARD_TREND] ?: false }

    suspend fun setThemeMode(mode: String) {
        // 同步镜像给启动窗口用（见 themeModeForSplash）：DataStore 是异步的，MainActivity
        // 在 super.onCreate() 之前读不到它。
        themeMirrorPrefs().edit().putString(KEY_THEME_MODE_MIRROR, mode).apply()
        context.dataStore.edit { it[THEME_MODE] = mode }
    }
    suspend fun setDefaultBillType(type: String) {
        context.dataStore.edit { it[DEFAULT_BILL_TYPE] = type }
    }
    suspend fun setBudgetReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[BUDGET_REMINDER_ENABLED] = enabled }
    }
    suspend fun setBudgetNotifyEnabled(enabled: Boolean) {
        context.dataStore.edit { it[BUDGET_NOTIFY_ENABLED] = enabled }
    }
    /** 预算通知去重账本（读）。损坏或为空时按「没提醒过」处理。 */
    suspend fun budgetAlertNotified(): Map<String, Int> {
        val raw = context.dataStore.data.first()[BUDGET_ALERT_NOTIFIED] ?: return emptyMap()
        return try {
            kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                .decodeFromString<Map<String, Int>>(raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }
    suspend fun setBudgetAlertNotified(map: Map<String, Int>) {
        val raw = kotlinx.serialization.json.Json.encodeToString(map)
        context.dataStore.edit { it[BUDGET_ALERT_NOTIFIED] = raw }
    }
    suspend fun setBudgetCardTrend(showTrend: Boolean) {
        context.dataStore.edit { it[BUDGET_CARD_TREND] = showTrend }
    }

    /** 同步读（首页首帧要用，不等 DataStore 首发射）。 */
    fun getBudgetCardTrendSync(): Boolean = prefsState.value[BUDGET_CARD_TREND] ?: false

    suspend fun setAssetViewMode(isGrid: Boolean) {
        context.dataStore.edit { it[ASSET_VIEW_MODE] = isGrid }
    }

    val calendarSyncEnabled: Flow<Boolean> = prefsFlow.map { it[CALENDAR_SYNC_ENABLED] ?: false }

    suspend fun setCalendarSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[CALENDAR_SYNC_ENABLED] = enabled }
    }

    // ── 专注计时持久化：离屏/杀进程后计时继续 ──
    // startAt > 0 = 计时中；accumMs = 暂停前累计。elapsed = accumMs + (now - startAt)。
    // itemId = 归属条目；计时是全局单份的，没有归属就会把会话记到「恰好打开的那条」记录上。
    val lifeFocusTimerStartAt: Flow<Long> = prefsFlow.map { it[LIFE_FOCUS_TIMER_START_AT] ?: 0L }
    val lifeFocusTimerAccumMs: Flow<Long> = prefsFlow.map { it[LIFE_FOCUS_TIMER_ACCUM_MS] ?: 0L }
    val lifeFocusTimerItemId: Flow<Long> = prefsFlow.map { it[LIFE_FOCUS_TIMER_ITEM_ID] ?: 0L }

    /** 三键一次写入：计时状态与归属成对，分开写会出现「计时中但无归属」的中间态。 */
    suspend fun setFocusTimer(startAt: Long, accumMs: Long, itemId: Long) {
        context.dataStore.edit {
            it[LIFE_FOCUS_TIMER_START_AT] = startAt
            it[LIFE_FOCUS_TIMER_ACCUM_MS] = accumMs
            it[LIFE_FOCUS_TIMER_ITEM_ID] = itemId
        }
    }

    val themeColor: Flow<String> = prefsFlow.map { it[THEME_COLOR] ?: DEFAULT_THEME_COLOR }

    suspend fun setThemeColor(color: String) {
        context.dataStore.edit { it[THEME_COLOR] = color }
    }

    val appIconStyle: Flow<String> = prefsFlow.map {
        when (val style = it[APP_ICON_STYLE]) {
            // 升级前选过已下线的 white_green 图标：归一化到新的默认青白，避免设置页选中态异常
            APP_ICON_WHITE_GREEN_LEGACY -> DEFAULT_APP_ICON_STYLE
            // 绿白已并入白青：老用户升级后落到白青（alias 组件名仍是 IconGreenWhite，桌面图标不会消失）
            APP_ICON_GREEN_WHITE_LEGACY -> APP_ICON_WHITE_CYAN
            null -> DEFAULT_APP_ICON_STYLE
            else -> style
        }
    }

    suspend fun setAppIconStyle(style: String) {
        context.dataStore.edit { it[APP_ICON_STYLE] = style }
    }

    val wallpaperStyle: Flow<String> = prefsFlow.map { it[WALLPAPER_STYLE] ?: DEFAULT_WALLPAPER_STYLE }
    val wallpaperBlur: Flow<Float> = prefsFlow.map { it[WALLPAPER_BLUR] ?: DEFAULT_WALLPAPER_BLUR }
    val wallpaperOpacity: Flow<Float> = prefsFlow.map { it[WALLPAPER_OPACITY] ?: DEFAULT_WALLPAPER_OPACITY }
    val wallpaperCustomUri: Flow<String> = prefsFlow.map { it[WALLPAPER_CUSTOM_URI] ?: "" }
    val wallpaperCustomColor: Flow<String> = prefsFlow.map { it[WALLPAPER_CUSTOM_COLOR] ?: DEFAULT_WALLPAPER_CUSTOM_COLOR }
    val wallpaperCustomGen: Flow<Int> = prefsFlow.map { it[WALLPAPER_CUSTOM_GEN] ?: DEFAULT_WALLPAPER_CUSTOM_GEN }

    suspend fun setWallpaperStyle(style: String) {
        context.dataStore.edit { it[WALLPAPER_STYLE] = style }
    }
    suspend fun setWallpaperBlur(blur: Float) {
        context.dataStore.edit { it[WALLPAPER_BLUR] = blur }
    }
    suspend fun setWallpaperOpacity(opacity: Float) {
        context.dataStore.edit { it[WALLPAPER_OPACITY] = opacity }
    }
    suspend fun setWallpaperCustomUri(uri: String) {
        // 自定义壁纸固定覆盖写到同一个文件，所以「再选一次图」时 uri 字符串**不变**、只有文件内容变了。
        // 只写 uri 的话值前后相同 → 下游 MutableState 判等跳过 → 整条链路都不会重组，新图永远刷不出来。
        // 因此在同一次 edit 里带上代数 +1：它是解码结果的失效凭据（缓存 key、produceState key 都含它），
        // 换图后才会重新解码。合在一次 edit 里，保证两个值永远一致。
        context.dataStore.edit {
            it[WALLPAPER_CUSTOM_URI] = uri
            it[WALLPAPER_CUSTOM_GEN] = (it[WALLPAPER_CUSTOM_GEN] ?: DEFAULT_WALLPAPER_CUSTOM_GEN) + 1
        }
    }
    suspend fun setWallpaperCustomColor(color: String) {
        context.dataStore.edit { it[WALLPAPER_CUSTOM_COLOR] = color }
    }

    /**
     * 主题 / 壁纸偏好的**同步快照**，只给 UI 首帧用（为什么要它见 [ThemeSnapshot] 的类注释）。
     *
     * 取值一律走 [prefsState]（Eagerly 的 StateFlow，Application 启动即开始加载）：
     * - 暖启动（进程存活、Activity 重建）时它必定已有值 → 首帧直接是真实偏好，跳变消失；
     * - 冷启动若 DataStore 尚未读完则退化为默认值（等价于旧行为，此时开屏页仍在保持，看不到）。
     *
     * 刻意不阻塞主线程等 DataStore：那会把「首帧延迟」换成启动卡顿，得不偿失。
     */
    fun themeSnapshot(): ThemeSnapshot = resolveThemeSnapshot(prefsState.value)

    // ── 启动首帧的深浅色：给 MainActivity 在 super.onCreate() 前同步读 ──

    private fun themeMirrorPrefs() =
        context.getSharedPreferences(THEME_MIRROR_PREFS, Context.MODE_PRIVATE)

    /**
     * 供 [androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode] 用的**同步**主题模式。
     *
     * 为什么不用 [themeSnapshot]：DataStore 是异步加载的，Activity 起来时 `prefsState` 可能
     * 还是空的 → 开屏 / 窗口底色会退化成「跟随系统」，与应用内选的深浅色不一致（白闪/黑闪）。
     * 所以 [setThemeMode] 额外写一份 SharedPreferences 镜像，这里同步读；镜像还没写过时
     * （升级后首次启动）回退 DataStore 快照并回写，再回退 SYSTEM。
     *
     * 只影响 values-night 资源的解析（开屏、windowBackground、状态栏），运行中的配色仍由 Compose 管。
     */
    fun themeModeForSplash(): String {
        val mirror = themeMirrorPrefs()
        val stored = mirror.getString(KEY_THEME_MODE_MIRROR, null)
        val resolved = stored ?: prefsState.value[THEME_MODE] ?: THEME_MODE_SYSTEM
        if (stored != resolved) {
            mirror.edit().putString(KEY_THEME_MODE_MIRROR, resolved).apply()
        }
        return resolved
    }

    // ── 小组件按实例的配置（账本选择）：键带 appWidgetId，一个组件一份 ──

    private fun widgetBookKey(appWidgetId: Int) = stringPreferencesKey("widget_book_$appWidgetId")

    private fun widgetOpacityKey(appWidgetId: Int) = floatPreferencesKey("widget_opacity_$appWidgetId")

    private fun widgetAccentThemeKey(appWidgetId: Int) = stringPreferencesKey("widget_accent_theme_$appWidgetId")

    private fun widgetBackgroundKey(appWidgetId: Int) = stringPreferencesKey("widget_bg_color_$appWidgetId")

    /**
     * 某个组件实例的强调色覆盖：null = 跟随应用主题包；非 null = 强制用指定主题包的主色
     * （值是 ThemePackages 的 id，如 "cyan"）。让单个组件的配色独立于应用当前主题。
     */
    fun widgetAccentThemeFor(appWidgetId: Int): Flow<String?> = prefsFlow.map { prefs ->
        prefs[widgetAccentThemeKey(appWidgetId)]
    }

    /** 传 null = 取消覆盖、回到跟随应用。 */
    suspend fun setWidgetAccentThemeFor(appWidgetId: Int, themeId: String?) {
        context.dataStore.edit { prefs ->
            val key = widgetAccentThemeKey(appWidgetId)
            if (themeId == null) {
                prefs.remove(key)
            } else {
                prefs[key] = themeId
            }
        }
    }

    /**
     * 某个组件实例的**实际**不透明度：有按实例的覆盖就用它，没有就是 [DEFAULT_WIDGET_OPACITY]。
     * 越界值一律夹回合法区间，避免坏值写进偏好后组件隐形。
     */
    fun widgetOpacityFor(appWidgetId: Int): Flow<Float> = prefsFlow.map { prefs ->
        (prefs[widgetOpacityKey(appWidgetId)] ?: DEFAULT_WIDGET_OPACITY)
            .coerceIn(MIN_WIDGET_OPACITY, 1f)
    }

    /** 该实例的**覆盖值**；null = 没有覆盖、用默认值（配置页要据此显示「跟随默认」还是「已自定义」）。 */
    fun widgetOpacityOverride(appWidgetId: Int): Flow<Float?> = prefsFlow.map { prefs ->
        prefs[widgetOpacityKey(appWidgetId)]?.coerceIn(MIN_WIDGET_OPACITY, 1f)
    }

    /** 传 null = 取消覆盖、回到默认（直接删键，不留脏值）。 */
    suspend fun setWidgetOpacityFor(appWidgetId: Int, opacity: Float?) {
        context.dataStore.edit { prefs ->
            val key = widgetOpacityKey(appWidgetId)
            if (opacity == null) {
                prefs.remove(key)
            } else {
                prefs[key] = opacity.coerceIn(MIN_WIDGET_OPACITY, 1f)
            }
        }
    }

    /**
     * 某个组件实例的**背景色**（hex，如 "#RRGGBB"）；null = 默认卡片底色。
     * 刻意与 app 的全局壁纸（WALLPAPER_*）脱钩：小组件的背景是逐实例的个性化项，
     * 编辑入口在添加面板与配置页，不随 app 壁纸联动。
     */
    fun widgetBackgroundFor(appWidgetId: Int): Flow<String?> =
        prefsFlow.map { prefs -> prefs[widgetBackgroundKey(appWidgetId)] }

    /** colorHex 传 null = 回到默认卡片底色（直接删键，不留脏值）。 */
    suspend fun setWidgetBackgroundFor(appWidgetId: Int, colorHex: String?) {
        context.dataStore.edit { prefs ->
            val key = widgetBackgroundKey(appWidgetId)
            if (colorHex == null) prefs.remove(key) else prefs[key] = colorHex
        }
    }

    // ── 图片背景的模糊度（逐实例；只对 img: 背景生效，0 = 不模糊） ──

    private fun widgetBlurKey(appWidgetId: Int) =
        floatPreferencesKey("widget_blur_$appWidgetId")

    /** 该实例图片背景的模糊度 0..1；null/0 = 不模糊。 */
    fun widgetBlurFor(appWidgetId: Int): Flow<Float> = prefsFlow.map { prefs ->
        (prefs[widgetBlurKey(appWidgetId)] ?: 0f).coerceIn(0f, 1f)
    }

    /** blur 传 null 或 0 = 不模糊（直接删键，不留脏值）。 */
    suspend fun setWidgetBlurFor(appWidgetId: Int, blur: Float?) {
        context.dataStore.edit { prefs ->
            val key = widgetBlurKey(appWidgetId)
            if (blur == null || blur <= 0f) prefs.remove(key) else prefs[key] = blur.coerceIn(0f, 1f)
        }
    }

    /** 组件实例选中的账本；**无键 = 全账本**（默认，也是老用户升级后的行为）。 */
    fun widgetBook(appWidgetId: Int): Flow<Long?> =
        prefsFlow.map { it[widgetBookKey(appWidgetId)]?.toLongOrNull() }

    /** bookId 传 null 表示全账本：直接删键，不留 "null" 之类的脏值。 */
    suspend fun setWidgetBook(appWidgetId: Int, bookId: Long?) {
        context.dataStore.edit { prefs ->
            val key = widgetBookKey(appWidgetId)
            if (bookId == null) prefs.remove(key) else prefs[key] = bookId.toString()
        }
    }

    val dashboardMessageMode: Flow<Boolean> = prefsFlow.map { it[DASHBOARD_MESSAGE_MODE] ?: false }

    suspend fun setDashboardMessageMode(enabled: Boolean) {
        context.dataStore.edit { it[DASHBOARD_MESSAGE_MODE] = enabled }
    }

    fun getDashboardMessageModeSync(): Boolean = prefsState.value[DASHBOARD_MESSAGE_MODE] ?: false

    // ========== 自动备份 ==========
    // 系统级 Auto Backup 已关闭（AndroidManifest: allowBackup="false"，因包内密码本密钥不可外流），
    // 因此 App 内备份是用户唯一的数据退路：它必须可开关、可调节奏、可看到结果，不能是黑盒。

    // 默认关闭：备份位置/密码是用户自己的决定，静默开启会让人以为"没开过也就无所谓"
    val autoBackupEnabled: Flow<Boolean> = prefsFlow.map { it[AUTO_BACKUP_ENABLED] ?: false }
    val autoBackupIntervalDays: Flow<Int> =
        prefsFlow.map { it[AUTO_BACKUP_INTERVAL_DAYS] ?: DEFAULT_AUTO_BACKUP_INTERVAL_DAYS }
    val autoBackupKeepCount: Flow<Int> =
        prefsFlow.map { it[AUTO_BACKUP_KEEP_COUNT] ?: DEFAULT_AUTO_BACKUP_KEEP_COUNT }

    /** 最近一次自动备份失败的时间戳（0 = 无失败记录）。 */
    val autoBackupLastErrorAt: Flow<Long> = prefsFlow.map { it[AUTO_BACKUP_LAST_ERROR_AT] ?: 0L }
    val autoBackupLastErrorMsg: Flow<String> = prefsFlow.map { it[AUTO_BACKUP_LAST_ERROR_MSG] ?: "" }

    /** 只置 true、不清 false：「曾用过加密备份」是历史事实，用户清掉密码后仍要据此提示明文降级。 */
    val backupPasswordEverSet: Flow<Boolean> = prefsFlow.map { it[BACKUP_PASSWORD_EVER_SET] ?: false }

    suspend fun setBackupPasswordEverSet(everSet: Boolean) {
        context.dataStore.edit { it[BACKUP_PASSWORD_EVER_SET] = everSet }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun setAutoBackupIntervalDays(days: Int) {
        context.dataStore.edit { it[AUTO_BACKUP_INTERVAL_DAYS] = days.coerceIn(1, MAX_AUTO_BACKUP_INTERVAL_DAYS) }
    }

    suspend fun setAutoBackupKeepCount(count: Int) {
        context.dataStore.edit { it[AUTO_BACKUP_KEEP_COUNT] = count.coerceAtLeast(1) }
    }

    /** 记录自动备份失败；成功后由 [clearAutoBackupError] 清除，避免旧错误长期挂在健康度卡片上。 */
    suspend fun recordAutoBackupError(message: String, at: Long = System.currentTimeMillis()) {
        context.dataStore.edit {
            it[AUTO_BACKUP_LAST_ERROR_AT] = at
            it[AUTO_BACKUP_LAST_ERROR_MSG] = message
        }
    }

    suspend fun clearAutoBackupError() {
        context.dataStore.edit {
            it[AUTO_BACKUP_LAST_ERROR_AT] = 0L
            it[AUTO_BACKUP_LAST_ERROR_MSG] = ""
        }
    }

    val defaultStartPage: Flow<String> = prefsFlow.map { it[DEFAULT_START_PAGE] ?: "dashboard" }

    suspend fun setDefaultStartPage(route: String) {
        context.dataStore.edit { it[DEFAULT_START_PAGE] = route }
    }

    val language: Flow<String> = prefsFlow.map { it[LANGUAGE] ?: "SYSTEM" }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[LANGUAGE] = lang }
    }

    val receiptStyle: Flow<String> = prefsFlow.map { it[RECEIPT_STYLE] ?: RECEIPT_STYLE_DETAIL }

    suspend fun setReceiptStyle(style: String) {
        context.dataStore.edit { it[RECEIPT_STYLE] = style }
    }

    /** 仅在启动迁移时置 true（见 LanguageHelper.syncStoredLanguageFromSystem），此后不再读取。 */
    val languageMigrated: Flow<Boolean> = prefsFlow.map { it[LANGUAGE_MIGRATED] ?: false }

    suspend fun setLanguageMigrated() {
        context.dataStore.edit { it[LANGUAGE_MIGRATED] = true }
    }

    val dashboardCardConfigs: Flow<List<DashboardCardConfig>> = prefsFlow.map { prefs ->
        val json = prefs[DASHBOARD_CARD_CONFIGS]
        if (json == null) {
            DashboardCardConfig.defaults
        } else {
            val stored = DashboardCardConfig.fromJson(json)
            // 保留用户自定义的存储顺序（拖拽排序依赖该顺序持久化），
            // 仅把新版本新增的卡片（如 VAULT）追加到末尾，避免用户丢失新卡片
            val storedTypes = stored.map { it.type }.toSet()
            stored + DashboardCardConfig.defaults.filter { it.type !in storedTypes }
        }
    }

    suspend fun saveDashboardCardConfigs(configs: List<DashboardCardConfig>) {
        context.dataStore.edit { it[DASHBOARD_CARD_CONFIGS] = DashboardCardConfig.toJson(configs) }
    }

    /**
     * **全 App 唯一演示开关**（API 名改自历史上的 `lifeDemoMode`——它早已不只管生活页）：
     * 开启时财富模块播种示例账本/账单/物品、生活模块按互斥口径取示例行（生活示例内容
     * 暂空载，见 [LifeDemoSeeder]）；供截图/演示与新手引导；**默认开启**。
     * `distinctUntilChanged`：DataStore 任意键写入都会重发 prefsFlow，不去重的话
     * 每存一条无关偏好，下游按演示态展开的 4 条查询就会全部重跑。
     */
    val demoMode: Flow<Boolean> =
        prefsFlow.map { it[LIFE_DEMO_MODE] ?: true }.distinctUntilChanged()

    suspend fun setDemoMode(enabled: Boolean) {
        context.dataStore.edit { it[LIFE_DEMO_MODE] = enabled }
    }

    /**
     * 上次从创建面板选择的模板 **id**（FAB 长按直达用）。
     * 语义是「上次在创建面板选了谁」——高频用户八成的记录就一两个模板，
     * 长按 FAB 省掉弹窗一层。未选过为空（长按退化为单击）。
     *
     * 存 id 而不是图标：图标是显示属性、会撞（自定义模板从内置图标里挑），
     * 撞了以后「上次是谁」就认不出来（同 LifeRoute.LifeCreateRecord 的说明）。
     */
    val lifeLastTemplateId: Flow<Long?> = prefsFlow.map { it[LIFE_LAST_TEMPLATE_ID] }

    suspend fun setLifeLastTemplateId(templateId: Long) {
        context.dataStore.edit { it[LIFE_LAST_TEMPLATE_ID] = templateId }
    }

    /** 首次进入演示模式时的一次性说明是否已看过（用户定：默认开启，但要提醒）。 */
    /**
     * 示例数据当前是否已播种。
     * 关闭演示模式时置 false ⟹ **下次开启会重建**（用户定：关掉再开等于是重置，
     * 编辑过或删过的示例都会复原）。
     */
    val lifeDemoSeeded: Flow<Boolean> = prefsFlow.map { it[LIFE_DEMO_SEEDED] ?: false }

    suspend fun setLifeDemoSeeded(seeded: Boolean) {
        context.dataStore.edit { it[LIFE_DEMO_SEEDED] = seeded }
    }

    /**
     * 已播种示例内容的**版本号**（默认 0 = 从未按版本号播种）。
     *
     * 示例内容（`LifeDemoData`）是**真实写进库的行**，改动代码不会自动改写库里已有的行。
     * 所以每次改示例条目/标题就把 `LifeDemoSeeder.SEED_VERSION` +1：启动或开启演示时
     * 若发现库内版本落后，就**自动重播种** —— 否则改示例只对全新用户生效，
     * 老用户看不到任何变化（只能手动关/开演示模式来重置）。
     */
    val lifeDemoSeedVersion: Flow<Int> = prefsFlow.map { it[LIFE_DEMO_SEED_VERSION] ?: 0 }

    suspend fun setLifeDemoSeedVersion(version: Int) {
        context.dataStore.edit { it[LIFE_DEMO_SEED_VERSION] = version }
    }

    /**
     * 示例数据上次播种的**本地日期**（epochDay；0 = 从未记录，按"需要重锚"处理）。
     * 见 [LIFE_DEMO_SEED_DAY]：示例行日期锚在播种当天，隔天必须重播才不会「今天全空」。
     */
    val lifeDemoSeedDay: Flow<Long> = prefsFlow.map { it[LIFE_DEMO_SEED_DAY] ?: 0L }

    suspend fun setLifeDemoSeedDay(epochDay: Long) {
        context.dataStore.edit { it[LIFE_DEMO_SEED_DAY] = epochDay }
    }

    // ── 演示数据（记账 / 物品）：与生活页同款「已播种 + 版本」双条件 ──

    val wealthDemoSeeded: Flow<Boolean> = prefsFlow.map { it[WEALTH_DEMO_SEEDED] ?: false }

    suspend fun setWealthDemoSeeded(seeded: Boolean) {
        context.dataStore.edit { it[WEALTH_DEMO_SEEDED] = seeded }
    }

    val wealthDemoSeedVersion: Flow<Int> = prefsFlow.map { it[WEALTH_DEMO_SEED_VERSION] ?: 0 }

    suspend fun setWealthDemoSeedVersion(version: Int) {
        context.dataStore.edit { it[WEALTH_DEMO_SEED_VERSION] = version }
    }

    /** 播种演示数据时的应用语言码（null = 尚未记录；null 也算"与当前语言不一致"，见 DemoDataSeeder）。 */
    val demoSeedLanguage: Flow<String?> = prefsFlow.map { it[DEMO_SEED_LANGUAGE] }

    suspend fun setDemoSeedLanguage(language: String) {
        context.dataStore.edit { it[DEMO_SEED_LANGUAGE] = language }
    }

    val lifeCalendarSelectedDate: Flow<Long> = prefsFlow.map { it[LIFE_CALENDAR_SELECTED_DATE] ?: java.time.LocalDate.now().toEpochDay() }

    suspend fun setLifeCalendarSelectedDate(epochDay: Long) {
        context.dataStore.edit { it[LIFE_CALENDAR_SELECTED_DATE] = epochDay }
    }

    fun isAppLockEnabled(): Boolean = prefsState.value[APP_LOCK_ENABLED] ?: false

    val appLockEnabledFlow: Flow<Boolean> = prefsFlow.map { it[APP_LOCK_ENABLED] ?: false }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[APP_LOCK_ENABLED] = enabled }
    }

    fun setAppLockEnabledSync(enabled: Boolean) {
        scope.launch { setAppLockEnabled(enabled) }
    }

    fun getEncryptedPin(): String = prefsState.value[ENCRYPTED_PIN] ?: ""

    /** 加密 PIN 的 DataStore flow（供冷启动等待首次加载后做锁定决策）。 */
    val encryptedPinFlow: Flow<String> = prefsFlow.map { it[ENCRYPTED_PIN] ?: "" }

    fun getLanguage(): String = prefsState.value[LANGUAGE] ?: "SYSTEM"

    suspend fun setEncryptedPin(pin: String) {
        context.dataStore.edit { it[ENCRYPTED_PIN] = pin }
    }

    suspend fun setAppLockCredentials(pin: String, enabled: Boolean) {
        context.dataStore.edit {
            it[ENCRYPTED_PIN] = pin
            it[APP_LOCK_ENABLED] = enabled
        }
    }

    val reminderAdvanceDays: Flow<Int> = prefsFlow.map { resolveReminderAdvanceDays(it) }

    suspend fun setReminderAdvanceDays(days: Int) {
        context.dataStore.edit { it[REMINDER_ADVANCE_DAYS] = days }
    }

    val assetExpiryReminderEnabled: Flow<Boolean> = prefsFlow.map { it[ASSET_EXPIRY_REMINDER_ENABLED] ?: true }

    suspend fun setAssetExpiryReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[ASSET_EXPIRY_REMINDER_ENABLED] = enabled }
    }

    val dailyReminderEnabled: Flow<Boolean> = prefsFlow.map { it[DAILY_REMINDER_ENABLED] ?: true }

    suspend fun setDailyReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[DAILY_REMINDER_ENABLED] = enabled }
    }

    val billReminderEnabled: Flow<Boolean> = prefsFlow.map { it[BILL_REMINDER_ENABLED] ?: true }

    suspend fun setBillReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[BILL_REMINDER_ENABLED] = enabled }
    }

    val updateAutoCheck: Flow<Boolean> = prefsFlow.map { it[UPDATE_AUTO_CHECK] ?: false }

    suspend fun setUpdateAutoCheck(enabled: Boolean) {
        context.dataStore.edit { it[UPDATE_AUTO_CHECK] = enabled }
    }

    val updateCheckIntervalDays: Flow<Int> =
        prefsFlow.map { it[UPDATE_CHECK_INTERVAL_DAYS] ?: DEFAULT_UPDATE_INTERVAL_DAYS }

    suspend fun setUpdateCheckIntervalDays(days: Int) {
        context.dataStore.edit { it[UPDATE_CHECK_INTERVAL_DAYS] = days }
    }

    val lastUpdateCheckAt: Flow<Long> = prefsFlow.map { it[LAST_UPDATE_CHECK_AT] ?: 0L }

    suspend fun setLastUpdateCheckAt(at: Long) {
        context.dataStore.edit { it[LAST_UPDATE_CHECK_AT] = at }
    }

    val ignoredUpdateVersion: Flow<String> = prefsFlow.map { it[IGNORED_UPDATE_VERSION] ?: "" }

    suspend fun setIgnoredUpdateVersion(version: String) {
        context.dataStore.edit { it[IGNORED_UPDATE_VERSION] = version }
    }

    val baseCurrency: Flow<String> =
        prefsFlow.map { it[BASE_CURRENCY] ?: com.palmnote.domain.model.CurrencyMeta.DEFAULT_BASE_CURRENCY }

    val walletQuickPresetIds: Flow<List<String>> = prefsFlow.map { prefs ->
        val raw = prefs[WALLET_QUICK_PRESET_IDS] ?: DEFAULT_WALLET_QUICK_PRESET_IDS
        val ids = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(4)
        if (ids.isEmpty()) DEFAULT_WALLET_QUICK_PRESET_IDS.split(',') else ids
    }.distinctUntilChanged()

    suspend fun setWalletQuickPresetIds(ids: List<String>) {
        val cleaned = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(4)
        val value = cleaned.ifEmpty { DEFAULT_WALLET_QUICK_PRESET_IDS.split(',') }
        context.dataStore.edit { it[WALLET_QUICK_PRESET_IDS] = value.joinToString(",") }
    }

    suspend fun setBaseCurrency(code: String) {
        context.dataStore.edit { it[BASE_CURRENCY] = code }
    }

    val baseCurrencyLocked: Flow<Boolean> = prefsFlow.map { it[BASE_CURRENCY_LOCKED] ?: false }

    suspend fun setBaseCurrencyLocked(locked: Boolean) {
        context.dataStore.edit { it[BASE_CURRENCY_LOCKED] = locked }
    }

    val exchangeRateAutoUpdate: Flow<Boolean> = prefsFlow.map { it[EXCHANGE_RATE_AUTO_UPDATE] ?: false }

    suspend fun setExchangeRateAutoUpdate(enabled: Boolean) {
        context.dataStore.edit { it[EXCHANGE_RATE_AUTO_UPDATE] = enabled }
    }

    val exchangeRateUpdateIntervalDays: Flow<Int> =
        prefsFlow.map { it[EXCHANGE_RATE_UPDATE_INTERVAL_DAYS] ?: DEFAULT_EXCHANGE_RATE_INTERVAL_DAYS }

    suspend fun setExchangeRateUpdateIntervalDays(days: Int) {
        context.dataStore.edit { it[EXCHANGE_RATE_UPDATE_INTERVAL_DAYS] = days.coerceIn(1, 365) }
    }

    val lastExchangeRateUpdateAt: Flow<Long> = prefsFlow.map { it[LAST_EXCHANGE_RATE_UPDATE_AT] ?: 0L }

    suspend fun setLastExchangeRateUpdateAt(at: Long) {
        context.dataStore.edit { it[LAST_EXCHANGE_RATE_UPDATE_AT] = at }
    }

    val exchangeRateAutoDirectionFixed: Flow<Boolean> =
        prefsFlow.map { it[EXCHANGE_RATE_AUTO_DIRECTION_FIXED] ?: false }

    suspend fun setExchangeRateAutoDirectionFixed(fixed: Boolean) {
        context.dataStore.edit { it[EXCHANGE_RATE_AUTO_DIRECTION_FIXED] = fixed }
    }

    val exchangeRateAnchorMigrated: Flow<Boolean> =
        prefsFlow.map { it[EXCHANGE_RATE_ANCHOR_MIGRATED] ?: false }

    suspend fun setExchangeRateAnchorMigrated(migrated: Boolean) {
        context.dataStore.edit { it[EXCHANGE_RATE_ANCHOR_MIGRATED] = migrated }
    }

    val dailyReminderHour: Flow<Int> = prefsFlow.map { it[DAILY_REMINDER_HOUR] ?: 9 }

    suspend fun setDailyReminderHour(hour: Int) {
        context.dataStore.edit { it[DAILY_REMINDER_HOUR] = hour }
    }

    val dailyReminderMinute: Flow<Int> = prefsFlow.map { it[DAILY_REMINDER_MINUTE] ?: 0 }

    suspend fun setDailyReminderMinute(minute: Int) {
        context.dataStore.edit { it[DAILY_REMINDER_MINUTE] = minute }
    }

    val biometricEnabled: Flow<Boolean> = prefsFlow.map { it[BIOMETRIC_ENABLED] ?: false }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[BIOMETRIC_ENABLED] = enabled }
    }

    val onboardingCompleted: Flow<Boolean> = prefsFlow.map { it[ONBOARDING_COMPLETED] ?: false }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[ONBOARDING_COMPLETED] = completed }
    }

    // 资产汇总卡面板展开/收起状态（**默认收起**：首次安装进入物品页直接看卡片，
    // 想看汇总/筛选顶部往下拉一下即可展开）。prefsState 是 Application 启动即加载的
    // StateFlow，读取 assetPanelExpandedInitial 可同步拿到当前持久化值，供页面首帧初始化。
    val assetPanelExpanded: Flow<Boolean> = prefsFlow.map { it[ASSET_PANEL_EXPANDED] ?: false }
    val assetPanelExpandedInitial: Boolean get() = prefsState.value[ASSET_PANEL_EXPANDED] ?: false
    suspend fun setAssetPanelExpanded(expanded: Boolean) {
        context.dataStore.edit { it[ASSET_PANEL_EXPANDED] = expanded }
    }

    /**
     * 网格视图物品卡样式（五档：小图浅底 / 小图无面板 / 大图 / 自适应大图 / 沉浸大图，见 [ASSET_GRID_STYLE_*]）。
     *
     * 只影响网格视图；列表视图另用 [assetListCardStyle]。
     * 存字符串而不是布尔：以后加样式不用改键名，也不用迁移已存的用户选择。
     */
    val assetGridCardStyle: Flow<String> =
        prefsFlow.map { it[ASSET_GRID_CARD_STYLE] ?: DEFAULT_ASSET_GRID_STYLE }

    /**
     * 首帧用的同步快照（同 [assetPanelExpandedInitial] 的做法）。
     *
     * 从设置页返回物品页时，`stateIn` 的初始值若写死某一档，第一帧会先按那一档画一遍、
     * 下一帧才切成真正选中的样式——整屏卡片当场跳一下。prefsState 在 Application 启动时就已加载，
     * 这里直接读它，首帧即正确。
     */
    val assetGridCardStyleInitial: String
        get() = prefsState.value[ASSET_GRID_CARD_STYLE] ?: DEFAULT_ASSET_GRID_STYLE

    suspend fun setAssetGridCardStyle(style: String) {
        context.dataStore.edit { it[ASSET_GRID_CARD_STYLE] = style }
    }

    /** 列表视图物品卡样式（[ASSET_LIST_STYLE_SMALL] / [ASSET_LIST_STYLE_LARGE]），与网格样式互不影响。 */
    val assetListCardStyle: Flow<String> =
        prefsFlow.map { it[ASSET_LIST_CARD_STYLE] ?: ASSET_LIST_STYLE_SMALL }

    /** 列表样式首帧同步快照，理由同 [assetGridCardStyleInitial]。 */
    val assetListCardStyleInitial: String
        get() = prefsState.value[ASSET_LIST_CARD_STYLE] ?: ASSET_LIST_STYLE_SMALL

    suspend fun setAssetListCardStyle(style: String) {
        context.dataStore.edit { it[ASSET_LIST_CARD_STYLE] = style }
    }

    val profileNickname: Flow<String> = prefsFlow.map { it[PROFILE_NICKNAME] ?: "" }
    val profileSignature: Flow<String> = prefsFlow.map { it[PROFILE_SIGNATURE] ?: "" }
    val profileAvatar: Flow<String> = prefsFlow.map { it[PROFILE_AVATAR] ?: "Spa" }
    val profileAvatarPath: Flow<String> = prefsFlow.map { it[PROFILE_AVATAR_PATH] ?: "" }

    suspend fun setProfileNickname(name: String) {
        context.dataStore.edit { it[PROFILE_NICKNAME] = name }
    }
    suspend fun setProfileSignature(sig: String) {
        context.dataStore.edit { it[PROFILE_SIGNATURE] = sig }
    }
    suspend fun setProfileAvatar(avatar: String) {
        context.dataStore.edit { it[PROFILE_AVATAR] = avatar }
    }
    suspend fun setProfileAvatarPath(path: String) {
        context.dataStore.edit { it[PROFILE_AVATAR_PATH] = path }
    }

    val categoryColorOverrides: Flow<Map<String, String>> = prefsFlow.map { prefs ->
        val json = prefs[CATEGORY_COLOR_OVERRIDES]
        if (json != null) {
            try {
                val obj = org.json.JSONObject(json)
                obj.keys().asSequence().associateWith { obj.getString(it) }
            } catch (_: Exception) {
                emptyMap()
            }
        } else {
            emptyMap()
        }
    }

    suspend fun saveCategoryColorOverrides(overrides: Map<String, String>) {
        context.dataStore.edit { it[CATEGORY_COLOR_OVERRIDES] = org.json.JSONObject(overrides.toMap()).toString() }
    }

    val presetCategoryOverrides: Flow<Map<String, String>> = prefsFlow.map { prefs ->
        val json = prefs[PRESET_CATEGORY_OVERRIDES]
        if (json != null) {
            try {
                val obj = org.json.JSONObject(json)
                obj.keys().asSequence().associateWith { obj.getString(it) }
            } catch (_: Exception) {
                emptyMap()
            }
        } else {
            emptyMap()
        }
    }

    suspend fun savePresetCategoryOverrides(overrides: Map<String, String>) {
        context.dataStore.edit { it[PRESET_CATEGORY_OVERRIDES] = org.json.JSONObject(overrides.toMap()).toString() }
    }

    fun getVaultSalt(): String = prefsState.value[VAULT_SALT] ?: ""

    /** vault_salt 的 DataStore flow（用于冷启动后重校验密码本初始化状态）。 */
    val vaultSalt: Flow<String> = prefsFlow.map { it[VAULT_SALT] ?: "" }

    fun getVaultKeyWrap(): String = prefsState.value[VAULT_KEY_WRAP] ?: ""

    /** 创建 PIN 包裹所用的 PBKDF2 迭代次数；0 = 历史包裹（无参数记录，需回退探测）。 */
    fun getVaultKdfIterations(): Int = prefsState.value[VAULT_KDF_ITERATIONS] ?: 0

    /** 原子写入 salt + 包裹 + 派生参数（单次 DataStore edit）。 */
    suspend fun setVaultCredentials(salt: String, keyWrap: String, kdfIterations: Int) {
        context.dataStore.edit {
            it[VAULT_SALT] = salt
            it[VAULT_KEY_WRAP] = keyWrap
            if (kdfIterations > 0) it[VAULT_KDF_ITERATIONS] = kdfIterations
        }
    }

    suspend fun clearVaultCredentials() {
        context.dataStore.edit {
            it.remove(VAULT_SALT)
            it.remove(VAULT_KEY_WRAP)
            it.remove(VAULT_KDF_ITERATIONS)
        }
    }

    val vaultRequireAuth: Flow<Boolean> = prefsFlow.map { it[VAULT_REQUIRE_AUTH] ?: true }

    suspend fun setVaultRequireAuth(enabled: Boolean) {
        context.dataStore.edit { it[VAULT_REQUIRE_AUTH] = enabled }
    }

    val vaultBiometricEnabled: Flow<Boolean> = prefsFlow.map { it[VAULT_BIO_ENABLED] ?: false }

    fun getVaultBioKeyWrap(): String = prefsState.value[VAULT_BIO_KEY_WRAP] ?: ""

    /** 原子写入生物识别包裹 + 启用标志（单次 DataStore edit，避免双数据源不一致窗口）。 */
    suspend fun setVaultBioCredentials(wrap: String) {
        context.dataStore.edit {
            it[VAULT_BIO_KEY_WRAP] = wrap
            it[VAULT_BIO_ENABLED] = true
        }
    }

    suspend fun setVaultBioKeyWrap(wrap: String) {
        context.dataStore.edit { it[VAULT_BIO_KEY_WRAP] = wrap }
    }

    suspend fun clearVaultBio() {
        context.dataStore.edit {
            it.remove(VAULT_BIO_ENABLED)
            it.remove(VAULT_BIO_KEY_WRAP)
        }
    }

    /** 密码本是否为无锁模式（DK 用无认证 Keystore 密钥包裹，打开即用）。 */
    val vaultNoLock: Flow<Boolean> = prefsFlow.map { it[VAULT_NO_LOCK] ?: false }

    suspend fun setVaultNoLock(enabled: Boolean) {
        context.dataStore.edit { it[VAULT_NO_LOCK] = enabled }
    }

    /** 无锁模式引导横幅是否已被用户关闭（持久化，跨导航保持隐藏）。 */
    val vaultNoLockBannerDismissed: Flow<Boolean> =
        prefsFlow.map { it[VAULT_NO_LOCK_BANNER_DISMISSED] ?: false }

    suspend fun setVaultNoLockBannerDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[VAULT_NO_LOCK_BANNER_DISMISSED] = dismissed }
    }

    suspend fun clearVaultNoLock() {
        context.dataStore.edit { it.remove(VAULT_NO_LOCK) }
    }

    /** 自动锁定模式：immediate=切后台立即锁 / system=跟随系统锁屏（默认） / timeout=锁屏+超时。 */
    val autoLockMode: Flow<String> = prefsFlow.map { it[AUTO_LOCK_MODE] ?: AUTO_LOCK_MODE_SYSTEM }

    suspend fun setAutoLockMode(mode: String) {
        context.dataStore.edit { it[AUTO_LOCK_MODE] = mode }
    }

    /** 自动锁定超时（分钟），timeout 模式下切后台超过该时长才回锁。 */
    val autoLockTimeoutMinutes: Flow<Int> =
        prefsFlow.map { it[AUTO_LOCK_TIMEOUT_MINUTES] ?: DEFAULT_AUTO_LOCK_TIMEOUT_MINUTES }

    suspend fun setAutoLockTimeoutMinutes(minutes: Int) {
        context.dataStore.edit { it[AUTO_LOCK_TIMEOUT_MINUTES] = minutes }
    }

    val vaultCardIdentity: Flow<String> = prefsFlow.map { it[VAULT_CARD_IDENTITY] ?: "email_first" }

    suspend fun setVaultCardIdentity(identity: String) {
        context.dataStore.edit { it[VAULT_CARD_IDENTITY] = identity }
    }
}

/**
 * 「提前几天提醒」的取值：新键优先，其次合并前的三个旧键，最后默认 3。
 *
 * 为什么要读旧键：v1.4.0 里生日、纪念日各有一个 1/2/3/5/7/14 的选择器，用户点出来的值存在
 * 各自的键里。合并成一个键之后如果只读新键，那些设过的人升级上来会**静默变回 3 天**——
 * 设置项还在、值却换了，用户不会收到任何提示。
 *
 * 三个旧键都有值且不一致时只能保一个：按 生日 → 纪念日 → 保质期 的固定顺序取第一个
 * （生日是三者里用得最多的）。用户之后在设置页改一次，新键就生效并一直优先。
 */
fun resolveReminderAdvanceDays(prefs: Preferences): Int =
    prefs[PreferencesManager.REMINDER_ADVANCE_DAYS]
        ?: prefs[PreferencesManager.LEGACY_BIRTHDAY_ADVANCE_DAYS]
        ?: prefs[PreferencesManager.LEGACY_ANNIVERSARY_ADVANCE_DAYS]
        ?: prefs[PreferencesManager.LEGACY_ASSET_EXPIRY_ADVANCE_DAYS]
        ?: PreferencesManager.DEFAULT_REMINDER_ADVANCE_DAYS
