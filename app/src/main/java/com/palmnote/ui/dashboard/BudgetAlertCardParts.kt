package com.palmnote.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palmnote.app.R
import com.palmnote.domain.model.BudgetProgress
import com.palmnote.domain.model.toMoney
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.ui.bills.budgetTrendPrefixRes
import com.palmnote.ui.theme.DarkSuccess
import com.palmnote.ui.theme.ErrorLight
import com.palmnote.ui.theme.InfoBlue
import kotlin.math.abs

/**
 * 预算预警卡的部件（[BudgetAlertBody] 的拆分）：标题行（图标块 + 标题 + 剩余天数 + 管理入口）
 * 之下的两列——「已支出」列（标签、主数字、第三行副文案）与「预算」列（标签、数字、进度条），
 * 右侧是已用比例环。
 *
 * 四态**定高**支点：
 * 1. 文字行框全部显式钉死（lineHeight + [BudgetCardLineHeightStyle]），CJK 回退字体不撑高；
 * 2. 两个金额框同为 30dp 定高，第三行副文案外框钉死 14dp，隐私态用等高的空白占位；
 * 3. 进度条高度固定 9dp，隐私态整条换成遮罩灰块——填充比例本身也是信息；
 * 4. 隐私态的金额、进度条、环心都是灰块（不是隐藏整块）：行的存在与高度不变，只是数不露。
 */

/** 预算卡文字共用的行框裁剪：行框精确等于 lineHeight，不被 CJK 回退字体撑高。 */
internal val BudgetCardLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both
)

/**
 * 环的描边宽度：5dp（设计稿量得约 5.2dp），比早前的 6dp 细。
 * 细环在大外径下更像仪表：轨道与已用段分得开，环心数字也有更多空间（内径 = 52 − 2×5 = 42dp）。
 */
private val BudgetRingStroke = 5.dp

/**
 * 「预算」列的进度条：整宽轨道 + 左侧按已用比例填充（超支封顶满格）。
 * 隐私态整条换成遮罩灰块——填充比例本身也是信息，遮罩下不能漏。
 */
@Composable
internal fun BudgetProgressBar(status: BudgetProgress, accent: Color, amountsHidden: Boolean) {
    // 轨道透明度分深浅两档：浅色 12% 已有足够对比；深色卡面接近黑，12% 的 accent 叠上去
    // 只有约 1.2:1，整条轨道会「消失」、卡面出现断层，故深色提到 26%。
    //
    // 判断依据用**实际卡面色的亮度**而不是 isSystemInDarkTheme()：应用的深浅由
    // 设置项（SYSTEM / LIGHT / DARK）决定，系统深色但应用强制浅色时前者会误判。
    val trackAlpha = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) 0.26f else 0.12f
    // 隐私态：整条换成遮罩灰块，而不是「只画轨道」。
    // 空轨道看起来像「进度 0%」，那本身就是一个错的信息；灰块明确表示「这里有值、已隐藏」。
    if (amountsHidden) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(RoundedCornerShape(50))
                .background(budgetMaskColor())
        )
        return
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // 9dp：设计稿量出来 8.6dp，6dp 在同尺寸卡上明显偏细（对比图差一倍观感）
            .height(9.dp)
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = trackAlpha))
    ) {
        // fillMaxHeight 在纵向滚动（无界高度）里会退化成 0：这里外层是定高 9dp 的 Box，
        // fillMaxHeight 有界，直接用即可；比 matchParentSize 更直白。
        Box(
            modifier = Modifier
                .fillMaxWidth((status.ratio).coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(accent)
        )
    }
}

/**
 * 环比行：「较上月同期 ↓ 35.1%」。
 *
 * [prefix] 由调用方按预算的周期给（较上周同期 / 较上月同期 / 较去年同期，见 [com.palmnote.ui.bills.budgetTrendPrefixRes]）。
 *
 * 颜色按**变化方向**而不是卡片状态：支出比上期同期少就是好事（绿），多就是坏事（红），
 * 即使整体已超支——「这月比上月省了」这句话本身不该因为超支而变红。
 *
 * 宽度只有支出列的 120dp 出头，所以接 TextAutoSize 向下兜底（下限见 [dpCappedTextSize]）：
 * 环比数字被省略号吃掉就没有意义了。
 *
 * 上期同期支出 <= 0 时直接不渲染：从 0 涨到任何数都是"无穷大"，显示 +∞% 是噪音。
 */
