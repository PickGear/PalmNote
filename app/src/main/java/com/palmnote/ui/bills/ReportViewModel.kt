package com.palmnote.ui.bills
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.palmnote.data.db.dao.CategoryTotal
import com.palmnote.data.db.dao.DailySummary
import com.palmnote.data.db.dao.ExpenseBreakdown
import com.palmnote.data.db.dao.MonthTotal
import com.palmnote.data.db.entity.CategoryConfig
import com.palmnote.domain.model.BillType
import com.palmnote.domain.repository.BillRepository
import com.palmnote.domain.repository.groupToDailySummaries
import com.palmnote.domain.util.DateUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar


@Stable
data class ReportData(
    val totalExpense: Long = 0,
    val totalIncome: Long = 0,
    val billCount: Int = 0,
    val avgDaily: Double = 0.0,
    val categories: List<CategoryTotal> = emptyList(),
    val dailySummary: List<DailySummary> = emptyList(),
    val monthlyTrend: List<MonthTotal> = emptyList(),
    /** 其中已报销回来的金额（分）。净支出 = [totalExpense] - [reimbursed]。 */
    val reimbursed: Long = 0,
    /** 当前统计口径内原币种非本位币的账单笔数。 */
    val foreignBillCount: Int = 0
) {
    /** 真正自己掏的钱：垫付的报销款不该算进个人支出。 */
    val netExpense: Long get() = (totalExpense - reimbursed).coerceAtLeast(0L)
}

