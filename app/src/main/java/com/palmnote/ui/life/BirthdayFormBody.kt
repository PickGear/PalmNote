@file:Suppress("TooManyFunctions")

package com.palmnote.ui.life

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.palmnote.app.R
import com.palmnote.data.db.entity.BuiltinFieldText
import com.palmnote.domain.model.ChecklistRow
import com.palmnote.ui.components.CropPurpose
import com.palmnote.ui.components.ImageCropDialog
import com.palmnote.ui.components.ImageGridPicker
import com.palmnote.domain.model.encodeChecklist
import com.palmnote.domain.model.parseChecklist
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.theme.Spacing
import com.palmnote.ui.theme.Success
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 生日模板专用编辑页布局（v2 设计稿，2026-11-11；11-13 对稿全量校准）。
 *
 * **整页粉底渐变**（Scaffold containerColor 由调用方切为浅粉），
 * 白色圆角卡浮在粉底上，蛋糕插画占 hero 右侧。
 * 所有字段读写走既有 [CreateRecordUiState] / [FieldFormHost] 体系，全部可交互：
 * 日期选择器 / 人名对话框 / 关系选择 / 提醒开关 + 提前天数 + 提醒时间 / 礼物清单 / 头像 / 农历 / 备注。
 *
 * 分支入口：[LifeCreateRecordScreen] 按 templateIcon=="cake" 分流到这里。
 */
@Composable
internal fun BirthdayFormBody(
    state: CreateRecordUiState,
    host: FieldFormHost,
    accent: Color,
    onSetReminderTime: (Int, Int) -> Unit
) {
    val context = LocalContext.current
    val birth = birthDateFrom(state)
    val lunar = state.values["lunar"]?.toBooleanStrictOrNull() ?: false
    val person = state.values["person"] ?: ""

    var showDatePicker by remember { mutableStateOf(false) }
    var showPersonEditor by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BirthdayHeroSection(
            state, host, accent, birth, lunar, person,
            onDateClick = { showDatePicker = true },
            onPersonClick = { showPersonEditor = true }
        )
        BirthdayRelationCard(state, host, accent, context)
        BirthdayReminderCard(state, host, accent, onSetReminderTime)
        BirthdayMoreInfoCard(state, host, accent, lunar)
    }

    if (showDatePicker) {
        BirthdayDatePickerDialog(
            initial = birth,
            onConfirm = { host.updateValue("date", it.toString()) },
            onDismiss = { showDatePicker = false }
        )
    }
    if (showPersonEditor) {
        TextFieldDialog(
            title = stringResource(R.string.life_birthday_add_person),
            initial = person,
            onConfirm = { host.updateValue("person", it) },
            onDismiss = { showPersonEditor = false }
        )
    }
}

/** 从表单状态解析出生日期（ISO / millis 双口径 → LocalDate）。 */
private fun birthDateFrom(state: CreateRecordUiState): LocalDate? {
    val raw = state.values["date"] ?: return null
    val ms = DateUtils.parseDateValueOrNull(raw) ?: return null
    return Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
}

// ───────────────────────── 对话框 ─────────────────────────

/** 生日日期选择：Material3 DatePicker，确认落 ISO 字符串。 */
@Composable
private fun BirthdayDatePickerDialog(
    initial: LocalDate?,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial
            ?.atStartOfDay(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                datePickerState.selectedDateMillis?.let { ms ->
                    onConfirm(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate())
                }
                onDismiss()
            }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        }
    ) { DatePicker(state = datePickerState) }
}

/** 单行文本编辑对话框（人名等）。空文本确认 = 清空该字段；回车即确认。 */
@Composable
private fun TextFieldDialog(
    title: String,
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onConfirm(text.trim()); onDismiss() }),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()); onDismiss() }) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        }
    )
}

