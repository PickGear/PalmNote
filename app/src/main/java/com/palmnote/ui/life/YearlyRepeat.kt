package com.palmnote.ui.life

import com.palmnote.data.worker.nextLunarBirthday
import java.time.LocalDate

/**
 * 「每年重复」的读数语义（生日 / 纪念日这类）。
 *
 * ## 为什么需要它
 *
 * 「下一次周年」的算法此前**只活在提醒 Worker 里**：提醒会在生日前 N 天响，
 * 但**记录本身不滚** —— 生日过去之后，详情页和卡片的「剩余天数」仍按当年那个已过去的日期算，
 * 读数是负的，而标签还写着「剩余天数」。倒数日品类（Days Matter 等）把「重复与否」
 * 做成事件的显式属性，这也正是本品类用户的默认期待。
 *
 * ## 一条硬约束：口径必须与提醒**共用**
 *
 * 本文件的 [nextYearlyOccurrence] 与 `LifeDailyCheckWorker.checkBirthdayReminders` 必须给出
 * **同一个日期**。两处一旦漂移，就会出现「提醒说还有 3 天、详情页说还有 368 天」这种自相矛盾 ——
 * 所以农历分支直接复用 Worker 里那份 `nextLunarBirthday`，公历分支的 2/29 处理也照抄其口径。
 */
internal data class YearlyRepeat(val lunar: Boolean)

/**
 * 下一次周年（**含今天**：今天就是周年日则返回今天）。
 *
 * - 农历：走 [nextLunarBirthday]（按农历月-日反算今年，已过则滚到明年，保留闰月语义）；
 * - 公历：`withYear` 平移到今年，已过则 +1 年；2/29 在平年落到 2/28（避免抛异常）；
 * - 农历反算失败（如当年无对应闰月）：**回退公历口径**而不是放弃 —— 提醒路径同样这么处理，
 *   宁可早一天也不静默丢掉。
 */
internal fun nextYearlyOccurrence(anchor: LocalDate, today: LocalDate, lunar: Boolean): LocalDate {
    if (lunar) nextLunarBirthday(anchor, today)?.let { return it }
    val thisYear = try {
        anchor.withYear(today.year)
    } catch (_: java.time.DateTimeException) {
        LocalDate.of(today.year, 2, 28)
    }
    return if (thisYear.isBefore(today)) thisYear.plusYears(1) else thisYear
}

/**
 * 条目 fieldsData 里的 `lunar` 开关（生日 / 纪念日模板才有）；解析不出按公历。
 * 仪表盘倒数卡与计数器组件共用这一个解析，口径不再各写各的。
 */
internal fun fieldsDataLunarFlag(fieldsData: String): Boolean = runCatching {
    val obj = kotlinx.serialization.json.Json.parseToJsonElement(fieldsData)
        .let { it as? kotlinx.serialization.json.JsonObject }
    parseLunarFlag((obj?.get("lunar") as? kotlinx.serialization.json.JsonPrimitive)?.content)
}.getOrDefault(false)

/**
 * 从 fieldsConfig 的第一个 DATE 字段读出原始生日日期。
 * 倒计时徽标与「日期副行」共用这一步，避免两处各解析一遍 JSON。
 */
private fun yearlyBirthDate(fieldsConfig: String, fieldsData: String): LocalDate? = runCatching {
    val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
    val configs = json.decodeFromString<List<com.palmnote.domain.model.FieldConfig>>(fieldsConfig)
    val dateKey = configs.firstOrNull { it.type == com.palmnote.domain.model.FieldType.DATE }?.key
        ?: return null
    val obj = json.decodeFromString<kotlinx.serialization.json.JsonObject>(fieldsData)
    val raw = (obj[dateKey] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return null
    val date = com.palmnote.domain.util.DateUtils.parseDateValueOrNull(raw) ?: return null
    java.time.Instant.ofEpochMilli(date)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
}.getOrNull()

/**
 * 「每年重复」卡片的**下次发生日期**（用于卡片副行「12月20日 周六」）。
 * 与倒计时徽标同源：同一个生日、同一个农历开关、同一个 nextYearlyOccurrence。
 */
internal fun yearlyNextDate(
    fieldsConfig: String,
    fieldsData: String,
    today: LocalDate
): LocalDate? = runCatching {
    yearlyBirthDate(fieldsConfig, fieldsData)?.let { birth ->
        nextYearlyOccurrence(birth, today, fieldsDataLunarFlag(fieldsData))
    }
}.getOrNull()

/**
 * 「每年重复」卡片的**倒计时天数**（0 = 就是今天）：
 * 从 fieldsConfig 找第一个 DATE 字段读值，按农历开关滚到下一次周年。
 * 无日期字段 / 解析不出 → null（不画徽标）。
 *
 * 这里只给天数、不给文案：文案必须由 UI 走 `stringResource`（见 `life_yearly_today` /
 * `life_yearly_in_days`）。此前返回硬编码中文「今天」「80 天」，英文界面会整块显示中文；
 * 首页还要靠 `if (badge == "今天")` 这种「拿文案当哨兵」的写法判断要不要补「后」——
 * 一旦文案本地化，那个比较就静默失效，变成「Today 后」。
 */
internal fun yearlyCountdownDays(
    fieldsConfig: String,
    fieldsData: String,
    today: LocalDate
): Long? = yearlyNextDate(fieldsConfig, fieldsData, today)?.let { next ->
    java.time.temporal.ChronoUnit.DAYS.between(today, next)
}
