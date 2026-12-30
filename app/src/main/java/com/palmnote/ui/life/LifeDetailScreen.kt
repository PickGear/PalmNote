package com.palmnote.ui.life

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.R
import com.palmnote.domain.util.LifeTemplateKind
import com.palmnote.domain.util.getKind
import com.palmnote.ui.components.AppBottomSheet
import com.palmnote.ui.components.AppDialog
import com.palmnote.ui.components.SecondaryTopAppBar
import com.palmnote.ui.theme.BigCardShape
import com.palmnote.ui.theme.Spacing
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * 详情页（总纲 §14）：**四段骨架** —— ① 英雄区 / ② 主指标行 / ③ 结构区 / ④ 时间与关联。
 *
 * 取代旧实现的三处病（§14.1）：自绘进度环（第七套外观）、按 fixed key 猜 `cur`/`tot`、
 * 空值字段整条消失。现在：进度走形态族、取值全经 `FieldConfig`（契约）、空值照常占位。
 * 内容全部来自数据库（`LifeItem` + `LifeTemplate`），**没有写在界面上的假数据**。
 */
@Composable
fun LifeDetailScreen(
    onBack: () -> Unit,
    onEditTemplate: (Long) -> Unit,
    onEditRecord: (Long) -> Unit = {},
    viewModel: LifeDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 生日 v2：粉稿整页（渐变底 + 浅色定妆 + 系统栏染粉），与编辑页同一套共享基建
    val ready0 = state as? DetailUiState.Ready
    val pink = isPinkTemplate(ready0?.ui?.ctx?.template?.icon)
    // 环境深浅在定妆前取（定妆后 colorScheme 已被换掉），供离开粉稿页时还原图标对比度
    val ambientDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    PinkPageTheme(pink, ready0?.ui?.ctx?.accent?.takeIf { pink }) {
        LifeDetailScreenBody(
            state = state,
            pink = pink,
            ambientDark = ambientDark,
            onBack = onBack,
            onEditTemplate = onEditTemplate,
            onEditRecord = onEditRecord,
            viewModel = viewModel
        )
    }
}

/** 详情页主体：头部/正文/庆祝浮层/分享/删除确认；粉稿底色、顶栏居中与 hero 去卡在此分支。 */
@Composable
private fun LifeDetailScreenBody(
    state: DetailUiState,
    pink: Boolean,
    ambientDark: Boolean,
    onBack: () -> Unit,
    onEditTemplate: (Long) -> Unit,
    onEditRecord: (Long) -> Unit,
    viewModel: LifeDetailViewModel
) {
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var milestone by remember { mutableStateOf<Int?>(null) }
    var shareOpen by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        viewModel.milestoneEvents.collect { milestone = it }
    }
    LaunchedEffect(milestone) {
        if (milestone != null) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(2400)
            milestone = null
        }
    }
    LifePinkSystemBarsEffect(enabled = pink, ambientDark = ambientDark)

    // 粉稿=渐变底；其余模板=纯色背景（SolidColor 让两种形态共用一个 background 重载）
    val pageBg: Brush = if (pink) {
        Brush.verticalGradient(lifePinkColors())
    } else {
        SolidColor(MaterialTheme.colorScheme.background)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().background(pageBg)) {
            val ready = state as? DetailUiState.Ready
            DetailHeader(
                pink = pink,
                title = ready?.ui?.ctx?.item?.title.orEmpty(),
                accent = ready?.ui?.ctx?.accent,
                menuOpen = menuOpen,
                onMenuOpenChange = { menuOpen = it },
                onBack = onBack,
                actions = DetailHeaderActions(
                    onShare = ready?.let { { shareOpen = true } },
                    onEditTemplate = ready?.ui?.ctx?.template?.id?.let { id -> { onEditTemplate(id) } },
                    onEditRecord = ready?.let { { onEditRecord(it.ui.ctx.item.id) } },
                    onDelete = { confirmDelete = true }
                )
            )

            when (val s = state) {
                is DetailUiState.Ready -> DetailReadySection(s, viewModel)
                else -> DetailStateFallback(s)
            }
        }

        // 庆祝卡是浮层（fillMaxSize 居中）：此前排在 fillMaxSize().verticalScroll() 的
        // DetailBody 之后、分到 0 剩余高度被推出屏幕，用户基本只能看到震动。挪进外层 Box。
        milestone?.let { streak -> MilestoneCelebration(streak = streak) }
    }

    DetailOverlays(
        state = state,
        shareOpen = shareOpen,
        confirmDelete = confirmDelete,
        onDismissShare = { shareOpen = false },
        onDismissDelete = { confirmDelete = false },
        onConfirmDelete = {
            confirmDelete = false
            viewModel.delete(onBack)
        }
    )
}

