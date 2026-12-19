package com.palmnote.ui.asset

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palmnote.app.R
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.components.AppBottomSheet
import com.palmnote.ui.components.COMPACT_DRAG_HANDLE_PADDING
import com.palmnote.ui.components.FormDateField
import com.palmnote.ui.components.FormInputField
import com.palmnote.ui.components.ModuleCard
import com.palmnote.ui.components.NoDialogWindowAnimation
import com.palmnote.ui.components.SlidingSegmentedLayout
import com.palmnote.ui.components.SlidingSegmentedOption
import com.palmnote.ui.components.SlidingSegmentedToggle
import com.palmnote.ui.components.SlidingSegmentedTypography
import com.palmnote.ui.components.pressScale
import com.palmnote.ui.theme.DopamineAmber
import com.palmnote.ui.theme.TypeScale
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * 非核心字段的收纳层（对应「记一笔」的「更多信息」入口 + 面板）：
 * 表单首屏只留 大图 / 名称 / 分类 / 价格日期 / 位置保障与成本方式，
 * 备注、物品信息（品牌型号、序列号、成色）、成本与保障（维护、折旧、保险）收进「更多」面板。
 */

@Composable
internal fun AssetMoreInfoRow(
    filledCount: Int,
    onClick: () -> Unit
) {
    val noteFilledText = stringResource(R.string.asset_more_filled_count, filledCount)
    ModuleCard(
        tint = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth().testTag("asset_more_entry")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onClick() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Notes,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.asset_more_entry),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.asset_more_info_sub),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        lineHeight = 14.sp,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .weight(1f)
                    )
                }
                if (filledCount > 0) {
                    Text(
                        text = noteFilledText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** 更多：按「备注 / 物品信息 / 成本与保障」三张分区卡整理。 */
@Composable
internal fun AssetMoreSheet(
    formState: AddAssetFormState,
    viewModel: AssetViewModel,
    onOpenMaintenance: () -> Unit,
    onDismiss: () -> Unit
) {
    AppBottomSheet(
        onDismissRequest = onDismiss,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        SheetHeader(title = stringResource(R.string.asset_more_info), onDismiss = onDismiss)
        // 1. 备注
        MoreSectionCard(
            icon = Icons.AutoMirrored.Outlined.Notes,
            title = stringResource(R.string.asset_description)
        ) {
            FormInputField(
                value = formState.description,
                onValueChange = { viewModel.updateFormField { copy(description = it) } },
                placeholder = stringResource(R.string.asset_add_remark_hint),
                singleLine = false,
                minHeight = 84.dp
            )
        }
        // 2. 物品信息：品牌 / 型号、序列号、成色
        MoreSectionCard(
            icon = Icons.Outlined.Inventory2,
            title = stringResource(R.string.asset_form_section_basic)
        ) {
            AdvancedBrandModelRow(formState, viewModel)
            AdvancedSerialField(formState, viewModel)
            AdvancedConditionChips(formState, viewModel)
        }
        // 3. 成本与保障：添加维护（与成本方式互换位置）、折旧率、保险
        MoreSectionCard(
            icon = Icons.Outlined.Tune,
            title = stringResource(R.string.asset_more_section_cost)
        ) {
            val maintenanceFilled = (formState.maintenanceIntervalDays.toIntOrNull() ?: 0) > 0
            MoreActionTile(
                icon = Icons.Outlined.Build,
                label = stringResource(R.string.asset_maintenance_interval),
                value = formState.maintenanceIntervalDays.toIntOrNull()?.takeIf { it > 0 }?.let {
                    stringResource(R.string.asset_maintenance_every, it.toString())
                } ?: stringResource(R.string.asset_maintenance_add),
                highlighted = !maintenanceFilled,
                onClick = onOpenMaintenance
            )
            AdvancedDepreciationField(formState, viewModel)
            AdvancedInsuranceRow(formState, viewModel)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                FormFieldLabel(stringResource(R.string.asset_insurance_expire_date))
                FormDateField(
                    selectedDate = formState.insuranceExpireDate,
                    onDateSelected = { viewModel.updateFormField { copy(insuranceExpireDate = it) } },
                    placeholder = stringResource(R.string.asset_select_insurance_date)
                )
            }
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.bill_more_done),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** 面板内的操作磁贴：与表单里的位置/保障磁贴同源，用作「添加维护」入口。 */
@Composable
private fun MoreActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        interactionSource = source,
        modifier = Modifier.fillMaxWidth().pressScale(source, 0.97f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    fontSize = 12.5.sp,
                    fontWeight = if (highlighted) FontWeight.Medium else FontWeight.SemiBold,
                    color = if (highlighted) primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/** 面板内的分区卡：左上角小图标 + 区块标题，样式与表单主卡同源。 */
@Composable
private fun MoreSectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    FormSectionCard(padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** 「位置 / 保质期」各自独立的面板：点哪个磁贴就只显示哪一项，不混在一起。 */
internal enum class AssetMetaSheet { LOCATION, SHELF_LIFE }

/** 获取方式底部弹窗：沿用「选择账户类型」的分组两列卡片、胶囊选中徽标、关闭头与底部主按钮。 */
@Composable
internal fun AssetAcquisitionSheet(
    formState: AddAssetFormState,
    viewModel: AssetViewModel,
    onDismiss: () -> Unit
) {
    var pendingType by remember { mutableStateOf(formState.acquisitionType) }
    // 用户是否真的点选过选项：只有主动选择才清掉旧值保留/旧自定义文案，
    // 编辑旧记录时直接点「完成」不改变原有数据。
    var picked by remember { mutableStateOf(false) }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        heightFraction = 0.56f,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        AcquisitionSheetHeader(title = stringResource(R.string.asset_acquisition_type), onDismiss = onDismiss)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val groups = listOf(
                R.string.acquisition_group_common to acquisitionTypes.take(4),
                R.string.acquisition_group_more to (acquisitionTypes.drop(4) + customAcquisitionOption)
            )
            groups.forEach { (headerRes, options) ->
                Box(Modifier.padding(top = 4.dp)) {
                    AcquisitionGroupHeader(headerRes)
                }
                options.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { option ->
                            AcquisitionSheetCard(
                                option = option,
                                selected = pendingType == option.type,
                                onClick = {
                                    pendingType = option.type
                                    picked = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        Button(
            onClick = {
                // 主动点到自定义且原本就是自定义时保留已输入的文案；其他任何主动选择
                // （包括重选旧值映射出的同一类别）都视为确认新类别，清掉旧值保留/旧文案。
                val keepCustom = pendingType == "CUSTOM" && formState.acquisitionType == "CUSTOM"
                val clearLabel = picked && !keepCustom
                viewModel.updateFormField {
                    copy(
                        acquisitionType = pendingType,
                        customAcquisitionLabel = if (clearLabel) "" else customAcquisitionLabel
                    )
                }
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                text = stringResource(R.string.done),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AcquisitionSheetHeader(title: String, onDismiss: () -> Unit) {
    val closeSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.done),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .pressScale(closeSource, 0.9f)
                .clip(CircleShape)
                .clickable(interactionSource = closeSource, indication = null, onClick = onDismiss)
                .padding(4.dp)
                .size(20.dp)
        )
    }
}

@Composable
private fun AcquisitionGroupHeader(@StringRes titleRes: Int) {
    Row(
        modifier = Modifier.padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(13.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(DopamineAmber)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = TypeScale.note),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AcquisitionSheetCard(
    option: AcquisitionTypeOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(14.dp)
    val source = remember { MutableInteractionSource() }
    val tint = option.iconTint ?: primary
    Row(
        modifier = modifier
            .testTag("acq_option_${option.type}")
            .height(62.dp)
            .pressScale(source, 0.97f)
            .clip(shape)
            .background(
                if (selected) primary.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                option.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(9.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(option.labelRes),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 17.sp),
            fontWeight = FontWeight.SemiBold,
            color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun AssetRemindersSheet(
    formState: AddAssetFormState,
    viewModel: AssetViewModel,
    section: AssetMetaSheet,
    onDismiss: () -> Unit
) {
    AppBottomSheet(
        onDismissRequest = onDismiss,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        when (section) {
            AssetMetaSheet.LOCATION -> {
                SheetHeader(title = stringResource(R.string.asset_location), onDismiss = onDismiss)
                AssetLocationField(formState, viewModel)
            }
            AssetMetaSheet.SHELF_LIFE -> {
                SheetHeader(title = stringResource(R.string.asset_shelf_life_info), onDismiss = onDismiss)
                ShelfLifeSection(formState, viewModel::updateFormField)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SheetHeader(title: String, onDismiss: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onDismiss) {
            Text(
                stringResource(R.string.bill_more_done),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
    Spacer(Modifier.height(16.dp))
}


// ---------------------------------------------------------------------------
// 高级字段（面板内）
// ---------------------------------------------------------------------------

@Composable
private fun AdvancedBrandModelRow(formState: AddAssetFormState, viewModel: AssetViewModel) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            FormFieldLabel(stringResource(R.string.asset_brand))
            FormInputField(
                value = formState.brand,
                onValueChange = { viewModel.updateFormField { copy(brand = it) } },
                placeholder = stringResource(R.string.asset_brand_hint)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            FormFieldLabel(stringResource(R.string.asset_model_name))
            FormInputField(
                value = formState.model,
                onValueChange = { viewModel.updateFormField { copy(model = it) } },
                placeholder = stringResource(R.string.asset_model_hint)
            )
        }
    }
}

@Composable
private fun AdvancedSerialField(formState: AddAssetFormState, viewModel: AssetViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        FormFieldLabel(stringResource(R.string.asset_serial_number))
        FormInputField(
            value = formState.serialNumber,
            onValueChange = { viewModel.updateFormField { copy(serialNumber = it) } },
            placeholder = stringResource(R.string.asset_serial_number_hint)
        )
    }
}

@Composable
private fun AdvancedConditionChips(formState: AddAssetFormState, viewModel: AssetViewModel) {
    val conditions = listOf(
        "NEW" to R.string.asset_condition_new,
        "GOOD" to R.string.asset_condition_good,
        "FAIR" to R.string.asset_condition_fair,
        "POOR" to R.string.asset_condition_poor
    )
    val selectedIndex = conditions.indexOfFirst { it.first == formState.condition }.coerceAtLeast(0)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FormFieldLabel(stringResource(R.string.asset_condition))
        SlidingSegmentedToggle(
            options = conditions.map { SlidingSegmentedOption(label = stringResource(it.second)) },
            selectedIndex = selectedIndex,
            onSelect = { index ->
                val condition = conditions[index].first
                viewModel.updateFormField { copy(condition = condition, conditionTouched = true) }
            },
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            trackShape = RoundedCornerShape(12.dp),
            itemShape = RoundedCornerShape(9.dp),
            layout = SlidingSegmentedLayout(
                trackPadding = 4.dp,
                itemSpacing = 2.dp,
                itemPaddingVertical = 9.dp
            ),
            typography = SlidingSegmentedTypography(
                textStyle = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, letterSpacing = 0.sp),
                unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
                selectedFontWeight = FontWeight.Bold,
                unselectedFontWeight = FontWeight.Medium
            )
        )
    }
}

@Composable
private fun AdvancedInsuranceRow(formState: AddAssetFormState, viewModel: AssetViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FormFieldLabel(stringResource(R.string.asset_insurance_info))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                FormFieldLabel(stringResource(R.string.asset_insurance_company))
                FormInputField(
                    value = formState.insuranceCompany,
                    onValueChange = { viewModel.updateFormField { copy(insuranceCompany = it) } },
                    placeholder = stringResource(R.string.asset_insurance_company_hint)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                FormFieldLabel(stringResource(R.string.asset_insurance_policy))
                FormInputField(
                    value = formState.insurancePolicyNo,
                    onValueChange = { viewModel.updateFormField { copy(insurancePolicyNo = it) } },
                    placeholder = stringResource(R.string.asset_insurance_policy_no_hint)
                )
            }
        }
    }
}

private val depreciationInputRegex = Regex("^\\d{0,3}(\\.\\d{0,2})?$")

@Composable
private fun AdvancedDepreciationField(formState: AddAssetFormState, viewModel: AssetViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        FormFieldLabel(stringResource(R.string.asset_depreciation_rate))
        FormInputField(
            value = formState.depreciationRate,
            onValueChange = {
                if (it.isEmpty() || it.matches(depreciationInputRegex)) {
                    viewModel.updateFormField { copy(depreciationRate = it) }
                }
            },
            placeholder = stringResource(R.string.asset_depreciation_rate_hint),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            trailing = {
                Text(
                    text = "%",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
    }
}

// ---------------------------------------------------------------------------
// 保修日期选择弹窗（既有流程，未改）
// ---------------------------------------------------------------------------

/** Material3 DatePicker 以 UTC 零点表示所选日历日；把本地“保修到期日”转成对应的 UTC 零点。 */
internal fun warrantyInitialPickerMillis(baseDate: Long): Long {
    val localDate = Instant.ofEpochMilli(baseDate).atZone(ZoneId.systemDefault()).toLocalDate()
    return localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

/** 把 DatePicker 选中的具体日历日还原成本地时区当天，并保留原时间部分，精确到年月日。 */
internal fun warrantyDateSelectionMillis(baseDate: Long, selectedUtcDateMillis: Long): Long {
    val zone = ZoneId.systemDefault()
    val selectedLocalDate = Instant.ofEpochMilli(selectedUtcDateMillis)
        .atZone(ZoneOffset.UTC)
        .toLocalDate()
    val localMidnight = selectedLocalDate.atStartOfDay(zone).toInstant().toEpochMilli()
    return DateUtils.preserveTimeOfDay(baseDate, localMidnight)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssetWarrantyDialog(
    formState: AddAssetFormState,
    viewModel: AssetViewModel,
    onDismiss: () -> Unit
) {
    val baseDate = formState.warrantyExpireDate ?: System.currentTimeMillis()
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = warrantyInitialPickerMillis(baseDate)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        tonalElevation = 0.dp,
        colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        confirmButton = {
            TextButton(onClick = {
                dateState.selectedDateMillis?.let { utcDate ->
                    viewModel.updateFormField {
                        copy(warrantyExpireDate = warrantyDateSelectionMillis(baseDate, utcDate))
                    }
                }
                onDismiss()
            }) { Text(stringResource(R.string.confirm), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                if (formState.warrantyExpireDate != null) {
                    TextButton(onClick = {
                        viewModel.updateFormField { copy(warrantyExpireDate = null) }
                        onDismiss()
                    }) { Text(stringResource(R.string.search_clear), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
                }
            }
        }
    ) {
        NoDialogWindowAnimation()
        DatePicker(
            state = dateState,
            colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        )
    }
}

@Composable
internal fun MaintenanceIntervalDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.asset_maintenance_interval), fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { input ->
                    if (input.length <= 4 && input.all { it.isDigit() }) value = input
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.asset_maintenance_interval_hint)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) {
                Text(stringResource(R.string.confirm), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
            }
        }
    )
}

/** 规范化维护间隔：只接受正整数天，空串/0/非数字一律按「未设置」处理。 */
internal fun normalizeMaintenanceIntervalDays(raw: String): String =
    raw.trim().toIntOrNull()?.takeIf { it > 0 }?.toString().orEmpty()

/** 「更多」入口上展示的已填条目数：只统计收纳在更多面板里的字段。 */
internal fun AddAssetFormState.moreInfoFilledCount(): Int {
    var count = 0
    if (description.isNotBlank()) count++
    if (brand.isNotBlank()) count++
    if (model.isNotBlank()) count++
    if (serialNumber.isNotBlank()) count++
    if (condition != "GOOD" || conditionTouched) count++
    if (normalizeMaintenanceIntervalDays(maintenanceIntervalDays).isNotEmpty()) count++
    if (insuranceCompany.isNotBlank()) count++
    if (insurancePolicyNo.isNotBlank()) count++
    if (insuranceExpireDate != null) count++
    if (depreciationRate.isNotBlank()) count++
    return count
}

