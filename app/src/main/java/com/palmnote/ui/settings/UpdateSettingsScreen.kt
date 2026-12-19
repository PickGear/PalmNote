@file:Suppress("LongMethod")

package com.palmnote.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.BuildConfig
import com.palmnote.app.R
import com.palmnote.data.update.displayTag
import com.palmnote.ui.components.AppBottomSheet
import com.palmnote.ui.components.AppDialog
import com.palmnote.ui.components.CompactTopAppBar
import com.palmnote.ui.components.SlidingSegmentedLayout
import com.palmnote.ui.components.SlidingSegmentedOption
import com.palmnote.ui.components.SlidingSegmentedToggle
import com.palmnote.ui.components.SlidingSegmentedTypography
import com.palmnote.ui.theme.DarkSuccess
import com.palmnote.ui.theme.LocalIsDarkTheme
import com.palmnote.ui.theme.Success
import com.palmnote.ui.theme.TypeScale
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * App 设置 → 检查更新。
 *
 * 自动检查默认关闭；手动「立即检查」随时可点。发现 GitHub 正式版新版本后可
 * App 内下载 APK → SHA-256 校验 → 拉起系统安装器覆盖安装。
 *
 * 版式：当前版本 Hero 卡（版本号 / 更新日志入口 / 主按钮 / 新版本详情 / 构建与发布信息）
 * → 自动检查卡（开关 + 间隔分段 + 已忽略版本）→ 安全与隐私卡（校验详情底部弹窗）。
 */
@Composable
fun UpdateSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateVersionHistory: () -> Unit = {},
    viewModel: UpdateViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val copiedMessage = stringResource(R.string.update_copied_version)
    var showTrustDetails by rememberSaveable { mutableStateOf(false) }
    var showNotes by rememberSaveable { mutableStateOf(false) }
    // 当前版本的更新日志直接取随包 changelog（离线可用），版本号与 BuildConfig 精确对齐。
    val changelogEntry: VersionEntry? = remember(context) {
        loadChangelogText(context)?.let { text ->
            parseChangelog(text).firstOrNull { it.version == BuildConfig.VERSION_NAME }
        }
    }

    fun copyVersionInfo() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val info = "v${state.currentVersion} (Build ${BuildConfig.VERSION_CODE})"
        clipboard?.setPrimaryClip(ClipData.newPlainText("PalmNote", info))
        scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CompactTopAppBar(
                title = stringResource(R.string.update_settings_title),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.settings_navigate_back)
                        )
                    }
                },
                actions = { ReleaseChannelPill(state) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                VersionHeroCard(
                    state = state,
                    releasedDate = changelogEntry?.date,
                    onCheck = viewModel::checkNow,
                    onDownload = viewModel::downloadAndInstall,
                    onCopy = ::copyVersionInfo,
                    onOpenGitHub = viewModel::openReleasePage,
                    onIgnore = viewModel::ignoreCurrentVersion,
                    onOpenNotes = { showNotes = true },
                    onOpenReleasePage = viewModel::openCurrentVersionReleasePage
                )
            }
            item {
                AutoCheckCard(
                    state = state,
                    onAutoCheckChange = viewModel::setAutoCheck,
                    onIntervalChange = viewModel::setIntervalDays,
                    onClearIgnored = viewModel::clearIgnoredVersion
                )
            }
            item {
                TrustCard(onShowDetails = { showTrustDetails = true })
            }
        }
    }

    if (showTrustDetails) {
        TrustDetailsSheet(onDismiss = { showTrustDetails = false })
    }
    if (showNotes) {
        CurrentVersionNotesSheet(
            entry = changelogEntry,
            onDismiss = { showNotes = false },
            onOpenHistory = {
                showNotes = false
                onNavigateVersionHistory()
            }
        )
    }
}

/**
 * 顶栏右侧通道标：标注更新来源为 GitHub Release。
 * 检查成功后整枚转为绿色（深色主题用亮绿），让「网络是通的」一眼可见；
 * 检查中为主色，失败为错误色，从未检查过则保持灰色。
 */
