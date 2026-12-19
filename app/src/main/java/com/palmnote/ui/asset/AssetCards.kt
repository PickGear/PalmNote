package com.palmnote.ui.asset

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.palmnote.app.R
import com.palmnote.data.db.entity.Asset
import com.palmnote.data.db.entity.getNearestExpiryText
import com.palmnote.data.db.entity.nearestExpiryDate
import com.palmnote.domain.model.toMoney
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.components.CategoryItem
import com.palmnote.ui.components.CustomIconImage
import com.palmnote.ui.components.hasCustomIconImage
import com.palmnote.ui.components.ModuleCard
import com.palmnote.ui.components.coverImagePath
import com.palmnote.ui.components.toImageList
import java.util.Locale
import com.palmnote.ui.theme.AccentOrange
import com.palmnote.ui.theme.IncomeGreen
import com.palmnote.ui.theme.TypeScale
import com.palmnote.ui.theme.ValuationBlue

/** 卡片浅底数值面板圆角（B1 网格小图 / 左大图横卡共用）。 */
private val CardValuePanelShape = RoundedCornerShape(10.dp)

/** 自适应大图封面比例兜底与上下限：无图/加载中用 1:1，极端长图裁到可读范围。 */
private const val ADAPTIVE_COVER_DEFAULT_RATIO = 1f
private const val ADAPTIVE_COVER_MIN_RATIO = 0.65f
private const val ADAPTIVE_COVER_MAX_RATIO = 1.8f