/** 分享图卡 + 删除确认两个浮层（庆祝卡在主体里，它不是弹窗而是页面级覆盖）。 */
@Composable
private fun DetailOverlays(
    state: DetailUiState,
    shareOpen: Boolean,
    confirmDelete: Boolean,
    onDismissShare: () -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    // 分享图卡：弹层里那张卡片就是截图对象（所见即所分享）
    if (shareOpen) {
        (state as? DetailUiState.Ready)?.let { readyState ->
            LifeShareSheet(ui = readyState.ui, onDismiss = onDismissShare)
        }
    }

    if (confirmDelete) {
        AppDialog(
            onDismissRequest = onDismissDelete,
            title = { Text(stringResource(R.string.life_detail_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.life_detail_delete_message)) },
            confirmButton = {
                TextButton(onClick = onConfirmDelete) {
                    Text(
                        stringResource(R.string.life_detail_delete_confirm),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDelete) {
                    Text(stringResource(R.string.settings_cancel))
                }
            }
        )
    }
}

/**
 * 顶栏左侧的次要动作：身份色圆点（识别，不承担判断语义，§14.12(7) 第 4 条）+ 分享。
 *
 * 抽出来是因为 `DetailHeader` 已经顶到 detekt 的 `LongMethod` 阈值（60 行）——
 * 拆的是"次要动作"与"页面骨架"两件事，不是为凑行数。
 */
@Composable
private fun DetailHeaderLeadingActions(accent: Color?, onShare: (() -> Unit)?) {
    if (accent != null) {
        Box(
            modifier = Modifier
                .padding(end = Spacing.xxs)
                .size(9.dp)
                .clip(CircleShape)
                .background(accent)
        )
    }
    if (onShare != null) {
        IconButton(onClick = onShare) {
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.life_share_action),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** 详情页顶栏动作包：分享/编辑记录/编辑模板/删除（粉稿与通用顶栏共用一份）。 */
private data class DetailHeaderActions(
    val onShare: (() -> Unit)? = null,
    val onEditTemplate: (() -> Unit)? = null,
    val onEditRecord: (() -> Unit)? = null,
    val onDelete: () -> Unit = {}
)

@Composable
private fun DetailHeader(
    pink: Boolean,
    title: String,
    accent: Color?,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    actions: DetailHeaderActions
) {
    if (pink) {
        PinkDetailHeader(title, menuOpen, onMenuOpenChange, onBack, actions)
        return
    }
    // 与完整列表/分类页同一套二级页头（排版统一）
    SecondaryTopAppBar(
        title = title,
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.settings_navigate_back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        actions = {
            // 身份色圆点 + 分享（菜单本体在 DetailHeaderMenu：它要读写 menuOpen）
            DetailHeaderLeadingActions(accent = accent, onShare = actions.onShare)
            Box {
                IconButton(onClick = { onMenuOpenChange(true) }) {
                    Icon(
                        Icons.Filled.MoreHoriz,
                        contentDescription = stringResource(R.string.life_detail_more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DetailHeaderMenu(menuOpen = menuOpen, onMenuOpenChange = onMenuOpenChange, actions = actions)
            }
        }
    )
}

/** 生日粉稿顶栏（对稿）：标题**居中** + 右侧 ⋮ 收纳分享/编辑/删除；容器透明叠在渐变上。 */
@Composable
private fun PinkDetailHeader(
    title: String,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    actions: DetailHeaderActions
) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.settings_navigate_back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        actions = {
            IconButton(onClick = { onMenuOpenChange(true) }) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.life_detail_more),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DetailHeaderMenu(menuOpen = menuOpen, onMenuOpenChange = onMenuOpenChange, actions = actions, includeShare = true)
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
    )
}

/** ⋮ 菜单本体（编辑记录/编辑模板/删除；粉稿额外有分享），两种顶栏共用同一份条目。 */
@Composable
private fun DetailHeaderMenu(
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    actions: DetailHeaderActions,
    includeShare: Boolean = false
) {
    DropdownMenu(expanded = menuOpen, onDismissRequest = { onMenuOpenChange(false) }) {
        if (includeShare && actions.onShare != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.life_share_action)) },
                onClick = {
                    onMenuOpenChange(false)
                    actions.onShare?.invoke()
                }
            )
        }
        if (actions.onEditRecord != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.life_record_edit_title)) },
                onClick = {
                    onMenuOpenChange(false)
                    actions.onEditRecord?.invoke()
                }
            )
        }
        if (actions.onEditTemplate != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.life_template_edit)) },
                onClick = {
                    onMenuOpenChange(false)
                    actions.onEditTemplate?.invoke()
                }
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.life_detail_delete_confirm)) },
            onClick = {
                onMenuOpenChange(false)
                actions.onDelete()
            }
        )
    }
}

