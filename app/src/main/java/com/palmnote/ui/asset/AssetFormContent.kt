package com.palmnote.ui.asset

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Redeem
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.palmnote.app.R
import com.palmnote.domain.model.ShelfLifeUnit
import com.palmnote.domain.util.DateUtils
import com.palmnote.domain.util.shelfLifeExpiryOrNull
import com.palmnote.ui.components.CategoryItem
import com.palmnote.ui.components.CategoryPicker
import com.palmnote.ui.components.FormDateField
import com.palmnote.ui.components.FormInputField
import com.palmnote.ui.components.ModuleCard
import com.palmnote.ui.components.SlidingSegmentedGrid
import com.palmnote.ui.components.SlidingSegmentedGridLayout
import com.palmnote.ui.components.SlidingSegmentedLayout
import com.palmnote.ui.components.SlidingSegmentedOption
import com.palmnote.ui.components.SlidingSegmentedToggle
import com.palmnote.ui.components.SlidingSegmentedTypography
import com.palmnote.ui.components.pressScale
import com.palmnote.ui.components.toImageList
import com.palmnote.ui.theme.AccentOrange
import com.palmnote.ui.theme.DopamineAmber
import com.palmnote.ui.theme.DopamineCoral
import com.palmnote.ui.theme.DopamineMint
import com.palmnote.ui.theme.DopaminePink
import com.palmnote.ui.theme.DopamineSky
import com.palmnote.ui.theme.DopamineViolet
import com.palmnote.ui.theme.StatusActive

/**
 * 添加/编辑物品的表单主体（本轮重做后的版式）。
 *
 * 沿用「记一笔」的卡片节奏（16dp 页边距、8dp 卡间距、白卡 + 1dp 细边），但把
 * 六张卡收敛成五张，并统一为同一套字段语言：
 *
 * 1. [AssetIdentityCard] 主卡：封面图 + 更多图片 + 物品名称 + 数量（一个身份区，不再拆两张卡）；
 * 2. [AssetCategoryCard] 分类宫格（与「记一笔」同构，仅保留标题与宫格）；
 * 3. [AssetValueCard] 获取方式滑动分段 + 价格/估值填充金额格 + 日期/渠道填充字段；
 * 4. [AssetMetaCard] 位置/保质期磁贴 + 保修/成本计算方式；
 * 5. 「更多（选填）」收纳入口（备注、物品信息、成本与保障都在面板里）。
 *
 * 强调色统一回主题主色（与顶栏、底部主按钮一致）；获取方式图标各自带辨识色。
 */

internal data class AcquisitionTypeOption(
    val type: String,
    val labelRes: Int,
    val icon: ImageVector,
    /** 为空时回落到主题主色（购买项跟随主色）。 */
    val iconTint: Color? = null
)

@Composable
private fun legacyAcquisitionText(raw: String): String = when (raw) {
    "LOTTERY" -> stringResource(R.string.acquisition_lottery)
    "PRIZE" -> stringResource(R.string.acquisition_prize)
    "INHERITANCE" -> stringResource(R.string.acquisition_inheritance)
    "OTHER" -> stringResource(R.string.acquisition_other)
    else -> raw
}

internal val acquisitionTypes = listOf(
    AcquisitionTypeOption("PURCHASE", R.string.acquisition_purchase, Icons.Outlined.ShoppingBag),
    AcquisitionTypeOption("SELF_MADE", R.string.acquisition_self_made, Icons.Outlined.Build, DopamineMint),
    AcquisitionTypeOption("EXCHANGE", R.string.acquisition_exchange, Icons.Outlined.SwapHoriz, DopamineViolet),
    AcquisitionTypeOption("GIFT", R.string.acquisition_gift, Icons.Outlined.CardGiftcard, DopaminePink),
    AcquisitionTypeOption("RENT_SHARE", R.string.acquisition_rent_share, Icons.Outlined.Key, DopamineCoral),
    AcquisitionTypeOption("REWARD", R.string.acquisition_reward, Icons.Outlined.Redeem, DopamineAmber)
)

internal val customAcquisitionOption = AcquisitionTypeOption(
    "CUSTOM",
    R.string.acquisition_custom,
    Icons.Outlined.Tune,
    DopamineSky
)

