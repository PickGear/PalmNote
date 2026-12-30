package com.palmnote.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.palmnote.domain.util.BuiltinGoalTemplate

// ============================================================
// PalmNote Design Tokens
// ============================================================

// ----- Brand Colors -----
val PrimaryGreen = Color(0xFF2D4A3E)
val AccentOrange = Color(0xFFFF8C42)

/**
 * 日历「选中日」圆底的配色变迁（账单页 `CalendarView` 的 DayCell）：
 * 初始 = AccentOrange 实色 + 白字；期间试过浅橙底（#FFD9C4 / #FFC6A1，两轮校准）
 * + 深橙数字、白描边、深色圆点变体，均被用户否掉。2026-10-11 定稿＝**回归初始**：
 * AccentOrange 实色底 + 白字（用户「恢复到初始差不多的状态」），圆点恒用红/绿原色。
 * 用**实色**而非 alpha：深色主题下 alpha 叠的是暗卡底，会变成浑浊的深棕。
 */

// ----- Status Colors -----
val StatusHeld = Color(0xFF34A853)
val StatusAway = Color(0xFFFF9800)
val StatusRemoved = Color(0xFF9E9E9E)
val StatusActive = StatusHeld
val Success = StatusHeld
val StatusRetired = StatusRemoved
val StatusLost = Color(0xFFEA4335)

/**
 * 收入绿的「彩底版」：给青卡（净资产）这类饱和底色用——收入数字与上涨箭头。
 *
 * [IncomeGreen] 压在 #0891B2 上只有 1.02:1，等于看不见；这支是 2.54:1
 * （渐变右端最差 2.06:1）。超支那侧配过一支同亮度的浅粉，用户明确否决（2026-11-02），
 * 深红 [StatusLost] 保持原样，别再顺着「成对」的思路加回来。
 */
val IncomeGreenLight = Color(0xFF8FE8C0)
val StatusSold = Color(0xFFFBBC04)

/**
 * 「清出 / 退役」的**操作**强调色（不是状态色）。
 *
 * 原实现复用 [StatusRemoved]（#9E9E9E）：同一个灰既做实心按钮底色、又做选中 chip 的文字色。
 * 问题不在「灰」而在「浅」——#9E9E9E 在白底只有 2.68:1，连非文本组件 3:1 的门槛都没过，
 * 实心浅灰＋白字恰好是 Material「禁用」的标准视觉，用户反馈「看着以为不能点击」。
 *
 * 改用**深**炭灰（带一点冷调的墨灰，与 PrimaryGreen 的深绿同一沉稳语气）：深底白字是
 * 「重操作」的常规表达，绝不会被读成禁用；也能和「丢失红 / 售出橙」形成深色 vs 彩色的清晰对照。
 * 状态徽章仍用 [StatusRemoved] 的浅灰：状态该中性，操作该重。
 *
 * 对比度（实测）：亮色 #37474F 白底 9.65:1、白字压底 9.65:1、15% 淡底 7.50:1；
 * 暗色必须换亮一档 [StatusRetiredAccentDark] #78909C，否则深炭压深色界面边界糊掉
 * （压 #1E1E1E 4.98:1、15% 淡底 4.02:1）。
 */
val StatusRetiredAccent = Color(0xFF37474F)
val StatusRetiredAccentDark = Color(0xFF78909C)

/**
 * 状态按钮「实心填充＋白字」的碳灰（清出）。**绿和橙不另造色值**：
 * 直接把语义主色搬上来——绿用 [StatusHeld]、橙用 [AccentOrange]（日历选中日那颗）。
 *
 * 2026-12-14 走过两轮弯路：① 自造 #F08900（H=34°，比日历橙 H=23° 偏黄 11°）；
 * ② 改成同色相但压明度 #F96D10（H=24°，明度比日历橙低 11 点）→ 用户拿截图实测仍是
 * 「和日历的橙不一样」。**教训：说「跟随主色」就必须是同一个 hex，色相同、明度不同一样会被看出来。**
 * 代价是白字对比只有 3.06 / 2.31:1（不达 AA），这是用户在「一致/好看」与对比度之间选的，
 * 别再自动加深或另造中间档。
 */
val StatusRetiredSolid = Color(0xFF37474F)

/**
 * 「日均成本」主数字用的深橙。品牌橙 [AccentOrange] #FF8C42 在白底只有 2.31:1，
 * 而详情页把它做成 27~31px 的主数字（大字 AA 门槛 3:1），必须深一档：这支 3.09:1，
 * 色相不变、观感几乎一样。别拿 [AccentOrange] 直接当大号数字用。
 */
val AccentOrangeDeep = Color(0xFFE46E22)

