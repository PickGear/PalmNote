package com.palmnote.domain.util

object BuiltinTemplates {
    const val SUBSCRIPTION_KEYWORD = "订阅"

    /** 模板 `category` 字段的取值（全仓唯一真源）：计划 / 时间 / 记录。 */
    const val PLAN_CATEGORY = "计划"
    const val TIME_CATEGORY = "时间"

    /**
     * 「记录」分类键（模板 `category` 字段的三个取值之一：计划 / 记录 / 时间）。
     *
     * 语义：**记录类＝「某天发生过什么」**（打卡 / 心情 / 日记 / 专注 / 身体记录 / 订阅），
     * 其日期是「记录发生日」而非「截止日」——所以：
     * - 写入时若无日期字段，以 `createdAt` 兜底 `dueDate`（见 `LifeItemRepositoryImpl.recordFallbackDueDate`）；
     * - **不参与逾期**（逾期是「计划 / 时间」才有的概念）。
     */
    const val RECORD_CATEGORY = "记录"

    /**
     * 「追踪」分类键（第四分类，随记录追踪独立成类新增）。
     *
     * 语义：**追踪类＝「某件事累计发生过几次」**——事项（父条目，无字段无日期）→
     * 事件（子条目，dueDate=发生日、fieldsData.note=说明）两级结构；与「记录」的差别：
     * 记录是「某天发生过什么」（一条记录一天、日期即语义），追踪的事项本身无日期，
     * 统计与补记都发生在事件层。创建入口统一走「事项库」面板（重名拦截）。
     */
    const val TRACK_CATEGORY = "追踪"

    /**
     * 四个分类的**完整取值**，顺序即首页分类入口的顺序（计划 / 时间 / 记录 / 追踪）。
     *
     * 用途：模板编辑器把它当**封闭选项**（此前分类是自由输入框，用户能造出「理财」这类
     * 分类，而首页只认分类卡 —— 造出来的模板没有任何入口，真机反馈
     * 「新建自定义模板不生效」即此）；保存前也用它做归一，把历史自造分类收敛回来。
     */
    val ALL_CATEGORIES = listOf(PLAN_CATEGORY, TIME_CATEGORY, RECORD_CATEGORY, TRACK_CATEGORY)
}