// ---------------------------------------------------------------------------
// 一、身份主卡（封面 + 更多图片 + 名称 + 数量）
// ---------------------------------------------------------------------------

@Composable
internal fun AssetIdentityCard(
    formState: AddAssetFormState,
    viewModel: AssetViewModel,
    coverAccent: Color
) {
    val imageList = formState.images.toImageList()
    FormSectionCard(padding = PaddingValues(12.dp)) {
        // 顶部图片区：左「添加首图」竖磁贴 + 右「更多图片 n/3」与 3 个方形图片槽（并排）
        // 首图轮廓跟随当前所选分类图标色，切换分类时实时更新
        AssetImageMatrix(
            images = imageList,
            onAddImage = { path, slot -> viewModel.addImage(path, slot) },
            onRemoveImage = { viewModel.removeImage(it) },
            onReorderImages = { from, to -> viewModel.reorderImages(from, to) },
            coverAccent = coverAccent
        )
        Spacer(Modifier.height(10.dp))
        // 名称输入直接嵌在卡内：前置方块图标，不再单独起标签行
        FormInputField(
            value = formState.name,
            onValueChange = { viewModel.updateFormField { copy(name = it, nameError = null) } },
            placeholder = stringResource(R.string.asset_input_name_hint),
            error = formState.nameError,
            minHeight = 48.dp,
            textStyle = TextStyle(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.sp
            ),
            leading = {
                Icon(
                    Icons.Outlined.ViewInAr,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier.size(19.dp)
                )
            },
            trailing = {
                if (formState.name.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                viewModel.updateFormField { copy(name = "", nameError = null) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.search_clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        )
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.asset_quantity_label),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val currentQty = formState.quantity.toIntOrNull() ?: 1
                QuantityStepButton(
                    icon = Icons.Filled.Remove,
                    contentDescription = stringResource(R.string.field_decrease),
                    enabled = currentQty > 1,
                    onClick = {
                        viewModel.updateFormField {
                            copy(quantity = (currentQty - 1).coerceAtLeast(1).toString())
                        }
                    }
                )
                Text(
                    text = formState.quantity,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(34.dp)
                )
                QuantityStepButton(
                    icon = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.field_increase),
                    onClick = {
                        viewModel.updateFormField { copy(quantity = (currentQty + 1).toString()) }
                    }
                )
            }
        }
    }
}