@Composable
private fun ReleaseChannelPill(state: UpdateUiState) {
    val isDark = LocalIsDarkTheme.current
    val successColor = if (isDark) DarkSuccess else Success
    val connected = state.lastCheckedAt > 0L && !state.checking && state.error == null
    val accent = when {
        state.checking -> MaterialTheme.colorScheme.primary
        connected -> successColor
        state.error != null -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .padding(end = 12.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.10f))
            .border(1.dp, accent.copy(alpha = 0.22f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.update_channel_github),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.labelS),
            fontWeight = FontWeight.Medium,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun VersionHeroCard(
    state: UpdateUiState,
    releasedDate: String?,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onCopy: () -> Unit,
    onOpenGitHub: () -> Unit,
    onIgnore: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenReleasePage: () -> Unit
) {
    val release = state.release
    val updateAvailable = state.updateAvailable && release != null
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.update_current_version),
                        style = MaterialTheme.typography.bodySmall,
                        color = secondary
                    )
                    Spacer(Modifier.height(2.dp))
                    VersionLine(version = state.currentVersion, onCopy = onCopy)
                }
                Spacer(Modifier.width(8.dp))
                NotesEntry(onClick = onOpenNotes)
            }
            Spacer(Modifier.height(16.dp))
            CheckActionButton(
                state = state,
                updateAvailable = updateAvailable,
                onCheck = onCheck,
                onDownload = onDownload
            )
            if (updateAvailable && release != null) {
                Spacer(Modifier.height(12.dp))
                UpdateDetailsPanel(
                    state = state,
                    tag = release.tag,
                    title = release.title,
                    notes = release.notes,
                    onOpenGitHub = onOpenGitHub,
                    onIgnore = onIgnore
                )
            }
            state.notice?.let { notice ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            state.error?.let { error ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (releasedDate.isNullOrBlank()) {
                        stringResource(R.string.update_build_info_only, BuildConfig.VERSION_CODE)
                    } else {
                        stringResource(R.string.update_build_info, BuildConfig.VERSION_CODE, releasedDate)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.update_release_page),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenReleasePage)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun VersionLine(version: String, onCopy: () -> Unit) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val copyLabel = stringResource(R.string.update_copy_content_desc)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = copyLabel, onClick = onCopy),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "v${versionMainPart(version)}",
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = TypeScale.displayS),
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        versionBadge(version)?.let { badge ->
            Spacer(Modifier.width(6.dp))
            VersionBadge(badge)
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            Icons.Outlined.ContentCopy,
            contentDescription = copyLabel,
            tint = secondary.copy(alpha = 0.7f),
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun VersionBadge(text: String) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(primary.copy(alpha = 0.10f))
            .border(1.dp, primary.copy(alpha = 0.22f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.labelM),
            fontWeight = FontWeight.SemiBold,
            color = primary,
            maxLines = 1
        )
    }
}

/** 卡片顶部的「更新日志」胶囊入口：打开当前版本（随包 changelog）的更新内容。 */
@Composable
private fun NotesEntry(onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(primary.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.Article,
            contentDescription = null,
            tint = primary,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.update_notes_entry),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.labelM),
            fontWeight = FontWeight.Medium,
            color = primary,
            maxLines = 1
        )
    }
}