@Composable
internal fun BudgetTrendLine(
    spent: Long,
    previousSpent: Long,
    prefix: String,
    modifier: Modifier = Modifier
) {
    if (previousSpent <= 0L) return
    val diff = spent - previousSpent
    if (diff == 0L) return
    val down = diff < 0
    // 降 = 预算卡的绿（比 StatusHeld 更接近设计稿）；升 = 告警红
    val trendColor = if (down) BudgetGreen else ErrorLight
    val arrow = if (down) "↓" else "↑"
    val percentText = String.format(
        java.util.Locale.getDefault(),
        "%.1f",
        kotlin.math.abs(diff).toFloat() * 100f / previousSpent
    )
    // 只报百分比、不报差额：「↓ ¥18,585.20（↑ 462.1%）」在超支态会溢出支出列（缩到 7sp 才塞得下），
    // 而百分比本身跨期可比——差额是 4 位数还是 5 位数，取决于上月基数，读者反而要再算一次。
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 稿子里这行前面有一根趋势折线；箭头字（↓/↑）已经表意，图标只补形态
        Icon(
            imageVector = if (down) Icons.Filled.TrendingDown else Icons.Filled.TrendingUp,
            contentDescription = null,
            tint = trendColor,
            // 11dp 与 11sp 文字等高：图标比字大就会"抢"过文字，整行重心偏左
            modifier = Modifier.size(11.dp)
        )
        Spacer(Modifier.width(3.dp))
        // weight 让 BasicText 拿到剩余宽度，autoSize 才会生效
        BasicText(
            text = "$prefix $arrow $percentText%",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                // SemiBold：10sp + Medium 在小字号下笔画发虚，和上面 28sp Bold 的主金额
                // 放在一起像"注释"。提到 11sp/SemiBold 才是名副其实的第二层信息。
                fontWeight = FontWeight.SemiBold,
                lineHeightStyle = BudgetCardLineHeightStyle,
                fontFeatureSettings = "tnum"
            ),
            color = { trendColor },
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = dpCappedTextSize(SubLineMinFontDp),
                maxFontSize = 11.sp,
                stepSize = 1.sp
            ),
            modifier = Modifier.weight(1f)
        )
    }
}

/** 第三行文案自适应字号的下限，按**实际高度**记（标准字体下即 9sp）。 */
private const val SubLineMinFontDp = 9f

/**
 * 把「按实际高度定的字号」换算成 sp：系统字体放大时相应减小 sp，让它的实际高度不超过 [maxDp]；
 * 字体比标准还小时不放宽（仍按 [maxDp] sp），保持原有观感。
 *
 * 用在两处被固定尺寸框住、不能跟着字体缩放一起变大的文字上：
 * - 第三行副文案的自适应下限（[SubLineMinFontDp]）：这一行的可用宽度不随字体缩放变宽，
 *   下限若写成固定的 9sp，大字体下它自己占的宽也跟着翻倍——1.5× 时「较上月同期 ↓ 35.2%」
 *   缩到 9sp 仍要 132dp，超出支出列的 122dp，末尾的百分比会被裁掉。按高度定之后，任何字体
 *   缩放下这一行都至少放得下标准字体下那么多字（1.5× 时同一句缩到 8sp 即可完整显示）；
 * - 环心两行字：环的外径定死 52dp，文字跟着放大只会顶出圆环。
 */
@Composable
private fun dpCappedTextSize(maxDp: Float): TextUnit {
    val fontScale = LocalDensity.current.fontScale
    return (maxDp / fontScale).coerceAtMost(maxDp).sp
}

/**
 * 右侧的大环：外径 52dp，环心两行「87% / 已使用」。
 *
 * 与旧版 44dp 单行环的区别是内径更大（42dp）且多一行小字——百分比和它的含义绑在一起，
 * 不用再靠外部标签解释。
 */
@Composable
internal fun BudgetBigRing(
    ratio: Float,
    percent: Int,
    accent: Color,
    amountsHidden: Boolean,
    modifier: Modifier = Modifier
) {
    val filled = ratio.coerceIn(0f, 1f)
    val trackAlpha = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) 0.30f else 0.18f
    val trackColor = accent.copy(alpha = trackAlpha)
    val usedDesc = if (amountsHidden) null else stringResource(R.string.budget_card_used_percent, percent)
    Box(
        modifier = modifier
            .size(BudgetBigRingSize)
            .then(
                if (usedDesc == null) Modifier
                else Modifier.semantics(mergeDescendants = true) { contentDescription = usedDesc }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = BudgetRingStroke.toPx()
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            // 隐私态不画已用弧：弧长就是已用比例，画出来等于把遮罩撕开一个口子。
            // 只留整圈轨道——环的形状还在，读数没了。
            if (!amountsHidden && filled > 0f) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * filled,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        BudgetRingCenter(percent = percent, accent = accent, amountsHidden = amountsHidden)
    }
}