/** 非就绪态的占位（加载圈 / 未找到 / 数据流失败），从主 when 里拆出来控复杂度。 */
/** ③ 结构区：每组一张卡，组间 14；清单组传就地勾选（展开后可用）。 */
@Composable
private fun StructureGroups(ui: DetailUi, ctx: DetailCtx, actions: DetailRowActions) {
    ui.groups.forEach { group ->
        Spacer(Modifier.height(14.dp))
        // key/config/原始表单值**按行取**（组内是多字段合并进一张卡，组级单值表达不了）。
        StructureGroupBlock(
            group = group,
            ctx = ctx,
            accent = ctx.accent,
            actions = actions,
            // 只有一组时不显示标题：泛化的手名（「数值」）在单组时是纯噪音
            showTitle = ui.groups.size > 1
        )
    }
}

/** 非就绪态的占位（加载圈 / 未找到 / 数据流失败），从主 when 里拆出来控复杂度。 */
@Composable
private fun DetailStateFallback(state: DetailUiState) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (state) {
            DetailUiState.Loading -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            // 数据流失败：此前没有这个分支，上游一抛异常页面就永远停在转圈上。
            DetailUiState.Error -> Text(
                stringResource(R.string.life_data_load_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> Text(
                stringResource(R.string.life_detail_not_found),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 「记一次」面板状态：选中日期 + 说明草稿（编辑态由聚合里「该天已有事件」实时解析）。 */
private data class TrackSheetState(
    val date: LocalDate,
    val note: String
)

/** 就绪态正文：就地编辑动作在此绑定 viewModel（计时归属判定也在这条记录上做）。 */
@Composable
private fun DetailReadySection(s: DetailUiState.Ready, viewModel: LifeDetailViewModel) {
    var trackSheet by remember { mutableStateOf<TrackSheetState?>(null) }
    val trackEvents = s.ui.ctx.aggregates.trackEvents
    DetailBody(
        ui = s.ui,
        actions = DetailRowActions(
            onToggleChecklist = { key, index -> viewModel.toggleChecklist(key, index) },
            onAddChecklistItem = { key, text -> viewModel.addChecklistItem(key, text) },
            onRemoveChecklistItem = { key, index -> viewModel.removeChecklistItem(key, index) },
            onSetProgress = { key, value -> viewModel.setProgress(key, value) },
            onNudgeProgress = { key, delta, min, max -> viewModel.nudgeProgress(key, delta, min, max) },
            onToggleCell = { key, row, col -> viewModel.toggleTableCell(key, row, col) },
            onEditField = { key, raw -> viewModel.setFieldValue(key, raw) },
            onEditTrackEvent = { entry -> trackSheet = TrackSheetState(LocalDate.parse(entry.day), entry.note ?: "") }
        ),
        onToggleCheckIn = { viewModel.toggleCheckIn() },
        onRecordOnce = { trackSheet = TrackSheetState(LocalDate.now(), "") },
        onFocusSessionSaved = { viewModel.saveFocusSession(it) },
        // 计时归属：全局只有一份计时态，只在这条记录上显示；别的记录看到的是空态，
        // 否则 A 记录开始计时、B 记录停止就会把时长记错账。
        focusTimer = viewModel.focusTimerState.collectAsStateWithLifecycle()
            .value
            .takeIf { it.itemId == s.ui.ctx.item.id } ?: LifeDetailViewModel.FocusTimerState(),
        onFocusStart = viewModel::startFocusTimer,
        onFocusResume = viewModel::resumeFocusTimer,
        onFocusPause = viewModel::pauseFocusTimer
    )

    // 记录追踪「记一次」面板：选日期（含过去补记）+ 可选说明；该天已有事件时进入编辑态（改说明 / 删除）
    trackSheet?.let { state ->
        val existing = trackEvents.firstOrNull { it.day == state.date.toString() }
        TrackEventSheet(
            state = state,
            existing = existing,
            accent = s.ui.ctx.accent,
            onDateChange = { newDate ->
                trackSheet = TrackSheetState(
                    date = newDate,
                    note = trackEvents.firstOrNull { it.day == newDate.toString() }?.note ?: state.note
                )
            },
            onNoteChange = { trackSheet = TrackSheetState(state.date, it) },
            onSave = {
                val note = state.note
                if (existing != null) {
                    viewModel.updateTrackEventNote(existing.eventId, note)
                } else {
                    viewModel.recordTrackOccurrence(state.date, note)
                }
                trackSheet = null
            },
            onDelete = {
                existing?.let { viewModel.deleteTrackEvent(it.eventId) }
                trackSheet = null
            },
            onDismiss = { trackSheet = null }
        )
    }
}

@Composable
private fun DetailBody(
    ui: DetailUi,
    actions: DetailRowActions,
    onToggleCheckIn: () -> Unit,
    onRecordOnce: () -> Unit,
    onFocusSessionSaved: (Long) -> Unit,
    focusTimer: LifeDetailViewModel.FocusTimerState,
    onFocusStart: () -> Unit,
    onFocusResume: () -> Unit,
    onFocusPause: () -> Unit
) {
    val ctx = ui.ctx
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(Spacing.xs))
        // ① 英雄区：白卡（浮底）或粉稿直绘（生日，卡去壳直接画在渐变上，§14.12(2) 的粉稿例外）
        val heroOnPink = isPinkTemplate(ctx.template.icon)
        val heroModifier = if (heroOnPink) {
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .fillMaxWidth()
                .shadow(3.dp, BigCardShape, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.10f))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), BigCardShape)
        }
        Surface(
            modifier = heroModifier,
            shape = BigCardShape,
            color = if (heroOnPink) Color.Transparent else MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            LifeHero(
                ctx = ctx,
                onToggleChecklist = actions.onToggleChecklist ?: { _, _ -> },
                onSetProgress = actions.onSetProgress,
                onNudgeProgress = actions.onNudgeProgress,
                onSaveFocus = onFocusSessionSaved,
                focusTimer = focusTimer,
                onFocusStart = onFocusStart,
                onFocusResume = onFocusResume,
                onFocusPause = onFocusPause
            )
        }

        // 生日 v2：提醒 / 提前量 / 农历收拢成一行设置小字（字段 showInDetail=false 退出结构区）
        BirthdayReminderSlot(ctx)

        // ①→② 间距 12；② 只在英雄区不是指标型时出现
        if (ui.metrics.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.sm))
            MetricRow(ui.metrics)
        }

        // 打卡模板：③ 结构区之前放「今日打卡」按钮（dtl_11 §14.12(5)）
        HabitCheckInSlot(ctx, ui.checkInTodayDone, onToggleCheckIn)

        // 记录追踪模板：放「记一次」按钮（面板内选日期，支持过去补记）
        TrackRecordSlot(ctx, onRecordOnce)

        StructureGroups(ui, ctx, actions)

        // ④ 时间与关联
        Spacer(Modifier.height(20.dp))
        TimeFooter(
            createdAt = ctx.item.createdAt,
            updatedAt = ctx.item.updatedAt,
            relationCounts = ui.relationCounts
        )
        Spacer(Modifier.height(Spacing.lg))
    }
}

