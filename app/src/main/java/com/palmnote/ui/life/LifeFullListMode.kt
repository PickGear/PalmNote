package com.palmnote.ui.life

/**
 * 首页各卡的全量视图模式。
 *
 * 只承载「从哪张卡进来」，不是新的数据口径：各模式的过滤逻辑仍由
 * [LifeCalendarViewModel] 的同一份派生数据提供，避免完整页与首页出现两套定义。
 */
enum class LifeFullListMode(val routeValue: String) {
    OVERDUE("OVERDUE"),
    AGENDA("AGENDA"),
    UNSCHEDULED("UNSCHEDULED"),
    /** 全部记录：生活事件卡 / 最近记录卡的「查看全部」入口（数据源 boardRows，不是当日安排）。 */
    ALL_RECORDS("ALL_RECORDS");

    companion object {
        fun fromRouteValue(value: String): LifeFullListMode? =
            entries.firstOrNull { it.routeValue == value }
    }
}
