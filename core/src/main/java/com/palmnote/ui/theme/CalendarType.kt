package com.palmnote.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/**
 * 一组日号排版：字号 + 普通日 / 今天的粗细（选中恒为 [CalendarType.selectedWeight]）。
 * 打包成一个参数传给日格，避免 `DayCell` 参数过多（detekt LongParameterList）。
 */
data class CalendarDayText(
    val size: TextUnit,
    val weight: FontWeight,
    val todayWeight: FontWeight
)

/**
 * 日历日号 / 格子的共享样式（**生活页周历条 + 月历浮层**、**账单页周视图 + 月视图**）。
 *
 * 两页各有一份日历实现，但视觉必须是一套字：同一个视图给同一个字号和粗细，状态只用
 * 「普通 / 今天 / 选中」三档区分。此前两边各写各的，账单页周视图吃月视图的 13sp、
 * 「今天」又是 Bold，与生活页周历条（20sp Medium）并排看一大一小、一粗一细。
 *
 * 口径：
 * - 日号：周视图与月视图**共用一档 16sp**；周视图 Medium、月视图 Normal，今天 Medium、选中 Bold。
 *   理由见 [daySize]；
 * - 格子：周视图与月视图**同为 40dp**（两页同直径、按列宽封顶）；周视图保持 14dp 圆角的方形底，
 *   月视图是圆；
 * - 点：**不画在选中圆里**，固定放在日号圆下方的 [dotBlock] 区域。选中底只负责日号，
 *   有 / 无点、选中 / 未选中的点位置与颜色都一致；红绿点也不会贴着圆边或压在橙底上。
 * - 星期表头：11sp / Medium / onSurfaceVariant，两页三处（生活周历、生活月历、账单日历）同款，
 *   与日号行间距同取 [headerGap]；
 * - 大字号：日格只钳制到 [maxFontScale]，见 [CalendarFontScale]。
 *
 * 新代码一律引这里，不要再在页面里写死字号、粗细或格子直径。
 */
object CalendarType {
    // ───────── 日号（周 / 月共用一档）─────────

    /**
     * 日历日号字号：周视图与月视图**同一档（16sp）**。
     *
     * 2026-12-14 定稿过程：先试过「月视图跟周视图同为 20sp」，月视图里 42 个数字连成一片，
     * 且比浮层标题（`TypeScale.titleL` 18sp）还大；于是两处一起降到 16sp。
     * 系统日历（iOS / Google）也是周、月共用一档字；周 / 月格径统一 40dp 后，
     * 两边的「日号 / 格子」比例也完全一致。
     *
     * 16sp 落在比例 16/40dp = 0.40，与 iOS 月历（约 0.39）同档，略高于 Material3 DatePicker（0.35）。
     */
    val daySize = TypeScale.titleM

    // ───────── 周视图（生活周历条 / 账单周视图）─────────

    /** 周历普通日粗细；今天同档，选中 [selectedWeight]。 */
    val weekDayWeight = FontWeight.Medium

    /**
     * 周历格直径：与月视图 [monthCell] 同为 40dp（2026-12-14 用户：「周的选中圆圈大小和月保持一致」）。
     * 生活页是 14dp 圆角方形底，账单页是圆；只统一尺寸，不统一形状。
     */
    val weekCell: Dp = 40.dp

    // ───────── 月视图（生活月历浮层 / 账单月视图）─────────

    /** 月历普通日粗细；今天 [todayWeight]，选中 [selectedWeight]。 */
    val monthDayWeight = FontWeight.Normal

    /**
     * 月历日格圆直径：两页同为 40dp。
     *
     * 16sp 日号在 40dp 圆里占 0.40，与 iOS 月历同一量级；圆本身也给到 40dp（接近 48dp 最小点按
     * 目标的 7 列等分上限），窄屏时再按列宽收缩，见 [monthCircle]。
     */
    val monthCell: Dp = 40.dp

