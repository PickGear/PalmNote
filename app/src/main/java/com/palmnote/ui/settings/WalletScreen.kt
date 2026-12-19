package com.palmnote.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.R
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.WalletDistribution
import com.palmnote.domain.util.WalletGroups
import com.palmnote.ui.components.*
import com.palmnote.ui.theme.*
import java.io.File

/** 以 TypeScale 字号为基准按倍数换行高（如 1.35 倍）。 */
private fun TextUnit.leading(factor: Float): TextUnit = (value * factor).sp
/** 钱包堆叠卡片的宽高参数，与 WalletAppleCard 保持一致。 */
private const val WALLET_CARD_WIDTH_RATIO = 0.74f
private const val WALLET_CARD_MIN_WIDTH_DP = 200
private const val WALLET_CARD_MAX_WIDTH_DP = 300
private const val WALLET_CARD_ASPECT_RATIO = 1.586f
/** 我的账户视图模式：堆叠卡片 / 平铺小卡 / 分组列表。 */
private enum class WalletViewMode { STACK, GRID, LIST }

private data class WalletOverview(
    val wallets: List<Wallet>,
    val groups: List<WalletGroups.Group>,
    val totalBalance: Long?,
    val creditCardDebt: Long?,
    val baseCurrency: String,
    val distribution: List<WalletDistribution.Slice>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    onNavigateBack: () -> Unit = {},
    onNavigateToAddWallet: () -> Unit = {},
    /** 点任一账户卡 → 进账户详情全屏页（原先的点按弹层已由 [WalletDetailScreen] 取代）。 */
    onNavigateToWalletDetail: (Long) -> Unit = {},
    viewModel: WalletViewModel = hiltViewModel()
) {
    val wallets by viewModel.wallets.collectAsStateWithLifecycle()
    val totalBalance by viewModel.totalBalance.collectAsStateWithLifecycle()
    val baseCurrency by viewModel.baseCurrency.collectAsStateWithLifecycle()
    val creditCardDebt by viewModel.creditCardDebt.collectAsStateWithLifecycle()
    val distribution by viewModel.walletDistribution.collectAsStateWithLifecycle()
    val overview = WalletOverview(
        wallets = wallets,
        groups = remember(wallets) { WalletGroups.derive(wallets) },
        totalBalance = totalBalance,
        creditCardDebt = creditCardDebt,
        baseCurrency = baseCurrency,
        distribution = distribution
    )
    var viewMode by rememberSaveable { mutableStateOf(WalletViewMode.STACK) }
    var pendingAnchorKey by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(viewMode) {
        val anchor = pendingAnchorKey ?: return@LaunchedEffect
        pendingAnchorKey = null
        val target = walletAnchorIndex(anchor, overview.groups)
        if (target != null) {
            withFrameNanos { }
            listState.scrollToItem(target)
        }
    }

    WalletOverviewBody(
        overview = overview,
        listState = listState,
        viewMode = viewMode,
        onNavigateBack = onNavigateBack,
        onAddWallet = onNavigateToAddWallet,
        onViewModeChange = { newMode ->
            if (newMode != viewMode) {
                pendingAnchorKey = visibleWalletAnchor(listState)
                viewMode = newMode
            }
        },
        onOpenDetail = { onNavigateToWalletDetail(it.id) }
    )
}

private fun walletAnchorIndex(anchor: String, groups: List<WalletGroups.Group>): Int? = when {
    anchor == "hero" -> 0
    anchor == "page_header" -> 1
    anchor.startsWith("group_") -> groups.indexOfFirst { "group_${it.name}" == anchor }.takeIf { it >= 0 }?.plus(2)
    else -> null
}