/** 生日 v2：提醒 / 提前量 / 农历收拢成一行设置小字（字段 showInDetail=false 退出结构区，主视野让给内容）。 */
@Composable
private fun BirthdayReminderSlot(ctx: DetailCtx) {
    if (ctx.template.getKind() != LifeTemplateKind.BIRTHDAY) return
    Spacer(Modifier.height(Spacing.xs))
    BirthdayReminderLine(ctx)
}

/** 打卡模板槽位：③ 结构区之前放「今日打卡」按钮（dtl_11 §14.12(5)），非打卡模板空操作。 */
@Composable
private fun HabitCheckInSlot(ctx: DetailCtx, done: Boolean, onToggle: () -> Unit) {
    if (ctx.template.getKind() != LifeTemplateKind.HABIT) return
    Spacer(Modifier.height(Spacing.sm))
    CheckInTodayButton(done = done, onClick = onToggle, accent = ctx.accent)
}

/** 记录追踪槽位：③ 结构区之前放「记一次」按钮（面板内选任意日期，含过去补记），非追踪模板空操作。 */
@Composable
private fun TrackRecordSlot(ctx: DetailCtx, onRecord: () -> Unit) {
    if (ctx.template.getKind() != LifeTemplateKind.TRACK) return
    Spacer(Modifier.height(Spacing.sm))
    val haptics = LocalHapticFeedback.current
    Button(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onRecord()
        },
        modifier = Modifier.fillMaxWidth().height(44.dp),
        shape = BigCardShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = ctx.accent,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Text(
            stringResource(R.string.life_detail_track_record_today),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * 记录追踪「记一次」面板：
 * - 日期默认今天，可选过去任一天（补记）；说明可选（一段文字）；
 * - 该天已有事件（[existing] 非空）时进入编辑态：保存＝改说明，另提供删除（带二次确认）——
 *   同一天一事件，重记不重复插行。
 */
@Composable
private fun TrackEventSheet(
    state: TrackSheetState,
    existing: TrackEventEntry?,
    accent: Color,
    onDateChange: (LocalDate) -> Unit,
    onNoteChange: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    AppBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.life_track_sheet_title),
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
        Spacer(Modifier.height(12.dp))
        TrackEventDateRow(
            date = state.date,
            accent = accent,
            onPickClick = { showDatePicker = true }
        )
        if (existing != null) {
            Text(
                stringResource(R.string.life_track_same_day_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = state.note,
            onValueChange = onNoteChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.life_track_sheet_note_hint)) },
            minLines = 1,
            maxLines = 4
        )
        Spacer(Modifier.height(14.dp))
        TrackEventButtonsRow(
            editing = existing != null,
            accent = accent,
            onSave = onSave,
            onRequestDelete = { confirmDelete = true }
        )
    }
    if (showDatePicker) {
        LifeDatePickerDialog(
            initial = state.date,
            onPick = onDateChange,
            onDismiss = { showDatePicker = false }
        )
    }
    if (confirmDelete) {
        TrackEventDeleteDialog(
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun TrackEventDateRow(
    date: LocalDate,
    accent: Color,
    onPickClick: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.life_track_sheet_date),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        TextButton(onClick = onPickClick) {
            Text(date.toString(), fontWeight = FontWeight.SemiBold, color = accent)
        }
    }
}