/** 环心两行：百分比（随位数缩放）+「已使用」。拆出来是为了让 [BudgetBigRing] 只负责画弧。 */
@Composable
private fun BudgetRingCenter(percent: Int, accent: Color, amountsHidden: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (amountsHidden) {
            // 与金额同一套遮法：灰块。短横线读起来像「没有数据」，灰块才是「有值但被藏起来」
            Box(
                modifier = Modifier
                    .size(width = 20.dp, height = 11.dp)
                    .background(budgetMaskColor(), RoundedCornerShape(3.dp))
            )
        } else {
            Text(
                text = stringResource(R.string.budget_card_percent, percent),
                style = MaterialTheme.typography.titleMedium.copy(
                    // 环心文字按实际高度封顶（见 dpCappedTextSize）：环就这么大，不能跟着字体缩放变大。
                    // 位数越多字号越小，三位数的「754%」才不出环。
                    fontSize = dpCappedTextSize(
                        when {
                            percent >= 1000 -> 10f
                            percent >= 100 -> 12f
                            else -> 15f
                        }
                    ),
                    lineHeight = dpCappedTextSize(16f),
                    fontWeight = FontWeight.Bold,
                    lineHeightStyle = BudgetCardLineHeightStyle,
                    fontFeatureSettings = "tnum"
                ),
                color = accent,
                maxLines = 1
            )
        }
        Text(
            stringResource(R.string.budget_card_used_label),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = dpCappedTextSize(9f),
                lineHeight = dpCappedTextSize(11f),
                lineHeightStyle = BudgetCardLineHeightStyle
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** 大环外径 52dp：约占卡片内容宽（337dp）的 15%。 */
private val BudgetBigRingSize = 52.dp

/** 标题行右端的管理入口：纯文字 + 箭头，不用胶囊底（省 24dp 横向）。 */
@Composable
internal fun BudgetManageLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.budget_card_action),
            style = MaterialTheme.typography.labelLarge.copy(
                lineHeight = 18.sp,
                lineHeightStyle = BudgetCardLineHeightStyle
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.width(2.dp))
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * 「剩 3 天」：本期还剩几个自然日。比日期更好读，也不需要下拉交互。
 *
 * 配色跟设计稿的日期胶囊走（蓝紫底 + 蓝字），与卡片状态色无关——它是"时间"不是"钱"，
 * 超支时也不该跟着变红，否则一眼看过去以为天数也出问题了。
 */
@Composable
internal fun BudgetDueChip(daysLeft: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.budget_card_days_left, daysLeft),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            lineHeight = 14.sp,
            lineHeightStyle = BudgetCardLineHeightStyle
        ),
        color = InfoBlue,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(InfoBlue.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/**
 * 三栏上方的字段名：12sp 次级灰，只负责说明下面的数字是什么。
 *
 * 比第三行（11sp）**大一级**是刻意的：标签描述"这个数是什么"，副行补充"还剩/超了多少"，
 * 两者同号会让层次塌掉。行框保持 14sp 不增高，卡高不受影响。
 */
@Composable
internal fun BudgetMetricLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 12.sp,
            lineHeight = 14.sp,
            lineHeightStyle = BudgetCardLineHeightStyle
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1
    )
}

/**
 * 两列数字的排版规格。
 *
 * [offsetY] 是**绘制位置的微调**（不占布局、不改列高）：两列字号不同，各自在 30dp 定高框里
 * 底对齐后墨迹中心不在一条水平线上，预算那一列靠它上移，让两串数字的墨迹中心对齐。
 */
private data class AmountStyle(
    val fontSize: TextUnit,
    val lineHeight: TextUnit,
    val weight: FontWeight,
    val minFontSize: TextUnit,
    val offsetY: Dp,
    /** 隐私态遮罩块宽度：固定值，不跟真实位数走——位数本身也是信息。 */
    val maskWidth: Dp
)

