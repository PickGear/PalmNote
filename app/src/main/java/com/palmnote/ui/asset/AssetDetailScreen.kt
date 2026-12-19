package com.palmnote.ui.asset

import android.app.Activity
import android.os.Build
import android.view.WindowInsetsController
import android.view.WindowManager
import com.palmnote.domain.model.DemoOrigin
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.palmnote.app.R
import com.palmnote.data.db.entity.Asset
import com.palmnote.data.db.entity.UsageRecord
import com.palmnote.data.db.entity.getInsuranceStatusText
import com.palmnote.data.db.entity.getNearestExpiryText
import com.palmnote.data.db.entity.nearestExpiryDate
import com.palmnote.domain.model.AssetStatus
import com.palmnote.domain.model.Money
import com.palmnote.domain.model.ShelfLifeUnit
import com.palmnote.domain.model.toMoney
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.components.*
import com.palmnote.ui.theme.*
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AssetDetailScreen(
    assetId: Long,
    onNavigateBack: () -> Unit = {},
    onNavigateToEdit: (Long) -> Unit = {},
    viewModel: AssetViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val showAwayDialog by viewModel.showAwayDialog.collectAsStateWithLifecycle()
    val showClearDialog by viewModel.showClearDialog.collectAsStateWithLifecycle()
    val showDeleteDialog by viewModel.showDeleteDialog.collectAsStateWithLifecycle()

    // 「清出」是操作而不是状态：原来的 StatusRemoved 灰既做按钮底又做 chip 字，读起来像禁用。
    // 深浅按实际卡面亮度判断，不用 isSystemInDarkTheme——应用深浅由设置项决定，系统深色但
    // 应用强制浅色时前者会误判（同 BudgetProgressBar 的既有教训）。
    val retiredAccent = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        StatusRetiredAccentDark
    } else {
        StatusRetiredAccent
    }

    LaunchedEffect(assetId) {
        viewModel.loadAssetDetail(assetId)
    }

    val asset = detailState.asset

    if (asset == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (detailState.isLoading) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.asset_not_found), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(onClick = { viewModel.loadAssetDetail(assetId) }) {
                        Text(stringResource(R.string.life_screen_retry))
                    }
                }
            }
        }
        return
    }

    val statusColor = getStatusColor(asset.status)
    val statusText = getStatusText(asset.status)

    val presetVer by viewModel.presetCategoryOverrides.collectAsStateWithLifecycle()
    val customItems by viewModel.customCategories.collectAsStateWithLifecycle()
    val catInfo = remember(asset.category, customItems) { getCategoryIcon(asset.category, customItems) }

    val imageList = remember(asset.images) { asset.images.toImageList() }
    // 首图可能是空的（用户删了封面但后面还留着图）：封面单独取，画廊去掉那个空占位
    val coverImage = remember(imageList) { imageList.coverImagePath() }
    val galleryImages = remember(imageList) { imageList.imagePaths() }
    val tags = remember(asset.tags) { parseTags(asset.tags) }
    var previewIndex by remember { mutableIntStateOf(-1) }
    val showPreview = previewIndex in galleryImages.indices
    var showAllRecords by remember { mutableStateOf(false) }

    DarkSystemBarsForPreview(showPreview)

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                CompactTopAppBar(
                    title = stringResource(R.string.asset_detail_page_title),
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    actions = {
                        // 示例物品只读：编辑入口不渲染（你自己加的不受影响）
                        if (asset.demoOrigin != DemoOrigin.SEED) IconButton(onClick = { onNavigateToEdit(assetId) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.edit))
                        }
                        if (asset.demoOrigin != DemoOrigin.SEED) IconButton(onClick = { viewModel.showDeleteDialog() }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                // 顶栏高度并进 contentPadding，而不是用 Modifier.padding(padding)：
                // 后者把整个列表视口压在顶栏下方，滚动时列表顶上永远留着一条空白带
                // （顶栏底 → 视口顶 → 16dp），看着就是用户说的「往上滑有一大块虚位」；
                // 并进来之后内容能滑到顶栏底下被遮住，边缘是连续滚动的。
                // 顶部只留 8dp：标题本身是 displaySmall（34sp），再加 16dp 会显得松散。
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    // 头部：116dp 正方形图 + 右侧名称 / 状态 / 日均成本。
                    //
                    // 原来「横幅图 + 名称行 + 三格指标」纵向叠三块要 218dp；横排后整卡 140dp，
                    // 一张卡就省出 78dp —— 这一屏后面能一屏排完全靠它。
                    // 图必须正方形：非 1:1 + ContentScale.Crop 会把大多数照片裁成中间一条，
                    // 看不出物品；方框裁切能留住主体（2026-12-15 用户按截图指出）。
                    // 白卡：淡色 tint 会把「单价」抬成主题色块，和下面三张白卡不成一组（用户 12-15 指出）
                    ModuleCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(116.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(
                                        if (coverImage == null) catInfo.color.copy(alpha = 0.12f) else Color.Transparent
                                    )
                                    .then(if (galleryImages.isNotEmpty()) Modifier.clickable { previewIndex = 0 } else Modifier),
                                contentAlignment = Alignment.Center
                            ) {
                                val firstImage = coverImage
                                if (firstImage != null) {
                                    AsyncImage(
                                        model = File(firstImage),
                                        contentDescription = asset.name,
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
                                if (galleryImages.size > 1) {
                                    // 方图里「1 / 3」读不清，只挂总张数；点图进全屏画廊左右翻
                                    Surface(
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                        shape = MaterialTheme.shapes.extraLarge,
                                        color = Color.Black.copy(alpha = 0.55f)
                                    ) {
                                        Text(
                                            text = "${galleryImages.size}",
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = asset.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    StatusChip(text = statusText, color = statusColor)
                                    if (asset.quantity > 1) {
                                        Surface(shape = MaterialTheme.shapes.small, color = AccentOrange.copy(alpha = 0.12f)) {
                                            Text(
                                                text = "×${asset.quantity}",
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = AccentOrange,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = buildList {
                                        add(getCategoryDisplayName(asset.category, context, presetVer))
                                        if (asset.model.isNotEmpty()) add(asset.model)
                                    }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                                    // 单价是这张卡的主数字：headlineSmall(24sp) 和左侧名称(22sp)只差 2sp，
                                    // 读起来像名称的附注（用户 12-15 反馈「0.43 怎么不是大数字」）。
                                    // 提到 28sp + 负字距，金额才真的压得住整张卡；行高钉 32sp 防止撑高右侧列。
                                    // 用 BasicText 而非 Text：material3 的 Text 没有 autoSize，长金额只能截断；
                                    // 「¥12,345.67」这类在右侧 176dp 里会挤出单位，靠 16→28sp 自适缩号兜住。
                                    BasicText(
                                        text = CurrencyUtils.formatCurrency(
                                            context,
                                            Money.fromYuan(
                                                if (asset.costMode == "PER_USE") detailState.costPerUse else detailState.costPerDay
                                            )
                                        ),
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            // 用品牌橙本体（AccentOrange #FF8C42），和日历选中日、状态「暂离」
                                            // 是同一个值。原本为了让白底对比度过 3:1 压成了 #E46E22
                                            // （AccentOrangeDeep，3.20:1），视觉上明显偏沉（用户 12-15 反馈
                                            // 「橙色怎么有点偏暗」）。28sp Bold 下 2.31:1 仍读得清，
                                            // 这里按「全 App 只有一支橙」优先，**别再自动加深**。
                                            color = AccentOrange,
                                            fontSize = TypeScale.displayM,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 32.sp,
                                            letterSpacing = (-0.5).sp
                                        ),
                                        maxLines = 1,
                                        autoSize = TextAutoSize.StepBased(
                                            minFontSize = 16.sp,
                                            maxFontSize = 28.sp,
                                            stepSize = 1.sp
                                        )
                                    )
                                    Text(
                                        text = stringResource(
                                            if (asset.costMode == "PER_USE") R.string.asset_unit_per_use else R.string.asset_unit_per_day
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                                    )
                                    Spacer(Modifier.weight(1f))
                                    // 质保 / 保质期里更紧迫的那个：放右下与大数字同行，不额外占行
                                    asset.nearestExpiryDate?.let { deadline ->
                                        StatusChip(text = asset.getNearestExpiryText(context), color = expiryAccentColor(deadline))
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.asset_cost_companion_hint, detailState.daysOwned),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                // 成本卡：一条时间线（购入 → 今天）+ 三格数字。
                // 原来的「价值信息」用 4 行 DetailRow 平铺，和头部大数字讲的是一件事，合成一卡才连贯；
                // 折旧额是算出来的（购入 − 现值），没有就不写「¥0.00」而是占位符，避免像真的折旧完了。
                item {
                    ModuleCard(tint = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        val buyPrice = asset.purchasePrice
                        val nowValue = asset.currentValue
                        val depreciated = if (buyPrice > 0 && nowValue > 0) buyPrice - nowValue else 0L
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            CostTimelineDot(IncomeGreen)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (buyPrice > 0) {
                                    stringResource(R.string.asset_cost_bought, CurrencyUtils.formatCurrency(context, buyPrice.toMoney()))
                                } else {
                                    getAcquisitionText(asset.acquisitionType)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.weight(1f))
                            asset.acquisitionDate?.let {
                                Text(
                                    text = DateUtils.formatDisplayYearDate(context, it),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        // 竖连接线：17dp，与圆点垂直居中对齐（点 8dp - 线 1dp / 2 ≈ 3.5dp 缩进）
                        Box(
                            Modifier
                                .padding(start = 3.5.dp)
                                .size(width = 1.dp, height = 17.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            CostTimelineDot(AccentOrange)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (nowValue > 0) {
                                    stringResource(R.string.asset_cost_today, CurrencyUtils.formatCurrency(context, nowValue.toMoney()))
                                } else {
                                    stringResource(R.string.asset_cell_now) + " —"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = stringResource(R.string.asset_cost_days, detailState.daysOwned),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // 金额为 0 时写占位符而不是「¥0.00」：赠送得来的物品没花过 0 元，
                            // 现值没填也不等于一文不值 —— 都是「没有这个数」，不是「这个数是零」。
                            //
                            // 三格按语义分三色：购入＝买入时的投入用收入绿（与时间线「购入」圆点同色）、
                            // 现值＝当前值用深蓝、已折旧＝损耗用品牌橙。三色扫一眼就分得出「投入 / 现值 / 损耗」。
                            // 购入沿用账单收入金额的 IncomeGreen，全 App 一支绿。
                            CostStatCell(
                                value = if (buyPrice > 0) CurrencyUtils.formatCurrency(context, buyPrice.toMoney()) else "—",
                                label = stringResource(R.string.asset_cell_bought),
                                modifier = Modifier.weight(1f),
                                accent = IncomeGreen
                            )
                            CostStatCell(
                                value = if (nowValue > 0) CurrencyUtils.formatCurrency(context, nowValue.toMoney()) else "—",
                                label = stringResource(R.string.asset_cell_now),
                                modifier = Modifier.weight(1f),
                                accent = ValuationBlue
                            )
                            CostStatCell(
                                value = if (depreciated > 0) CurrencyUtils.formatCurrency(context, depreciated.toMoney()) else "—",
                                label = stringResource(R.string.asset_cell_depreciated),
                                modifier = Modifier.weight(1f),
                                // 用品牌橙本体，和上方「今天」圆点、顶部大数字同一个值
                                accent = AccentOrange
                            )
                        }
                    }
                }
                // 属性：2 列「标签-值」网格。原来是 15 行 DetailRow（每行一行 label + 右侧值），
                // 独占半屏；网格同样信息只要 8 行。
                item {
                    ModuleCard(tint = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        // 只有「成色」有质量语义，给它一枚淡底 + 同色文字的胶囊；其余字段保持
                        // 纯文本 —— 12 格全上色会变成一墙彩色标签，反而更难扫读（用户要求「别太花」）。
                        // 四档按质量递减走 绿→蓝→橙→红，全新/良好不再共用一色（用户 12-15 反馈）。
                        val conditionLabel = stringResource(R.string.asset_condition)
                        val conditionBadge = when (asset.condition) {
                            "NEW" -> ConditionNew
                            "GOOD" -> ConditionGood
                            "FAIR" -> ConditionFair
                            "POOR" -> ConditionPoor
                            else -> null
                        }
                        val infoPairs = buildList {
                            add(stringResource(R.string.asset_category) to getCategoryDisplayName(asset.category, context, presetVer))
                            if (asset.subCategory.isNotEmpty()) add(stringResource(R.string.asset_subcategory) to asset.subCategory)
                            if (asset.brand.isNotEmpty()) add(stringResource(R.string.asset_brand) to asset.brand)
                            if (asset.model.isNotEmpty()) add(stringResource(R.string.asset_model_name) to asset.model)
                            if (asset.serialNumber.isNotEmpty()) add(stringResource(R.string.asset_serial_number) to asset.serialNumber)
                            add(
                                stringResource(R.string.asset_condition) to when (asset.condition) {
                                    "NEW" -> stringResource(R.string.asset_condition_new)
                                    "GOOD" -> stringResource(R.string.asset_condition_good)
                                    "FAIR" -> stringResource(R.string.asset_condition_fair)
                                    "POOR" -> stringResource(R.string.asset_condition_poor)
                                    else -> asset.condition
                                }
                            )
                            if (asset.quantity > 1) add(stringResource(R.string.asset_quantity_label) to "×${asset.quantity}")
                            if (tags.isNotEmpty()) add(stringResource(R.string.asset_tags_label) to tags.joinToString("、"))
                            if (asset.isFavorite) add(stringResource(R.string.asset_favorite) to stringResource(R.string.asset_yes))
                            add(stringResource(R.string.asset_acquisition_type) to getAcquisitionText(asset.acquisitionType))
                            asset.acquisitionDate?.let { acquiredAt ->
                                val dateLabel = if (asset.acquisitionType == "PURCHASE") {
                                    stringResource(R.string.asset_purchase_date)
                                } else {
                                    stringResource(R.string.asset_acquisition_date)
                                }
                                add(dateLabel to DateUtils.formatDisplayFullDate(context, acquiredAt))
                            }
                            if (asset.acquisitionType == "PURCHASE" && asset.purchaseChannel.isNotEmpty()) {
                                add(stringResource(R.string.asset_purchase_channel) to asset.purchaseChannel)
                            }
                            if (asset.location.isNotEmpty()) add(stringResource(R.string.asset_location) to asset.location)
                            if (asset.room.isNotEmpty()) add(stringResource(R.string.asset_room) to asset.room)
                            asset.linkedBillId?.let { add(stringResource(R.string.asset_linked_bill) to "#$it") }
                            asset.linkedMomentId?.let { add(stringResource(R.string.asset_linked_moment) to "#$it") }
                        }
                        // 行间 12dp：原来是 0 间距，label(12sp) 与 value(14sp) 紧贴成一块灰砖，
                        // 三行读起来没有分段（用户 12-15 反馈「文字太密」）。
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            infoPairs.chunked(2).forEach { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    AssetInfoCell(
                                        label = pair[0].first,
                                        value = pair[0].second,
                                        modifier = Modifier.weight(1f),
                                        badge = if (pair[0].first == conditionLabel) conditionBadge else null
                                    )
                                    if (pair.size > 1) {
                                        AssetInfoCell(
                                            label = pair[1].first,
                                            value = pair[1].second,
                                            modifier = Modifier.weight(1f),
                                            badge = if (pair[1].first == conditionLabel) conditionBadge else null
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        if (asset.description.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            Row(Modifier.fillMaxWidth()) {
                                Text(
                                    text = stringResource(R.string.asset_description),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = asset.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(2f)
                                )
                            }
                        }
                    }
                }


                // Warranty Info
                if (asset.warrantyExpireDate != null) {
                    val warrantyExpireDate = asset.warrantyExpireDate!!
                    item {
                        ModuleCard(
                            tint = if (asset.isWarrantyValid) goalTint() else anniversaryTint(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = if (asset.isWarrantyValid) Icons.Filled.VerifiedUser else Icons.Outlined.GppBad, contentDescription = null, tint = if (asset.isWarrantyValid) StatusActive else StatusLost, modifier = Modifier.size(24.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(text = stringResource(R.string.asset_warranty_info), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = stringResource(
                                                R.string.asset_warranty_expiry_format,
                                                DateUtils.formatDisplayYearDate(context, warrantyExpireDate)
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                val daysLeft = DateUtils.getDaysUntil(warrantyExpireDate)
                                if (daysLeft >= 0) {
                                    StatusChip(
                                        text = pluralStringResource(
                                            R.plurals.asset_warranty_remaining_days,
                                            daysLeft,
                                            daysLeft
                                        ),
                                        color = StatusActive
                                    )
                                } else {
                                    StatusChip(
                                        text = pluralStringResource(
                                            R.plurals.asset_warranty_expired_days,
                                            -daysLeft,
                                            -daysLeft
                                        ),
                                        color = StatusRetired
                                    )
                                }
                            }
                        }
                    }
                }
                // Shelf Life Info
                if (asset.shelfLifeExpireDate != null) {
                    item { ShelfLifeCard(asset) }
                }
                // Maintenance Info
                if (asset.maintenanceIntervalDays > 0 || asset.lastMaintenanceDate != null) {
                    item {
                        val isDue = asset.isMaintenanceDue
                        ModuleCard(tint = if (isDue) anniversaryTint() else goalTint(), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Build, contentDescription = null, tint = if (isDue) AccentOrange else MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(text = stringResource(R.string.asset_maintenance_info), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (asset.lastMaintenanceDate != null) {
                                            val lastMaintenanceDate = asset.lastMaintenanceDate!!
                                            Text(
                                                text = stringResource(
                                                    R.string.asset_last_maintenance_format,
                                                    DateUtils.formatDisplayYearDate(context, lastMaintenanceDate)
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (asset.maintenanceIntervalDays > 0) {
                                            Text(
                                                text = pluralStringResource(
                                                    R.plurals.asset_maintenance_cycle_format,
                                                    asset.maintenanceIntervalDays,
                                                    asset.maintenanceIntervalDays
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (isDue) {
                                    StatusChip(text = stringResource(R.string.asset_maintenance_needed), color = AccentOrange)
                                } else if (asset.nextMaintenanceDate != null) {
                                    val nextMaintenanceDate = asset.nextMaintenanceDate!!
                                    val daysUntil = DateUtils.getDaysUntil(nextMaintenanceDate)
                                    StatusChip(
                                        text = if (daysUntil >= 0) {
                                            pluralStringResource(
                                                R.plurals.asset_days_later_format,
                                                daysUntil,
                                                daysUntil
                                            )
                                        } else {
                                            stringResource(R.string.asset_maintenance_expired)
                                        },
                                        color = if (daysUntil < 7) AccentOrange else StatusActive
                                    )
                                }
                            }
                            if (isDue) {
                                Spacer(Modifier.height(8.dp))
                                var showMaintConfirm by remember { mutableStateOf(false) }
                                Button(onClick = { showMaintConfirm = true }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = ButtonDefaults.buttonColors(containerColor = AccentOrange)) {
                                    Icon(Icons.Filled.Check, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.asset_complete_maintenance), fontWeight = FontWeight.Bold)
                                }
                                if (showMaintConfirm) {
                                    AppDialog(
                                        onDismissRequest = { showMaintConfirm = false },
                                        title = { Text(stringResource(R.string.asset_maintenance_info), fontWeight = FontWeight.Bold) },
                                        text = { Text(stringResource(R.string.asset_maintenance_complete_confirm)) },
                                        confirmButton = {
                                            TextButton(onClick = {
                                                viewModel.completeMaintenance(assetId)
                                                showMaintConfirm = false
                                            }) { Text(stringResource(R.string.confirm)) }
                                        },
                                        dismissButton = { TextButton(onClick = { showMaintConfirm = false }) { Text(stringResource(R.string.cancel)) } }
                                    )
                                }
                            }
                        }
                    }
                }
                // Insurance Info
                if (asset.insuranceExpireDate != null || asset.insuranceCompany.isNotEmpty()) {
                    item {
                        ModuleCard(
                            tint = if (asset.isInsuranceValid) goalTint() else anniversaryTint(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = stringResource(R.string.asset_insurance_info), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            if (asset.insuranceCompany.isNotEmpty()) DetailRow(stringResource(R.string.asset_insurance_company), asset.insuranceCompany)
                            if (asset.insurancePolicyNo.isNotEmpty()) DetailRow(stringResource(R.string.asset_insurance_policy), asset.insurancePolicyNo)
                            if (asset.insuranceExpireDate != null) {
                                val insuranceExpireDate = asset.insuranceExpireDate!!
                                DetailRow(
                                    stringResource(R.string.asset_insurance_expiry),
                                    DateUtils.formatDisplayYearDate(context, insuranceExpireDate)
                                )
                            }
                            if (asset.getInsuranceStatusText(context).isNotEmpty()) DetailRow(stringResource(R.string.asset_status), asset.getInsuranceStatusText(context))
                        }
                    }
                }
                // Status Info (for non-held)
                if (asset.status != AssetStatus.HELD) {
                    item {
                        val statusBg = when (asset.status) {
                            AssetStatus.AWAY -> billTint()
                            AssetStatus.REMOVED -> anniversaryTint()
                            else -> MaterialTheme.colorScheme.surface
                        }

                        ModuleCard(tint = statusBg, modifier = Modifier.fillMaxWidth()) {
                            val statusTitle = when (asset.status) {
                                AssetStatus.AWAY -> stringResource(R.string.asset_away_info)
                                AssetStatus.REMOVED -> stringResource(R.string.asset_removed_info)
                                else -> stringResource(R.string.asset_status_info_label)
                            }
                            Text(text = statusTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            when (asset.status) {
                                AssetStatus.AWAY -> {
                                    tags.takeIf { it.isNotEmpty() }?.let { DetailRow(stringResource(R.string.asset_away_reason), it.joinToString("、")) }
                                    asset.retireDate?.let { DetailRow(stringResource(R.string.asset_away_date), DateUtils.formatDisplayFullDate(context, it)) }
                                    if (asset.retireReason.isNotEmpty()) DetailRow(stringResource(R.string.asset_description), asset.retireReason)
                                }
                                AssetStatus.REMOVED -> {
                                    tags.takeIf { it.isNotEmpty() }?.let { DetailRow(stringResource(R.string.asset_clear_reason), it.joinToString("、")) }
                                    asset.retireDate?.let { DetailRow(stringResource(R.string.asset_retire_date), DateUtils.formatDisplayFullDate(context, it)) }
                                    if (asset.retireReason.isNotEmpty()) DetailRow(stringResource(R.string.asset_retire_reason), asset.retireReason)
                                    asset.lostDate?.let { DetailRow(stringResource(R.string.asset_lost_date), DateUtils.formatDisplayFullDate(context, it)) }
                                    if (asset.lostReason.isNotEmpty()) {
                                        DetailRow(stringResource(R.string.asset_lost_reason), asset.lostReason)
                                    }
                                    asset.soldDate?.let { DetailRow(stringResource(R.string.asset_sold_date), DateUtils.formatDisplayFullDate(context, it)) }
                                    asset.soldPrice?.let { soldPrice ->
                                        DetailRow(
                                            stringResource(R.string.asset_sold_price_label),
                                            CurrencyUtils.formatCurrency(context, soldPrice.toMoney())
                                        )
                                    }
                                    asset.soldChannel?.let { DetailRow(stringResource(R.string.asset_sold_channel), it) }
                                    asset.soldToWhom?.takeIf { it.isNotEmpty() }?.let {
                                        DetailRow(stringResource(R.string.asset_sold_to), it)
                                    }
                                    if (asset.purchasePrice > 0 && asset.soldPrice != null) {
                                        val soldPrice = asset.soldPrice!!
                                        DetailRow(
                                            stringResource(R.string.asset_profit_loss),
                                            (if (soldPrice >= asset.purchasePrice) "+" else "") +
                                                CurrencyUtils.formatCurrency(
                                                    LocalContext.current,
                                                    (soldPrice - asset.purchasePrice).toMoney()
                                                )
                                        )
                                    }
                                }
                                else -> {}
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            var showReactConfirm by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { showReactConfirm = true }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.asset_reactivate))
                            }
                            if (showReactConfirm) {
                                AppDialog(
                                    onDismissRequest = { showReactConfirm = false },
                                    title = { Text(stringResource(R.string.asset_status_held), fontWeight = FontWeight.Bold) },
                                    text = { Text(stringResource(R.string.asset_restore_confirm)) },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            viewModel.reactivateAsset(assetId)
                                            showReactConfirm = false
                                        }) { Text(stringResource(R.string.confirm), color = MaterialTheme.colorScheme.primary) }
                                    },
                                    dismissButton = { TextButton(onClick = { showReactConfirm = false }) { Text(stringResource(R.string.cancel)) } }
                                )
                            }
                        }
                    }
                }

                // Usage Records：标题、按钮、记录、空态合进**同一张卡**，记录之间用分隔线。
                // 原来是「标题卡 + 每条记录各一张卡」，三条记录就是四张卡纵向堆叠，读起来像四条
                // 互不相关的条目（用户 12-15 反馈「做成一个整体」）。
                // 滑动删除保留：行在卡内左滑，编辑/删除垫在同一行右侧、由行的不透明背景遮住。
                item {
                    val density = LocalDensity.current
                    val actionWidthPx = with(density) { 140.dp.toPx() }
                    var editRecord by remember { mutableStateOf<UsageRecord?>(null) }
                    ModuleCard(tint = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(text = stringResource(R.string.asset_usage_records), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.asset_usage_count_format,
                                        asset.useCount,
                                        asset.useCount
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            // 对齐设计稿：淡橙底 + 深橙字的小胶囊，贴合文字不要大按钮。
                            // FilledTonalButton 默认 40dp 高 + 24dp 横向内边距，看着臃肿；
                            // 显式压到 30dp 高、12dp 内边距、labelMedium 字 + 14dp 图标。
                            // 深橙字用 AccentOrangeDeep（本体 #FF8C42 在淡橙底上对比不足）。
                            FilledTonalButton(
                                onClick = { viewModel.addUsageRecord(assetId) },
                                modifier = Modifier.height(30.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = AccentOrange.copy(alpha = 0.15f),
                                    contentColor = AccentOrangeDeep
                                )
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(stringResource(R.string.asset_record_usage), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (detailState.usageRecords.isEmpty()) {
                            // 分区级空态用一行紧凑提示：整页级 EmptyState（大图标+大留白）在详情页分区里过重。
                            // 标题下不再画横线（用户 12-15 反馈「最上面那条横线去掉」）。
                            Text(
                                text = stringResource(R.string.asset_no_usage_records) + " · " +
                                    stringResource(R.string.asset_click_to_record_usage),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 2.dp)
                            )
                        } else {
                            val visibleRecords = if (showAllRecords) detailState.usageRecords else detailState.usageRecords.take(3)
                            visibleRecords.forEachIndexed { index, record ->
                                // 标题下不画横线：第一条用 6dp 间距替代（行自身已有 vertical 10dp）；
                                // 只有记录与记录之间才画分隔线。原来第一条也画 12dp 横线，用户要求去掉。
                                if (index == 0) {
                                    Spacer(Modifier.height(6.dp))
                                } else {
                                    HorizontalDivider()
                                }
                                UsageRecordRow(
                                    record = record,
                                    actionsWidthPx = actionWidthPx,
                                    onEdit = { editRecord = it },
                                    onDelete = { viewModel.deleteUsageRecord(it) }
                                )
                            }
                            if (detailState.usageRecords.size > 3) {
                                // 展开 / 收起放卡内底部：原来是一条独立按钮浮在卡外，把整卡断开
                                TextButton(
                                    onClick = { showAllRecords = !showAllRecords },
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                ) {
                                    Text(
                                        if (showAllRecords) {
                                            stringResource(R.string.asset_collapse)
                                        } else {
                                            pluralStringResource(
                                                R.plurals.asset_expand_all_format,
                                                detailState.usageRecords.size,
                                                detailState.usageRecords.size
                                            )
                                        },
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                    UsageRecordEditDialog(editRecord, viewModel, { editRecord = null })
                }

                item {
                    ModuleCard(tint = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(R.string.asset_status_change), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusActionButton(
                                onClick = { viewModel.reactivateAsset(assetId) },
                                label = stringResource(R.string.asset_status_held),
                                icon = Icons.Outlined.CheckCircle,
                                color = StatusHeld,
                                enabled = asset.status != AssetStatus.HELD
                            )
                            StatusActionButton(
                                onClick = { viewModel.showAwayDialog() },
                                label = stringResource(R.string.asset_status_away),
                                icon = Icons.Outlined.Schedule,
                                color = AccentOrange,
                                enabled = asset.status == AssetStatus.HELD
                            )
                            StatusActionButton(
                                onClick = { viewModel.showClearDialog() },
                                label = stringResource(R.string.asset_status_removed_label),
                                icon = Icons.Outlined.Archive,
                                color = StatusRetiredSolid,
                                enabled = asset.status == AssetStatus.HELD
                            )
                        }
                    }
                }
                // 创建 / 更新：原本独占一张「其他信息」卡，但这两行几乎没人看，
                // 降级成页面最后一行小字；关联账单 / 关联时刻已并入上面的属性网格。
                // top 留白刻意放大：让这行落在首屏之外，滑到底才看见，不干扰上面的主内容。
                item {
                    val createdText = stringResource(R.string.asset_created_at) + " " +
                        DateUtils.formatDisplayYearDate(context, asset.createdAt)
                    val updatedText = stringResource(R.string.asset_updated_at) + " " +
                        DateUtils.formatDisplayYearDate(context, asset.updatedAt)
                    Text(
                        text = "$createdText · $updatedText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 32.dp)
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }

        AppImagePreview(
            showPreview = showPreview,
            imageList = galleryImages,
            previewIndex = previewIndex,
            onClose = { previewIndex = -1 },
            onSaveImage = { com.palmnote.ui.components.saveImageToGallery(context, galleryImages[it]) }
        )

        if (showAwayDialog) {
            var reason by remember { mutableStateOf("") }
            SurfaceAlertDialog(
                onDismissRequest = { viewModel.hideAwayDialog() },
                title = { Text(stringResource(R.string.asset_dialog_away_title)) },
                text = {
                    Column {
                        Text(stringResource(R.string.asset_dialog_away_confirm, asset.name))
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(stringResource(R.string.asset_dialog_away_reason_hint)) }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                    }
                },
                confirmButton = { TextButton(onClick = { viewModel.awayAsset(assetId, asset.tags, reason) }) { Text(stringResource(R.string.asset_dialog_away_action), color = StatusAway) } }
            )
        }
        if (showClearDialog) {
            var clearType by remember { mutableIntStateOf(0) } // 0=退役, 1=丢失, 2=售出
            var reason by remember { mutableStateOf("") }
            var selectedPreset by remember { mutableIntStateOf(-1) }
            var price by remember { mutableStateOf("") }
            var channel by remember { mutableStateOf("") }
            // 清出日期默认今天（UTC 零点，与 DatePickerField 口径一致）；也允许补录未来，
            // 例如约定了下周上门回收 / 交货，先标记状态并把日期填到那天。
            val todayUtc = remember {
                LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }
            var clearDate by remember { mutableLongStateOf(todayUtc) }
            val typeLabels = listOf(
                stringResource(R.string.asset_clear_type_retire),
                stringResource(R.string.asset_clear_type_lost),
                stringResource(R.string.asset_clear_type_sell)
            )
            val typeIcons = listOf(Icons.Outlined.Archive, Icons.AutoMirrored.Outlined.HelpOutline, Icons.Outlined.Sell)
            val typeColors = listOf(retiredAccent, StatusLost, AccentOrange)
            val retirePresets = listOf(stringResource(R.string.asset_preset_scrapped), stringResource(R.string.asset_preset_expired), stringResource(R.string.asset_preset_damaged), stringResource(R.string.asset_preset_upgrade), stringResource(R.string.asset_preset_no_use))
            val lostPresets = listOf(stringResource(R.string.asset_preset_lost), stringResource(R.string.asset_preset_stolen), stringResource(R.string.asset_preset_forgotten), stringResource(R.string.asset_preset_missing))
            val sellPresets = listOf(stringResource(R.string.asset_preset_xianyu), stringResource(R.string.asset_preset_secondhand), stringResource(R.string.asset_preset_gift_others))
            val presets = when (clearType) {
                0 -> retirePresets
                1 -> lostPresets
                else -> sellPresets
            }
            // 售出态字段最多，内容可能顶到屏幕外 —— 内部滚动是兜底，不是常态：
            // 高度给到 0.68 屏，让常规内容（含售出态三字段）一屏排完、不用滑动；
            // 只有超大系统字号才会触发滚动。
            val maxContentHeight = (LocalConfiguration.current.screenHeightDp * 0.68f).dp
            SurfaceAlertDialog(
                onDismissRequest = { viewModel.hideClearDialog() },
                title = {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.asset_dialog_clear_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.asset_clear_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        // 右上角关闭：图里就有，比只能点「取消」多一条退出路径
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.hideClearDialog() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.close),
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = maxContentHeight)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // 三个类型做成等高卡片（图标在上）：原来是三个细长 chip 挤一行，
                        // 点中区只有半个指头高，且选中态只是淡底，看不出选的是哪个
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            typeLabels.forEachIndexed { i, label ->
                                ClearTypeCard(
                                    selected = clearType == i,
                                    label = label,
                                    icon = typeIcons[i],
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (clearType != i) {
                                            clearType = i
                                            // 日期是三种共通信息，切换时保留；原因和售出字段才清
                                            reason = ""
                                            selectedPreset = -1
                                        }
                                    }
                                )
                            }
                        }
                        ClearSectionLabel(stringResource(R.string.asset_clear_date))
                        DatePickerField(
                            selectedDate = clearDate,
                            onDateSelected = { clearDate = it },
                            placeholder = stringResource(R.string.asset_clear_date)
                        )
                        ClearSectionLabel(stringResource(R.string.asset_quick_select))
                        // FlowRow 换行：横向滚动会把「不再使用」这种末位选项直接裁掉，
                        // 用户不知道右边还有东西
                        ClearPresetChips(
                            presets = presets,
                            selectedIndex = selectedPreset,
                            accent = typeColors[clearType],
                            onSelect = { i, wasPicked ->
                                // 再点一次可以取消：原来点了就填死，回不到「不选快捷原因」
                                if (wasPicked) {
                                    selectedPreset = -1
                                    reason = ""
                                } else {
                                    selectedPreset = i
                                    reason = presets[i]
                                }
                            }
                        )
                        if (clearType < 2) {
                            ClearSectionLabel(
                                when (clearType) {
                                    0 -> stringResource(R.string.asset_retire_reason_hint)
                                    else -> stringResource(R.string.asset_lost_reason_hint)
                                }
                            )
                            OutlinedTextField(
                                value = reason,
                                onValueChange = {
                                    reason = it
                                    selectedPreset = -1
                                },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.asset_clear_reason_placeholder),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 1,
                                maxLines = 4,
                                shape = MaterialTheme.shapes.medium
                            )
                        } else {
                            // 售出态字段最多，要压进一屏就不能每个都占一整行：
                            // 价格与渠道**并排**（各半宽），label 挪进框内，省掉两行外部小节标题；
                            // 备注同样改用框内 label。
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = price,
                                    onValueChange = { price = it },
                                    label = { Text(stringResource(R.string.asset_sell_price)) },
                                    prefix = { Text(stringResource(R.string.currency_symbol)) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = MaterialTheme.shapes.medium
                                )
                                OutlinedTextField(
                                    value = channel,
                                    onValueChange = { channel = it },
                                    label = { Text(stringResource(R.string.asset_sell_channel_short)) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = reason,
                                onValueChange = {
                                    reason = it
                                    selectedPreset = -1
                                },
                                label = { Text(stringResource(R.string.asset_remark_hint)) },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 1,
                                maxLines = 2,
                                shape = MaterialTheme.shapes.medium
                            )
                        }
                    }
                },
                confirmButton = {
                    // 主操作从角落文字按钮变成实心按钮：原来「确定」是弹窗里最弱的元素，
                    // 却也是唯一必须点的那个。底色固定炭灰，与详情页「清出」按钮同一支。
                    Button(
                        onClick = {
                            when (clearType) {
                                0 -> viewModel.retireAsset(assetId, reason, clearDate)
                                1 -> viewModel.markAssetLost(assetId, reason, clearDate)
                                2 -> viewModel.sellAsset(
                                    assetId,
                                    com.palmnote.domain.model.Money.parse(price)?.cents ?: 0L,
                                    channel,
                                    clearDate
                                )
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusRetiredSolid,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.asset_clear_confirm),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )
        }
        if (showDeleteDialog) {
            SurfaceAlertDialog(
                onDismissRequest = { viewModel.hideDeleteDialog() },
                title = { Text(stringResource(R.string.asset_dialog_delete_title)) },
                text = { Text(stringResource(R.string.asset_dialog_delete_confirm, asset.name)) },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.deleteAsset(assetId)
                        viewModel.hideDeleteDialog()
                        onNavigateBack()
                    }) { Text(stringResource(R.string.delete), color = ErrorLight) }
                }
            )
        }
    } // closes Box wrapper
}

@Composable
private fun UsageRecordEditDialog(record: UsageRecord?, viewModel: AssetViewModel, onDismiss: () -> Unit) {
    record?.let { r ->
        val context = LocalContext.current
        var editNote by remember(r.id) { mutableStateOf(r.note) }
        var editDate by remember(r.id) { mutableStateOf(r.usedAt) }
        var showDatePicker by remember(r.id) { mutableStateOf(false) }
        AppDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.asset_edit_usage_record)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedCard(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(text = DateUtils.formatDisplayYearDate(context, editDate), style = MaterialTheme.typography.bodyLarge)
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedTextField(value = editNote, onValueChange = { editNote = it }, label = { Text(stringResource(R.string.asset_description)) }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateUsageRecord(r.id, editDate, editNote)
                    onDismiss()
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
        )
        if (showDatePicker) {
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = editDate)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                tonalElevation = 0.dp,
                colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { editDate = it }
                        showDatePicker = false
                    }) { Text(stringResource(R.string.confirm), color = AccentOrange) }
                },
                dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) } }
            ) {
                NoDialogWindowAnimation()
                DatePicker(
                    state = datePickerState,
                    colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                )
            }
        }
    }
}

/** 成本时间线的一站：8dp 实心圆点。 */
@Composable
private fun CostTimelineDot(color: Color) {
    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
}

/** 成本三格：数字在上、含义在下，浅底不自带边框（与信息网格区分层级）。 */
@Composable
private fun CostStatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    accent: Color? = null
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(vertical = 9.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = accent ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/**
 * 属性网格的一格：标签在上、值在下。
 *
 * 原来每个属性是一行 `DetailRow`（label 左、值右），15 个字段就要 15 行、独占半屏；
 * 2 列改成上下结构后同样信息只要 8 行，而且长值有第二行可折。
 *
 * [badge] 非空时值渲染成**淡色胶囊**（底色 = 语义色 14%，文字 = 语义色本体）。
 * 只有「成色」传它：那是唯一有质量语义的字段。传入的语义色都是**深色本体**（四档对各自淡底
 * ≥4.5:1），所以文字能跟着上色而不糊——浅语义色直接当字会踩「同色淡底 + 同色字」对比不足的坑。
 */
@Composable
private fun AssetInfoCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    badge: Color? = null
) {
    Column(modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(3.dp))
        if (badge != null) {
            Box(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(badge.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 1.dp)
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = badge,
                    maxLines = 1
                )
            }
        } else {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SurfaceAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    confirmButton: @Composable () -> Unit
) {
    AppDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        text = text,
        confirmButton = confirmButton,
        dismissButton = { TextButton(onClick = onDismissRequest) { Text(stringResource(R.string.cancel)) } }
    )
}

/**
 * 清出弹窗的类型卡片：图标在上、文字在下，选中态用主题色描边 + 淡底。
 *
 * 原来三个类型是并排的 FilterChip：细长条，点击区只有半个指头高，而且选中态只是淡底，
 * 在一行里看不出选中的是哪一个（用户截图反馈「看不出选中」）。改成等宽等高卡片后，
 * 点中区翻倍，选中靠「描边 + 图标文字一起上色」表达。
 */
@Composable
private fun ClearTypeCard(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/** 弹窗内的小节标题（清出日期 / 快捷选择 / 原因）。用它代替原来的 HorizontalDivider 分组。
 *
 * 上下留白刻意压得比常规表单小（10/6）：弹窗里有 4 个分区，每处 16/8 累加起来就是 60dp 的空白，
 * 正是用户截图里「空白留这么大干嘛」的来源。
 */
@Composable
private fun ClearSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
    )
}

/**
 * 快捷选择 chip 组。单独抽出来是为了让 `ExperimentalLayoutApi` 的 OptIn 只落在这里：
 * 直接往 `AssetDetailScreen` 的 `@OptIn` 里追加会让函数签名漂移，而 detekt 基线里的 ID
 * 就是整条签名 —— 签名一变，`LongMethod` / `CyclomaticComplexMethod` 的两条既有豁免全部失配，
 * 三百多条历史欠账会被误判成新增违规。（2026-12-15 踩过：加 ExperimentalLayoutApi 后 app 模块
 * 立刻冒出 2 条「未基线化」。）
 *
 * 用 FlowRow 而不是横向滚动：原来的 `horizontalScroll` 会把「不再使用」这类末位选项裁在屏幕外，
 * 用户根本不知道右边还有内容。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClearPresetChips(
    presets: List<String>,
    selectedIndex: Int,
    accent: Color,
    onSelect: (index: Int, wasAlreadyPicked: Boolean) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        presets.forEachIndexed { i, label ->
            val picked = selectedIndex == i
            // 不用 SuggestionChip：它左右各 16dp 内边距，五个中文预设一条排不下，
            // 会把「不再使用」挤成孤零零的第二行。收成 26dp 高的紧凑胶囊后五颗能排一整行。
            val shape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(if (picked) accent.copy(alpha = 0.10f) else Color.Transparent)
                    .border(
                        width = 1.dp,
                        color = if (picked) accent else MaterialTheme.colorScheme.outlineVariant,
                        shape = shape
                    )
                    .clickable { onSelect(i, picked) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (picked) accent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun DarkSystemBarsForPreview(showPreview: Boolean) {
    val window = (LocalContext.current as? Activity)?.window
    DisposableEffect(showPreview) {
        if (showPreview && window != null) {
            val w = window
            val origStatusBar = w.statusBarColor
            val origNavBar = w.navigationBarColor
            val decorView = w.decorView
            val origVis = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) decorView.systemUiVisibility else 0
            val origInsetsAppearance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) w.insetsController?.systemBarsAppearance ?: 0 else 0

            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            w.statusBarColor = android.graphics.Color.BLACK
            w.navigationBarColor = android.graphics.Color.BLACK

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                w.insetsController?.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
            } else if (Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                decorView.systemUiVisibility = 0
            }

            onDispose {
                w.statusBarColor = origStatusBar
                w.navigationBarColor = origNavBar
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    w.insetsController?.setSystemBarsAppearance(origInsetsAppearance, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
                } else if (Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.Q) {
                    @Suppress("DEPRECATION")
                    decorView.systemUiVisibility = origVis
                }
            }
        } else {
            onDispose { }
        }
    }
}

@Composable
private fun RowScope.StatusActionButton(
    onClick: () -> Unit,
    label: String,
    icon: ImageVector,
    color: Color,
    enabled: Boolean
) {
    // 三颗按钮平分一行，默认 24dp 水平内边距会把文字区挤到放不下 "Remove"（英文
    // 直接折成 "Rem/ove"）——收窄内边距，标签单行 + 自动缩号（大字体下也放得下）
    val compactPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    // 三颗都是「状态切换」，地位平等 → 统一**实心填充＋白字**，谁都不特殊。
    // 绿和橙直接用语义主色本体：StatusHeld #34A853、AccentOrange #FF8C42（= 日历选中日那颗橙）。
    // 别再"同色相压明度"造近亲色——试过 #F96D10，用户截图实测「和日历的橙不一样」；
    // 说一致就必须同一个 hex。代价是白字 3.06 / 2.31:1 不达 AA，这是用户选的一致性优先。
    //
    // 内容色必须显式写 White：暗色主题包的 onPrimary 是**黑**（ThemePackages:80），
    // 靠默认会让黑字压在彩色底上。这三颗底恒为彩色，白字与主题无关。文字统一加粗，弱对比下更好认。
    Button(
        onClick = onClick,
        modifier = Modifier.weight(1f),
        shape = MaterialTheme.shapes.medium,
        contentPadding = compactPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = Color.White
        ),
        enabled = enabled
    ) {
        Icon(icon, null, Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        BasicText(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = LocalContentColor.current,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 14.sp, stepSize = 1.sp)
        )
    }
}

/**
 * 使用记录的一行——**不含卡片**，卡片由调用方（单张记录卡）提供。
 *
 * 原来每条记录各自 `ModuleCard`，三条记录＝三张卡，加上标题卡就是四张纵向堆叠；
 * 现在整区一张卡、行间用分隔线，这里只负责「左滑露出编辑 / 删除」。
 * 因此行必须有**不透明背景**：滑动时它是盖在动作按钮上面的一层，透出底色会出现文字重叠。
 */
@Composable
private fun UsageRecordRow(
    record: UsageRecord,
    actionsWidthPx: Float,
    onEdit: (UsageRecord) -> Unit,
    onDelete: (Long) -> Unit
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = Modifier.fillMaxWidth().pointerInput(record.id) {
            detectHorizontalDragGestures(
                onDragEnd = { offsetX = if (offsetX < -actionsWidthPx / 2) -actionsWidthPx else 0f },
                onHorizontalDrag = { _, amount -> offsetX = (offsetX + amount).coerceIn(-actionsWidthPx, 0f) }
            )
        }
    ) {
        Row(
            // matchParentSize：尺寸由下面的内容行决定，动作按钮铺满同一高度——比 IntrinsicSize.Min
            // 少一次 intrinsic 测量（卡在 Column/Offset 里时 intrinsic 容易踩测量顺序问题）
            modifier = Modifier.matchParentSize().padding(end = 4.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onEdit(record) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit), tint = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = { onDelete(record.id) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete), tint = ErrorLight) }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text(text = DateUtils.formatDateTime(record.usedAt), style = MaterialTheme.typography.bodyMedium)
            }
            if (record.note.isNotEmpty()) {
                Text(text = record.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * 保质期倒计时卡：到期日 + 剩余（或已过期）天数。
 *
 * 单独提为 internal 是为了能离屏渲染核对（见 AssetShelfLifeRenderTest）：
 * 卡片在详情页 LazyColumn 靠下，整屏渲染取不到它。
 */
@Composable
internal fun ShelfLifeCard(asset: Asset, modifier: Modifier = Modifier) {
    val expireDate = asset.shelfLifeExpireDate ?: return
    val context = LocalContext.current
    // 过期判定与文案、徽标同口径：一律按自然日算。
    // 若这里改用毫秒比较，到期当天会渲染出「红色图标 + 绿色『剩余0天』」这种自相矛盾的卡。
    val daysLeft = DateUtils.getDaysUntil(expireDate)
    val expired = daysLeft < 0
    ModuleCard(tint = if (expired) anniversaryTint() else goalTint(), modifier = modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (expired) Icons.Outlined.EventBusy else Icons.Filled.EventAvailable,
                    contentDescription = null,
                    tint = if (expired) StatusLost else StatusActive,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = stringResource(R.string.asset_shelf_life_info),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(
                            R.string.asset_shelf_life_expiry_format,
                            DateUtils.formatDisplayYearDate(context, expireDate)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    // 按「生产日期 + 时长」录的物品才留得下这两行；直接填到期日的那种没有
                    asset.shelfLifeProducedDate?.let { produced ->
                        Text(
                            text = stringResource(
                                R.string.asset_shelf_life_produced_format,
                                DateUtils.formatDisplayYearDate(context, produced)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    shelfLifeDurationText(asset)?.let { durationText ->
                        Text(
                            text = stringResource(R.string.asset_shelf_life_duration_format, durationText),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            ShelfLifeDaysChip(daysLeft)
        }
    }
}

/** 剩余/已过期天数徽标：颜色与卡片图标、过期判定同口径（自然日，负数即过期）。 */
@Composable
private fun ShelfLifeDaysChip(daysLeft: Int) {
    if (daysLeft >= 0) {
        StatusChip(
            text = pluralStringResource(
                R.plurals.asset_shelf_life_remaining_days,
                daysLeft,
                daysLeft
            ),
            color = StatusActive
        )
    } else {
        StatusChip(
            text = pluralStringResource(
                R.plurals.asset_shelf_life_expired_days,
                -daysLeft,
                -daysLeft
            ),
            color = StatusRetired
        )
    }
}

/** 保质期时长的本地化文本（「12 个月」）；物品不是按「生产日期 + 时长」录的则为 null。 */
@Composable
private fun shelfLifeDurationText(asset: Asset): String? {
    val amount = asset.shelfLifeDurationValue ?: return null
    val unitPlural = when (ShelfLifeUnit.fromOrNull(asset.shelfLifeDurationUnit)) {
        ShelfLifeUnit.DAY -> R.plurals.asset_shelf_life_unit_days
        ShelfLifeUnit.MONTH -> R.plurals.asset_shelf_life_unit_months
        ShelfLifeUnit.YEAR -> R.plurals.asset_shelf_life_unit_years
        null -> return null
    }
    return pluralStringResource(unitPlural, amount, amount)
}