/** 网格/列表卡片共用的方图缩略图：有图显示照片，无图回落分类色底 + 分类图标。 */
@Composable
private fun AssetThumbBox(
    asset: Asset,
    catInfo: CategoryItem,
    width: Dp,
    height: Dp,
    iconSize: Dp
) {
    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(MaterialTheme.shapes.medium)
            .background(catInfo.color.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        val firstImage = asset.images.toImageList().coverImagePath()
        if (firstImage != null) {
            AsyncImage(
                model = firstImage,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else if (hasCustomIconImage(catInfo.iconImage)) {
            CustomIconImage(path = catInfo.iconImage, modifier = Modifier.fillMaxSize())
        } else {
            Icon(
                imageVector = catInfo.icon,
                contentDescription = null,
                tint = catInfo.color,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/** 卡片徽标胶囊：淡色语义底 + 同色小圆点 + 文字（玻璃态由 [containerColor] 覆盖）。 */
@Composable
private fun AssetBadgePill(
    text: String,
    color: Color,
    containerColor: Color = color.copy(alpha = 0.12f),
    showDot: Boolean = true
) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = containerColor) {
        // 2026-12-15 用户：状态/到期胶囊高度固定 18dp（等高的三行正好 3×18 呼应 54dp 缩略图）。
        Row(
            modifier = Modifier.height(18.dp).padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showDot) {
                Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(color))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 卡片共用徽标行：状态胶囊固定第一枚，其后是更紧迫的到期徽标（质保/保质期）。
 * [glass] 为 true 时用白底玻璃胶囊压在大图封面上。
 */
@Composable
private fun AssetBadgeRow(
    asset: Asset,
    statusColor: Color,
    statusText: String,
    modifier: Modifier = Modifier,
    glass: Boolean = false,
    verticalSpacing: Dp = 4.dp
) {
    val context = LocalContext.current
    val glassBg = Color.White.copy(alpha = 0.92f)
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing)
    ) {
        AssetBadgePill(
            text = statusText,
            color = statusColor,
            containerColor = if (glass) glassBg else statusColor.copy(alpha = 0.12f)
        )
        asset.nearestExpiryDate?.let { deadline ->
            val c = expiryAccentColor(deadline)
            AssetBadgePill(
                text = asset.getNearestExpiryText(context),
                color = c,
                containerColor = if (glass) glassBg else c.copy(alpha = 0.12f),
                showDot = false
            )
        }
    }
}

/** 现值数字 + 小标签（各卡主数字样式不同，由调用方传入；金额过大时自动缩字号不撑破行）。 */
@Composable
private fun AssetNowValueRow(
    asset: Asset,
    context: Context,
    numberStyle: TextStyle,
    labelColor: Color,
    numberColor: Color,
    modifier: Modifier = Modifier
) {
    val fallbackToPurchase = asset.currentValue <= 0L && asset.purchasePrice > 0L
    val maxNumberSize = if (numberStyle.fontSize.isSpecified) numberStyle.fontSize else TypeScale.metricValue
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        BasicText(
            text = assetCardAmountText(context, if (fallbackToPurchase) asset.purchasePrice else asset.currentValue),
            style = numberStyle.copy(fontWeight = FontWeight.Bold, color = numberColor),
            modifier = Modifier.weight(1f, fill = false),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 10.sp,
                maxFontSize = maxNumberSize,
                stepSize = 0.5.sp
            )
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = stringResource(if (fallbackToPurchase) R.string.asset_card_purchase_value else R.string.asset_cell_now),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** 日均成本紧凑文案（¥x/天；按次计费保留单次口径；过长自动缩字号）。 */
@Composable
private fun AssetDailyCostText(
    asset: Asset,
    daysOwned: Int,
    style: TextStyle,
    color: Color,
    fontWeight: FontWeight = FontWeight.SemiBold,
    modifier: Modifier = Modifier
) {
    val maxSize = if (style.fontSize.isSpecified) style.fontSize else TypeScale.note
    BasicText(
        text = assetCompactCostText(asset.costMode, asset.purchasePrice, asset.useCount, daysOwned),
        style = style.copy(fontWeight = fontWeight, color = color),
        modifier = modifier,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        autoSize = TextAutoSize.StepBased(
            minFontSize = 8.sp,
            maxFontSize = maxSize,
            stepSize = 0.5.sp
        )
    )
}

/** 「标签 + 金额」小对（购入 / 折），标签用弱化色，金额由调用方给语义色。 */
@Composable
private fun AssetCostPair(label: String, value: String, valueColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * 列表视图·横向小图卡（默认样式）：
 * 76dp 方图 + 右侧 名称 / 状态胶囊·分类·型号·天数 / 现值·日均·购入。
 * 2026-12-15 用户：折旧金额不在此卡显示（进详情页）；没填现值时主数字回退放大
 * 「购入价」并换标签，副行不再重复购入、改为提示现值未填。
 */
@Composable
fun EnhancedAssetCard(
    asset: Asset,
    onClick: () -> Unit,
    presetOverrides: Map<String, String>? = null,
    customItems: List<CategoryItem>? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val statusColor = getStatusColor(asset.status)
    val statusText = getStatusText(asset.status)
    val catInfo = remember(asset.category, presetOverrides, customItems) { getCategoryIcon(asset.category, customItems) }
    val daysOwned = DateUtils.getDaysSince(asset.effectiveDate).coerceAtLeast(1)

    ModuleCard(
        tint = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AssetThumbBox(asset = asset, catInfo = catInfo, width = 76.dp, height = 76.dp, iconSize = 30.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = asset.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = TypeScale.metricValue),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                ListSmallMetaRow(
                    asset = asset,
                    context = context,
                    statusColor = statusColor,
                    statusText = statusText,
                    daysOwned = daysOwned,
                    presetOverrides = presetOverrides
                )
                Spacer(Modifier.height(6.dp))
                ListSmallPriceRow(asset = asset, context = context, daysOwned = daysOwned)
            }
        }
    }
}

@Composable
private fun ListSmallMetaRow(
    asset: Asset,
    context: Context,
    statusColor: Color,
    statusText: String,
    daysOwned: Int,
    presetOverrides: Map<String, String>?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AssetBadgeRow(asset = asset, statusColor = statusColor, statusText = statusText)
        Text(
            text = assetMetaLine(asset, context, presetOverrides),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.note),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(R.string.asset_cost_days, daysOwned),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ListSmallPriceRow(asset: Asset, context: Context, daysOwned: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // 主数字权重占左、右列固定：金额再大也只缩主数字，不挤压右侧日均/购入列。
        AssetNowValueRow(
            asset = asset,
            context = context,
            numberStyle = MaterialTheme.typography.titleMedium,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            numberColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = getCostText(asset.costMode, asset.purchasePrice, asset.useCount, daysOwned),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = AccentOrange,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.height(2.dp))
            // 折旧金额不在此卡显示（详情页看）；主数字回退购入价时这里只提示现值未填。
            Text(
                text = if (asset.currentValue <= 0L && asset.purchasePrice > 0L) {
                    stringResource(R.string.asset_cell_now) + " —"
                } else {
                    stringResource(R.string.asset_card_bought_short) + " " +
                        assetCardAmountText(context, asset.purchasePrice)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 列表视图·左大图横卡（列表大图样式）：112×104 方图 + 右侧名称/状态·分类·天数 + 浅底数值面板。 */
@Composable
fun LargeListAssetCard(
    asset: Asset,
    onClick: () -> Unit,
    presetOverrides: Map<String, String>? = null,
    customItems: List<CategoryItem>? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val statusColor = getStatusColor(asset.status)
    val statusText = getStatusText(asset.status)
    val catInfo = remember(asset.category, presetOverrides, customItems) { getCategoryIcon(asset.category, customItems) }
    val daysOwned = DateUtils.getDaysSince(asset.effectiveDate).coerceAtLeast(1)
    val metaText = getCategoryDisplayName(asset.category, context, presetOverrides) + " · " +
        stringResource(R.string.asset_cost_days, daysOwned)

    ModuleCard(
        tint = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AssetThumbBox(asset = asset, catInfo = catInfo, width = 112.dp, height = 104.dp, iconSize = 36.dp)
            Column(
                modifier = Modifier.weight(1f).heightIn(min = 104.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = asset.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssetBadgeRow(asset = asset, statusColor = statusColor, statusText = statusText)
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.note),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                ListLargeValuePanel(asset = asset, context = context, daysOwned = daysOwned)
            }
        }
    }
}

@Composable
private fun ListLargeValuePanel(asset: Asset, context: Context, daysOwned: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardValuePanelShape)
            // 2026-12-15 用户：浅底面板太白卡上略深抢焦点 → surfaceVariant 50% 叠白，淡成一层底。
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            AssetNowValueRow(
                asset = asset,
                context = context,
                numberStyle = MaterialTheme.typography.titleMedium,
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                numberColor = MaterialTheme.colorScheme.onSurface
            )
            AssetDailyCostText(
                asset = asset,
                daysOwned = daysOwned,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.note),
                color = AccentOrange
            )
        }
        Spacer(Modifier.height(4.dp))
        val purchaseIsPrimary = asset.currentValue <= 0L && asset.purchasePrice > 0L
        // 2026-12-15 用户：这一样式保留「已折」；购入在左、已折在右，沿用原布局。
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            AssetCostPair(
                label = stringResource(if (purchaseIsPrimary) R.string.asset_cell_now else R.string.asset_card_bought_short),
                value = if (purchaseIsPrimary) "—" else assetCardAmountText(context, asset.purchasePrice),
                valueColor = if (!purchaseIsPrimary && asset.purchasePrice > 0) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.asset_card_depreciation_full) + " " +
                    assetCardAmountText(context, assetDepreciationCents(asset)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * 网格视图·小图卡：
 * - [showValuePanel] true = B1 浅底面板（surfaceVariant 把数据区框出来）
 * - false = B2 无面板（无底板、无分隔线，更轻盈；应用默认样式走的是这一档，见
 *   `PreferencesManager.DEFAULT_ASSET_GRID_STYLE`）
 * 54dp 方图 + 状态胶囊·分类天数 + 名称 + 数值区（主数字现值 + 日均）。
 * 2026-12-15 用户定案：小图卡只留主要信息（现值/回退购入价 + 日均），
 * 购入/折旧两项放详情页，避免金额大时四组数字挤成一团。
 */
@Composable
fun GridAssetCard(
    modifier: Modifier = Modifier,
    asset: Asset,
    onClick: () -> Unit,
    presetOverrides: Map<String, String>? = null,
    customItems: List<CategoryItem>? = null,
    showValuePanel: Boolean = true
) {
    val context = LocalContext.current
    val statusColor = getStatusColor(asset.status)
    val statusText = getStatusText(asset.status)
    val catInfo = remember(asset.category, presetOverrides, customItems) { getCategoryIcon(asset.category, customItems) }
    val daysOwned = DateUtils.getDaysSince(asset.effectiveDate).coerceAtLeast(1)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            GridSmallHeader(
                asset = asset,
                context = context,
                statusColor = statusColor,
                statusText = statusText,
                catInfo = catInfo,
                daysOwned = daysOwned,
                presetOverrides = presetOverrides
            )
            Spacer(Modifier.height(8.dp))
            GridSmallContent(asset = asset, context = context, daysOwned = daysOwned, showValuePanel = showValuePanel)
        }
    }
}

@Composable
private fun GridSmallHeader(
    asset: Asset,
    context: Context,
    statusColor: Color,
    statusText: String,
    catInfo: CategoryItem,
    daysOwned: Int,
    presetOverrides: Map<String, String>?
) {
    val subText = getCategoryDisplayName(asset.category, context, presetOverrides) + " · " +
        stringResource(R.string.asset_cost_days, daysOwned)
    // 2026-12-15 用户：右侧三行与 54dp 缩略图等高 —— 胶囊固定 18dp、行距 2dp、
    // 分类·天数的 labelSmall 行高 14dp：18 + 2 + 18 + 2 + 14 = 54dp，图片保持 54dp 正方形。
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        AssetThumbBox(asset = asset, catInfo = catInfo, width = 54.dp, height = 54.dp, iconSize = 24.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            AssetBadgeRow(
                asset = asset,
                statusColor = statusColor,
                statusText = statusText,
                verticalSpacing = 2.dp
            )
            Text(
                text = subText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun GridSmallContent(asset: Asset, context: Context, daysOwned: Int, showValuePanel: Boolean) {
    Text(
        text = asset.name,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth()
    )
    if (showValuePanel) {
        // 面板自带上下 4dp 内边距：名称→数值的视觉间距与无面板版一致为 4dp。
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardValuePanelShape)
                // 2026-12-15 用户：面板底略深抢焦点 → surfaceVariant 50% 叠白，只留一层底。
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            GridSmallValueBlock(asset = asset, context = context, daysOwned = daysOwned)
        }
    } else {
        // 2026-12-15 用户：名称下方行距统一 4dp（名称→数值、现值→日均）。
        Spacer(Modifier.height(4.dp))
        GridSmallValueBlock(asset = asset, context = context, daysOwned = daysOwned)
    }
}

/**
 * 小图卡数值区（2026-12-15 定稿）：只展示现值（未填回退购入价）+ 日均两行；
 * 键值排版：左列标签、右列金额统一右对齐成纵列，金额大只缩金额自身；标签已有语义，
 * 主数字统一正文黑不再用颜色区分，日均保留橙色。购入/折旧移到详情页。
 */
@Composable
private fun GridSmallValueBlock(asset: Asset, context: Context, daysOwned: Int, coloredPrimary: Boolean = false) {
    val fallbackToPurchase = asset.currentValue <= 0L && asset.purchasePrice > 0L
    // 大图卡回退态复用本块时保留语义色（蓝现值/绿购入价）；小图卡默认正文黑。
    val primaryColor = if (!coloredPrimary) MaterialTheme.colorScheme.onSurface
    else if (asset.currentValue > 0L) ValuationBlue
    else if (asset.purchasePrice > 0L) IncomeGreen else MaterialTheme.colorScheme.onSurface
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(
            text = stringResource(if (fallbackToPurchase) R.string.asset_card_purchase_value else R.string.asset_cell_now),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, softWrap = false
        )
        Spacer(Modifier.width(8.dp))
        BasicText(
            text = assetCardAmountText(context, if (fallbackToPurchase) asset.purchasePrice else asset.currentValue),
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = TypeScale.metricValue, fontWeight = FontWeight.Bold,
                color = primaryColor, textAlign = TextAlign.End
            ),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 10.sp,
                maxFontSize = TypeScale.metricValue,
                stepSize = 0.5.sp
            )
        )
    }
    Spacer(Modifier.height(4.dp))
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // 按次计费资产的数值是「¥x/次」，标签必须跟口径走，不能写死「日均」。
        val secondaryLabel = stringResource(
            if (asset.costMode == "PER_USE") R.string.asset_card_per_use_label else R.string.asset_card_daily_label
        )
        Text(
            text = secondaryLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.width(8.dp))
        AssetDailyCostText(
            asset = asset,
            daysOwned = daysOwned,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.note, textAlign = TextAlign.End),
            color = AccentOrange,
            modifier = Modifier.weight(1f)
        )
    }
}