/**
 * 成色四档语义色（全新 / 良好 / 一般 / 较差），按质量递减走 绿→蓝→橙→红 四相，
 * 每档文字用**深色本体**（14sp Medium 文字需 ≥4.5:1），底用同色 12% 淡底。
 *
 * 不用浅语义色（StatusHeld #34A853 等）直接当文字：它们压在淡底上只有 1.8–2.7:1，
 * 会重蹈状态按钮「同色淡底 + 同色字」看不清的坑。四色对白底 5.38~5.80:1、对各自淡底 4.56~4.85:1。
 */
val ConditionNew = Color(0xFF1B7A3F) // 全新：深绿
val ConditionGood = Color(0xFF1565C0) // 良好：深蓝
val ConditionFair = Color(0xFFA34E00) // 一般：深橙
val ConditionPoor = Color(0xFFC5221F) // 较差：深红

/**
 * 物品「现值」数字色：和购入的 IncomeGreen、折旧的 AccentOrange 形成 绿/蓝/橙 三色对照，
 * 取代原来的深墨（中性色在两格彩色之间读不出「这是现在的价值」）。
 * 用深蓝而非 InfoBlue(#4285F4)：后者在浅灰格底只有 3.33:1，这支 5.36:1 才立得住。
 * 与 ConditionGood 同值但语义独立，便于各自调整（同值不同名是本文件的惯例）。
 */
val ValuationBlue = Color(0xFF1565C0)

// ----- Warning -----
val Warning = Color(0xFFFFBD44)
val DarkWarning = Color(0xFFE8B94A)

// ----- Error -----
val ErrorLight = Color(0xFFEA4335)

// ----- Surface / Background (Light) -----
val BackgroundLight = Color(0xFFF8F6F3)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFF2EFE9)
val NavBarLight = Color(0xFFFBF8F2)

// ----- Surface / Background (Dark) -----
val BackgroundDark = Color(0xFF121212)
val SurfaceDark = Color(0xFF1E1E1E)
val SurfaceVariantDark = Color(0xFF2A2A2A)
val NavBarDark = Color(0xFF1E1E1E)

// ----- Text Colors (Light) -----
val TextPrimaryLight = Color(0xFF1C1B1F)
val TextSecondaryLight = Color(0xFF7A7570)
val TextTertiaryLight = Color(0xFFB0ABA5)

// ----- Text Colors (Dark) -----
val TextPrimaryDark = Color(0xFFE8E8E8)
val TextSecondaryDark = Color(0xFFABABAB)
val TextTertiaryDark = Color(0xFF8A8580)

// ----- Dark Theme Brand Colors -----
val DarkSecondary = Color(0xFFF0A060)
val DarkSuccess = Color(0xFF66D98D)
val ErrorDark = Color(0xFFFF6B6B)

// ----- Outline -----
val OutlineLight = Color(0xFFD0CBC5)
val OutlineDark = Color(0xFF4A4540)

// ----- Module Tint Colors (Light) -----
val AssetTint = Color(0xFFE8EFF5)
val BillTint = Color(0xFFFFF8EE)
val GoalTint = Color(0xFFEAF4EC)
val AnniversaryTint = Color(0xFFFFF0EE)
val MomentTint = Color(0xFFF4EFFE)

// ----- Module Tint Colors (Dark) -----
val AssetTintDark = Color(0xFF1A2A36)
val BillTintDark = Color(0xFF2E261A)
val GoalTintDark = Color(0xFF1A2E20)
val AnniversaryTintDark = Color(0xFF2E1A1C)
val MomentTintDark = Color(0xFF221A30)

// ----- Chart Colors -----
val ChartColors = listOf(
    Color(0xFFE8D5B7),
    AccentOrange,
    StatusActive,
    Color(0xFF4285F4),
    Color(0xFFFBBC04),
    Color(0xFFEA4335),
    Color(0xFF9C27B0),
    Color(0xFF00BCD4)
)

// ----- Utility Colors -----
val ExpenseRed = Color(0xFFEA4335)
val IncomeGreen = Color(0xFF34A853)
val InfoBlue = Color(0xFF4285F4)
val Purple = Color(0xFF9C27B0)
val DeepOrange = Color(0xFFFF6D00)
val Amber = Color(0xFFFBBC04)
val Brown = Color(0xFF795548)