@Stable
data class ReportState(
    val periodTab: Int = 1,
    val incomeExpenseTab: Int = 0,
    val currentYearMonth: String = DateUtils.getCurrentYearMonth(),
    val currentYear: String = Calendar.getInstance().get(Calendar.YEAR).toString(),
    val weekStart: Long = DateUtils.getWeekStart(),
    val weekEnd: Long = DateUtils.getWeekEnd(),
    val data: ReportData = ReportData(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val selectedBookId: Long = -1L
)
@HiltViewModel
class ReportViewModel @Inject constructor(
    private val billRepository: BillRepository,
    private val cachedCategoryConfigs: @JvmSuppressWildcards StateFlow<List<CategoryConfig>>,
    private val accountBookRepository: com.palmnote.domain.repository.AccountBookRepository,
    private val preferencesManager: com.palmnote.data.datastore.PreferencesManager
) : ViewModel() {

    private val _state = MutableStateFlow(ReportState())
    val state: StateFlow<ReportState> = _state.asStateFlow()

    val categoryConfigs: StateFlow<List<CategoryConfig>> = cachedCategoryConfigs

    private var dataJob: Job? = null
    private var hasLoadedOnce = false

    init { loadData() }

    fun setPeriodTab(tab: Int) { _state.value = _state.value.copy(periodTab = tab); loadData() }
    fun setIncomeExpenseTab(tab: Int) { _state.value = _state.value.copy(incomeExpenseTab = tab); loadData() }
    fun setSelectedBookId(bookId: Long) {
        if (_state.value.selectedBookId == bookId) return  // 同值重复设置会触发一次多余的整页重载
        _state.value = _state.value.copy(selectedBookId = bookId)
        loadData()
    }

    /**
     * 查询口径：演示模式下强制钉到示例账本。
     *
     * 全账本 DAO 查询没有 `isDemo` 维度（月度收入是唯一例外），演示模式选「全部账本」时
     * 会把真实账单混进来，出现「收入只算演示、支出/笔数算全部」的撕裂口径。
     * 走 ByBook 分支后，周/月/年三套报表天然只剩示例账本的数据。
     *
     * 演示开启但没有示例账本时返回 0（不存在的 id），让各查询得到空集——
     * 展示真实数据比展示空报表更容易误导。
     */
    private suspend fun effectiveBookId(): Long {
        val selected = _state.value.selectedBookId
        if (!preferencesManager.demoMode.first()) return selected
        return accountBookRepository.demoBookId() ?: 0L
    }

    fun previousMonth() {
        // Bug fix: validate format before parsing to avoid IndexOutOfBoundsException
        val parts = _state.value.currentYearMonth.split("-")
        if (parts.size != 2) return
        val year = parts[0].toIntOrNull() ?: return
        val month = parts[1].toIntOrNull() ?: return
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month - 1)
        cal.add(Calendar.MONTH, -1)
        _state.value = _state.value.copy(currentYearMonth = DateUtils.formatYearMonth(cal.timeInMillis))
        loadData()
    }

    fun nextMonth() {
        val parts = _state.value.currentYearMonth.split("-")
        if (parts.size != 2) return
        val year = parts[0].toIntOrNull() ?: return
        val month = parts[1].toIntOrNull() ?: return
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month - 1)
        cal.add(Calendar.MONTH, 1)
        _state.value = _state.value.copy(currentYearMonth = DateUtils.formatYearMonth(cal.timeInMillis))
        loadData()
    }

    fun previousWeek() {
        val cal = Calendar.getInstance().apply { timeInMillis = _state.value.weekStart }
        cal.add(Calendar.WEEK_OF_YEAR, -1)
        _state.value = _state.value.copy(
            weekStart = DateUtils.getWeekStartForDate(cal.timeInMillis),
            weekEnd = DateUtils.getWeekEndForDate(cal.timeInMillis)
        )
        loadData()
    }

    fun nextWeek() {
        val cal = Calendar.getInstance().apply { timeInMillis = _state.value.weekEnd }
        cal.add(Calendar.DAY_OF_MONTH, 1)
        _state.value = _state.value.copy(
            weekStart = DateUtils.getWeekStartForDate(cal.timeInMillis),
            weekEnd = DateUtils.getWeekEndForDate(cal.timeInMillis)
        )
        loadData()
    }

    fun previousYear() {
        _state.update { it.copy(currentYear = (it.currentYear.toIntOrNull()?.minus(1)?.toString() ?: it.currentYear)) }
        loadData()
    }

    fun nextYear() {
        _state.update { it.copy(currentYear = (it.currentYear.toIntOrNull()?.plus(1)?.toString() ?: it.currentYear)) }
        loadData()
    }

    private fun loadData() {
        dataJob?.cancel()
        dataJob = viewModelScope.launch {
            try {
                // 仅首次加载显示 loading，切换选项时直接刷新数据避免卡顿
                _state.update { if (hasLoadedOnce) it.copy(error = null) else it.copy(isLoading = true, error = null) }
                val s = _state.value
                val isExpense = s.incomeExpenseTab == 0
                when (s.periodTab) {
                    0 -> loadWeeklyData(isExpense)
                    1 -> loadMonthlyData(isExpense)
                    2 -> loadYearlyData(isExpense)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }

    private suspend fun loadWeeklyData(isExpense: Boolean) {
        val s = _state.value.weekStart; val e = _state.value.weekEnd
        val bookId = effectiveBookId()
        val isAllBooks = bookId == -1L
        try {
            combine(
                if (isAllBooks) billRepository.getWeeklyBillCount(s, e) else billRepository.getWeeklyBillCountByBook(bookId, s, e),
                if (isAllBooks) {
                    billRepository.getWeeklyExpenseBreakdown(s, e)
                } else {
                    billRepository.getWeeklyExpenseBreakdownByBook(bookId, s, e)
                },
                if (isAllBooks) billRepository.getWeeklyIncome(s, e) else billRepository.getWeeklyIncomeByBook(bookId, s, e),
                if (isAllBooks) {
                    if (isExpense) billRepository.getWeeklyExpenseByCategory(s, e) else billRepository.getWeeklyIncomeByCategory(s, e)
                } else {
                    if (isExpense) billRepository.getWeeklyExpenseByCategoryByBook(bookId, s, e) else billRepository.getWeeklyIncomeByCategoryByBook(bookId, s, e)
                },
                if (isAllBooks) billRepository.getBillsByDateRange(s, e) else billRepository.getBillsByDateRangeByBook(bookId, s, e)
            ) { billCount, expenseBd, income, categories, bills ->
                val daily = bills.groupToDailySummaries()
                val expense = expenseBd?.expense ?: 0L
                // 日均按自然日（周 = 7 天）算：按有账单的天数除会把数字抬高
                val total = if (isExpense) expense else income ?: 0L
                val avg = total.toDouble() / ((e - s) / com.palmnote.domain.util.DateUtils.MILLIS_PER_DAY + 1)
                val baseCurrency = preferencesManager.baseCurrency.first()
                val targetType = if (isExpense) BillType.EXPENSE else BillType.INCOME
                val foreignCount = bills.count {
                    it.type == targetType && !it.currency.equals(baseCurrency, true)
                }
                ReportData(
                    expense, income ?: 0L, billCount, avg, categories, daily,
                    reimbursed = expenseBd?.reimbursed ?: 0L,
                    foreignBillCount = foreignCount
                )
            }.collect { reportData ->
                hasLoadedOnce = true
                _state.update { it.copy(data = reportData, isLoading = false) }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(isLoading = false, error = e.message ?: e.javaClass.simpleName) }
        }
    }

    private suspend fun loadMonthlyData(isExpense: Boolean) {
        val ym = _state.value.currentYearMonth
        val bookId = effectiveBookId()
        val isAllBooks = bookId == -1L
        try {
            combine(
                if (isAllBooks) billRepository.getMonthlyBillCount(ym) else billRepository.getMonthlyBillCountByBook(bookId, ym),
                if (isAllBooks) {
                    billRepository.getMonthlyExpenseBreakdown(ym)
                } else {
                    billRepository.getMonthlyExpenseBreakdownByBook(bookId, ym)
                },
                if (isAllBooks) billRepository.getMonthlyIncome(ym) else billRepository.getMonthlyIncomeByBook(bookId, ym),
                if (isAllBooks) {
                    if (isExpense) billRepository.getExpenseByCategory(ym) else billRepository.getIncomeByCategory(ym)
                } else {
                    if (isExpense) billRepository.getExpenseByCategoryByBook(bookId, ym) else billRepository.getIncomeByCategoryByBook(bookId, ym)
                },
                if (isAllBooks) billRepository.getBillsByMonth(ym) else billRepository.getBillsByBookAndMonth(bookId, ym)
            ) { billCount, expenseBd, income, categories, bills ->
                val daily = bills.groupToDailySummaries()
                val expense = expenseBd?.expense ?: 0L
                // 日均按已过自然日算：当前月取本月已过天数，历史月取整月天数，未来月为 0
                val total = if (isExpense) expense else income ?: 0L
                val parsedYm = java.time.YearMonth.parse(ym)
                val elapsedDays = when {
                    parsedYm.isAfter(java.time.YearMonth.now()) -> 0
                    parsedYm == java.time.YearMonth.now() -> java.time.LocalDate.now().dayOfMonth
                    else -> parsedYm.lengthOfMonth()
                }
                val avg = if (elapsedDays > 0) total.toDouble() / elapsedDays else 0.0
                val baseCurrency = preferencesManager.baseCurrency.first()
                val targetType = if (isExpense) BillType.EXPENSE else BillType.INCOME
                val foreignCount = bills.count {
                    it.type == targetType && !it.currency.equals(baseCurrency, true)
                }
                ReportData(
                    expense, income ?: 0L, billCount, avg, categories, daily,
                    reimbursed = expenseBd?.reimbursed ?: 0L,
                    foreignBillCount = foreignCount
                )
            }.collect { reportData ->
                hasLoadedOnce = true
                _state.update { it.copy(data = reportData, isLoading = false) }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(isLoading = false, error = e.message ?: e.javaClass.simpleName) }
        }
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private suspend fun loadYearlyData(isExpense: Boolean) {
        val year = _state.value.currentYear
        val bookId = effectiveBookId()
        val isAllBooks = bookId == -1L
        val yearStart = java.time.LocalDate.of(year.toIntOrNull() ?: 1970, 1, 1)
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val yearEnd = java.time.LocalDate.of((year.toIntOrNull() ?: 1970) + 1, 1, 1)
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
        val yearBillsFlow = if (isAllBooks) {
            billRepository.getBillsByDateRange(yearStart, yearEnd)
        } else {
            billRepository.getBillsByDateRangeByBook(bookId, yearStart, yearEnd)
        }
        try {
            val expenseBdFlow = if (isAllBooks) {
                billRepository.getYearlyExpenseBreakdown(year)
            } else {
                billRepository.getYearlyExpenseBreakdownByBook(bookId, year)
            }
            val incomeFlow = if (isAllBooks) {
                billRepository.getYearlyIncome(year)
            } else {
                billRepository.getYearlyIncomeByBook(bookId, year)
            }
            val expTrendFlow = if (isAllBooks) {
                billRepository.getYearlyExpenseTrend(year)
            } else {
                billRepository.getYearlyExpenseTrendByBook(bookId, year)
            }
            val incTrendFlow = if (isAllBooks) {
                billRepository.getYearlyIncomeTrend(year)
            } else {
                billRepository.getYearlyIncomeTrendByBook(bookId, year)
            }
            val categoriesFlow = if (isAllBooks) {
                if (isExpense) billRepository.getYearlyExpenseByCategory(year) else billRepository.getYearlyIncomeByCategory(year)
            } else {
                if (isExpense) billRepository.getYearlyExpenseByCategoryByBook(bookId, year) else billRepository.getYearlyIncomeByCategoryByBook(bookId, year)
            }
            combine(
                combine(expenseBdFlow, incomeFlow) { exp, inc -> exp to inc },
                combine(expTrendFlow, incTrendFlow) { expT, incT -> expT to incT },
                categoriesFlow,
                yearBillsFlow
            ) { (expenseBd, income), (expTrend, incTrend), categories, bills ->
                val baseCurrency = preferencesManager.baseCurrency.first()
                val targetType = if (isExpense) BillType.EXPENSE else BillType.INCOME
                val foreignCount = bills.count {
                    it.type == targetType && !it.currency.equals(baseCurrency, true)
                }
                ReportData(
                    expenseBd?.expense ?: 0L, income ?: 0L, 0, 0.0,
                    categories.map { CategoryTotal(it.category, it.total) },
                    emptyList(),
                    if (isExpense) expTrend else incTrend,
                    reimbursed = expenseBd?.reimbursed ?: 0L,
                    foreignBillCount = foreignCount
                )
            }.collect { reportData ->
                hasLoadedOnce = true
                _state.update { it.copy(data = reportData, isLoading = false) }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(isLoading = false, error = e.message ?: e.javaClass.simpleName) }
        }
    }
}