/** 关系选择对话框：预设 chips + 自定义输入（存量自定义值会回填到输入框可改）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RelationPickDialog(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    context: android.content.Context
) {
    // 当前值不在预设里（历史自定义值）→ 回填输入框，否则它会被"选丢了"
    var custom by remember { mutableStateOf(if (selected in options) "" else selected) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current

    fun commitCustom() {
        val t = custom.trim()
        if (t.isNotBlank()) onSelect(t)
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.life_birthday_relation)) },
        text = {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { option ->
                        val isSelected = selected == option
                        Text(
                            BuiltinFieldText.localize(context, option),
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                )
                                .clickable {
                                    haptics.performHapticFeedback(
                                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                                    )
                                    onSelect(option)
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it },
                    placeholder = { Text(stringResource(R.string.life_birthday_relation_custom_hint), fontSize = 13.sp) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { commitCustom() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { commitCustom() }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        }
    )
}

// ───────────────────────── hero ─────────────────────────

/** hero：左列（头像行 + 日期），蛋糕插画右侧占位（对稿 2026-11-13：蛋糕约占宽 1/3、垂直居中）。 */
@Composable
private fun BirthdayHeroSection(
    state: CreateRecordUiState,
    host: FieldFormHost,
    accent: Color,
    birth: LocalDate?,
    lunar: Boolean,
    person: String,
    onDateClick: () -> Unit,
    onPersonClick: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            BirthdayAvatarRow(state, person, accent, host, onPersonClick)
            Spacer(Modifier.height(20.dp))
            Box(modifier = Modifier.clickable(onClick = onDateClick)) {
                BirthdayDateColumn(birth, lunar, state.missingRequiredKey)
            }
        }
        BirthdayCakeIllustration(accent, modifier = Modifier.size(160.dp))
    }
}

/** 头像行：实拍图 / 首字圈 + 相机徽标（点击换头像）+ 人名 + 紧跟其后的 chevron（对稿：不顶最右）。 */
@Composable
private fun BirthdayAvatarRow(
    state: CreateRecordUiState,
    person: String,
    accent: Color,
    host: FieldFormHost,
    onPersonClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onPersonClick)
    ) {
        BirthdayAvatarThumb(state, host, accent)
        Spacer(Modifier.width(14.dp))
        Text(
            text = person.ifBlank { stringResource(R.string.life_birthday_add_person) },
            fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            color = if (person.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** 头像缩略图（photos 载荷 / 裸路径 / content:// 都认）+ 相机徽标。
 *  徽标点击：无头像直接进选择器；已有头像弹「更换 / 移除」——头像与生日照片是两个字段，互不相干。 */
@Composable
private fun BirthdayAvatarThumb(state: CreateRecordUiState, host: FieldFormHost, accent: Color) {
    val avatarPath = parsePhotos(state.values["avatar"]).firstOrNull()?.path
    // 选图 → **裁剪管线**（1:1 圆形，落盘为本地文件）——content:// 会过期，落盘才是长久之计
    var pendingAvatarUri by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    val avatarPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) pendingAvatarUri = uri }
    var showAvatarDialog by remember { mutableStateOf(false) }

    pendingAvatarUri?.let { uri ->
        ImageCropDialog(
            sourceUri = uri,
            purpose = CropPurpose.PROFILE_AVATAR,
            onCancel = { pendingAvatarUri = null },
            onDone = { path ->
                pendingAvatarUri = null
                host.updateValue("avatar", serializePhotos(listOf(LifePhoto(path))))
            }
        )
    }

    Box(modifier = Modifier.size(64.dp)) {
        if (avatarPath != null && (avatarPath.startsWith("content://") || File(avatarPath).exists())) {
            AsyncImage(
                model = avatarPath,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.size(64.dp).clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = accent, modifier = Modifier.size(32.dp))
            }
        }
        CameraBadge(
            hasAvatar = avatarPath != null,
            onLaunch = { avatarPicker.launch(imageOnlyRequest) },
            onManage = { showAvatarDialog = true }
        )
    }
    if (showAvatarDialog) {
        AvatarManageDialog(
            onChange = {
                showAvatarDialog = false
                avatarPicker.launch(imageOnlyRequest)
            },
            onRemove = {
                showAvatarDialog = false
                host.updateValue("avatar", "")
            },
            onDismiss = { showAvatarDialog = false }
        )
    }
}

/** 已有头像时的「更换 / 移除」选择（头像与生日照片是两个字段，互不相干）。 */
@Composable
private fun AvatarManageDialog(onChange: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.life_birthday_avatar_title)) },
        confirmButton = {
            TextButton(onClick = onChange) { Text(stringResource(R.string.life_birthday_change_avatar)) }
        },
        dismissButton = {
            TextButton(onClick = onRemove) {
                Text(stringResource(R.string.life_birthday_remove_avatar), color = MaterialTheme.colorScheme.error)
            }
        }
    )
}