/** 大图封面顶部的玻璃胶囊行：左侧状态（+到期）玻璃胶囊，右侧深色天数胶囊。 */
@Composable
private fun GridCoverTopBar(
    asset: Asset,
    statusColor: Color,
    statusText: String,
    daysOwned: Int,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.Top) {
        AssetBadgeRow(
            asset = asset,
            statusColor = statusColor,
            statusText = statusText,
            glass = true,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        AssetBadgePill(
            text = stringResource(R.string.asset_cost_days, daysOwned),
            color = Color.White,
            containerColor = Color(0x94181B20),
            showDot = false
        )
    }
}

/** 大图封面块：有图铺满 / 无图分类色底+图标，顶部叠 [GridCoverTopBar]。 */
@Composable
private fun GridCover(
    asset: Asset,
    catInfo: CategoryItem,
    statusColor: Color,
    statusText: String,
    daysOwned: Int,
    ratio: Float
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .background(catInfo.color.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        val firstImage = asset.images.toImageList().coverImagePath()
        if (firstImage != null) {
            AsyncImage(
                model = firstImage,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else if (hasCustomIconImage(catInfo.iconImage)) {
            CustomIconImage(path = catInfo.iconImage, modifier = Modifier.fillMaxSize())
        } else {
            Icon(
                imageVector = catInfo.icon,
                contentDescription = null,
                tint = catInfo.color,
                modifier = Modifier.size(40.dp)
            )
        }
        GridCoverTopBar(
            asset = asset,
            statusColor = statusColor,
            statusText = statusText,
            daysOwned = daysOwned,
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(8.dp)
        )
    }
}

/**
 * 网格视图·大图卡（标准）：1:0.92 封面 + 图上玻璃胶囊，下方 名称 / 分类·型号 + 分隔线 +
 * 现值/日均/购折。与小图卡同一组信息，只是图占上半。
 */
@Composable
fun LargeGridAssetCard(
    modifier: Modifier = Modifier,
    asset: Asset,
    onClick: () -> Unit,
    presetOverrides: Map<String, String>? = null,
    customItems: List<CategoryItem>? = null
) {
    val context = LocalContext.current
    val statusColor = getStatusColor(asset.status)
    val statusText = getStatusText(asset.status)
    val catInfo = remember(asset.category, presetOverrides, customItems) { getCategoryIcon(asset.category, customItems) }
    val daysOwned = DateUtils.getDaysSince(asset.effectiveDate).coerceAtLeast(1)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column {
            GridCover(
                asset = asset,
                catInfo = catInfo,
                statusColor = statusColor,
                statusText = statusText,
                daysOwned = daysOwned,
                ratio = 1f / 0.92f
            )
            GridLargeBody(asset = asset, context = context, daysOwned = daysOwned, presetOverrides = presetOverrides)
        }
    }
}

/** 网格·大图卡信息区：现值/购入价文字去掉、金额用颜色区分（蓝=现值、绿=回退购入价）。 */
@Composable
private fun GridLargeBody(asset: Asset, context: Context, daysOwned: Int, presetOverrides: Map<String, String>?) {
    Column(modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 9.dp, bottom = 10.dp)) {
        Text(
            text = asset.name,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = TypeScale.metricValue),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = assetMetaLine(asset, context, presetOverrides),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.note),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(9.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))
        val purchaseIsPrimary = asset.currentValue <= 0L && asset.purchasePrice > 0L
        if (purchaseIsPrimary) {
            GridSmallValueBlock(asset = asset, context = context, daysOwned = daysOwned, coloredPrimary = true)
        } else {
            val mainColor = if (asset.currentValue > 0L) ValuationBlue else MaterialTheme.colorScheme.onSurface
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                BasicText(
                    text = assetCardAmountText(context, asset.currentValue),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = mainColor),
                    modifier = Modifier.weight(1f),
                    maxLines = 1, softWrap = false,
                    overflow = TextOverflow.Clip,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = TypeScale.titleM, stepSize = 0.5.sp)
                )
                Spacer(Modifier.width(8.dp))
                AssetDailyCostText(
                    asset = asset,
                    daysOwned = daysOwned,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.note),
                    color = AccentOrange
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AssetCostPair(
                    label = stringResource(R.string.asset_card_bought_short),
                    value = assetCardAmountText(context, asset.purchasePrice),
                    valueColor = if (asset.purchasePrice > 0) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.asset_card_depreciation_short) + " " +
                        assetCardAmountText(context, assetDepreciationCents(asset)),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 网格视图·自适应大图：内嵌圆角封面按原图宽高比定高（瀑布流错落排布），
 * 下方 名称 / 分类·型号·天数 / 现值·日均，无数值面板与分隔线。
 *
 * [coverAspectRatioOverride] 仅供样式预览页指定两张不同比例作对照；真实数据传 null。
 */
