// 「网格视图 | 列表视图」吸顶用的是 LazyColumn 的 stickyHeader（仍是 Experimental）。放在文件级
// 而不加到函数注解上，理由同 BudgetScreen：detekt 基线的 ID 里含注解文本，改注解会让整条
// LongMethod 失配、被当成新问题报出来。
@file:OptIn(ExperimentalFoundationApi::class)

package com.palmnote.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.R
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.entity.Asset
import com.palmnote.domain.model.AssetStatus
import com.palmnote.ui.asset.AdaptiveGridAssetCard
import com.palmnote.ui.asset.EnhancedAssetCard
import com.palmnote.ui.asset.GridAssetCard
import com.palmnote.ui.asset.ImmersiveGridAssetCard
import com.palmnote.ui.asset.LargeGridAssetCard
import com.palmnote.ui.asset.LargeListAssetCard
import com.palmnote.ui.components.CompactTopAppBar
import com.palmnote.ui.life.PillToggle
import com.palmnote.ui.theme.TypeScale

// 样式预览固定用两件假物品，不读真实数据；金额/日期只是为了让排版有内容可看。
private val stylePreviewBoughtAt = System.currentTimeMillis() - 180L * 24L * 60L * 60L * 1000L
private val stylePreviewAssets = listOf(
    Asset(
        id = 1L,
        name = "智能手机",
        category = "DIGITAL",
        model = "Pro",
        purchasePrice = 499900,
        acquisitionDate = stylePreviewBoughtAt,
        status = AssetStatus.HELD,
        condition = "GOOD",
        useCount = 42,
        currentValue = 320000
    ),
    Asset(
        id = 2L,
        name = "胶囊咖啡机",
        category = "APPLIANCE",
        model = "Mini",
        purchasePrice = 89900,
        acquisitionDate = stylePreviewBoughtAt - 90L * 24L * 60L * 60L * 1000L,
        status = AssetStatus.HELD,
        condition = "GOOD",
        useCount = 18,
        currentValue = 62000
    )
)

/** 「网格视图 | 列表视图」两个分段的序号；只在本页用，不落盘。 */
private const val ASSET_TAB_GRID = 0
private const val ASSET_TAB_LIST = 1

/**
 * 物品卡片样式选择页：网格五档 / 列表两档都用真实卡片组件展示，点选即切换。
 *
 * 两套样式各管一种视图，所以按视图分成两组。两组不再上下堆成一条七块的长列表，而是用顶部
 * 「网格视图 | 列表视图」分段切换 —— 一次只看当前视图的档位（5 或 2），页面长度减半；
 * 分段吸顶，滚到长列表底部也能直接换视图。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetCardStyleScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // -1 = 还没手动切过，跟着物品页当前的视图走：进来的人多半想调自己正在看的那个。
    // 偏好是异步到达的，不能拿它当 rememberSaveable 的初值（会永远停在首帧的默认值）。
    var pickedTab by rememberSaveable { mutableIntStateOf(-1) }
    val tab = when {
        pickedTab >= 0 -> pickedTab
        state.assetViewModeIsGrid -> ASSET_TAB_GRID
        else -> ASSET_TAB_LIST
    }

    Scaffold(
        topBar = {
            CompactTopAppBar(
                title = stringResource(R.string.settings_asset_card_style),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.settings_navigate_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        AssetCardStyleChoices(
            tab = tab,
            onTabChange = { pickedTab = it },
            gridStyle = state.assetGridCardStyle,
            listStyle = state.assetListCardStyle,
            onGridSelect = viewModel::setAssetGridCardStyle,
            onListSelect = viewModel::setAssetListCardStyle,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

/** 顶部视图切换 + 当前视图的那组样式块。 */
@Composable
private fun AssetCardStyleChoices(
    tab: Int,
    onTabChange: (Int) -> Unit,
    gridStyle: String,
    listStyle: String,
    onGridSelect: (String) -> Unit,
    onListSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    // 换视图时回到顶部：两组的块高差很多，留着原滚动位置会停在半截卡片上
    LaunchedEffect(tab) { listState.scrollToItem(0) }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        // 顶部不留 contentPadding：吸顶头一钉住，卡片就会从它上面那截空白里穿过去。
        // 顶部留白改由说明文字自己的 padding 出，吸顶头则自带底色把内容盖死。
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                stringResource(R.string.settings_asset_card_style_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
        stickyHeader { ViewModeSwitch(tab, onTabChange) }
        if (tab == ASSET_TAB_GRID) {
            GridStyleBlocks(gridStyle, onGridSelect)
        } else {
            ListStyleBlocks(listStyle, onListSelect)
        }
    }
}