/**
 * 相机徽标：视觉 24dp，触控目标外扩 48dp（a11y 最小触控），圆片钉右下角不跑位。
 * 触控层 indication = null + 裁圆：默认水波纹会以 48dp **方块**画在头像上（MIUI 实拍）。
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.CameraBadge(hasAvatar: Boolean, onLaunch: () -> Unit, onManage: () -> Unit) {
    val badgeInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .align(Alignment.BottomEnd)
            .clip(CircleShape)
            .clickable(interactionSource = badgeInteraction, indication = null) {
                if (hasAvatar) onManage() else onLaunch()
            },
        contentAlignment = Alignment.BottomEnd
    ) {
        Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.PhotoCamera,
                contentDescription = stringResource(R.string.life_birthday_avatar_title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/** 单选头像的媒体选择器请求（ImageOnly）。 */
private val imageOnlyRequest = androidx.activity.result.PickVisualMediaRequest(
    androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
)

/** 日期列：巨字 + 星期 · 农历（birth 为空给占位提示）。 */
@Composable
private fun BirthdayDateColumn(
    birth: LocalDate?,
    lunar: Boolean,
    missingRequiredKey: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        if (birth != null) {
            Text(
                "${birth.monthValue}月${birth.dayOfMonth}日",
                fontSize = 42.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            val weekday = birth.dayOfWeek.getDisplayName(
                java.time.format.TextStyle.FULL, java.util.Locale.CHINESE
            )
            val lunarText = if (lunar) lunarMonthDayOf(birth) else null
            val parts = listOf(weekday) + listOfNotNull(lunarText)
            Text(parts.joinToString(" · "), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            // 占位与实值同字号（避免选完日期布局跳变）；必填缺失时红一下（与通用表单标红同口径）
            val missing = missingRequiredKey == "date"
            Text(
                stringResource(R.string.life_birthday_pick_date),
                fontSize = 42.sp, fontWeight = FontWeight.Bold,
                color = if (missing) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

// ───────────────────────── 关系卡 ─────────────────────────

/** 关系卡：单行（图标 + 标签 + 选中值粉胶囊 + chevron），点击弹选择对话框（对稿 2026-11-13）。 */
@Composable
private fun BirthdayRelationCard(
    state: CreateRecordUiState,
    host: FieldFormHost,
    accent: Color,
    context: android.content.Context
) {
    val cfg = state.fields.firstOrNull { it.key == "relation" } ?: return
    val selected = state.values["relation"] ?: ""
    var showPicker by remember { mutableStateOf(false) }

    WhiteCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { showPicker = true }
        ) {
            Icon(Icons.Filled.Group, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Text(
                BuiltinFieldText.localize(context, cfg.label),
                fontSize = 16.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f)
            )
            if (selected.isNotBlank()) {
                Text(
                    BuiltinFieldText.localize(context, selected),
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = accent,
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(accent.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (showPicker) {
        RelationPickDialog(
            options = cfg.options,
            selected = selected,
            onSelect = { host.updateValue("relation", it) },
            onDismiss = { showPicker = false },
            context = context
        )
    }
}

// ───────────────────────── 提醒卡 ─────────────────────────

@Composable
private fun BirthdayReminderCard(
    state: CreateRecordUiState,
    host: FieldFormHost,
    accent: Color,
    onSetReminderTime: (Int, Int) -> Unit
) {
    val reminderOn = state.values["reminder"]?.toBooleanStrictOrNull() ?: true
    val advance = state.values["advanceDays"] ?: ""
    var showAdvanceDialog by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    WhiteCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Notifications, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Text(
                stringResource(R.string.life_birthday_remind_me),
                fontSize = 16.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f)
            )
            Switch(
                checked = reminderOn,
                onCheckedChange = { host.updateValue("reminder", it.toString()) },
                colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color.White)
            )
        }
        if (reminderOn) {
            Spacer(Modifier.height(6.dp))
            // 提前天数：可点改（0 = 当天提醒）
            BirthdayAdvanceRow(advance, onClick = { showAdvanceDialog = true })
            // 提醒时间：行文案只留时间（对稿）；点击弹时间选择器改全局提醒时间并重排每日 worker
            BirthdayReminderTimeRow(
                state.reminderTimeText,
                onClick = { showTimePicker = true }
            )
        }
    }

    if (showAdvanceDialog) {
        NumberFieldDialog(
            title = stringResource(R.string.life_birthday_advance_title),
            initial = advance.toDoubleOrNull()?.toInt()?.toString().orEmpty(),
            maxValue = 30,
            suffix = stringResource(R.string.life_birthday_advance_unit),
            onConfirm = { host.updateValue("advanceDays", it) },
            onDismiss = { showAdvanceDialog = false }
        )
    }
    if (showTimePicker) {
        ReminderTimePickerDialog(
            initialText = state.reminderTimeText,
            onConfirm = onSetReminderTime,
            onDismiss = { showTimePicker = false }
        )
    }
}

/** 提前天数行：可点改（0 = 当天提醒）。行高与设计稿一致（图标行 48dp 呼吸感）。 */
@Composable
private fun BirthdayAdvanceRow(advance: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.Schedule, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            if (advance.isNotBlank() && advance != "0") {
                stringResource(R.string.life_birthday_advance_label, advance)
            } else {
                stringResource(R.string.life_birthday_advance_default)
            },
            fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)
        )
    }
}

/** 提醒时间行：时间文案 + chevron。长按/次动作改时刻（弹时间选择器），点击整行进**提醒设置页**
 *  ——该时刻是全局的（所有生活提醒统一在此刻发出），设置入口才是它的家，避免「改一个生日，
 *  全部提醒跟着变」的惊吓。 */
@Composable
private fun BirthdayReminderTimeRow(reminderTimeText: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.Alarm, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            reminderTimeText.ifBlank { stringResource(R.string.life_birthday_reminder_time_default) },
            fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)
        )
    }
}

