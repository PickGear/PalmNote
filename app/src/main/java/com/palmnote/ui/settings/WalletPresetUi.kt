package com.palmnote.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palmnote.app.R
import com.palmnote.ui.bills.DEFAULT_WALLET_QUICK_PRESET_IDS
import com.palmnote.ui.bills.WalletPreset
import com.palmnote.ui.bills.WalletPresetCategory
import com.palmnote.ui.bills.walletPresets
import com.palmnote.ui.components.AppBottomSheet
import com.palmnote.ui.components.COMPACT_DRAG_HANDLE_PADDING
import com.palmnote.ui.components.WalletBrandIcon
import com.palmnote.ui.components.walletBankBrandIcons
import com.palmnote.ui.components.walletBrandIconResForIcon
import com.palmnote.ui.theme.AppIcon
import com.palmnote.ui.theme.DopamineAmber
import com.palmnote.ui.theme.TypeScale

/** 统一账户类型区：4 个外露常用类型 + 更多；标题行右侧可进入自定义。 */
@Composable
internal fun WalletPresetSection(
    presets: List<WalletPreset>,
    selectedId: String?,
    showCustomize: Boolean,
    onSelect: (WalletPreset) -> Unit,
    onMore: () -> Unit,
    onCustomize: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.wallet_type),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = TypeScale.note),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (showCustomize) {
            TextButton(
                onClick = onCustomize,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.height(26.dp)
            ) {
                Text(
                    text = stringResource(R.string.wallet_preset_customize),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = TypeScale.note),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        presets.take(4).forEach { preset ->
            WalletPresetTile(
                preset = preset,
                selected = preset.id == selectedId,
                onClick = { onSelect(preset) },
                modifier = Modifier.weight(1f)
            )
        }
        repeat((4 - presets.size.coerceAtMost(4)).coerceAtLeast(0)) {
            Spacer(Modifier.weight(1f))
        }
        WalletMoreTile(onClick = onMore, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun WalletPresetTile(
    preset: WalletPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 3.dp, horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (selected) primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface)
                .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            val brandRes = walletBrandIconResForIcon(preset.icon)
            if (brandRes != null) {
                Image(
                    painter = painterResource(brandRes),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Icon(
                    imageVector = preset.icon.imageVector,
                    contentDescription = null,
                    tint = preset.color,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(preset.nameRes),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WalletMoreTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 3.dp, horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.MoreHoriz,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.wallet_preset_more),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** 更多账户类型弹窗：按普通/信用/投资/充值/其他分组，用两列卡片展示完整预设。 */
@Composable
internal fun WalletPresetMoreSheet(
    selectedId: String?,
    onSelect: (WalletPreset) -> Unit,
    onDismiss: () -> Unit
) {
    AppBottomSheet(
        onDismissRequest = onDismiss,
        heightFraction = 0.86f,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        WalletSheetHeader(
            title = stringResource(R.string.wallet_preset_more_title),
            onDismiss = onDismiss
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WalletPresetCategory.entries.forEach { category ->
                val presets = walletPresets.filter { it.category == category }
                if (presets.isNotEmpty()) {
                    item(key = "header_${category.name}") {
                        Box(Modifier.padding(top = 6.dp)) {
                            WalletCategoryHeader(category.labelRes)
                        }
                    }
                    val rows = presets.chunked(2)
                    itemsIndexed(
                        items = rows,
                        key = { index, _ -> "row_${category.name}_$index" }
                    ) { _, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { preset ->
                                WalletPresetCard(
                                    preset = preset,
                                    selected = preset.id == selectedId,
                                    onClick = { onSelect(preset) },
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
        }
    }
}

@StringRes
private fun walletPresetDescRes(id: String): Int = when (id) {
    "cash" -> R.string.wallet_preset_desc_cash
    "wechat" -> R.string.wallet_preset_desc_wechat
    "alipay" -> R.string.wallet_preset_desc_alipay
    "debit_card" -> R.string.wallet_preset_desc_debit_card
    "other" -> R.string.wallet_preset_desc_other
    "credit_card" -> R.string.wallet_preset_desc_credit_card
    "huabei" -> R.string.wallet_preset_desc_huabei
    "jiebei" -> R.string.wallet_preset_desc_jiebei
    "jd_baitiao" -> R.string.wallet_preset_desc_jd_baitiao
    "douyin_pay" -> R.string.wallet_preset_desc_douyin_pay
    "meituan_pay" -> R.string.wallet_preset_desc_meituan_pay
    "credit_other" -> R.string.wallet_preset_desc_credit_other
    "stock" -> R.string.wallet_preset_desc_stock
    "fund" -> R.string.wallet_preset_desc_fund
    "invest_other" -> R.string.wallet_preset_desc_invest_other
    "meal_card" -> R.string.wallet_preset_desc_meal_card
    "transit_card" -> R.string.wallet_preset_desc_transit_card
    "member_card" -> R.string.wallet_preset_desc_member_card
    "topup_other" -> R.string.wallet_preset_desc_topup_other
    "borrow_in" -> R.string.wallet_preset_desc_borrow_in
    "lend_out" -> R.string.wallet_preset_desc_lend_out
    else -> R.string.wallet_preset_desc_other
}

@Composable
private fun WalletPresetCard(
    preset: WalletPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .height(62.dp)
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
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(preset.color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            val brandRes = walletBrandIconResForIcon(preset.icon)
            if (brandRes != null) {
                Image(
                    painter = painterResource(brandRes),
                    contentDescription = null,
                    modifier = Modifier.size(30.dp)
                )
            } else {
                Icon(
                    imageVector = preset.icon.imageVector,
                    contentDescription = null,
                    tint = preset.color,
                    modifier = Modifier.size(21.dp)
                )
            }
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
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(preset.nameRes),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                fontWeight = FontWeight.SemiBold,
                color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(walletPresetDescRes(preset.id)),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 自定义外露的 4 个常用账户：点选图标直接切换，最多选 4 个。 */
@Composable
internal fun WalletQuickPresetSheet(
    selectedIds: List<String>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember(selectedIds) { mutableStateOf(selectedIds) }
    var limitReached by remember { mutableStateOf(false) }
    val toggle: (String) -> Unit = { id ->
        when {
            id in selected -> {
                selected = selected - id
                limitReached = false
            }
            selected.size < 4 -> {
                selected = selected + id
                limitReached = false
            }
            else -> limitReached = true
        }
    }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        heightFraction = 0.86f,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        WalletSheetHeader(
            title = stringResource(R.string.wallet_preset_customize_title),
            onDismiss = onDismiss
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (limitReached) {
                    stringResource(R.string.wallet_preset_customize_max_hint)
                } else {
                    stringResource(R.string.wallet_preset_customize_hint)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (limitReached) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.wallet_preset_customize_count, selected.size),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            TextButton(
                onClick = {
                    selected = DEFAULT_WALLET_QUICK_PRESET_IDS
                    limitReached = false
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Text(
                    text = stringResource(R.string.wallet_preset_customize_reset),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(walletPresets, key = { it.id }) { preset ->
                QuickPresetPickTile(
                    preset = preset,
                    selected = preset.id in selected,
                    onClick = { toggle(preset.id) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        QuickPresetSaveButton(
            enabled = selected.isNotEmpty(),
            onClick = { onSave(selected) }
        )
    }
}

@Composable
private fun QuickPresetPickTile(
    preset: WalletPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) primary.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) primary
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                shape = shape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(preset.color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            val brandRes = walletBrandIconResForIcon(preset.icon)
            if (brandRes != null) {
                Image(
                    painter = painterResource(brandRes),
                    contentDescription = null,
                    modifier = Modifier.size(29.dp)
                )
            } else {
                Icon(
                    imageVector = preset.icon.imageVector,
                    contentDescription = null,
                    tint = preset.color,
                    modifier = Modifier.size(20.dp)
                )
            }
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
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(preset.nameRes),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickPresetSaveButton(enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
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

@Composable
private fun WalletSheetHeader(title: String, onDismiss: () -> Unit) {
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
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .padding(4.dp)
                .size(20.dp)
        )
    }
}

@Composable
internal fun WalletCategoryHeader(@StringRes titleRes: Int) {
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

/** 通用图标库：按账户常用场景精简分类，过滤掉 Flag/Close/Arrow 等非账户类系统图标。 */
@Composable
internal fun WalletIconPicker(
    selectedIcon: AppIcon?,
    onSelected: (AppIcon) -> Unit,
    modifier: Modifier = Modifier
) {
    val financeIcons = remember {
        listOf(
            AppIcon.Savings, AppIcon.AccountBalance, AppIcon.CreditCard, AppIcon.AccountBalanceWallet,
            AppIcon.Wallet, AppIcon.Payments, AppIcon.MonetizationOn, AppIcon.CurrencyExchange,
            AppIcon.TrendingUp, AppIcon.PieChart, AppIcon.ShowChart, AppIcon.BarChart,
            AppIcon.PriceCheck, AppIcon.Receipt, AppIcon.ReceiptLong, AppIcon.Percent,
            AppIcon.HealthAndSafety
        )
    }
    val lifeIcons = remember {
        listOf(
            AppIcon.Home, AppIcon.ShoppingCart, AppIcon.Restaurant, AppIcon.Coffee,
            AppIcon.Pets, AppIcon.Movie, AppIcon.MusicNote, AppIcon.SportsEsports,
            AppIcon.CardGiftcard, AppIcon.LocalFireDepartment, AppIcon.School, AppIcon.MenuBook
        )
    }
    val travelIcons = remember {
        listOf(
            AppIcon.DirectionsCar, AppIcon.DirectionsBus, AppIcon.Train, AppIcon.Flight,
            AppIcon.DirectionsBoat, AppIcon.TwoWheeler, AppIcon.Luggage
        )
    }
    val otherIcons = remember {
        listOf(
            AppIcon.Work, AppIcon.BusinessCenter, AppIcon.PhoneAndroid, AppIcon.Devices,
            AppIcon.Timer, AppIcon.Groups
        )
    }
    val allLabel = stringResource(R.string.wallet_icon_cat_all)
    val financeLabel = stringResource(R.string.wallet_icon_cat_finance)
    val lifeLabel = stringResource(R.string.wallet_icon_cat_life)
    val travelLabel = stringResource(R.string.wallet_icon_cat_travel)
    val otherLabel = stringResource(R.string.wallet_icon_cat_other)
    val categories = remember(
        selectedIcon, financeIcons, lifeIcons, travelIcons, otherIcons,
        allLabel, financeLabel, lifeLabel, travelLabel, otherLabel
    ) {
        val baseAll = (financeIcons + lifeIcons + travelIcons + otherIcons).distinct()
        val allIcons = if (
            selectedIcon != null && selectedIcon.walletBrand == null && selectedIcon !in baseAll
        ) {
            baseAll + selectedIcon
        } else {
            baseAll
        }
        listOf(
            allLabel to allIcons,
            financeLabel to financeIcons,
            lifeLabel to lifeIcons,
            travelLabel to travelIcons,
            otherLabel to otherIcons
        )
    }
    var selectedCategory by rememberSaveable { mutableStateOf(0) }
    val icons = categories[selectedCategory.coerceIn(categories.indices)].second
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            categories.forEachIndexed { index, (label, _) ->
                val active = index == selectedCategory
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                            else Color.Transparent
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { selectedCategory = index },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 264.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(icons, key = { it.name }) { icon ->
                val isSelected = icon == selectedIcon
                val shape = RoundedCornerShape(13.dp)
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clip(shape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                        )
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = shape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelected(icon) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon.imageVector,
                        contentDescription = icon.name,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else icon.tint,
                        modifier = Modifier.size(24.dp)
                    )
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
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
            }
        }
    }
}

/** 图标外观弹层中的银行图标选择区（仅银行卡类账户展示）。 */
@Composable
internal fun WalletBankIconPicker(
    selectedIcon: AppIcon?,
    onSelected: (AppIcon) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WalletCategoryHeader(R.string.wallet_category_bank)
        WalletBrandGrid(walletBankBrandIcons, selectedIcon, onSelected)
    }
}

@Composable
private fun WalletBrandGrid(
    items: List<WalletBrandIcon>,
    selectedIcon: AppIcon?,
    onSelected: (AppIcon) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(5).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rowItems.forEach { item ->
                    WalletBrandTile(
                        item = item,
                        selected = item.icon == selectedIcon,
                        onClick = { onSelected(item.icon) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(5 - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RowScope.WalletBrandTile(
    item: WalletBrandIcon,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(shape)
                .background(
                    if (selected) primary.copy(alpha = 0.10f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                )
                .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) primary else Color.Transparent,
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(item.drawableRes),
                contentDescription = null,
                modifier = Modifier.size(32.dp)
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp)
                        .size(13.dp)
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
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(item.labelRes),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