// ----- 设置页「多巴胺」装饰色 -----
// 设置页的图标/分区标题按视觉节奏上色（活泼、多彩），**不是**归属语义——
// 归属语义归模块色（见下方 Module*），数据身份归分类/模板色；这里只负责好看。
// 用途固定：菜单项、分区标题、统计小图标；不要拿它们去表达任何状态或归属。
//
// 色阶刻意压在「既有强调色（S≈84%/L≈55%）与模块色（S≈70%/L≈40%）之间」（S≈76%/L≈54%）：
// 初版用 500 级（S 91.7%/L 58.7%）在真机偏刺眼，按色相家族分别定亮度后收敛——
// 暖色（珊瑚/琥珀/粉/紫）L≈54~58%，冷色（薄荷/天蓝）L≈45~52%，同族之间读起来才是一套。
// 琥珀与薄荷再深一档：它们在浅色底（#F8F6F3）上原为 2.0:1，低于图标 3:1 的可读线；
// 现取值两边都达标（浅色 3.6/3.8、深色 4.6/4.4）。
val DopamineCoral = Color(0xFFE44444)
val DopamineAmber = Color(0xFFB57C00)
val DopamineMint = Color(0xFF0C9482)
val DopamineSky = Color(0xFF289AE2)
val DopamineViolet = Color(0xFF7D45E3)
val DopaminePink = Color(0xFFE5437A)

// ----- Module Theme Colors -----
val ModuleHome = Color(0xFF0891B2)
val ModuleBill = Color(0xFFA67A00)
val ModuleLife = Color(0xFFC2185B)
val ModuleSettings = Color(0xFF607D8B)
val ModuleItem = Color(0xFF2A6BAB)

// ----- Life Module Category Colors -----
// 蓝 / 紫 / 绿 / 青四色系，主色提亮增艳；浅辅助底见 design-spec §1.7.1。
val LifePlan = Color(0xFF2B6FE0) // 亮蓝：计划/蓝图
val LifeTime = Color(0xFF9A4FD0) // 亮紫（偏品红，小圆点上与蓝更易区分）
val LifeRecord = Color(0xFF1FA870) // 亮绿：记录/档案
val LifeTrack = Color(0xFF0097A7) // 深青：追踪（与追踪模板身份色 #26C6DA 同族，压深保对比度）

// ----- Life Module Preset Template Colors -----
/**
 * 模板身份色唯一真源（总纲 §5.2，2026-09-20 定案 26）：按 6 领域族分配，
 * key = 内置模板 icon（与 LifeDataSeeder.lifeTemplateSeeds 的身份标识一致）。
 * 种子写入 DB 的 color 与下面所有 LifeXxx 常量都从这张表取值，
 * 「宫格」与「列表页」在类型层面不可能不一致。
 * 注意：给内置模板换 icon 时必须同步这里，否则取到灰色兜底。
 */
val LifeTemplateIdentityHex: Map<String, String> = mapOf(
    "savings" to "#EC407A", // 存钱计划（钱）
    "shopping_cart" to "#FF7043", // 购物计划（钱）
    "subscriptions" to "#FFB300", // 订阅记录（钱）
    "checklist" to "#5C6BC0", // 待办（事）
    "calendar_month" to "#3F51B5", // 打卡（事）
    "celebration" to "#EF5350", // 纪念日（日子）
    "cake" to "#F06292", // 生日（日子）
    "timer_off" to "#FFCA28", // 倒计时（日子）
    "trending_up" to "#AB47BC", // 正数日（日子）
    "book" to "#7E57C2", // 日记（心）
    "mood" to "#FFA726", // 心情（心）
    "menu_book" to "#26A69A", // 阅读（远方与成长）
    "flight" to "#66BB6A", // 旅行计划（远方与成长）
    "school" to "#29B6F6", // 学习计划（远方与成长）
    "BarChart" to "#42A5F5", // 周报月报（系统型）
    "timer" to "#00ACC1", // 专注（系统型）
    "fitness_center" to "#00897B", // 身体记录（身体，§5.3 新增）
    "build" to "#8D6E63", // 物品维护（家物，§5.3 新增）
    "track" to "#26C6DA", // 记录追踪（事，累计型记录，2026-12-29 新增）
    // 单一真源取自 BuiltinGoalTemplate.COLOR（迁移与种子共用的那枚常量），
    // 避免「种子色」与「迁移插入色」两处手抄同一串 hex 而静默漂移
    "flag" to BuiltinGoalTemplate.COLOR // 目标（同设置页统计条的珊瑚色，v1.4.2 新增）
)

/** 取内置模板身份色（hex 字符串，DB 存储用）；未知 icon 返回 null。 */
fun lifeTemplateIdentityHex(icon: String): String? = LifeTemplateIdentityHex[icon]

/** 取内置模板身份色；未知 icon 返回 null。 */
fun lifeTemplateIdentityColor(icon: String): Color? =
    LifeTemplateIdentityHex[icon]?.let { Color(0xFF000000L or it.removePrefix("#").toLong(16)) }