private fun visibleWalletAnchor(listState: LazyListState): String {
    val visibleKeys = listState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? String }
    return visibleKeys.firstOrNull { it == "page_header" || it.startsWith("group_") } ?: "hero"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletOverviewBody(
    overview: WalletOverview,
    listState: LazyListState,
    viewMode: WalletViewMode,
    onNavigateBack: () -> Unit,
    onAddWallet: () -> Unit,
    onViewModeChange: (WalletViewMode) -> Unit,
    onOpenDetail: (Wallet) -> Unit
) {
    Scaffold(
        topBar = {
            CompactTopAppBar(
                title = stringResource(R.string.settings_wallet_manage),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    WalletAddPillAction(onClick = onAddWallet, modifier = Modifier.padding(end = 12.dp))
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            if (overview.wallets.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Outlined.AccountBalanceWallet,
                        title = stringResource(R.string.wallet_empty),
                        subtitle = stringResource(R.string.wallet_empty_hint)
                    )
                }
            } else {
                WalletOverviewList(overview, listState, viewMode, onViewModeChange, onOpenDetail)
            }
        }
    }
}

@Composable
private fun WalletOverviewList(
    overview: WalletOverview,
    listState: LazyListState,
    viewMode: WalletViewMode,
    onViewModeChange: (WalletViewMode) -> Unit,
    onOpenDetail: (Wallet) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
    ) {
        item(key = "hero") {
            WalletHeroCard(
                totalBalance = overview.totalBalance,
                creditCardDebt = overview.creditCardDebt,
                walletCount = overview.wallets.size,
                baseCurrency = overview.baseCurrency,
                distribution = overview.distribution
            )
        }
        item(key = "page_header") {
            WalletPageHeader(
                group = overview.groups.firstOrNull(),
                viewMode = viewMode,
                onViewChange = onViewModeChange
            )
        }
        overview.groups.forEachIndexed { groupIndex, group ->
            item(key = "group_${group.name}") {
                WalletGroupSection(
                    group = group,
                    showHeader = groupIndex != 0,
                    topPadding = 10.dp,
                    viewMode = viewMode,
                    onOpenDetail = onOpenDetail
                )
            }
        }
    }
}

@Composable
private fun WalletPageHeader(
    group: WalletGroups.Group?,
    viewMode: WalletViewMode,
    onViewChange: (WalletViewMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (group != null) {
            WalletGroupHeading(
                name = group.name,
                count = group.wallets.size,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        WalletViewToggle(viewMode = viewMode, onViewChange = onViewChange)
    }
}

@Composable
private fun WalletGroupSection(
    group: WalletGroups.Group,
    showHeader: Boolean,
    topPadding: Dp,
    viewMode: WalletViewMode,
    onOpenDetail: (Wallet) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (showHeader) {
            WalletGroupHeading(
                name = group.name,
                count = group.wallets.size,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = topPadding)
            )
        }
        AnimatedContent(
            targetState = viewMode,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            transitionSpec = {
                (
                    fadeIn(tween(200)) +
                        scaleIn(initialScale = 0.98f, animationSpec = tween(200))
                    ).togetherWith(fadeOut(tween(120)))
                    .using(SizeTransform(clip = false))
            },
            label = "wallet_view_content"
        ) { mode ->
            WalletGroupContent(mode = mode, wallets = group.wallets, onOpenDetail = onOpenDetail)
        }
    }
}