/** 全局提醒时间选择：M3 TimePicker 包 AlertDialog（与提醒设置页同交互）。
 *  标题与副文案把「全局」语义说透——这里改的是所有生活提醒的统一时刻。 */
@Composable
private fun ReminderTimePickerDialog(
    initialText: String,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val parts = initialText.split(":")
    val initialHour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
    val initialMinute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.life_birthday_change_time)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.life_birthday_change_time_caption),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(timePickerState.hour, timePickerState.minute)
                onDismiss()
            }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        }
    )
}

/** 数字输入对话框（提前天数 0–30）：常用档位一键填入，回车即确认；清空确认 = 0（当天提醒）。 */
@Composable
private fun NumberFieldDialog(
    title: String,
    initial: String,
    maxValue: Int,
    suffix: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 1, 3, 7).forEach { n ->
                        Text(
                            n.toString(),
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                                .clickable { text = n.toString() }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { c -> c.isDigit() } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = androidx.compose.ui.text.input.ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        val n = text.toIntOrNull() ?: 0
                        if (n in 0..maxValue) onConfirm(n.toString())
                        onDismiss()
                    }),
                    singleLine = true,
                    suffix = { Text(suffix, style = MaterialTheme.typography.bodySmall) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = text.toIntOrNull() ?: 0
                if (n in 0..maxValue) onConfirm(n.toString())
                onDismiss()
            }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        }
    )
}

// ───────────────────────── 更多信息折叠卡 ─────────────────────────