/**
 * 「网格视图 | 列表视图」分段切换。用全仓统一的 [PillToggle]（账单「周 | 月」、月度回顾同款），
 * 不另造一个分段控件。
 *
 * 吸顶必须自带底色，否则滚动时下面的卡片会从胶囊周围穿过去。
 */
@Composable
private fun ViewModeSwitch(tab: Int, onTabChange: (Int) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 6.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        PillToggle(
            options = listOf(
                stringResource(R.string.asset_grid_view),
                stringResource(R.string.asset_list_view)
            ),
            selectedIndex = tab,
            onSelect = onTabChange,
            // 整页级开关：比月历头部那档（22dp）高一档，触控目标更大
            optionHeight = 34.dp,
            optionHorizontalPadding = 22.dp,
            labelFontSize = TypeScale.labelL
        )
    }
}

private fun LazyListScope.GridStyleBlocks(gridStyle: String, onSelect: (String) -> Unit) {
    item {
        AssetStyleBlock(
            title = stringResource(R.string.asset_grid_style_small_panel),
            description = stringResource(R.string.asset_grid_style_small_panel_desc),
            selected = gridStyle == PreferencesManager.ASSET_GRID_STYLE_SMALL,
            onSelect = { onSelect(PreferencesManager.ASSET_GRID_STYLE_SMALL) }
        ) { GridStylePreview(showValuePanel = true) }
    }
    item {
        AssetStyleBlock(
            title = stringResource(R.string.asset_grid_style_small_line),
            description = stringResource(R.string.asset_grid_style_small_line_desc),
            selected = gridStyle == PreferencesManager.ASSET_GRID_STYLE_SMALL_LINE,
            onSelect = { onSelect(PreferencesManager.ASSET_GRID_STYLE_SMALL_LINE) }
        ) { GridStylePreview(showValuePanel = false) }
    }
    item {
        AssetStyleBlock(
            title = stringResource(R.string.asset_grid_style_large),
            description = stringResource(R.string.asset_grid_style_large_desc),
            selected = gridStyle == PreferencesManager.ASSET_GRID_STYLE_LARGE,
            onSelect = { onSelect(PreferencesManager.ASSET_GRID_STYLE_LARGE) }
        ) { LargeGridStylePreview(immersive = false) }
    }
    item {
        AssetStyleBlock(
            title = stringResource(R.string.asset_grid_style_large_adaptive),
            description = stringResource(R.string.asset_grid_style_large_adaptive_desc),
            selected = gridStyle == PreferencesManager.ASSET_GRID_STYLE_LARGE_ADAPTIVE,
            onSelect = { onSelect(PreferencesManager.ASSET_GRID_STYLE_LARGE_ADAPTIVE) }
        ) { AdaptiveGridStylePreview() }
    }
    item {
        AssetStyleBlock(
            title = stringResource(R.string.asset_grid_style_large_immersive),
            description = stringResource(R.string.asset_grid_style_large_immersive_desc),
            selected = gridStyle == PreferencesManager.ASSET_GRID_STYLE_LARGE_IMMERSIVE,
            onSelect = { onSelect(PreferencesManager.ASSET_GRID_STYLE_LARGE_IMMERSIVE) }
        ) { LargeGridStylePreview(immersive = true) }
    }
}