/** 支出：28sp Bold + 状态色，卡内的视觉焦点（每天在变的分子）。 */
private val SpentAmountStyle = AmountStyle(
    fontSize = 28.sp,
    // 行高与框同高（30dp）：28sp 的**墨迹**只有约 20dp，行距收掉不影响字形，
    // 但框能保持 30dp——两列数字框同高，卡高就不会因为主数字加粗加大而涨
    lineHeight = 30.sp,
    // Bold(700)。曾试过 Black(900)「补厚度」，但实测把它放回首页就露馅了：
    // Roboto 没有 800 这一档（`FontWeight(800)` 与 900 渲染出的笔画完全相同，均为 4.67dp），
    // 所以只有 700 / 900 二选一。而 Black 的相对笔画密度是 0.167，首页净资产卡（36sp Bold）
    // 和全页主数字都是 0.142——Black 让这张卡成为首页唯一的特粗体，整体不协调。
    weight = FontWeight.Bold,
    minFontSize = 14.sp,
    offsetY = 0.dp,
    maskWidth = 96.dp
)

/**
 * 预算：18sp SemiBold + 正文色（黑），比支出小两号、但用同一个颜色。
 *
 * 颜色从次级灰改回 onSurface：灰字在 18sp 这档会显得"脏"，而黑色能把两列拉进同一个视觉系；
 * 主次靠字号（28 vs 18）和字重（Bold vs SemiBold）拉开，不再靠颜色。
 * [AmountStyle.offsetY] 做的是**中心线对齐**，不是底边对齐——见字段注释。
 */
private val LimitAmountStyle = AmountStyle(
    fontSize = 18.sp,
    lineHeight = 22.sp,
    weight = FontWeight.SemiBold,
    minFontSize = 11.sp,
    // 中心线对齐而不是底边对齐：18sp 的墨迹只有 28sp 的 0.7 倍高，
    // 底边一齐，视觉重心就整体偏低（用户反馈「看着不同高」）。
    // 负值向上推 = 让两串数字的墨迹中心落在同一条水平线上。
    offsetY = (-3.3).dp,
    maskWidth = 84.dp
)

/**
 * 支出列的主数字：28sp Bold，**卡内的视觉焦点**。
 *
 * 「已支出」是每天在变的分子，用户打开这张卡想看的就是它；预算只是个静态的分母。
 * 两者同字号同字重时，黑字（预算）对比度远高于橙字（支出），视线会先被那个不动的数抓走——
 * 权重倒置。所以这里加粗加大，预算那边降一档。
 */
@Composable
internal fun BudgetSpentAmount(text: String?, color: Color) {
    BudgetAmountCore(text = text, color = color, style = SpentAmountStyle)
}

/**
 * 预算列的数字：18sp SemiBold + 正文色，是主数字旁边小一号的「分母」。
 *
 * 用 onSurface 而不是次级灰的原因见 [LimitAmountStyle]。
 */
@Composable
internal fun BudgetLimitAmount(text: String?) {
    BudgetAmountCore(
        text = text,
        color = MaterialTheme.colorScheme.onSurface,
        style = LimitAmountStyle
    )
}

/**
 * 两列数字的共用底座：固定 30dp 框 + 框内底对齐 + 规格化的字号 / 字重。
 *
 * 框高固定，标签行才不会因为金额长短或字号降档而错位；两列在各自框内底对齐，
 * 预算列再用 [AmountStyle.offsetY] 微调到与主数字中心线对齐。
 *
 * fillMaxWidth 与钉高都不能省：
 * - 宽度：Box 默认按内容宽度夹住子项，不给 fillMaxWidth 时 BasicText 拿不到列宽，
 *   autoSize 不会触发，长金额直接溢出（英文列曾在「¥3,000.00」上被判截断）；
 * - 高度：autoSize 降档时行框会跟着变矮，不钉死的话不同长度金额会撑出不同卡高。
 */
@Composable
private fun BudgetAmountCore(text: String?, color: Color, style: AmountStyle) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            // 只移动绘制位置、不占布局，也不改变列高
            .offset(y = style.offsetY),
        contentAlignment = Alignment.BottomStart
    ) {
        if (text == null) {
            // 隐私态：灰块占位（对齐净资产卡的做法）。宽度写死不跟真实金额走，
            // 否则块有多长就把「这个月花了十万还是几百」一起泄露了。
            Box(
                modifier = Modifier
                    .size(width = style.maskWidth, height = 20.dp)
                    .background(budgetMaskColor(), RoundedCornerShape(6.dp))
            )
            return@Box
        }
        BasicText(
            text = text,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = style.fontSize,
                lineHeight = style.lineHeight,
                fontWeight = style.weight,
                lineHeightStyle = BudgetCardLineHeightStyle,
                fontFeatureSettings = "tnum"
            ),
            color = { color },
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = style.minFontSize,
                maxFontSize = style.fontSize,
                stepSize = 1.sp
            )
        )
    }
}