/** 更多信息卡：**不折叠**（用户定案 2026-11-14），四宫格常驻；点宫格切换下方对应编辑区。 */
@Composable
private fun BirthdayMoreInfoCard(
    state: CreateRecordUiState,
    host: FieldFormHost,
    accent: Color,
    lunar: Boolean
) {
    var activeSection by remember { mutableStateOf<String?>(null) }

    WhiteCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Text(
                stringResource(R.string.life_birthday_more_info),
                fontSize = 16.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            val giftsLabel = stringResource(R.string.life_birthday_gifts)
            val photosLabel = stringResource(R.string.life_birthday_photos)
            val lunarLabel = stringResource(R.string.life_birthday_lunar)
            val noteLabel = stringResource(R.string.life_birthday_note)
            MoreInfoEntry(Icons.Outlined.CardGiftcard, giftsLabel, "gifts", activeSection, accent) {
                activeSection = if (activeSection == "gifts") null else "gifts"
            }
            MoreInfoEntry(Icons.Outlined.Image, photosLabel, "photos", activeSection, accent) {
                activeSection = if (activeSection == "photos") null else "photos"
            }
            MoreInfoEntry(Icons.Outlined.Sync, lunarLabel, "lunar", activeSection, accent) {
                activeSection = if (activeSection == "lunar") null else "lunar"
            }
            MoreInfoEntry(Icons.Outlined.EditNote, noteLabel, "note", activeSection, accent) {
                activeSection = if (activeSection == "note") null else "note"
            }
        }
        if (activeSection != null) {
            Spacer(Modifier.height(14.dp))
            when (activeSection) {
                "gifts" -> GiftChecklist(state, host, accent)
                "photos" -> BirthdayPhotosEditor(state, host, accent)
                "lunar" -> LunarToggle(host, lunar, accent)
                "note" -> BirthdayNoteField(state, host)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** 更多信息宫格项：描边图标（对稿：暗色 outline 在浅灰圆里），激活态着 accent。**整格可点**（label 也是热区）。 */
@Composable
private fun MoreInfoEntry(
    icon: ImageVector,
    label: String,
    key: String,
    activeSection: String?,
    accent: Color,
    onClick: () -> Unit
) {
    val isActive = activeSection == key
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier.size(52.dp).clip(CircleShape)
                .background(
                    if (isActive) accent.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon, contentDescription = null,
                tint = if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label, fontSize = 12.sp,
            color = if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

// ───────────────────────── 编辑区 ─────────────────────────

/** 礼物：走全局 CHECKLIST 编解码（与详情页勾选同载荷）；每条礼物内嵌同款 ImageGridPicker 管理配图。 */
@Composable
private fun GiftChecklist(state: CreateRecordUiState, host: FieldFormHost, accent: Color) {
    val raw = state.values["gifts"] ?: ""
    val rows = remember(raw) { parseChecklist(raw) }
    var newItem by remember { mutableStateOf("") }
    // 待添加礼物的暂存配图：**配图入口必须在成行之前可见**（空状态零入口的教训）。
    // saveable：选图/裁剪期间 Activity 可能被重建；只整体赋值、不就地改，快照才是干净的。
    var newPhotos by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val deleteLabel = stringResource(R.string.life_record_delete_item)

    fun commit(next: List<ChecklistRow>) = host.updateValue("gifts", encodeChecklist(next))

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEachIndexed { index, row ->
            GiftBlock(row, index, rows, accent, haptics, deleteLabel, onCommit = ::commit)
        }
        // 新礼物一组：暂存配图与名字输入框是**同一次添加的两个半边**（照片随名字落行一起提交），
        // 组内收紧、与已有行之间保持 10dp——视觉上先归组、再归列表；
        // title「新礼物」给网格标身份：它与每条礼物的网格同款，不标会和最后一行的网格混淆
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GiftPhotoGrid(
                newPhotos,
                accent,
                stringResource(R.string.life_birthday_gift_pending_photos_hint),
                title = stringResource(R.string.life_birthday_gift_pending_title)
            ) { newPhotos = ArrayList(it) }

            OutlinedTextField(
                value = newItem,
                onValueChange = { newItem = it },
                placeholder = { Text(stringResource(R.string.life_record_add_item), fontSize = 13.sp) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (newItem.isNotBlank()) {
                        commit(rows + ChecklistRow(newItem.trim(), false, newPhotos.toList()))
                        newItem = ""
                        newPhotos = arrayListOf()
                    }
                }),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** 单条礼物：名字行（勾选 / 删除）+ 同款 ImageGridPicker 管理配图（最多 3 张，可拍照/裁剪/拖拽）。 */
@Composable
private fun GiftBlock(
    row: ChecklistRow,
    index: Int,
    rows: List<ChecklistRow>,
    accent: Color,
    haptics: androidx.compose.ui.hapticfeedback.HapticFeedback,
    deleteLabel: String,
    onCommit: (List<ChecklistRow>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onCommit(rows.toMutableList().also { it[index] = row.copy(done = !row.done) })
            }.padding(vertical = 4.dp)
        ) {
            // 勾选圈：与详情页清单行同一画法（Success 填充+白勾 / outline 描边）。
            // 整行可点，圈只做视觉——不再像旧版那样以纯文本 ✓/○ 出现
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (row.done) Success else Color.Transparent)
                    .border(1.5.dp, if (row.done) Success else MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (row.done) {
                    Text("✓", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
            Spacer(Modifier.width(Spacing.xs))
            // 行配图缩略图（有图时出首图；cd = 礼物名）
            row.photos.firstOrNull()?.let { p ->
                AsyncImage(
                    model = p, contentDescription = row.text,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.width(Spacing.xs))
            }
            Text(
                row.text, fontSize = 14.sp,
                color = if (row.done) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (row.done) TextDecoration.LineThrough else null,
                modifier = Modifier.weight(1f)
            )
            androidx.compose.material3.IconButton(
                onClick = {
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onCommit(rows.filterIndexed { i, _ -> i != index })
                },
                modifier = Modifier
                    .size(28.dp)
                    .semantics { contentDescription = deleteLabel }
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        // 配图管理：与生日照片网格同一组件（拍照/裁剪落盘/拖拽排序，最多 3 张）
        GiftPhotoGrid(row.photos, accent, "") { next ->
            onCommit(rows.toMutableList().also { it[index] = row.copy(photos = next) })
        }
    }
}

/** 礼物配图网格：**与生日照片同一组件**（ImageGridPicker，拍照/裁剪落盘/拖拽排序，最多 3 张）。
 *  已有行与待添加礼物的暂存网格共用同一份配置，回调只给新照片列表；
 *  [title] 给暂存网格标身份（「新礼物」），行网格空着——它的身份由上方礼物名行给出。 */
@Composable
private fun GiftPhotoGrid(
    photos: List<String>,
    accent: Color,
    hint: String,
    title: String = "",
    onChange: (List<String>) -> Unit
) {
    ImageGridPicker(
        title = title,
        images = photos,
        accentColor = accent,
        hint = hint,
        cropPurpose = CropPurpose.LIFE_PHOTO,
        onAddImage = { path, _ -> onChange(photos + path) },
        onRemoveImage = { i -> onChange(photos.filterIndexed { ix, _ -> ix != i }) },
        onReorderImages = { from, to ->
            val moved = photos.toMutableList()
            moved.add(to, moved.removeAt(from))
            onChange(moved)
        },
        maxCount = 3,
        columns = 3
    )
}

/** 生日照片：**独立于头像的相册字段**（photos，最多 9 张）——复用账单/资产的
 *  [ImageGridPicker]（多选/拍照/裁剪落盘为本地文件/长按拖拽排序），不再手写第三套。 */
@Composable
private fun BirthdayPhotosEditor(state: CreateRecordUiState, host: FieldFormHost, accent: Color) {
    val photos = parsePhotos(state.values["photos"]).map { it.path }

    fun commit(next: List<String>) = host.updateValue("photos", serializePhotos(next.map { LifePhoto(it) }))

    ImageGridPicker(
        title = stringResource(R.string.life_birthday_photos),
        images = photos,
        accentColor = accent,
        hint = stringResource(R.string.life_birthday_photos_hint),
        cropPurpose = CropPurpose.LIFE_PHOTO,
        onAddImage = { path, _ ->
            commit(parsePhotos(state.values["photos"]).map { it.path } + path)
        },
        onRemoveImage = { i ->
            commit(parsePhotos(state.values["photos"]).map { it.path }.filterIndexed { ix, _ -> ix != i })
        },
        onReorderImages = { from, to ->
            val list = parsePhotos(state.values["photos"]).map { it.path }.toMutableList()
            list.add(to, list.removeAt(from))
            commit(list)
        },
        maxCount = 3,
        // 3 列 × 3 张：精选回忆不要太多张，预览也大（4 列的凭证口径是账单/资产的）
        columns = 3
    )
}

@Composable
private fun LunarToggle(host: FieldFormHost, current: Boolean, accent: Color) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.life_birthday_lunar_repeat),
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f)
        )
        Switch(
            checked = current,
            onCheckedChange = { host.updateValue("lunar", it.toString()) },
            colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color.White)
        )
    }
}

@Composable
private fun BirthdayNoteField(state: CreateRecordUiState, host: FieldFormHost) {
    OutlinedTextField(
        value = state.values["note"] ?: "",
        onValueChange = { host.updateValue("note", it) },
        placeholder = { Text(stringResource(R.string.life_birthday_note_hint)) },
        modifier = Modifier.fillMaxWidth(), minLines = 2,
        textStyle = MaterialTheme.typography.bodySmall
    )
}

// ───────────────────────── 共用小组件 ─────────────────────────

/** 白色圆角卡（生日表单的卡片容器：白底浮在粉底上）。 */
@Composable
private fun WhiteCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        content = content
    )
}