@Composable
private fun QuantityStepButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val shape = CircleShape
    val buttonColor = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .size(32.dp)
            .pressScale(source, 0.9f)
            .clip(shape)
            .background(Color.Transparent)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
                shape = shape
            )
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription,
            tint = buttonColor.copy(alpha = if (enabled) 0.9f else 0.28f),
            modifier = Modifier.size(16.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// 二、分类（标题行 + 五行两列彩色宫格，与「记一笔」分类卡同构）
// ---------------------------------------------------------------------------

@Composable
internal fun AssetCategoryCard(
    formState: AddAssetFormState,
    viewModel: AssetViewModel,
    allAssetCategories: List<CategoryItem>,
    presetDisplayName: (String) -> String,
    onNavigateToCategory: (String) -> Unit
) {
    ModuleCard(
        tint = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.asset_category),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        if (formState.categoryError != null) {
            Text(
                formState.categoryError ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        CategoryPicker(
            selected = formState.category,
            onSelected = { viewModel.updateFormField { copy(category = it, categoryError = null) } },
            categories = allAssetCategories,
            onManageCategories = { onNavigateToCategory("ASSET") },
            getDisplayName = presetDisplayName
        )
    }
}

// ---------------------------------------------------------------------------
// 三、价格与获取（获取方式滑动分段 / 金额双格 / 日期·渠道双列）
// ---------------------------------------------------------------------------

@Composable
internal fun AssetValueCard(
    formState: AddAssetFormState,
    viewModel: AssetViewModel,
    onOpenAcquisition: () -> Unit = {}
) {
    val isPurchase = formState.acquisitionType == "PURCHASE"
    FormSectionCard(padding = PaddingValues(12.dp)) {
        Text(
            text = stringResource(R.string.asset_acquisition_type),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(10.dp))
        AcquisitionEntry(formState, onOpenAcquisition)
        if (formState.acquisitionType == "CUSTOM") {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                FormFieldLabel(stringResource(R.string.asset_custom_acquisition))
                FormInputField(
                    value = formState.customAcquisitionLabel,
                    onValueChange = { viewModel.updateFormField { copy(customAcquisitionLabel = it) } },
                    placeholder = stringResource(R.string.asset_custom_acquisition)
                )
            }
        }
        if (formState.acquisitionType != "CUSTOM" && formState.customAcquisitionLabel.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(
                    R.string.asset_acquisition_legacy_kept,
                    legacyAcquisitionText(formState.customAcquisitionLabel)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))
        // 金额区：仅「购买」有购买价格；其他获取方式只保留当前估值并独占整行，切换回购买时保留已填价格
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isPurchase) {
                MoneyField(
                    label = stringResource(R.string.asset_price),
                    icon = Icons.Outlined.Sell,
                    iconTint = StatusActive,
                    value = formState.purchasePrice,
                    onValueChange = { viewModel.updateFormField { copy(purchasePrice = it) } },
                    modifier = Modifier.weight(1f)
                )
            }
            MoneyField(
                label = stringResource(R.string.asset_current_value) + stringResource(R.string.asset_optional_suffix),
                icon = Icons.Outlined.TrendingUp,
                iconTint = AccentOrange,
                value = formState.currentValue,
                onValueChange = { viewModel.updateFormField { copy(currentValue = it) } },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                FormFieldLabel(
                    stringResource(if (isPurchase) R.string.asset_purchase_date else R.string.asset_acquisition_date)
                )
                FormDateField(
                    selectedDate = formState.acquisitionDate,
                    onDateSelected = {
                        viewModel.updateFormField { copy(acquisitionDate = it, dateError = null) }
                    },
                    placeholder = stringResource(R.string.field_select_date)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                FormFieldLabel(stringResource(R.string.asset_purchase_channel))
                FormInputField(
                    value = formState.purchaseChannel,
                    onValueChange = { viewModel.updateFormField { copy(purchaseChannel = it) } },
                    placeholder = stringResource(R.string.asset_channel_short_hint)
                )
            }
        }
        if (formState.dateError != null) {
            Text(
                text = formState.dateError ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
            )
        }
    }
}