@Composable
private fun TrackEventButtonsRow(
    editing: Boolean,
    accent: Color,
    onSave: () -> Unit,
    onRequestDelete: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onSave,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                stringResource(if (editing) R.string.life_track_update else R.string.life_track_save),
                fontWeight = FontWeight.SemiBold
            )
        }
        if (editing) {
            TextButton(
                onClick = onRequestDelete,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text(stringResource(R.string.life_track_delete))
            }
        }
    }
}

@Composable
private fun TrackEventDeleteDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.life_track_delete_title), fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.life_track_delete_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(R.string.life_track_delete),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel))
            }
        }
    )
}

@Composable
private fun BirthdayReminderLine(ctx: DetailCtx) {
    val reminderOn = ctx.raw("reminder")?.let {
        runCatching {
            (
                kotlinx.serialization.json.Json.parseToJsonElement(it)
                    as? kotlinx.serialization.json.JsonPrimitive
                )?.content?.toBooleanStrict()
        }.getOrNull()
    } ?: true
    val advance = ctx.raw("advanceDays")?.let {
        runCatching {
            (
                kotlinx.serialization.json.Json.parseToJsonElement(it)
                    as? kotlinx.serialization.json.JsonPrimitive
                )?.content?.toDoubleOrNull()
        }.getOrNull()
    }?.toInt()?.takeIf { it >= 0 }
    val lunar = parseLunarFlag(ctx.raw("lunar"))

    val parts = buildList {
        add(
            stringResource(
                if (reminderOn) R.string.life_detail_reminder_on else R.string.life_detail_reminder_off
            )
        )
        advance?.let { add(stringResource(R.string.life_detail_advance_days, it)) }
        if (lunar) add(stringResource(R.string.life_detail_lunar_repeat))
    }
    Text(
        parts.joinToString(" · "),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center
    )
}