// ───────────────────────── 蛋糕插画 ─────────────────────────

/**
 * 蛋糕 Canvas 插画（对稿 2026-11-13）：托盘 + 双层蛋糕 + 奶油滴边 + 三根
 * 蜡烛（条纹 + 火苗）+ 彩带，全矢量、零资源依赖。
 */
@Composable
internal fun BirthdayCakeIllustration(accent: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val white = Color.White
        val deepPink = Color(0xFFF06292)
        val midPink = Color(0xFFF48FB1)
        val lightPink = Color(0xFFF8A5C4)

        // 托盘：白椭圆托住蛋糕
        drawOval(white, topLeft = Offset(w * 0.08f, h * 0.84f), size = Size(w * 0.84f, h * 0.12f))

        // ── 下层（深粉）＋ 白奶油盖与垂滴 ──
        val lowTop = h * 0.52f
        val lowCapH = h * 0.075f
        drawRoundRect(
            deepPink,
            topLeft = Offset(w * 0.14f, lowTop),
            size = Size(w * 0.72f, h * 0.33f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
        drawRoundRect(
            white,
            topLeft = Offset(w * 0.14f, lowTop),
            size = Size(w * 0.72f, lowCapH),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
        // 垂滴：圆心贴盖底、大小交错（有机节奏）
        listOf(
            0.19f to 0.040f, 0.29f to 0.028f, 0.38f to 0.045f, 0.48f to 0.026f,
            0.58f to 0.042f, 0.67f to 0.028f, 0.77f to 0.040f
        ).forEach { (cx, r) ->
            drawCircle(white, radius = w * r, center = Offset(w * cx, lowTop + lowCapH))
        }

        // ── 上层（浅粉）＋ 白奶油盖与垂滴 ──
        val upTop = h * 0.27f
        val upCapH = h * 0.06f
        drawRoundRect(
            lightPink,
            topLeft = Offset(w * 0.255f, upTop),
            size = Size(w * 0.49f, h * 0.27f),
            cornerRadius = CornerRadius(w * 0.035f, w * 0.035f)
        )
        drawRoundRect(
            white,
            topLeft = Offset(w * 0.255f, upTop),
            size = Size(w * 0.49f, upCapH),
            cornerRadius = CornerRadius(w * 0.035f, w * 0.035f)
        )
        listOf(
            0.31f to 0.032f, 0.41f to 0.024f, 0.50f to 0.035f,
            0.59f to 0.022f, 0.68f to 0.030f
        ).forEach { (cx, r) ->
            drawCircle(white, radius = w * r, center = Offset(w * cx, upTop + upCapH))
        }

        // 三根蜡烛 + 火苗 + 彩带
        drawCandles(w, h, midPink)
        drawConfetti(accent, w, h)
    }
}

/** 三根蜡烛：白色烛身带粉条纹，顶部橙黄火苗。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCandles(w: Float, h: Float, body: Color) {
    val candleW = w * 0.045f
    val candleTop = h * 0.08f
    listOf(0.32f, 0.50f, 0.68f).forEach { cx ->
        drawRoundRect(
            Color.White,
            topLeft = Offset(w * cx - candleW / 2, candleTop),
            size = Size(candleW, h * 0.18f),
            cornerRadius = CornerRadius(candleW / 3, candleW / 3)
        )
        // 斜条纹（左右交替的横带，近似螺旋卷纹）
        var y = candleTop + candleW * 0.45f
        var flip = 0
        while (y < candleTop + h * 0.18f - candleW * 0.5f) {
            val shift = if (flip % 2 == 0) 0f else candleW * 0.22f
            drawRoundRect(
                body,
                topLeft = Offset(w * cx - candleW / 2 + shift, y),
                size = Size(candleW - shift, candleW * 0.34f),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            y += candleW * 0.72f
            flip++
        }
        // 火苗（橙圈黄心）
        drawCircle(Color(0xFFFFB74D), radius = candleW * 0.55f, center = Offset(w * cx, candleTop - candleW * 0.65f))
        drawCircle(Color(0xFFFFD54F), radius = candleW * 0.32f, center = Offset(w * cx, candleTop - candleW * 0.55f))
    }
}

/** 彩带：蛋糕右上两撇（粉 + 黄）。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawConfetti(accent: Color, w: Float, h: Float) {
    drawLine(accent, Offset(w * 0.86f, h * 0.10f), Offset(w * 0.93f, h * 0.04f), strokeWidth = w * 0.02f)
    drawLine(Color(0xFFFFD54F), Offset(w * 0.90f, h * 0.16f), Offset(w * 0.98f, h * 0.13f), strokeWidth = w * 0.02f)
}