@Composable
fun AdaptiveGridAssetCard(
    modifier: Modifier = Modifier,
    asset: Asset,
    onClick: () -> Unit,
    presetOverrides: Map<String, String>? = null,
    customItems: List<CategoryItem>? = null,
    coverAspectRatioOverride: Float? = null
) {
    val context = LocalContext.current
    val catInfo = remember(asset.category, presetOverrides, customItems) { getCategoryIcon(asset.category, customItems) }
    val daysOwned = DateUtils.getDaysSince(asset.effectiveDate).coerceAtLeast(1)
    val metaText = assetMetaLine(asset, context, presetOverrides) + " · " +
        stringResource(R.string.asset_cost_days, daysOwned)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            AdaptiveGridCover(
                asset = asset,
                catInfo = catInfo,
                aspectRatioOverride = coverAspectRatioOverride
            )
            Spacer(Modifier.height(10.dp))
            AdaptiveGridInfo(
                asset = asset,
                context = context,
                daysOwned = daysOwned,
                metaText = metaText
            )
        }
    }
}

/** 自适应大图下方信息区：名称 / 分类·型号·天数 / 现值与日均。 */
@Composable
private fun AdaptiveGridInfo(asset: Asset, context: Context, daysOwned: Int, metaText: String) {
    Text(
        text = asset.name,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = TypeScale.metricValue),
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(3.dp))
    Text(
        text = metaText,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.note),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    // 2026-12-15 用户：自适应大图卡也不写「现值 / 购入价」文字，改用金额颜色区分
    // （蓝=现值、绿=回退购入价）；主数字占剩余宽度自动缩字，日均橙色固定靠右。
    val fallbackToPurchase = asset.currentValue <= 0L && asset.purchasePrice > 0L
    val mainColor = if (asset.currentValue > 0L) ValuationBlue
    else if (asset.purchasePrice > 0L) IncomeGreen else MaterialTheme.colorScheme.onSurface
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        BasicText(
            text = assetCardAmountText(context, if (fallbackToPurchase) asset.purchasePrice else asset.currentValue),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = mainColor),
            modifier = Modifier.weight(1f),
            maxLines = 1, softWrap = false,
            overflow = TextOverflow.Clip,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = TypeScale.titleM, stepSize = 0.5.sp)
        )
        Spacer(Modifier.width(8.dp))
        AssetDailyCostText(
            asset = asset,
            daysOwned = daysOwned,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.note),
            color = AccentOrange
        )
    }
}