/** 打卡「今日打卡」按钮（dtl_11）：今天已打 → 静态「今天已打卡 ✓」，不可再点。 */
@Composable
private fun CheckInTodayButton(done: Boolean, onClick: () -> Unit, accent: Color) {
    val haptics = LocalHapticFeedback.current
    Button(
        onClick = {
            if (!done) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        enabled = !done,
        modifier = Modifier.fillMaxWidth().height(44.dp),
        shape = BigCardShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (done) MaterialTheme.colorScheme.surfaceVariant else accent,
            contentColor = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Text(
            if (done) stringResource(R.string.life_detail_checkin_done) else stringResource(R.string.life_detail_checkin_today),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * 打卡目标达成微庆祝：柔色 wash 居中卡 + 缩放入场 + 一次触觉，2.4s 自动散场。
 * 克制版仪式感——纯展示、不拦操作（散场由外层 LaunchedEffect 计时承担）。
 */
@Composable
private fun MilestoneCelebration(streak: Int) {
    val scale = remember { Animatable(0.7f) }
    LaunchedEffect(Unit) {
        scale.animateTo(
            1f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        )
    }
    val wash = lifeTint(MaterialTheme.colorScheme.primary)
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .graphicsLayer(scaleX = scale.value, scaleY = scale.value)
                .clip(RoundedCornerShape(24.dp))
                .background(wash)
                .padding(horizontal = 32.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🎉", fontSize = 46.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.life_milestone_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.life_milestone_days, streak),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