private fun LazyListScope.ListStyleBlocks(listStyle: String, onSelect: (String) -> Unit) {
    item {
        AssetStyleBlock(
            title = stringResource(R.string.asset_list_style_small),
            description = stringResource(R.string.asset_list_style_small_desc),
            selected = listStyle == PreferencesManager.ASSET_LIST_STYLE_SMALL,
            onSelect = { onSelect(PreferencesManager.ASSET_LIST_STYLE_SMALL) }
        ) { ListStylePreview(large = false) }
    }
    item {
        AssetStyleBlock(
            title = stringResource(R.string.asset_list_style_large),
            description = stringResource(R.string.asset_list_style_large_desc),
            selected = listStyle == PreferencesManager.ASSET_LIST_STYLE_LARGE,
            onSelect = { onSelect(PreferencesManager.ASSET_LIST_STYLE_LARGE) }
        ) { ListStylePreview(large = true) }
    }
}

/** 小图两档：两张真实小卡并排，直接看出浅底面板 / 无面板的差别。 */
@Composable
private fun GridStylePreview(showValuePanel: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        stylePreviewAssets.forEach { asset ->
            GridAssetCard(
                modifier = Modifier.weight(1f),
                asset = asset,
                onClick = {},
                showValuePanel = showValuePanel
            )
        }
    }
}

/** 大图两档：标准大图与沉浸式各两张并排，保留真实封面比例。 */
@Composable
private fun LargeGridStylePreview(immersive: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        stylePreviewAssets.forEach { asset ->
            if (immersive) {
                ImmersiveGridAssetCard(modifier = Modifier.weight(1f), asset = asset, onClick = {})
            } else {
                LargeGridAssetCard(modifier = Modifier.weight(1f), asset = asset, onClick = {})
            }
        }
    }
}

/** 自适应大图：两张不同比例（竖图 / 横图）并排，直观看出封面高度随比例错落。 */
@Composable
private fun AdaptiveGridStylePreview() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AdaptiveGridAssetCard(
            modifier = Modifier.weight(1f),
            asset = stylePreviewAssets.first(),
            onClick = {},
            coverAspectRatioOverride = 0.72f
        )
        AdaptiveGridAssetCard(
            modifier = Modifier.weight(1f),
            asset = stylePreviewAssets.last(),
            onClick = {},
            coverAspectRatioOverride = 1.55f
        )
    }
}

/** 列表两档：整行真实卡片，宽度与物品页一致。 */
@Composable
private fun ListStylePreview(large: Boolean) {
    val asset = stylePreviewAssets.first()
    if (large) {
        LargeListAssetCard(modifier = Modifier.fillMaxWidth(), asset = asset, onClick = {})
    } else {
        EnhancedAssetCard(modifier = Modifier.fillMaxWidth(), asset = asset, onClick = {})
    }
}

/** 单个样式的展示块：真实卡片预览 + 选中描边/使用中徽标 + 标题说明。 */
@Composable
private fun AssetStyleBlock(
    title: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit,
    preview: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val borderWidth by animateDpAsState(if (selected) 2.dp else 1.dp, label = "assetCardStyleBorder")
    val borderColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        label = "assetCardStyleBorderColor"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(width = borderWidth, color = borderColor, shape = shape)
            .clickable(onClick = onSelect)
    ) {
        AssetStyleStage(selected, onSelect, preview)
        AssetStyleCaption(selected, title, description)
    }
}

/** 预览卡自身可点，盖一层透明点击层把点击收归到整个样式块。 */
@Composable
private fun AssetStyleStage(
    selected: Boolean,
    onSelect: () -> Unit,
    preview: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            preview()
            Box(modifier = Modifier.matchParentSize().clickable(onClick = onSelect))
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.settings_receipt_style_in_use),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun AssetStyleCaption(selected: Boolean, title: String, description: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