private fun identity(icon: String): Color = lifeTemplateIdentityColor(icon)!!

val LifeSaving = identity("savings")
val LifeShopping = identity("shopping_cart")
val LifeTravel = identity("flight")
val LifeReading = identity("menu_book")
val LifeStudy = identity("school")
val LifeTodo = identity("checklist")
val LifeCountdown = identity("timer_off")
val LifeCountUp = identity("trending_up")
val LifeBirthday = identity("cake")
val LifeAnniversary = identity("celebration")
val LifeHabit = identity("calendar_month")
val LifeMoodColor = identity("mood")
val LifeJournal = identity("book")
val LifeFocus = identity("timer")
val LifeSubscription = identity("subscriptions")
val LifeReport = identity("BarChart")
val LifeAmber = Color(0xFFE8A848)
val RatingStar = Color(0xFFFFCA28)

// ----- Mood Colors -----
val LifeMoodHappy = Color(0xFFFFCA28)
val LifeMoodNormal = Color(0xFF78909C)
val LifeMoodUpset = Color(0xFF5C6BC0)
val LifeMoodSad = Color(0xFFEF5350)
val LifeMoodAngry = Color(0xFFE53935)

// ----- Category Colors -----
val CatLightGreen = Color(0xFF7CB342)
val CatRed = Color(0xFFD32F2F)
val CatOrange = Color(0xFFF4511E)
val CatLime = Color(0xFFC0CA33)
val CatTeal = Color(0xFF00897B)
val CatWarmGray = Color(0xFF8D6E63)
val CatBlueGray = Color(0xFF546E7A)
val CatLightPurple = Color(0xFFCE93D8)
val CatPink = Color(0xFFF48FB1)
val CatGold = Color(0xFFFFD54F)
val CatRose = Color(0xFFE91E63)
val CatSkyBlue = Color(0xFF29B6F6)
val CatMint = Color(0xFF4DB6AC)
val CatPeach = Color(0xFFFFAB91)

// ----- Bright Category Colors (supplement) -----
val CatBrightRed = Color(0xFFE57373)
val CatBrightTeal = Color(0xFF4DD0E1)
val CatIndigo = Color(0xFF7986CB)
val CatWarmRose = Color(0xFFFF80AB)
val CatFreshGreen = Color(0xFF66BB6A)
val CatBrightBlue = Color(0xFF64B5F6)
val CatBrightPink = Color(0xFFF06292)
val CatBrightPurple = Color(0xFFBA68C8)

// ----- Gray Scale -----
val Gray100 = Color(0xFFF5F5F5)
val Gray400 = Color(0xFFBDBDBD)

// ----- 堆叠占比条（§3.5.1「分类占比 · MULTI_SELECT + TAG 皮」）-----
/**
 * 占比段配色，**顺序取用**（设计稿 dtl_02「食品 42 / 日用 30 / 宠物 28」实测：
 * 橙 → 琥珀 → 紫；dtl_15「餐饮 / 交通 / 购物 / 其他」再补一档天蓝）。
 * 只做区分，不承担状态语义；超过 4 段循环复用。
 */
val SharePalette = listOf(
    Color(0xFFFF7043),
    Color(0xFFFFB300),
    Color(0xFFAB47BC),
    Color(0xFF29B6F6)
)

// ----- Composable helpers -----
@Composable
fun assetTint() = if (LocalIsDarkTheme.current) AssetTintDark else AssetTint

@Composable
fun billTint() = if (LocalIsDarkTheme.current) BillTintDark else BillTint

@Composable
fun goalTint() = if (LocalIsDarkTheme.current) GoalTintDark else GoalTint

@Composable
fun anniversaryTint() = if (LocalIsDarkTheme.current) AnniversaryTintDark else AnniversaryTint

@Composable
fun momentTint() = if (LocalIsDarkTheme.current) MomentTintDark else MomentTint

// ----- Life Module Tint Colors -----
@Composable
fun lifePlanTint() = if (LocalIsDarkTheme.current) Color(0xFF121E33) else Color(0xFFE8F0FC)

@Composable
fun lifeTimeTint() = if (LocalIsDarkTheme.current) Color(0xFF231830) else Color(0xFFF3EAF9)

@Composable
fun lifeRecordTint() = if (LocalIsDarkTheme.current) Color(0xFF132822) else Color(0xFFE6F5EF)

@Composable
fun lifeTrackTint() = if (LocalIsDarkTheme.current) Color(0xFF0D272B) else Color(0xFFE0F4F6)

// ----- Vault Module Tint Colors (密码本) -----
@Composable
fun vaultTint() = if (LocalIsDarkTheme.current) Color(0xFFD0BCFF) else Color(0xFF6750A4)