@Composable
private fun AcquisitionEntry(formState: AddAssetFormState, onOpenAcquisition: () -> Unit) {
    val selectedOption = acquisitionTypes.firstOrNull { it.type == formState.acquisitionType }
    val isCustomSelected = formState.acquisitionType == "CUSTOM"
    val currentOption = when {
        isCustomSelected -> customAcquisitionOption
        selectedOption != null -> selectedOption
        else -> customAcquisitionOption
    }
    val currentTint = currentOption.iconTint ?: MaterialTheme.colorScheme.primary
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = onOpenAcquisition,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        interactionSource = source,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("asset_acquisition_entry")
            .pressScale(source, 0.98f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                currentOption.icon,
                contentDescription = null,
                tint = currentTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(currentOption.labelRes),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun MoneyField(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val regex = Regex("^\\d{0,10}(\\.\\d{0,2})?$")
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        FormFieldLabel(text = label, icon = icon, iconTint = iconTint)
        FormInputField(
            value = value,
            onValueChange = { input -> if (input.isEmpty() || input.matches(regex)) onValueChange(input) },
            placeholder = "0.00",
            minHeight = 56.dp,
            leading = {
                Text(
                    text = stringResource(R.string.currency_symbol),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = TextStyle(
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.sp
            )
        )
    }
}

// ---------------------------------------------------------------------------
// 四、位置与保障（位置/保质期磁贴 + 保修·成本计算方式）
// ---------------------------------------------------------------------------

@Composable
internal fun AssetMetaCard(
    formState: AddAssetFormState,
    viewModel: AssetViewModel,
    onOpenLocation: () -> Unit,
    onOpenShelfLife: () -> Unit,
    onOpenWarranty: () -> Unit
) {
    val context = LocalContext.current
    val shelfLifeText = when {
        formState.shelfLifeExpireDate != null -> DateUtils.formatDisplayYearDate(context, formState.shelfLifeExpireDate)
        formState.shelfLifeMode == SHELF_LIFE_MODE_PERIOD &&
            formState.shelfLifeDurationValue.isNotBlank() ->
            shelfLifeExpiryOrNull(
                formState.shelfLifeProducedDate,
                formState.shelfLifeDurationValue.toIntOrNull(),
                ShelfLifeUnit.fromOrNull(formState.shelfLifeDurationUnit)
            )?.let { DateUtils.formatDisplayYearDate(context, it) }
        else -> null
    }
    FormSectionCard(padding = PaddingValues(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetaTile(
                icon = Icons.Outlined.Place,
                iconTone = DopamineViolet,
                label = stringResource(R.string.asset_location),
                value = formState.location.takeIf { it.isNotBlank() },
                emptyText = stringResource(R.string.asset_meta_unset),
                onClick = onOpenLocation,
                modifier = Modifier.weight(1f)
            )
            MetaTile(
                icon = Icons.Outlined.CalendarMonth,
                iconTone = DopaminePink,
                label = stringResource(R.string.asset_shelf_life_info),
                value = shelfLifeText,
                emptyText = stringResource(R.string.asset_meta_unset),
                onClick = onOpenShelfLife,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        AssetGuaranteeTiles(formState, viewModel, onOpenWarranty)
    }
}

@Composable
private fun MetaTile(
    icon: ImageVector,
    iconTone: Color,
    label: String,
    value: String?,
    emptyText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        interactionSource = source,
        modifier = modifier.pressScale(source, 0.97f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconTone.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTone, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value ?: emptyText,
                    fontSize = 12.5.sp,
                    fontWeight = if (value != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (value != null) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AssetGuaranteeTiles(
    formState: AddAssetFormState,
    viewModel: AssetViewModel,
    onOpenWarranty: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val context = LocalContext.current
        val warrantyText = formState.warrantyExpireDate?.let {
            stringResource(
                R.string.asset_warranty_until,
                DateUtils.formatDisplayYearDate(context, it)
            )
        } ?: stringResource(R.string.asset_warranty_add)
        GuaranteeTile(
            text = warrantyText,
            icon = Icons.Outlined.VerifiedUser,
            color = StatusActive,
            onClick = onOpenWarranty,
            modifier = Modifier.weight(1f)
        )
        // 成本计算方式从「更多」面板外移，接替原「添加维护」的位置
        CostModeToggle(
            costMode = formState.costMode,
            onSelect = { mode -> viewModel.updateFormField { copy(costMode = mode) } },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CostModeToggle(
    costMode: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = listOf("DAILY" to R.string.asset_cost_daily, "PER_USE" to R.string.asset_cost_per_use)
    val selectedIndex = options.indexOfFirst { it.first == costMode }.coerceAtLeast(0)
    SlidingSegmentedToggle(
        options = options.map { SlidingSegmentedOption(label = stringResource(it.second)) },
        selectedIndex = selectedIndex,
        onSelect = { index -> onSelect(options[index].first) },
        modifier = modifier,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        trackShape = RoundedCornerShape(12.dp),
        itemShape = RoundedCornerShape(9.dp),
        layout = SlidingSegmentedLayout(
            trackPadding = 3.dp,
            itemSpacing = 2.dp,
            itemPaddingVertical = 8.dp
        ),
        typography = SlidingSegmentedTypography(
            textStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, letterSpacing = 0.sp),
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedFontWeight = FontWeight.Bold,
            unselectedFontWeight = FontWeight.Medium
        )
    )
}

@Composable
private fun GuaranteeTile(
    text: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.10f),
        interactionSource = source,
        modifier = modifier
            .height(38.dp)
            .pressScale(source, 0.97f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
            Text(
                text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 「位置与提醒」面板内容：位置滑轨 + 保质期
// ---------------------------------------------------------------------------

@Composable
internal fun AssetLocationField(formState: AddAssetFormState, viewModel: AssetViewModel) {
    val commonLocations = listOf(
        stringResource(R.string.location_bedroom),
        stringResource(R.string.location_living_room),
        stringResource(R.string.location_study),
        stringResource(R.string.location_kitchen),
        stringResource(R.string.location_desk),
        stringResource(R.string.location_in_car)
    )
    var customActive by remember {
        mutableStateOf(formState.location.isNotBlank() && formState.location !in commonLocations)
    }
    val showCustomField = customActive || (formState.location.isNotBlank() && formState.location !in commonLocations)
    val customOptionIndex = commonLocations.size
    val selectedIndex = when {
        showCustomField -> customOptionIndex
        else -> commonLocations.indexOf(formState.location)
    }
    val locationRows = commonLocations.chunked(3).map { row ->
        row.map { SlidingSegmentedOption(label = it) }
    } + listOf(
        listOf(SlidingSegmentedOption(label = stringResource(R.string.asset_location_custom)))
    )
    val selectedRow = when {
        selectedIndex < 0 -> -1
        selectedIndex == customOptionIndex -> locationRows.lastIndex
        else -> selectedIndex / 3
    }
    val selectedCol = when {
        selectedIndex < 0 -> -1
        selectedIndex == customOptionIndex -> 0
        else -> selectedIndex % 3
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FormFieldLabel(
            text = stringResource(R.string.asset_location_common),
            textStyle = MaterialTheme.typography.labelLarge
        )
        SlidingSegmentedGrid(
            rows = locationRows,
            selectedRow = selectedRow,
            selectedCol = selectedCol,
            onSelect = { row, col ->
                val index = if (row == locationRows.lastIndex) customOptionIndex else row * 3 + col
                if (index == customOptionIndex) {
                    customActive = true
                    if (formState.location in commonLocations) {
                        viewModel.updateFormField { copy(location = "") }
                    }
                } else {
                    customActive = false
                    val loc = commonLocations[index]
                    val next = if (formState.location == loc) "" else loc
                    viewModel.updateFormField { copy(location = next) }
                }
            },
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            trackShape = RoundedCornerShape(16.dp),
            itemShape = RoundedCornerShape(11.dp),
            layout = SlidingSegmentedGridLayout(
                trackPadding = 4.dp,
                itemSpacing = 4.dp,
                rowSpacing = 4.dp,
                itemHeight = 50.dp
            ),
            typography = SlidingSegmentedTypography(
                textStyle = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, letterSpacing = 0.sp),
                unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
                selectedFontWeight = FontWeight.Bold,
                unselectedFontWeight = FontWeight.Medium
            )
        )
        AnimatedVisibility(
            visible = showCustomField,
            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FormFieldLabel(
                    text = stringResource(R.string.asset_location_custom),
                    textStyle = MaterialTheme.typography.labelLarge
                )
                FormInputField(
                    value = formState.location,
                    onValueChange = { viewModel.updateFormField { copy(location = it) } },
                    placeholder = stringResource(R.string.asset_custom_location_hint),
                    minHeight = 56.dp,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    horizontalPadding = 16.dp
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 保质期：到期日 / 保质期限两种录法，切换时已填数据不丢
// ---------------------------------------------------------------------------

private val shelfLifeUnitOptions = listOf(
    ShelfLifeUnit.DAY.value to R.string.asset_shelf_life_unit_day,
    ShelfLifeUnit.MONTH.value to R.string.asset_shelf_life_unit_month,
    ShelfLifeUnit.YEAR.value to R.string.asset_shelf_life_unit_year
)

@Composable
internal fun ShelfLifeSection(
    form: AddAssetFormState,
    onChange: (AddAssetFormState.() -> AddAssetFormState) -> Unit
) {
    val modes = listOf(
        SHELF_LIFE_MODE_DATE to R.string.asset_shelf_life_mode_date,
        SHELF_LIFE_MODE_PERIOD to R.string.asset_shelf_life_mode_duration
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FormFieldLabel(
                text = stringResource(R.string.asset_shelf_life_method),
                textStyle = MaterialTheme.typography.labelLarge
            )
            SlidingSegmentedToggle(
                options = modes.map { SlidingSegmentedOption(label = stringResource(it.second)) },
                selectedIndex = modes.indexOfFirst { it.first == form.shelfLifeMode }.coerceAtLeast(0),
                onSelect = { index -> onChange { copy(shelfLifeMode = modes[index].first) } },
                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                trackShape = RoundedCornerShape(16.dp),
                itemShape = RoundedCornerShape(11.dp),
                layout = SlidingSegmentedLayout(
                    trackPadding = 4.dp,
                    itemSpacing = 4.dp,
                    itemPaddingVertical = 14.dp
                ),
                typography = SlidingSegmentedTypography(
                    textStyle = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, letterSpacing = 0.sp),
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
                    selectedFontWeight = FontWeight.Bold,
                    unselectedFontWeight = FontWeight.Medium
                )
            )
        }
        AnimatedContent(
            targetState = form.shelfLifeMode,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "shelfLifeModeContent"
        ) { mode ->
            if (mode == SHELF_LIFE_MODE_DATE) {
                FormDateField(
                    selectedDate = form.shelfLifeExpireDate,
                    onDateSelected = { onChange { withAbsoluteShelfLife(it) } },
                    placeholder = stringResource(R.string.asset_select_shelf_life_date),
                    minHeight = 56.dp,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    trailingIconSize = 20.dp,
                    horizontalPadding = 16.dp
                )
            } else {
                ShelfLifePeriodFields(form, onChange)
            }
        }
    }
}

@Composable
private fun ShelfLifePeriodFields(
    form: AddAssetFormState,
    onChange: (AddAssetFormState.() -> AddAssetFormState) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FormFieldLabel(
                text = stringResource(R.string.asset_shelf_life_produced_date),
                textStyle = MaterialTheme.typography.labelLarge
            )
            FormDateField(
                selectedDate = form.shelfLifeProducedDate,
                onDateSelected = { onChange { withShelfLifePeriod(it, shelfLifeDurationValue, shelfLifeDurationUnit) } },
                placeholder = stringResource(R.string.field_select_date),
                minHeight = 56.dp,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                trailingIconSize = 20.dp,
                horizontalPadding = 16.dp
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FormFieldLabel(
                text = stringResource(R.string.asset_duration_label),
                textStyle = MaterialTheme.typography.labelLarge
            )
            ShelfLifeDurationField(
                value = form.shelfLifeDurationValue,
                unit = form.shelfLifeDurationUnit,
                onValueChange = { input ->
                    if (input.length <= 4 && input.all { it.isDigit() }) {
                        onChange { withShelfLifePeriod(shelfLifeProducedDate, input, shelfLifeDurationUnit) }
                    }
                },
                onUnitChange = { unit ->
                    onChange { withShelfLifePeriod(shelfLifeProducedDate, shelfLifeDurationValue, unit) }
                }
            )
        }
        ShelfLifeExpiryPreview(form)
    }
}

@Composable
private fun ShelfLifeDurationField(
    value: String,
    unit: String,
    onValueChange: (String) -> Unit,
    onUnitChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var boxHeight by remember { mutableIntStateOf(0) }
    var boxWidth by remember { mutableIntStateOf(0) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged {
                boxHeight = it.height
                boxWidth = it.width
            }
    ) {
        FormInputField(
            value = value,
            onValueChange = onValueChange,
            placeholder = stringResource(R.string.asset_shelf_life_duration_hint),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            minHeight = 56.dp,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            horizontalPadding = 14.dp,
            trailing = {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { expanded = true }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(shelfLifeUnitLabelRes(unit)),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        )
        if (expanded) {
            ShelfLifeUnitPopup(
                boxHeight = boxHeight,
                boxWidth = boxWidth,
                onUnitChange = onUnitChange,
                onDismiss = { expanded = false }
            )
        }
    }
}

@Composable
private fun ShelfLifeUnitPopup(
    boxHeight: Int,
    boxWidth: Int,
    onUnitChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    Popup(
        onDismissRequest = onDismiss,
        alignment = Alignment.TopEnd,
        offset = IntOffset(x = 0, y = boxHeight)
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 4.dp,
            modifier = Modifier.width(with(density) { boxWidth.toDp() })
        ) {
            Column {
                shelfLifeUnitOptions.forEach { (unitValue, labelRes) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(labelRes)) },
                        onClick = {
                            onUnitChange(unitValue)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

private fun shelfLifeUnitLabelRes(unit: String): Int =
    shelfLifeUnitOptions.firstOrNull { it.first == unit }?.second ?: R.string.asset_shelf_life_unit_month

@Composable
private fun ShelfLifeExpiryPreview(form: AddAssetFormState) {
    val previewExpiry = shelfLifeExpiryOrNull(
        form.shelfLifeProducedDate,
        form.shelfLifeDurationValue.toIntOrNull(),
        ShelfLifeUnit.fromOrNull(form.shelfLifeDurationUnit)
    ) ?: return
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Text(
            text = stringResource(
                R.string.asset_shelf_life_expiry_format,
                DateUtils.formatDisplayYearDate(LocalContext.current, previewExpiry)
            ),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}


