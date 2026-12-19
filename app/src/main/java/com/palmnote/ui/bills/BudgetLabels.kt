package com.palmnote.ui.bills

import android.content.Context
import androidx.annotation.StringRes
import com.palmnote.app.R
import com.palmnote.domain.model.BudgetPeriod
import com.palmnote.domain.model.BudgetProgress
import com.palmnote.domain.model.BudgetScope

/**
 * 预算的展示名。**普通函数而不是 @Composable**：同样的措辞要在两个地方用——
 * 界面（Compose）与通知（Worker，没有 Compose 上下文），各写一份必然会漂。
 */

/** 周期的短标签（本周 / 本月 / 本年）。 */
fun budgetPeriodLabel(context: Context, period: BudgetPeriod): String = context.getString(
    when (period) {
        BudgetPeriod.WEEK -> R.string.budget_period_week
        BudgetPeriod.MONTH -> R.string.budget_period_month
        BudgetPeriod.YEAR -> R.string.budget_period_year
    }
)

/**
 * 规则视角的周期名（「每周 / 每月 / 每年」），只给**设置弹窗**用。
 *
 * 与 [budgetPeriodLabel]（「本周 / 本月 / 本年」）分开是刻意的：
 * - 页签和卡片标题回答「看哪一期」，用「本周」；
 * - 弹窗回答「这条规则多久生效一次」，用「每周」。
 *
 * 预算在库里是**长期规则**（没有年月字段，每期用同一个额度重算），
 * 弹窗若还写「本周总预算」，会被读成「只对本周有效」——用户自然会问要不要每周重建。
 */
fun budgetRecurringPeriodLabel(context: Context, period: BudgetPeriod): String = context.getString(
    when (period) {
        BudgetPeriod.WEEK -> R.string.budget_period_each_week
        BudgetPeriod.MONTH -> R.string.budget_period_each_month
        BudgetPeriod.YEAR -> R.string.budget_period_each_year
    }
)

/**
 * 环比前缀的字符串资源（较上周同期 / 较上月同期 / 较去年同期），跟着预算自己的周期走。
 *
 * 环比比的是上一期**同期**：周预算对上周、月预算对上月、年预算对去年。前缀若写死「较上月」，
 * 自动口径选中周预算时卡面就会出现「本周总预算」配「较上月 ↓ 12%」这种自相矛盾的两行。
 * 「同期」两个字不能省：本期支出只算到今天，不写明的话会被读成「跟上期全额比」。
 */
@StringRes
fun budgetTrendPrefixRes(period: BudgetPeriod): Int = when (period) {
    BudgetPeriod.WEEK -> R.string.budget_card_trend_prefix_week
    BudgetPeriod.MONTH -> R.string.budget_card_trend_prefix_month
    BudgetPeriod.YEAR -> R.string.budget_card_trend_prefix_year
}

/**
 * 分类名的显示值：内置分类走既有本地化映射（`category_food` 等），
 * 自定义分类没有映射就原样显示。存库始终是中文 key（与 bills.category 对齐）。
 */
fun budgetCategoryDisplayName(context: Context, category: String): String =
    getLocalizedCategoryName(category)?.let { context.getString(it) } ?: category

/**
 * 一条预算的名字：「本月总预算」「本月「餐饮」预算」「本月「旅行账本」预算」。
 *
 * 账本名从 [bookNames] 取；账本已删（预算残留指向不存在的账本）时退化成「某账本」，
 * 不把 id 直接印给用户看。
 */
fun budgetLabel(context: Context, progress: BudgetProgress, bookNames: Map<Long, String>): String {
    val period = budgetPeriodLabel(context, progress.budget.periodEnum)
    return when (progress.budget.scopeEnum) {
        BudgetScope.TOTAL -> context.getString(R.string.budget_label_total, period)
        BudgetScope.CATEGORY -> context.getString(
            R.string.budget_label_category,
            period,
            budgetCategoryDisplayName(context, progress.budget.category.orEmpty())
        )
        BudgetScope.BOOK -> context.getString(
            R.string.budget_label_book,
            period,
            bookNames[progress.budget.bookId] ?: context.getString(R.string.budget_label_book_missing)
        )
    }
}