@Composable
private fun WalletGroupContent(
    mode: WalletViewMode,
    wallets: List<Wallet>,
    onOpenDetail: (Wallet) -> Unit
) {
    when (mode) {
        WalletViewMode.GRID -> WalletGridSection(wallets, onOpenDetail)
        WalletViewMode.LIST -> WalletGroupListCard(
            wallets = wallets,
            onClick = onOpenDetail,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        )
        WalletViewMode.STACK -> WalletAppleCardPager(
            wallets = wallets,
            selectedId = wallets.firstOrNull { it.isDefault }?.id,
            onPageChanged = {},
            onCardClick = onOpenDetail,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun WalletGridSection(
    wallets: List<Wallet>,
    onOpenDetail: (Wallet) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        wallets.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { wallet ->
                    WalletMiniCard(
                        wallet = wallet,
                        onClick = { onOpenDetail(wallet) },
                        modifier = Modifier
                            .weight(1f)
                            .height(106.dp)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WalletAddPillAction(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.height(32.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.wallet_add),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WalletHeroCard(
    totalBalance: Long?,
    creditCardDebt: Long?,
    walletCount: Int,
    baseCurrency: String,
    distribution: List<WalletDistribution.Slice>,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val visibleSlices = distribution.filter { it.amountBaseMinor > 0L && it.percent > 0 }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val walletCardWidth = (maxWidth * WALLET_CARD_WIDTH_RATIO)
            .coerceIn(WALLET_CARD_MIN_WIDTH_DP.dp, WALLET_CARD_MAX_WIDTH_DP.dp)
        val heroHeight = walletCardWidth / WALLET_CARD_ASPECT_RATIO
        val shape = RoundedCornerShape(20.dp)
        val gradientColors = if (isDark) {
            listOf(Color(0xFF3B3229), Color(0xFF2D2520), Color(0xFF241E19))
        } else {
            listOf(Color(0xFFFFFEFA), Color(0xFFF9F2E6), Color(0xFFF3E8D7))
        }
        val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE9DFD0)
        val shadowTint = if (isDark) Color.Black else Color(0xFF8A6B4A)
        val amountColor = if (isDark) Color(0xFFFBF7F0) else Color(0xFF252421)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(heroHeight)
                .shadow(
                    elevation = 8.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = shadowTint.copy(alpha = if (isDark) 0.24f else 0.08f),
                    spotColor = shadowTint.copy(alpha = if (isDark) 0.36f else 0.14f)
                )
                .clip(shape)
                .background(Brush.linearGradient(gradientColors))
                .border(1.dp, borderColor, shape)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                WalletHeroHeader(walletCount = walletCount, isDark = isDark)
                Spacer(Modifier.height(10.dp))
                WalletHeroAmount(totalBalance, baseCurrency, amountColor)
                Spacer(Modifier.height(4.dp))
                WalletHeroDebt(creditCardDebt, baseCurrency, isDark)
                if (visibleSlices.isNotEmpty()) {
                    Spacer(Modifier.weight(1f))
                    WalletHeroBottomBlock(visibleSlices, isDark)
                }
            }
        }
    }
}

@Composable
private fun WalletHeroAmount(totalBalance: Long?, baseCurrency: String, color: Color) {
    val context = LocalContext.current
    Text(
        text = CurrencyUtils.formatCurrency(context, totalBalance ?: 0L, baseCurrency),
        style = MaterialTheme.typography.headlineMedium.copy(
            fontSize = TypeScale.displayL,
            lineHeight = TypeScale.displayL.leading(1.15f)
        ),
        fontWeight = FontWeight.ExtraBold,
        color = color,
        letterSpacing = 0.sp
    )
}

@Composable
private fun WalletHeroBottomBlock(slices: List<WalletDistribution.Slice>, isDark: Boolean) {
    Column {
        WalletHeroDistributionBar(slices, isDark)
        Spacer(Modifier.height(8.dp))
        WalletHeroLegend(slices, isDark)
    }
}

@Composable
private fun WalletHeroHeader(walletCount: Int, isDark: Boolean) {
    val labelColor = if (isDark) {
        Color(0xFFF3ECE1).copy(alpha = 0.78f)
    } else {
        Color(0xFF5F5A53)
    }
    val pillShape = RoundedCornerShape(50)
    val pillBackground = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFFEAE5DC)
    val pillBorder = if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFFD9D2C6)
    val pillText = if (isDark) Color(0xFFF6EFE5).copy(alpha = 0.92f) else Color(0xFF45413C)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.wallet_total_assets),
            style = MaterialTheme.typography.bodyMedium,
            color = labelColor,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .clip(pillShape)
                .background(pillBackground)
                .border(1.dp, pillBorder, pillShape)
                .padding(horizontal = 12.dp, vertical = 1.dp)
        ) {
            Text(
                text = stringResource(R.string.wallet_group_count, walletCount),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = pillText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WalletHeroDebt(creditCardDebt: Long?, baseCurrency: String, isDark: Boolean) {
    val context = LocalContext.current
    val labelColor = if (isDark) {
        Color(0xFFF3ECE1).copy(alpha = 0.72f)
    } else {
        Color(0xFF6D675F)
    }
    val valueColor = if (isDark) {
        Color(0xFFF3ECE1).copy(alpha = 0.88f)
    } else {
        Color(0xFF4D4943)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.wallet_credit_debt_label),
            style = MaterialTheme.typography.bodyMedium,
            color = labelColor
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = CurrencyUtils.formatCurrency(context, creditCardDebt ?: 0L, baseCurrency),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = valueColor
        )
    }
}