@Composable
private fun CheckActionButton(
    state: UpdateUiState,
    updateAvailable: Boolean,
    onCheck: () -> Unit,
    onDownload: () -> Unit
) {
    val busy = state.checking || state.downloading
    Button(
        onClick = if (state.error == null && updateAvailable) onDownload else onCheck,
        enabled = !busy,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        when {
            busy -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.checking) {
                        stringResource(R.string.update_checking)
                    } else {
                        stringResource(R.string.update_downloading, (state.progress * 100).toInt())
                    },
                    fontWeight = FontWeight.Medium
                )
            }
            state.error == null && updateAvailable -> {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.update_download_install), fontWeight = FontWeight.Medium)
            }
            state.error == null && state.lastCheckedAt > 0L -> {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.update_already_latest), fontWeight = FontWeight.Medium)
            }
            else -> {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.update_check_now), fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun UpdateDetailsPanel(
    state: UpdateUiState,
    tag: String,
    title: String,
    notes: String,
    onOpenGitHub: () -> Unit,
    onIgnore: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), MaterialTheme.shapes.medium)
            .padding(12.dp)
    ) {
        Column {
            Text(
                text = stringResource(R.string.update_available_title, displayTag(tag)),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (title.isNotBlank() && title != tag) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = notes.trim().ifBlank { stringResource(R.string.update_notes_empty) },
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )
            if (state.downloading) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.update_downloading, (state.progress * 100).toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onOpenGitHub) {
                    Text(stringResource(R.string.update_open_github), color = primary)
                }
                TextButton(onClick = onIgnore) {
                    Text(stringResource(R.string.update_ignore_version), color = secondary)
                }
            }
        }
    }
}

@Composable
private fun AutoCheckCard(
    state: UpdateUiState,
    onAutoCheckChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onClearIgnored: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.update_auto_check),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.update_auto_check_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = state.autoCheck, onCheckedChange = onAutoCheckChange)
            }
            if (state.autoCheck) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.update_interval),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(
                            R.string.update_next_check,
                            nextCheckLabel(state.lastCheckedAt, state.intervalDays)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                IntervalSegmented(
                    selectedDays = state.intervalDays,
                    onSelect = onIntervalChange
                )
            }
            if (state.ignoredVersion.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.update_ignored_version_row,
                            displayTag(state.ignoredVersion)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearIgnored) {
                        Text(stringResource(R.string.update_clear_ignored))
                    }
                }
            }
        }
    }
}