/**
 * 支出列第三行：内容由用户设置决定，**这一行任何时候都有读数，不会空着**。
 *
 * | 设置 | 状态 | 显示 |
 * |---|---|---|
 * | 较上期（开） | 上期同期有支出 | 趋势图标 + 「较上月同期 ↓ 35.1%」（绿 / 红；前缀按预算周期给） |
 * | 较上期（开） | 上期同期没记账 / 持平 | **较上月同期 —**（灰色），不静默换回剩余 |
 * | 剩余 / 超出（默认） | 预算内 | 剩余 ¥393.00（钱包图标 + 绿色金额） |
 * | 剩余 / 超出（默认） | 超支 | 超出 ¥19,607.00（感叹号图标 + 红色金额） |
 *
 * 默认「剩余」而不是「环比」：环比要等上期同期有记账才成立，新用户第一次看到的是空白；
 * 「还剩多少」任何时候都算得出。
 *
 * 第二行那一格为什么不再回退：静默回退让用户以为开关没生效（真机反馈过「设置成较上月没变化」）。
 * 显式写「较上月同期 —」，用户才知道是「没有可比数据」而不是「功能没做」或「坏了」。
 *
 * 设置入口在首页「卡片管理」里预算卡的面板（与「显示哪条预算」同处），不在通用设置。
 * 图标与金额同色、11dp 与 11sp 文字等高：这一行 14dp，靠颜色把「好 / 坏」一眼分开。
 */
@Composable
internal fun BudgetSubLine(
    status: BudgetProgress,
    showTrend: Boolean,
    modifier: Modifier = Modifier
) {
    // previousDeltaRatio 已内含「上期同期为 null / ≤0」，再排除持平（0.0% 没有信息量）
    val trendAvailable = status.previousDeltaRatio?.takeIf { it != 0f } != null
    val prefix = stringResource(budgetTrendPrefixRes(status.budget.periodEnum))
    when {
        showTrend && trendAvailable ->
            BudgetTrendLine(status.spent, status.previousSpent ?: 0L, prefix, modifier)
        // 选了「较上期」但上期同期没有可比的支出：显示带前缀的空值（如「较上月同期 —」）而不是静默换回剩余。
        // 静默回退看起来就像「开关没生效」——用户会反复点、以为坏了。
        // 明确写出来，用户才知道是「没数据」而不是「功能没做」。
        showTrend -> BudgetIconLine(
            icon = Icons.Filled.TrendingFlat,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            text = AnnotatedString(stringResource(R.string.budget_card_trend_none, prefix)),
            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
        status.isOver -> {
            val amount = CurrencyUtils.formatCurrency(
                androidx.compose.ui.platform.LocalContext.current,
                abs(status.remaining).toMoney()
            )
            val text = stringResource(R.string.budget_card_over_amount, amount)
            BudgetIconLine(
                // 同理：单感叹号，与剩余的对勾、环比的折线同一套无容器画法
                icon = Icons.Filled.PriorityHigh,
                tint = ErrorLight,
                text = AnnotatedString(text),
                textColor = ErrorLight,
                modifier = modifier
            )
        }
        else -> BudgetRemainingLine(status.remaining, modifier)
    }
}

/**
 * 「剩余 ¥393.00」：金额绿色、标签保持次级灰、左侧一个同色对勾。
 *
 * 两种文字颜色必须**在同一段文本里**染：英文是「¥393.00 left」，金额在前、标签在后，
 * 与中文顺序相反，拆成两个 Text 顺序拼接在英文下会把标签排到金额前面。
 * 所以先取整句，再用金额子串定位切三段分别上色。
 *
 * 绿色分深浅两档，按卡面实际亮度选（与进度条轨道同一判据）：
 * 浅色卡面用 [BudgetGreen]，深色卡面用 DarkSuccess。
 */
@Composable
private fun BudgetRemainingLine(remaining: Long, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val amount = CurrencyUtils.formatCurrency(context, remaining.toMoney())
    val full = stringResource(R.string.budget_card_remaining_amount, amount)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val green = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        DarkSuccess
    } else {
        BudgetGreen
    }
    // 金额在整句里的位置随语言变化，indexOf 找不到（理论上不会）就整句素色，不崩
    val start = full.indexOf(amount)
    val text = buildAnnotatedString {
        if (start < 0) {
            withStyle(SpanStyle(color = labelColor)) { append(full) }
        } else {
            withStyle(SpanStyle(color = labelColor)) { append(full.substring(0, start)) }
            withStyle(SpanStyle(color = green)) { append(amount) }
            withStyle(SpanStyle(color = labelColor)) { append(full.substring(start + amount.length)) }
        }
    }
    BudgetIconLine(
        // 钱包：语义是「还剩多少钱」，12dp 下矩形轮廓仍清晰。
        // 对勾（原方案）读起来像「已完成」；存钱罐、钞票、$ 圆底图标在 12dp 下都糊成一团
        // （候选对比图实测）。三个图标统一为无外框单一符号，重量才齐。
        icon = Icons.Filled.Wallet,
        tint = green,
        text = text,
        // 文字色已按段写进 AnnotatedString，这里不能再用统一色盖掉
        textColor = Color.Unspecified,
        modifier = modifier
    )
}