/** 自适应大图封面：加载成功后按图片固有宽高比定高，无图回落分类色底 + 图标。 */
@Composable
private fun AdaptiveGridCover(
    asset: Asset,
    catInfo: CategoryItem,
    aspectRatioOverride: Float?
) {
    val firstImage = asset.images.toImageList().coverImagePath()
    var imageRatio by remember(firstImage) { mutableStateOf<Float?>(null) }
    val ratio = aspectRatioOverride ?: imageRatio ?: ADAPTIVE_COVER_DEFAULT_RATIO

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(12.dp))
            .background(catInfo.color.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        if (firstImage != null) {
            AsyncImage(
                model = firstImage,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onSuccess = { state ->
                    val width = state.painter.intrinsicSize.width
                    val height = state.painter.intrinsicSize.height
                    if (width > 0f && height > 0f) {
                        imageRatio = (width / height)
                            .coerceIn(ADAPTIVE_COVER_MIN_RATIO, ADAPTIVE_COVER_MAX_RATIO)
                    }
                }
            )
        } else if (hasCustomIconImage(catInfo.iconImage)) {
            CustomIconImage(path = catInfo.iconImage, modifier = Modifier.fillMaxSize())
        } else {
            Icon(
                imageVector = catInfo.icon,
                contentDescription = null,
                tint = catInfo.color,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}

/**
 * 网格视图·沉浸大图：3:4 封面铺满、底部渐变遮罩压白字（名称 / 分类·型号 / 现值 / 日均），
 * 顶部保留玻璃胶囊（状态·到期 + 天数）。无图时回落分类色底 + 分类图标。
 */
@Composable
fun ImmersiveGridAssetCard(
    modifier: Modifier = Modifier,
    asset: Asset,
    onClick: () -> Unit,
    presetOverrides: Map<String, String>? = null,
    customItems: List<CategoryItem>? = null
) {
    val context = LocalContext.current
    val statusColor = getStatusColor(asset.status)
    val statusText = getStatusText(asset.status)
    val catInfo = remember(asset.category, presetOverrides, customItems) { getCategoryIcon(asset.category, customItems) }
    val daysOwned = DateUtils.getDaysSince(asset.effectiveDate).coerceAtLeast(1)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = Color(0xFF222222)
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f)) {
            ImmersiveBackdrop(asset = asset, catInfo = catInfo)
            GridCoverTopBar(
                asset = asset,
                statusColor = statusColor,
                statusText = statusText,
                daysOwned = daysOwned,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(8.dp)
            )
            ImmersiveBottomInfo(
                asset = asset,
                context = context,
                daysOwned = daysOwned,
                presetOverrides = presetOverrides,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun ImmersiveBackdrop(asset: Asset, catInfo: CategoryItem) {
    val firstImage = asset.images.toImageList().coverImagePath()
    if (firstImage != null) {
        AsyncImage(
            model = firstImage,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = Modifier.fillMaxSize().background(catInfo.color.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center
        ) {
            if (hasCustomIconImage(catInfo.iconImage)) {
                CustomIconImage(path = catInfo.iconImage, modifier = Modifier.fillMaxSize())
            } else {
                Icon(
                    imageVector = catInfo.icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    }
    // 底部渐变遮罩：顶部轻压、越往下越深，保证白字压亮图也读得清
    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color.Black.copy(alpha = 0.12f),
                    0.30f to Color.Transparent,
                    0.68f to Color.Black.copy(alpha = 0.55f),
                    1f to Color.Black.copy(alpha = 0.86f)
                )
            )
        )
    )
}

@Composable
private fun ImmersiveBottomInfo(
    asset: Asset,
    context: Context,
    daysOwned: Int,
    presetOverrides: Map<String, String>?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().padding(10.dp)) {
        Text(
            text = asset.name,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = TypeScale.metricValue),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = assetMetaLine(asset, context, presetOverrides),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            AssetNowValueRow(
                asset = asset,
                context = context,
                numberStyle = MaterialTheme.typography.titleMedium,
                labelColor = Color.White.copy(alpha = 0.75f),
                numberColor = Color.White
            )
            AssetDailyCostText(
                asset = asset,
                daysOwned = daysOwned,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFFB067)
            )
        }
    }
}

