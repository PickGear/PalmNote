package com.palmnote.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.palmnote.app.BuildConfig
import com.palmnote.app.R
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.update.UpdateCheckResult
import com.palmnote.data.update.UpdateManager
import com.palmnote.data.update.UpdateRelease
import com.palmnote.data.update.displayTag
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UpdateUiState(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val autoCheck: Boolean = false,
    val intervalDays: Int = PreferencesManager.DEFAULT_UPDATE_INTERVAL_DAYS,
    val lastCheckedAt: Long = 0L,
    val ignoredVersion: String = "",
    val checking: Boolean = false,
    val release: UpdateRelease? = null,
    val updateAvailable: Boolean = false,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val notice: String? = null,
    val error: String? = null,
    val promptVisible: Boolean = false
)

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updateManager: UpdateManager,
    private val preferencesManager: PreferencesManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesManager.updateAutoCheck.collect { enabled ->
                _state.update { it.copy(autoCheck = enabled) }
            }
        }
        viewModelScope.launch {
            preferencesManager.updateCheckIntervalDays.collect { days ->
                val safe = if (days in setOf(1, 7, 30)) days else PreferencesManager.DEFAULT_UPDATE_INTERVAL_DAYS
                if (safe != days) preferencesManager.setUpdateCheckIntervalDays(safe)
                _state.update { it.copy(intervalDays = safe) }
            }
        }
        viewModelScope.launch {
            preferencesManager.lastUpdateCheckAt.collect { at ->
                _state.update { it.copy(lastCheckedAt = at) }
            }
        }
        viewModelScope.launch {
            preferencesManager.ignoredUpdateVersion.collect { version ->
                _state.update { it.copy(ignoredVersion = version) }
            }
        }
    }

    fun setAutoCheck(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setUpdateAutoCheck(enabled)
            if (!enabled) _state.update { it.copy(promptVisible = false) }
        }
    }

    fun setIntervalDays(days: Int) {
        if (days !in setOf(1, 7, 30)) return
        viewModelScope.launch { preferencesManager.setUpdateCheckIntervalDays(days) }
    }

    fun clearIgnoredVersion() {
        viewModelScope.launch {
            preferencesManager.setIgnoredUpdateVersion("")
            _state.update { it.copy(ignoredVersion = "", notice = null) }
        }
    }

    /** 手动检查（不受自动开关限制）。 */
    fun checkNow() {
        if (_state.value.checking) return
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            _state.update { it.copy(checking = true, notice = null, error = null) }
            val result = updateManager.checkLatest()
            applyCheckResult(result, fromAuto = false)
        }
    }

    /**
     * 应用进入前台时调用：仅在「自动检查」开启、距上次检查超过间隔时检查；
     * 发现新版本且开启弹窗提醒、未被忽略时显示更新弹窗。
     */
    fun checkAutoIfDue() {
        if (_state.value.checking || _state.value.promptVisible) return
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            val autoCheck = preferencesManager.updateAutoCheck.first()
            if (!autoCheck) return@launch
            val intervalDays = preferencesManager.updateCheckIntervalDays.first().coerceAtLeast(1)
            val lastAt = preferencesManager.lastUpdateCheckAt.first()
            val now = System.currentTimeMillis()
            if (lastAt > 0L && now - lastAt < intervalDays * 24L * 60L * 60L * 1000L) return@launch
            _state.update { it.copy(checking = true, error = null) }
            val result = updateManager.checkLatest()
            applyCheckResult(result, fromAuto = true)
        }
    }

    private suspend fun applyCheckResult(result: UpdateCheckResult, fromAuto: Boolean) {
        when (result) {
            is UpdateCheckResult.Available -> {
                preferencesManager.setLastUpdateCheckAt(System.currentTimeMillis())
                val ignored = preferencesManager.ignoredUpdateVersion.first()
                val showPrompt = fromAuto && result.release.tag != ignored
                _state.update {
                    it.copy(
                        checking = false,
                        release = result.release,
                        updateAvailable = true,
                        promptVisible = showPrompt,
                        notice = if (fromAuto) null else context.getString(
                            R.string.update_available_title,
                            displayTag(result.release.tag)
                        ),
                        error = null
                    )
                }
            }
            is UpdateCheckResult.UpToDate -> {
                preferencesManager.setLastUpdateCheckAt(System.currentTimeMillis())
                _state.update {
                    it.copy(
                        checking = false,
                        release = result.release,
                        updateAvailable = false,
                        promptVisible = false,
                        notice = null,
                        error = null
                    )
                }
            }
            is UpdateCheckResult.Error -> {
                // 失败不写 lastUpdateCheckAt：否则「检查过」被当成「已是最新」，
                // 主按钮显示对勾、顶栏 GitHub 标转绿。
                // promptVisible 保持 false —— 自动检查失败只在这里显示错误，不弹更新弹窗。
                // 也不清掉上次的 release/updateAvailable —— 保留上一次成功检查的结果，
                // 只是把失败信息呈现出来，让用户看得到「这次没查成」。
                _state.update {
                    it.copy(
                        checking = false,
                        promptVisible = false,
                        error = result.message
                    )
                }
            }
        }
    }

    fun dismissPrompt() {
        _state.update { it.copy(promptVisible = false) }
    }

    fun ignoreCurrentVersion() {
        val version = _state.value.release?.tag ?: return
        viewModelScope.launch {
            preferencesManager.setIgnoredUpdateVersion(version)
            _state.update {
                it.copy(
                    updateAvailable = false,
                    promptVisible = false,
                    notice = context.getString(R.string.update_ignored_version, displayTag(version))
                )
            }
        }
    }

    fun openReleasePage() {
        _state.value.release?.htmlUrl?.let(updateManager::openReleasePage)
    }

    /** 打开 GitHub Releases 列表页（当前版本尚未发布时 tag 页会是 404，列表页始终可用）。 */
    fun openCurrentVersionReleasePage() {
        updateManager.openReleasePage("https://github.com/${UpdateManager.REPO}/releases")
    }

    /**
     * 下载最新 APK → SHA-256 校验 → 拉起系统安装器覆盖安装。
     * 未授予「安装未知应用」时先跳到系统授权页并提示返回后重试。
     */
    @Suppress("ReturnCount")
    fun downloadAndInstall() {
        val release = _state.value.release ?: return
        if (_state.value.downloading) return
        if (!updateManager.canInstallPackages()) {
            updateManager.openInstallPermissionSettings()
            _state.update { it.copy(notice = context.getString(R.string.update_need_install_permission)) }
            return
        }
        if (release.apkUrl.isNullOrBlank()) {
            _state.update { it.copy(error = "该版本没有可下载的 APK，请前往 GitHub 查看") }
            return
        }
        if (release.checksumUrl.isNullOrBlank()) {
            _state.update { it.copy(error = "该版本缺少校验文件，请前往 GitHub 手动下载") }
            return
        }
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _state.update { it.copy(downloading = true, progress = 0f, error = null, notice = null) }
            val result = updateManager.downloadApk(release) { progress ->
                _state.update { it.copy(progress = progress) }
            }
            result.fold(
                onSuccess = { file ->
                    _state.update {
                        it.copy(
                            downloading = false,
                            progress = 1f,
                            notice = context.getString(R.string.update_download_done_opening)
                        )
                    }
                    updateManager.installApk(file)
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            downloading = false,
                            progress = 0f,
                            error = e.message ?: "下载失败"
                        )
                    }
                }
            )
        }
    }

    fun clearMessages() {
        _state.update { it.copy(notice = null, error = null) }
    }
}