/**
 * 预算卡内的绿：直接取设计稿的 #048F58（剩余金额、环比下降共用）。
 *
 * 白底 4.14:1，严格说 11sp 正文该到 4.5:1。这里按用户要求与设计稿一致——
 * 这条小字旁边总跟着具体金额，颜色只承担「好 / 坏」的快速判别，不承担逐字精读，
 * 4.14:1 在实测帧里是清晰可读的。
 */
internal val BudgetGreen = Color(0xFF048F58)

/**
 * 隐私遮罩色：onSurface 14% —— 白卡上是浅灰块，深色卡面上是淡白块，两边都看得见。
 *
 * 不能照抄净资产卡的 `AmountMaskBlock`（onPrimary 25%）：那张卡底色是深蓝、onPrimary 是白，
 * 25% 白在深底上是浅灰；本卡是白底，白 25% 叠在白上等于没画。
 */
@Composable
private fun budgetMaskColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)

/**
 * 预算卡内的橙：设计稿原值 #FE6E0D。
 *
 * 曾经为了把白底对比度从 2.82:1 拉到 3:1（28sp 大字的 WCAG 门槛）压深成 #F5650A，
 * 结果真机上看着发暗——橙色本来就是靠明度"跳"出来的，压深一档就变成砖橙了。
 * 恢复设计稿值；这张卡的橙面积都在图形（图标底、进度条、环）和 28sp 大字上，
 * 2.82:1 的观感是够的，清晰度由字重和字号承担。
 *
 * 不去动全局 AccentOrange（#FF8C42，偏橘黄、2.31:1）：那个值还被图标、胶囊等
 * 十几处用着，全局改会牵连别的页面。
 */
internal val BudgetOrange = Color(0xFFFE6E0D)

/**
 * 副文案的通用形态：11dp 图标 + 11sp 单行文本（超出 / 剩余 / 环比占位共用）。
 *
 * 图标与金额同色（[tint] 由调用方按状态给），[textColor] 传 [Color.Unspecified] 时
 * 由 [text] 自带的 span 决定颜色（「剩余」那行要标签灰 + 金额绿）。
 */
@Composable
private fun BudgetIconLine(
    icon: ImageVector,
    tint: Color,
    text: AnnotatedString,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            // 装饰性：紧跟其后的文字已经说明是「剩余」还是「超出」
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(11.dp)
        )
        Spacer(Modifier.width(3.dp))
        // BasicText + autoSize 而不是 Text：剩余金额可能比支出还长。
        // 预算九位数、支出一块钱时剩余是「¥999,999,998.00」15 个字符，
        // Text 只会甩省略号（实测 hasVisualOverflow=true），而金额被截断等于显示错误。
        // Box 给确定宽度（Row 里 weight 的 BasicText 拿不到列宽就不触发 autoSize），
        // heightIn 只兜下限——字号缩小时行框跟着缩，不会被裁。
        Box(
            modifier = Modifier.weight(1f).heightIn(min = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicText(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeightStyle = BudgetCardLineHeightStyle,
                    fontFeatureSettings = "tnum"
                ),
                // ColorProducer 懒取值；Unspecified 时由 AnnotatedString 里的 span 决定
                color = { textColor },
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = dpCappedTextSize(SubLineMinFontDp),
                    maxFontSize = 11.sp,
                    stepSize = 1.sp
                )
            )
        }
    }
}