@Composable
private fun IntervalSegmented(selectedDays: Int, onSelect: (Int) -> Unit) {
    val options = listOf(
        1 to R.string.update_interval_daily,
        7 to R.string.update_interval_weekly,
        30 to R.string.update_interval_monthly
    )
    val selectedIndex = options.indexOfFirst { it.first == selectedDays }.coerceAtLeast(0)
    SlidingSegmentedToggle(
        options = options.map { (_, labelRes) ->
            SlidingSegmentedOption(
                label = stringResource(labelRes),
                selectedTextColor = MaterialTheme.colorScheme.primary
            )
        },
        selectedIndex = selectedIndex,
        onSelect = { onSelect(options[it].first) },
        modifier = Modifier.fillMaxWidth(),
        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        trackShape = MaterialTheme.shapes.medium,
        itemShape = MaterialTheme.shapes.small,
        layout = SlidingSegmentedLayout(trackPadding = 3.dp, itemSpacing = 4.dp, itemPaddingVertical = 9.dp),
        typography = SlidingSegmentedTypography(
            textStyle = MaterialTheme.typography.labelLarge,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrustCard(onShowDetails: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, top = 14.dp, end = 8.dp, bottom = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Security,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.update_trust_title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onShowDetails) {
                    Text(
                        text = stringResource(R.string.update_trust_details),
                        color = primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            FlowRow(
                modifier = Modifier.padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TrustTag(stringResource(R.string.update_trust_tag_sha))
                TrustTag(stringResource(R.string.update_trust_tag_installer))
                TrustTag(stringResource(R.string.update_trust_tag_privacy))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.update_info_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}

@Composable
private fun TrustTag(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.note),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TrustDetailsSheet(onDismiss: () -> Unit) {
    AppBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.update_trust_dialog_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TrustPoint("1", stringResource(R.string.update_trust_dialog_body_1))
            TrustPoint("2", stringResource(R.string.update_trust_dialog_body_2))
            TrustPoint("3", stringResource(R.string.update_trust_dialog_body_3))
            TrustPoint("4", stringResource(R.string.update_trust_dialog_body_4))
        }
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(
                text = stringResource(R.string.update_trust_dialog_confirm),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * 当前版本的更新日志：内容取自随包 changelog（与「版本历史」页同源、离线可用），
 * 找不到对应版本时给占位说明，底部仍可跳到完整版本历史。
 */
@Composable
private fun CurrentVersionNotesSheet(
    entry: VersionEntry?,
    onDismiss: () -> Unit,
    onOpenHistory: () -> Unit
) {
    AppBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.update_notes_sheet_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        if (entry == null) {
            Text(
                text = stringResource(R.string.update_notes_missing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "v${entry.version}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = entry.date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            entry.sections.forEachIndexed { index, section ->
                ChangelogSectionBlock(section = section, index = index)
            }
        }
        TextButton(
            onClick = onOpenHistory,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.update_notes_open_history),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** 一条更新分区：色点 + 分区名 + 条目，配色复用「版本历史」页的语义色。 */
@Composable
private fun ChangelogSectionBlock(section: ChangelogSection, index: Int) {
    val tint = sectionTint(section.title, index)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = section.title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = TypeScale.labelM),
                fontWeight = FontWeight.SemiBold,
                color = tint
            )
        }
        section.items.forEach { item ->
            Row {
                Text(
                    text = "·",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = item,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun TrustPoint(index: String, text: String) {
    Row {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = index,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.labelM),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 版本号主段：去掉 `-beta3` 之类的预发布后缀，预发布信息由徽标承载。 */
private fun versionMainPart(version: String): String =
    version.substringBefore('-').substringBefore('+').ifBlank { version }

/** 预发布徽标文本：`beta3` → `Beta 3`；正式版返回 null。 */
private fun versionBadge(version: String): String? {
    val pre = version.substringAfter('-', "").substringBefore('+').trim()
    if (pre.isBlank()) return null
    return pre.replaceFirstChar { it.uppercase() }
        .replace(Regex("(?<=[A-Za-z])(?=\\d)"), " ")
}

/** 下次自动检查：距上次检查 + 间隔的剩余天数，向上取整；已到期则等下次进入应用。 */
@Composable
private fun nextCheckLabel(lastCheckedAt: Long, intervalDays: Int): String {
    val dayMs = TimeUnit.DAYS.toMillis(1)
    val intervalMs = TimeUnit.DAYS.toMillis(intervalDays.toLong().coerceAtLeast(1))
    val remainMs = lastCheckedAt + intervalMs - System.currentTimeMillis()
    if (lastCheckedAt <= 0L || remainMs <= 0L) {
        return stringResource(R.string.update_next_check_soon)
    }
    // 按「天」向上取整（此前误用 intervalMs 作除数：每月间隔会被显示成「约 1 天后」）。
    val days = ((remainMs + dayMs - 1) / dayMs).toInt().coerceAtLeast(1)
    return stringResource(R.string.update_next_check_days, days)
}

/**
 * 全局自动检查与更新弹窗：随主界面挂载，进入前台时按间隔触发一次检查；
 * 发现新版本且开启弹窗提醒（且未被忽略）时显示更新弹窗。
 */
@Composable
fun UpdatePromptHost(viewModel: UpdateViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 每次退回前台（ON_RESUME）都按间隔门控检查一次；进程存活期间切后台再回来也能重拉，
    // 不再只在组合首次进入时检查（原 LaunchedEffect(Unit) 的缺口）。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.checkAutoIfDue()
    }
    val release = state.release
    if (!state.promptVisible || release == null) return
    AppDialog(
        onDismissRequest = viewModel::dismissPrompt,
        title = {
            Text(
                text = stringResource(R.string.update_available_title, displayTag(release.tag)),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(
                    text = release.notes.trim().ifBlank { stringResource(R.string.update_notes_empty) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.downloading) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp))
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.update_downloading, (state.progress * 100).toInt()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.notice?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                state.error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        leadingButton = {
            TextButton(onClick = viewModel::ignoreCurrentVersion) {
                Text(stringResource(R.string.update_ignore_version))
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismissPrompt) {
                Text(stringResource(R.string.cancel))
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::downloadAndInstall, enabled = !state.downloading) {
                Text(stringResource(R.string.update_download_install), fontWeight = FontWeight.Bold)
            }
        }
    )
}