/** 卡片金额文案：缺值（0）写占位符 —，避免把「没填」显示成「值 0 元」。 */
private fun assetCardAmountText(context: Context, cents: Long): String =
    if (cents > 0) CurrencyUtils.formatCurrency(context, cents.toMoney()) else "—"

/** 折旧额 = 购入价 − 现值；任一方缺失（0）时按无数据占位，与详情页成本卡同口径。 */
private fun assetDepreciationCents(asset: Asset): Long =
    if (asset.purchasePrice > 0 && asset.currentValue > 0) {
        (asset.purchasePrice - asset.currentValue).coerceAtLeast(0L)
    } else {
        0L
    }

/** 卡片副标题：分类 · 型号（与详情页头部同口径，型号为空时只留分类）。 */
private fun assetMetaLine(asset: Asset, context: Context, overrides: Map<String, String>?): String =
    buildList {
        add(getCategoryDisplayName(asset.category, context, overrides))
        if (asset.model.isNotEmpty()) add(asset.model)
    }.joinToString(" · ")

/** 网格/列表紧凑日均成本：日均 ¥x/天；按次计费保留单次口径。 */
@Composable
private fun assetCompactCostText(costMode: String, purchasePrice: Long, useCount: Int, daysOwned: Int): String =
    when (costMode) {
        "PER_USE" -> if (useCount > 0) {
            stringResource(
                R.string.asset_cost_per_use_short,
                String.format(Locale.getDefault(), "%.1f", purchasePrice / 100.0 / useCount)
            )
        } else {
            stringResource(R.string.asset_cost_per_use_none)
        }
        else -> stringResource(
            R.string.asset_cost_daily_short,
            String.format(Locale.getDefault(), "%.1f", purchasePrice / 100.0 / daysOwned)
        )
    }