@Composable
private fun WalletHeroDistributionBar(slices: List<WalletDistribution.Slice>, isDark: Boolean) {
    val trackColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFFE8DFD0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        slices.forEach { slice ->
            Box(
                modifier = Modifier
                    .weight(slice.percent.toFloat())
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(distributionColor(slice.segment, isDark))
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletHeroLegend(slices: List<WalletDistribution.Slice>, isDark: Boolean) {
    val textColor = if (isDark) {
        Color(0xFFF3ECE1).copy(alpha = 0.82f)
    } else {
        Color(0xFF555049)
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        slices.forEach { slice ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(distributionColor(slice.segment, isDark))
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = stringResource(distributionLabelRes(slice.segment)) + " ${slice.percent}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}

private fun distributionColor(segment: WalletDistribution.Segment, isDark: Boolean): Color = when (segment) {
    WalletDistribution.Segment.BANK -> if (isDark) Color(0xFF6EE7B7) else Color(0xFF49C08A)
    WalletDistribution.Segment.E_WALLET -> if (isDark) Color(0xFF7DD3FC) else Color(0xFF56B6E8)
    WalletDistribution.Segment.INVESTMENT -> if (isDark) Color(0xFFF9A8D4) else Color(0xFFE58DB5)
    WalletDistribution.Segment.CASH -> if (isDark) Color(0xFFFCD34D) else Color(0xFFF2B84A)
    WalletDistribution.Segment.OTHER -> if (isDark) Color(0xFFCBD5E1) else Color(0xFFB8ADA0)
}

@StringRes
private fun distributionLabelRes(segment: WalletDistribution.Segment): Int = when (segment) {
    WalletDistribution.Segment.BANK -> R.string.wallet_bank
    WalletDistribution.Segment.E_WALLET -> R.string.wallet_type_e_wallet
    WalletDistribution.Segment.INVESTMENT -> R.string.wallet_distribution_investment
    WalletDistribution.Segment.CASH -> R.string.wallet_type_cash
    WalletDistribution.Segment.OTHER -> R.string.wallet_type_other
}

@Composable
private fun WalletViewToggle(viewMode: WalletViewMode, onViewChange: (WalletViewMode) -> Unit) {
    val pillShape = RoundedCornerShape(50)
    val tabs = listOf(
        WalletViewMode.STACK to R.string.wallet_view_stack,
        WalletViewMode.GRID to R.string.wallet_view_grid,
        WalletViewMode.LIST to R.string.wallet_view_list
    )
    val textStyle = MaterialTheme.typography.labelMedium.copy(fontSize = TypeScale.note, letterSpacing = 0.sp)
    val textMeasurer = rememberTextMeasurer()
    val maxTextWidthPx = tabs.maxOf { (_, labelRes) ->
        textMeasurer.measure(
            text = stringResource(labelRes),
            style = textStyle.copy(fontWeight = FontWeight.Bold)
        ).size.width
    }
    val tabWidth = with(LocalDensity.current) { maxTextWidthPx.toDp() } + 26.dp
    val selectedIndex = tabs.indexOfFirst { it.first == viewMode }.coerceAtLeast(0)
    val pillOffset by animateDpAsState(
        targetValue = (tabWidth + 2.dp) * selectedIndex,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "wallet_toggle_pill"
    )
    Box(
        modifier = Modifier
            .clip(pillShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .size(width = tabWidth, height = 28.dp)
                .shadow(1.dp, pillShape, clip = false)
                .background(MaterialTheme.colorScheme.surface, pillShape)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            tabs.forEach { (mode, labelRes) ->
                WalletToggleTab(
                    labelRes = labelRes,
                    selected = viewMode == mode,
                    tabWidth = tabWidth,
                    textStyle = textStyle,
                    onSelect = { onViewChange(mode) }
                )
            }
        }
    }
}

@Composable
private fun WalletToggleTab(
    labelRes: Int,
    selected: Boolean,
    tabWidth: Dp,
    textStyle: TextStyle,
    onSelect: () -> Unit
) {
    val pillShape = RoundedCornerShape(50)
    val contentColor = MaterialTheme.colorScheme.onSurface
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "wallet_toggle_press"
    )
    Box(
        modifier = Modifier
            .size(width = tabWidth, height = 28.dp)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clip(pillShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onSelect),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(labelRes),
            style = textStyle,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = contentColor,
            maxLines = 1
        )
    }
}
@Composable
private fun WalletGroupHeading(name: String, count: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val pillShape = RoundedCornerShape(50)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = WalletGroupLabels.label(context, name),
            style = MaterialTheme.typography.titleSmall.copy(lineHeight = TypeScale.titleS.leading(1.3f)),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(pillShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, pillShape)
                .padding(horizontal = 9.dp, vertical = 2.dp)
        ) {
            Text(
                text = stringResource(R.string.wallet_group_count, count),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.note),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/** 列表视图：分组内所有账户收进一张白卡，行间细分隔线；头像沿用账户彩底渐变 + 白图标块（品牌图 / AppIcon）。 */
@Composable
private fun WalletGroupListCard(
    wallets: List<Wallet>,
    onClick: (Wallet) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 12.dp, vertical = 2.dp)
    ) {
        wallets.forEachIndexed { index, wallet ->
            if (index > 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            WalletListRow(wallet = wallet, onClick = { onClick(wallet) })
        }
    }
}

@Composable
private fun WalletListRow(wallet: Wallet, onClick: () -> Unit) {
    val context = LocalContext.current
    val contentAlpha = if (wallet.isEnabled) 1f else 0.45f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(contentAlpha)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 2.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WalletListBadge(wallet)
        Spacer(Modifier.width(10.dp))
        WalletListTexts(wallet, context, Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        WalletListBalance(wallet, context)
    }
}

@Composable
private fun WalletListBadge(wallet: Wallet) {
    val shape = RoundedCornerShape(12.dp)
    val customFile = wallet.iconImage.takeIf { it.isNotBlank() }?.let(::File)
    if (customFile != null && customFile.exists()) {
        // 自定义图标：整块圆角显示裁切后的图片，不再套外框
        AsyncImage(
            model = customFile,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(40.dp)
                .clip(shape)
        )
        return
    }
    val brandRes = walletBrandIconResFor(wallet.icon, wallet.name)
    // 现金品牌图自带暖金色块，外底也取金色，避免旧数据卡片色发灰压暗
    val accent = if (brandRes == R.drawable.brand_cash) {
        Color(0xFFE0A93B)
    } else {
        wallet.color.toComposeColor()
    }
    val softTint = lerp(MaterialTheme.colorScheme.surface, accent, 0.16f)
    // 单层软底容器：品牌图原色直接放大展示，通用图标按独立图标色着色
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(softTint),
        contentAlignment = Alignment.Center
    ) {
        if (brandRes != null) {
            Image(
                painter = painterResource(brandRes),
                contentDescription = null,
                modifier = Modifier.size(26.dp)
            )
        } else {
            Icon(
                imageVector = wallet.icon.imageVector,
                contentDescription = null,
                tint = wallet.resolvedIconColorHex().toComposeColor(),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun WalletListTexts(wallet: Wallet, context: android.content.Context, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = getLocalizedWalletDisplayName(wallet, context),
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = TypeScale.bodyRead,
                lineHeight = TypeScale.bodyRead.leading(1.35f)
            ),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = walletCardTypeLine(wallet),
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = TypeScale.note,
                lineHeight = TypeScale.note.leading(1.35f)
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WalletListBalance(wallet: Wallet, context: android.content.Context) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = walletBalanceLabel(wallet),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = TypeScale.labelS,
                lineHeight = TypeScale.labelS.leading(1.35f)
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = CurrencyUtils.formatCurrency(context, wallet.currentBalance, wallet.currency),
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = TypeScale.titleS,
                lineHeight = TypeScale.titleS.leading(1.3f)
            ),
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
