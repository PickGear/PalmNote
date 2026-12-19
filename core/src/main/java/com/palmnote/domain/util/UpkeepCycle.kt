package com.palmnote.domain.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.time.ZoneId

/**
 * 「周期维护」类条目（内置「物品维护」模板：滤芯 / 牙刷 / 滤网…）的**到期日**计算。
 *
 * 语义：`boughtAt`（更换日期）是**起点**，`cycle`（更换周期，天）是间隔，
 * 到期日 = `boughtAt + cycle`。三次提醒口径必须同源：
 * - `LifeDailyCheckWorker.upkeepReminderFor`（通知）
 * - `LifeBoardItemRepository.mirrorExecutionColumns`（`dueDate` 索引）
 * - `LifeBoardItemRow.effectiveDueMillis`（首页逾期 / 当日安排 / 月历）
 *
 * 2026-12-14 修：此前 `mirrorExecutionColumns` 取模板里第一个 DATE 字段当 `dueDate`，
 * 而物品维护的第一个 DATE 正是 `boughtAt` —— 于是**买回来当天就算逾期**
 * （牙刷 11-14 换的、周期 30 天，10 天后就被挂进逾期区）。
 */
const val UPKEEP_START_KEY = "boughtAt"
const val UPKEEP_CYCLE_KEY = "cycle"

private val upkeepJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

/**
 * 周期维护条目的到期毫秒；不是周期维护条目（缺 `boughtAt` / `cycle` 非正数 / 日期解析失败）返回 null，
 * 调用方据此保留原 `dueDate`。
 *
 * `cycle` 是 DURATION 字段，单位由模板声明为「天」（见 `LifeDataSeeder` 物品维护的 fieldsConfig），
 * 与 Worker 的 `plusDays(cycle)` 同一口径。
 */
fun upkeepDueMillisOrNull(
    fieldsData: String,
    zone: ZoneId = ZoneId.systemDefault()
): Long? {
    // 空串 / 非 JSON 一律由 runCatching 兜成 null（不单列 isBlank 分支，return 数受 detekt 限制）。
    val obj = runCatching { upkeepJson.parseToJsonElement(fieldsData).jsonObject }.getOrNull()
        ?: return null
    val startMs = DateUtils.parseDateValueOrNull((obj[UPKEEP_START_KEY] as? JsonPrimitive)?.contentOrNull)
        ?: return null
    val cycleDays = (obj[UPKEEP_CYCLE_KEY] as? JsonPrimitive)?.contentOrNull
        ?.toDoubleOrNull()?.toLong()?.takeIf { it > 0 }
        ?: return null
    return DateUtils.millisToLocalDate(startMs).plusDays(cycleDays)
        .atStartOfDay(zone).toInstant().toEpochMilli()
}