    /**
     * 月历格圆按**实际列宽**封顶：正常手机取 [monthCell]，窄屏 / 分屏（列宽不足）时跟着列宽缩，
     * 不让圆溢出到相邻列。两页共用——生活页此前直接写死 [monthCell]，是唯一漏网处。
     */
    fun monthCircle(column: Dp, horizontalPad: Dp = 0.dp): Dp =
        minOf(monthCell, (column - horizontalPad).coerceAtLeast(0.dp))

    // ───────── 状态 ─────────

    /** 今天：比普通日重一档，但不抢「选中」的 Bold。 */
    val todayWeight = FontWeight.Medium

    /** 选中：全 App 日历里唯一的 Bold 日号。 */
    val selectedWeight = FontWeight.Bold

    /** 周视图日号排版（字号 + 普通 / 今天粗细）。 */
    val weekDayText = CalendarDayText(daySize, weekDayWeight, todayWeight)

    /** 月视图日号排版（字号 + 普通 / 今天粗细）。 */
    val monthDayText = CalendarDayText(daySize, monthDayWeight, todayWeight)

    // ───────── 星期表头 ─────────

    val headerSize = TypeScale.note

    val headerWeight = FontWeight.Medium

    /**
     * 星期表头与日号行之间的间距：两页三处同款。
     *
     * 2026-12-14 用户反馈账单日历「数字和星期行间距偏大」——账单页此前写死 8dp，生活周历是 4dp、
     * 生活月历是 2dp，同一块卡片换成周视图时明显更空。收成一处后三处都为 4dp；表头 Text 自带
     * 约 3dp 行内留白，所以不能再往上加。
     */
    val headerGap: Dp = 4.dp

    // ───────── 指示点（生活日历点 / 账单收支点共用）─────────

    /**
     * 指示点直径 5dp。
     *
     * 2026-12-14 用户反馈「红绿点可读性差」：4dp 在 440dpi 屏上只有 11px，缩略着看就是个小色块。
     * 点现在放在日号圆下方的独立点行（见 [dotBlock]），不再和日号抢圆内空间，5dp 有足够余量。
     */
    val dotSize: Dp = 5.dp

    val dotGap: Dp = 2.dp

    /**
     * 日号圆**下方**的点行总高（[dotGap] + [dotSize] + [dotGap]）。
     *
     * 2026-12-14 用户反馈「选中圆的红绿点几乎贴边」：点原先是塞在选中圆内部、随文字高度挤压，
     * 圆的直径同时要装日号和点，必然有一侧贴边。现在选中底只画日号圆，点固定落在圆下方
     * 的这条独立点行里——有 / 无点、选中 / 未选中的点位置完全一致，圆的大小也完全一致。
     *
     * 点行始终占位，所以同一行里有没有点的日号纵向位置不会跳。
     */
    val dotBlock: Dp = dotGap + dotSize + dotGap

    // ───────── 大字号兜底 ─────────

    /**
     * 日格文字的字体缩放上限。
     *
     * 日号在 2.0x 系统字号下会翻倍（16sp → 32sp，单行 ≈ 37dp），40dp 的日号圆会被数字撑满、
     * 甚至裁掉。日历是「密集网格控件」而不是正文（Material3 DatePicker 同样按固定格子画日号），
     * 所以只在这块区域钳制到 1.3x：16sp × 1.3 ≈ 21sp，单行 ≈ 24dp，40dp 圆里仍留 16dp 呼吸。
     * 点行 [dotBlock] 独立于圆，不再和文字抢直径。
     * 页面正文、列表、设置照系统字号完整放大。
     *
     * Android 14+ 的系统非线性缩放本身已压过一档（大字号放到「最大」约 1.3–1.4x）；
     * 这里主要是给 Android 13 及以下的线性 2x 兜底（minSdk 26）。
     */
    const val maxFontScale = 1.3f

    /** 日历日格区域的字体缩放钳制，见 [maxFontScale]。**只包日格 / 星期表头**，别包整页。 */
    @Composable
    fun CalendarFontScale(content: @Composable () -> Unit) {
        val density = LocalDensity.current
        if (density.fontScale <= maxFontScale) {
            content()
            return
        }
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, maxFontScale),
            content = content
        )
    }
}
