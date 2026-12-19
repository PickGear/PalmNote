package com.palmnote.ui.bills
import kotlin.jvm.JvmSuppressWildcards
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext

import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.palmnote.app.R
import com.palmnote.data.notify.BudgetAlertNotifier
import com.palmnote.data.db.dao.CategoryTotal
import com.palmnote.data.db.entity.AccountBook
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.Budget
import com.palmnote.domain.model.BudgetProgress
import com.palmnote.data.db.entity.CategoryConfig
import com.palmnote.data.db.entity.ExchangeRate
import com.palmnote.data.db.entity.Wallet
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.repository.ExchangeRateRepository
import com.palmnote.domain.model.Money
import com.palmnote.domain.model.BillType
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.model.PaymentMethod
import com.palmnote.domain.model.toYuanString
import com.palmnote.domain.repository.AccountBookRepository
import com.palmnote.domain.repository.BillRepository
import com.palmnote.domain.repository.BudgetRepository
import com.palmnote.domain.repository.ReimbursementAllocation
import com.palmnote.domain.util.BillMoneyCalculator
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.components.CategoryItem
import com.palmnote.ui.components.toComposeColor
import com.palmnote.ui.components.toImageJson
import com.palmnote.ui.components.toImageList
import androidx.compose.runtime.Stable
import com.palmnote.ui.theme.AppIcon
import android.content.Context
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import android.net.Uri
import java.io.File

@Stable
data class BillState(
    val bills: List<Bill> = emptyList(),
    val filteredBills: List<Bill> = emptyList(),
    val currentYearMonth: String = DateUtils.getCurrentYearMonth(),
    val selectedDay: Int? = null,
    val monthlyExpense: Long = 0,
    val monthlyIncome: Long = 0,
    val expenseByCategory: List<CategoryTotal> = emptyList(),
    val dailySummary: Map<Int, Pair<Long, Long>> = emptyMap(),
    val selectedBookId: Long = AccountBook.ALL_BOOKS_ID,
    val accountBooks: List<AccountBook> = emptyList(),
    val allAccountBooks: List<AccountBook> = emptyList(),
    val wallets: Map<Long, String> = emptyMap(),
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val currentFilter: BillFilter = BillFilter(),
    val showFilterSheet: Boolean = false,
    /** 演示模式：报表入口的账本标签要跟数据口径一致（数据会钉到示例账本）。 */
    val isDemoMode: Boolean = false
)

private data class BillBookPart(
    val walletNames: Map<Long, String>,
    val books: List<AccountBook>,
    val allBooks: List<AccountBook>,
    val isDemo: Boolean
)

private data class BillDataGroup(
    val bills: List<Bill>,
    val expense: Long,
    val income: Long,
    val categories: List<CategoryTotal>
)

@Stable
@kotlinx.serialization.Serializable
data class AddBillFormState(
    val id: Long? = null,
    val amount: String = "",
    val type: BillType = BillType.EXPENSE,
    val category: String = "",
    val subCategory: String = "",
    val note: String = "",
    val date: Long = System.currentTimeMillis(),
    val walletId: Long? = null,
    val toWalletId: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.OTHER,
    val merchant: String = "",
    val location: String = "",
    val tags: String = "",
    val images: String = "",
    val isReimbursable: Boolean = false,
    val isTaxDeductible: Boolean = false,
    /**
     * 收入侧的报销关联：这条收入覆盖了哪些待报销支出。
     * 只在 type=INCOME 且 category=「报销」时有意义，保存时按待报额顺序分摊收入金额。
     */
    val linkedExpenseIds: List<Long> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** 多币种：消费币种（空 = 跟随所选钱包币种）、手填汇率与转账到账金额。 */
    val currency: String = "",
    val rateToWalletInput: String = "",
    val toWalletAmountInput: String = "",
    /** 转账手续费输入（空 = 免费；与转出账户同币种）。 */
    val feeInput: String = "",
    /** 新转账是否同时保存为周期转账规则（编辑已有账单时不展示）。 */
    val recurringTransferEnabled: Boolean = false,
    val recurringFrequency: com.palmnote.domain.model.RecurringFrequency =
        com.palmnote.domain.model.RecurringFrequency.MONTHLY,
    /** 记账页汇率编辑开关：默认关闭（灰色只读，防误触），打开后允许手动修改汇率。 */
    val rateEditable: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val isEditing: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val amountError: String? = null,
    val categoryError: String? = null,
    /**
     * 保存整条失败（数据库/事务出错）时的可见提示。
     *
     * 以前这里只把 [isSaving] 置回 false，用户看到按钮恢复可点、页面没跳走，
     * 会以为「已经记上了」，于是重复记一次或干脆漏记——静默失败比报错更糟。
     */
    val saveError: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
@Suppress("LongParameterList")
class BillViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val savedStateHandle: androidx.lifecycle.SavedStateHandle,
    private val cachedWallets: @JvmSuppressWildcards StateFlow<List<Wallet>>,
    private val cachedCategoryConfigs: @JvmSuppressWildcards StateFlow<List<CategoryConfig>>,
    private val cachedAccountBooks: @JvmSuppressWildcards StateFlow<List<AccountBook>>,
    private val billRepository: BillRepository,
    private val budgetRepository: BudgetRepository,
    private val accountBookRepository: AccountBookRepository,
    private val budgetAlertNotifier: BudgetAlertNotifier,
    private val preferencesManager: PreferencesManager,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val recurringTransferRepository: com.palmnote.domain.repository.RecurringTransferRepository
) : ViewModel() {

    private fun computeMoney(
        form: AddBillFormState,
        wallets: List<Wallet>,
        rates: List<ExchangeRate>,
        base: String
    ): BillMoneyCalculator.BillMoneyResult {
        val wallet = wallets.find { it.id == form.walletId }
        val toWallet = wallets.find { it.id == form.toWalletId }
        val day = java.time.Instant.ofEpochMilli(form.date)
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalDate()
            .toEpochDay()
        return BillMoneyCalculator.compute(
            type = form.type,
            amountRaw = form.amount,
            formCurrency = form.currency,
            walletCurrency = wallet?.currency ?: base,
            baseCurrency = base,
            toWalletCurrency = toWallet?.currency,
            rateToWalletInput = form.rateToWalletInput,
            toWalletAmountInput = form.toWalletAmountInput,
            rates = rates,
            day = day
        )
    }

    private val _formState = MutableStateFlow(AddBillFormState())
    val formState: StateFlow<AddBillFormState> = _formState.asStateFlow()

    private val exchangeRates = MutableStateFlow<List<ExchangeRate>>(emptyList())
    private val baseCurrency = MutableStateFlow(CurrencyMeta.DEFAULT_BASE_CURRENCY)
    val baseCurrencyCode: StateFlow<String> = baseCurrency.asStateFlow()

    /** 记账页金额三层预览：原币 / 账户入账 / 本位币 + 缺汇率提示（响应式随钱包、汇率、日期更新）。 */
    val moneyPreview: StateFlow<BillMoneyCalculator.BillMoneyResult> =
        combine(_formState, cachedWallets, exchangeRates, baseCurrency) { form, wallets, rates, base ->
            computeMoney(form, wallets, rates, base)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            computeMoney(_formState.value, emptyList(), emptyList(), CurrencyMeta.DEFAULT_BASE_CURRENCY)
        )

    init {
        viewModelScope.launch {
            exchangeRateRepository.observeAll().collect { exchangeRates.value = it }
        }
        viewModelScope.launch {
            preferencesManager.baseCurrency.collect { baseCurrency.value = it }
        }
    }

    // 本次会话新建的图片文件（保存成功后统一清理，避免取消编辑留下孤儿文件）
    private val pendingNewFiles = mutableSetOf<String>()

    // ============ Ephemeral state (user actions) ============

    private val _selectedBookId = MutableStateFlow(AccountBook.ALL_BOOKS_ID)

    init {
        // 演示模式：默认「全部账本」会把真实账单一起读出来，落到示例账本上才同口径
        viewModelScope.launch {
            if (preferencesManager.demoMode.first()) {
                accountBookRepository.demoBookId()?.let { _selectedBookId.value = it }
            }
        }
    }
    private val _currentYearMonth = MutableStateFlow(DateUtils.getCurrentYearMonth())
    private val _selectedDay = MutableStateFlow<Int?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _isSearching = MutableStateFlow(false)
    private val _currentFilter = MutableStateFlow(BillFilter())
    private val _showFilterSheet = MutableStateFlow(false)
    private val _searchResults = MutableStateFlow<List<Bill>>(emptyList())

    // ============ Derived reactive data ============

    /**
     * 待报销支出：录入「报销」分类的收入时供勾选关联 + 列表首项提示卡。
     * 提示卡只跟当前账本走：选中具体账本只显示该本的待报销，全部账本才显示全部；
     * 报销管理页与分摊勾选仍走仓库的全局查询，不受此过滤影响。
     */
    val pendingReimbursements: StateFlow<List<Bill>> =
        combine(billRepository.getUnreimbursedBills(), _selectedBookId) { bills, bookId ->
            if (bookId == AccountBook.ALL_BOOKS_ID) bills
            else bills.filter { it.accountBookId == bookId }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wallets: StateFlow<List<Wallet>> = cachedWallets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val presetCategoryOverrides: StateFlow<Map<String, String>> =
        preferencesManager.presetCategoryOverrides
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** 小票纸面样式（明细流水 / 分类汇总），设置页可切换。 */
    val receiptStyle: StateFlow<String> = preferencesManager.receiptStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PreferencesManager.RECEIPT_STYLE_DETAIL)

    val exchangeRateAutoUpdate: StateFlow<Boolean> = preferencesManager.exchangeRateAutoUpdate
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val customExpenseCategories: StateFlow<List<CategoryItem>> = cachedCategoryConfigs
        .map { configs -> configs.filter { it.type == "BILL_EXPENSE" && it.isEnabled }
            .map { CategoryItem(it.name, it.icon.imageVector, it.color.toComposeColor(), it.iconImage) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customIncomeCategories: StateFlow<List<CategoryItem>> = cachedCategoryConfigs
        .map { configs -> configs.filter { it.type == "BILL_INCOME" && it.isEnabled }
            .map { CategoryItem(it.name, it.icon.imageVector, it.color.toComposeColor(), it.iconImage) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCustomExpenseCategories: StateFlow<List<CategoryItem>> = cachedCategoryConfigs
        .map { configs -> configs.filter { it.type == "BILL_EXPENSE" }
            .map { CategoryItem(it.name, it.icon.imageVector, it.color.toComposeColor(), it.iconImage) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCustomIncomeCategories: StateFlow<List<CategoryItem>> = cachedCategoryConfigs
        .map { configs -> configs.filter { it.type == "BILL_INCOME" }
            .map { CategoryItem(it.name, it.icon.imageVector, it.color.toComposeColor(), it.iconImage) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categoryUsageCounts: StateFlow<Map<String, Int>> = combine(
        billRepository.getCategoryUsageCounts("EXPENSE"),
        billRepository.getCategoryUsageCounts("INCOME")
    ) { expense, income ->
        (expense + income).groupBy({ it.category }, { it.count }).mapValues { it.value.sum() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /**
     * 预算页「选择分类」的选项：与记账页同一口径（内置预设 + 自定义，按使用频次排序）。
     *
     * **不能只列 `allCustomExpenseCategories`**：那只有用户自己建过的分类，
     * 没建过的人点「添加」会看到一张空列表（2026-11-05 的真机反馈）。
     * 预算存的是分类名，必须和记账页选出来的完全一致，否则设了也统计不到。
     *
     * 声明在 `categoryUsageCounts` 之后：Kotlin 属性按声明顺序初始化，提前引用会拿到未初始化值。
     */
    val budgetExpenseCategories: StateFlow<List<CategoryItem>> = combine(
        customExpenseCategories,
        presetCategoryOverrides,
        categoryUsageCounts
    ) { custom, overrides, usage ->
        resolveExpenseCategoryItems(custom, overrides, usage)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val walletNames: StateFlow<Map<Long, String>> = wallets
        .map { it.associate { w -> w.id to com.palmnote.ui.components.getLocalizedWalletDisplayName(w, context) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /**
     * 账本列表（含隐藏）。
     *
     * 公开出来是给预算页用的：它只需要账本名字，**不该订阅整个 [state]**。
     * [state] 依赖 [billData]（月账单 + 支出/收入/分类汇总 + 日汇总），
     * 订阅它就等于进预算页时把当月账单全算一遍——实测首页点「管理」有 350ms 级掉帧。
     */
    val allAccountBooks: StateFlow<List<AccountBook>> = accountBookRepository
        .getAllBooksIncludingHidden()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val billData: StateFlow<BillDataGroup?> = combine(_selectedBookId, _currentYearMonth) { a, b -> a to b }
        .flatMapLatest { (bookId, ym) ->
            val isAll = bookId == AccountBook.ALL_BOOKS_ID
            combine(
                if (isAll) billRepository.getBillsByMonth(ym) else billRepository.getBillsByBookAndMonth(bookId, ym),
                if (isAll) billRepository.getMonthlyExpense(ym) else billRepository.getMonthlyExpenseByBook(bookId, ym),
                if (isAll) billRepository.getMonthlyIncome(ym) else billRepository.getMonthlyIncomeByBook(bookId, ym),
                if (isAll) billRepository.getExpenseByCategory(ym) else billRepository.getExpenseByCategoryByBook(bookId, ym)
            ) { bills, expense, income, categories ->
                BillDataGroup(bills, expense ?: 0, income ?: 0, categories)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * 预算进度（全部周期 / 全部口径）。预算页与首页预警共用同一份计算，
     * 不再用「本账本支出 ÷ 全账本预算」这种错配口径。
     *
     * 初值刻意是 **null 而不是 emptyList**：预算要跑三次窗口查询才有结果，
     * 给 emptyList 会让订阅方第一帧就拿到「没有预算」，进页面先闪一下空态。
     * null = 还没算出来，`BudgetScreen` 据此显示骨架。
     */
    val budgetProgresses: StateFlow<List<BudgetProgress>?> = budgetRepository.getProgresses()
        .map<List<BudgetProgress>, List<BudgetProgress>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val dailySummary: StateFlow<Map<Int, Pair<Long, Long>>> = billData
        .map { data ->
            (data?.bills.orEmpty())
                .groupBy { DateUtils.millisToLocalDate(it.date).dayOfMonth }
                .mapValues { (_, bills) ->
                    Pair(
                        bills.filter { it.type == BillType.EXPENSE }.sumOf { it.amount },
                        bills.filter { it.type == BillType.INCOME }.sumOf { it.amount }
                    )
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // ============ Combined state ============

    val state: StateFlow<BillState> = combine(
        combine(_selectedBookId, _currentYearMonth, _selectedDay) { a, b, c -> Triple(a, b, c) },
        combine(_searchQuery, _isSearching) { a, b -> Pair(a, b) },
        combine(_currentFilter, _showFilterSheet) { a, b -> Pair(a, b) },
        combine(walletNames, cachedAccountBooks, allAccountBooks, preferencesManager.demoMode) { w, books, allBooks, demo ->
            BillBookPart(w, books, allBooks, demo)
        },
        combine(billData, dailySummary, _searchResults) { a, b, c -> Triple(a, b, c) },
    ) { nav, searchPair, filterPair, bookPart, dataTriple ->
        val (bookId, ym, day) = nav
        val (query, searching) = searchPair
        val (filter, sheet) = filterPair
        val (wNames, books, allBooks) = bookPart
        val (data, daily, searchRes) = dataTriple

        val filterActive = filter.type != null || filter.category != null || filter.paymentMethod != null || filter.amountMin != null || filter.amountMax != null
        // 全局搜索 DAO 不带账本条件：列表按账本展示，搜索结果也需按当前账本收敛（ALL_BOOKS 除外）
        val scopedSearchRes = if (bookId == AccountBook.ALL_BOOKS_ID) searchRes
        else searchRes.filter { it.accountBookId == bookId }
        @Suppress("InjectDispatcher")
        val filtered = withContext(kotlinx.coroutines.Dispatchers.Default) {
            if (searching) scopedSearchRes
            else if (!filterActive && query.isBlank()) emptyList()
            else (data?.bills.orEmpty()).filter { bill ->
                (filter.type == null || bill.type == filter.type) &&
                (filter.category == null || bill.category == filter.category) &&
                (filter.paymentMethod == null || bill.paymentMethod == filter.paymentMethod) &&
                (filter.amountMin == null || bill.amount >= filter.amountMin) &&
                (filter.amountMax == null || bill.amount <= filter.amountMax) &&
                (query.isBlank() || bill.note.contains(query, true) || bill.merchant.contains(query, true) ||
                    bill.location.contains(query, true) || bill.category.contains(query, true) ||
                    bill.amount.toYuanString().contains(query, true))
            }
        }

        BillState(
            bills = data?.bills.orEmpty(),
            filteredBills = filtered,
            currentYearMonth = ym,
            selectedDay = day,
            monthlyExpense = data?.expense ?: 0,
            monthlyIncome = data?.income ?: 0,
            expenseByCategory = data?.categories.orEmpty(),
            dailySummary = daily,
            selectedBookId = bookId,
            accountBooks = books,
            allAccountBooks = allBooks,
            wallets = wNames,
            searchQuery = query,
            isSearching = searching,
            currentFilter = filter,
            showFilterSheet = sheet,
            isDemoMode = bookPart.isDemo
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BillState())

    private var defaultBillType = "EXPENSE"
    private var searchJob: Job? = null

    init {
        savedStateHandle.get<String>("bill_year_month")?.let { _currentYearMonth.value = it }
        savedStateHandle.get<Int>("bill_selected_day")?.let { v -> _selectedDay.value = v.takeIf { it > 0 } }
        savedStateHandle.get<Long>("bill_selected_book")?.let { _selectedBookId.value = it }
        savedStateHandle.get<String>("bill_search_query")?.let { _searchQuery.value = it }
        val fType = savedStateHandle.get<String>("bill_filter_type")
        val fCategory = savedStateHandle.get<String>("bill_filter_category")
        val fMethod = savedStateHandle.get<String>("bill_filter_payment_method")
        val fMin = savedStateHandle.get<Long>("bill_filter_amount_min")
        val fMax = savedStateHandle.get<Long>("bill_filter_amount_max")
        if (fType != null || fCategory != null || fMethod != null || fMin != null || fMax != null) {
            _currentFilter.value = BillFilter(
                type = fType?.ifEmpty { null }?.let { BillType.from(it) },
                category = fCategory?.ifEmpty { null },
                paymentMethod = fMethod?.ifEmpty { null }?.let { PaymentMethod.from(it) },
                amountMin = fMin?.takeIf { it != -1L },
                amountMax = fMax?.takeIf { it != -1L }
            )
        }
        if (_selectedDay.value == null && _currentYearMonth.value == DateUtils.getCurrentYearMonth()) {
            _selectedDay.value = DateUtils.getDayOfMonth(System.currentTimeMillis())
        }
        viewModelScope.launch {
            preferencesManager.defaultBillType.collect { defaultBillType = it }
        }
        viewModelScope.launch {
            cachedAccountBooks.collect { books ->
                val selectedId = _selectedBookId.value
                if (selectedId == AccountBook.ALL_BOOKS_ID) {
                    val default = books.find { it.isDefault } ?: books.firstOrNull()
                    if (default != null) _selectedBookId.value = default.id
                } else if (books.isNotEmpty() && books.none { it.id == selectedId }) {
                    val default = books.find { it.isDefault } ?: books.first()
                    _selectedBookId.value = default.id
                }
            }
        }
        // 只在需要持久化的字段真正变化时才写 SavedStateHandle：
        // 此前对每次 state 发射（每次搜索键入、每次 DB tick）都写 9 个 key
        viewModelScope.launch {
            state.drop(1).map { s ->
                listOf(
                    s.currentYearMonth, s.selectedDay ?: -1, s.selectedBookId, s.searchQuery,  // selectedDay 必须写 Int：恢复侧 get<Int>，写 Long 会 ClassCastException
                    s.currentFilter.type?.value.orEmpty(), s.currentFilter.category.orEmpty(),
                    s.currentFilter.paymentMethod?.value.orEmpty(), s.currentFilter.amountMin ?: -1L,
                    s.currentFilter.amountMax ?: -1L
                )
            }.distinctUntilChanged().collect { v ->
                savedStateHandle["bill_year_month"] = v[0]
                savedStateHandle["bill_selected_day"] = v[1]
                savedStateHandle["bill_selected_book"] = v[2]
                savedStateHandle["bill_search_query"] = v[3]
                savedStateHandle["bill_filter_type"] = v[4]
                savedStateHandle["bill_filter_category"] = v[5]
                savedStateHandle["bill_filter_payment_method"] = v[6]
                savedStateHandle["bill_filter_amount_min"] = v[7]
                savedStateHandle["bill_filter_amount_max"] = v[8]
            }
        }
        // 恢复上次未提交的表单草稿（进程被杀重建后）
        savedStateHandle.get<String>("bill_draft")?.let { json ->
            try {
                val draft = Json.decodeFromString<AddBillFormState>(json)
                if (!draft.isEditing && !draft.isSaved) {
                    _formState.value = draft.copy(
                        isEditing = false, isSaving = false, isSaved = false,
                        amountError = null, categoryError = null
                    )
                }
            } catch (_: Exception) { savedStateHandle.remove<String>("bill_draft") }
        }
        // 自动保存新建表单草稿（防抖，避免频繁写）
        viewModelScope.launch {
            _formState.debounce(500).collect { form ->
                val hasContent = form.amount.isNotBlank() || form.note.isNotBlank() ||
                    form.merchant.isNotBlank() || form.category.isNotBlank() ||
                    form.paymentMethod != PaymentMethod.OTHER || form.location.isNotBlank()
                if (form.isSaved || form.isEditing || !hasContent) {
                    savedStateHandle.remove<String>("bill_draft")
                } else {
                    savedStateHandle["bill_draft"] = Json.encodeToString(form)
                }
            }
        }
    }

    fun selectAccountBook(bookId: Long) {
        _selectedBookId.value = bookId
        _currentFilter.value = BillFilter()
        _searchResults.value = emptyList()
    }

    fun addAccountBook(
        name: String,
        icon: AppIcon,
        color: String,
        description: String = "",
        bookType: String = "CUSTOM",
        iconImage: String = ""
    ) {
        viewModelScope.launch {
            val book = AccountBook(
                name = name, icon = icon, color = color,
                description = description, bookType = bookType, iconImage = iconImage
            )
            _selectedBookId.value = accountBookRepository.insertBook(book)
        }
    }

    fun updateAccountBook(book: AccountBook) {
        viewModelScope.launch { accountBookRepository.updateBook(book) }
    }

    fun hideAccountBook(bookId: Long) {
        viewModelScope.launch { accountBookRepository.setHidden(bookId, true) }
    }

    fun unhideAccountBook(bookId: Long) {
        viewModelScope.launch { accountBookRepository.setHidden(bookId, false) }
    }

    fun deleteAccountBookWithData(bookId: Long) {
        viewModelScope.launch {
            if (bookId == AccountBook.ALL_BOOKS_ID) return@launch
            accountBookRepository.deleteAccountBookWithData(bookId)
        }
    }

    fun setDefaultBook(bookId: Long) {
        viewModelScope.launch { accountBookRepository.setDefault(bookId) }
    }

    fun setMonth(yearMonth: String) {
        val day = if (yearMonth == DateUtils.getCurrentYearMonth()) DateUtils.getDayOfMonth(System.currentTimeMillis()) else null
        _currentYearMonth.value = yearMonth
        _selectedDay.value = day
        _currentFilter.value = BillFilter()
    }

    fun setSelectedDay(day: Int?) { _selectedDay.value = day }

    /**
     * 进入账单页时补默认选中：看的是当月且没有选中日，就选中今天。
     *
     * 只在 init 里设一次不够——本页点同一天会取消选中（null），而从其他 tab 切回时
     * ViewModel 复用、不会重跑 init，于是回来看到的是「整月流水、日历无选中」。
     * 由页面进入时调用，保证每次进来都是「默认选今天」。
     */
    fun ensureTodaySelected() {
        if (_selectedDay.value == null && _currentYearMonth.value == DateUtils.getCurrentYearMonth()) {
            _selectedDay.value = DateUtils.getDayOfMonth(System.currentTimeMillis())
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        _isSearching.value = query.isNotBlank()
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            _isSearching.value = false
        } else {
            searchJob = viewModelScope.launch {
                delay(300)
                _searchResults.value = billRepository.search(query)
                _isSearching.value = false
            }
        }
    }

    fun clearSearch() {
        _searchQuery.value = ""
        _isSearching.value = false
        _searchResults.value = emptyList()
        searchJob?.cancel()
    }

    fun setFilterType(type: String) {
        _currentFilter.value = _currentFilter.value.copy(type = if (type == "ALL") null else BillType.from(type))
    }

    fun toggleFilterSheet() { _showFilterSheet.value = !_showFilterSheet.value }

    fun syncDateFromSaved(date: Long) {
        _currentYearMonth.value = DateUtils.formatYearMonth(date)
        _selectedDay.value = DateUtils.getDayOfMonth(date)
    }

    fun applyFilter(filter: BillFilter) { _currentFilter.value = filter }

    fun clearFilter() { _currentFilter.value = BillFilter() }

    fun deleteBill(billId: Long) {
        viewModelScope.launch { billRepository.deleteBill(billId) }
    }

    fun initFormForEdit(billId: Long) {
        viewModelScope.launch {
            pendingNewFiles.clear()
            val bill = billRepository.getBillById(billId) ?: return@launch
            _selectedBookId.value = bill.accountBookId
            val billMeta = CurrencyMeta.ofOrNull(bill.currency) ?: CurrencyMeta.CNY
            val toMeta = bill.toWalletCurrency?.let { CurrencyMeta.ofOrNull(it) }
            _formState.value = AddBillFormState(
                id = bill.id,
                amount = billMeta.toPlainString(bill.amount),
                type = bill.type,
                category = bill.category,
                subCategory = bill.subCategory,
                note = bill.note,
                date = bill.date,
                walletId = bill.walletId,
                toWalletId = bill.toWalletId,
                paymentMethod = bill.paymentMethod,
                merchant = bill.merchant,
                location = bill.location,
                tags = bill.tags,
                images = bill.images,
                isReimbursable = bill.isReimbursable,
                isTaxDeductible = bill.isTaxDeductible,
                latitude = bill.latitude,
                longitude = bill.longitude,
                currency = bill.currency,
                // 编辑时保留原快照里的账户侧汇率，避免仅改备注也被最新汇率重算
                rateToWalletInput = if (bill.currency != bill.walletCurrency) bill.rateToWallet else "",
                toWalletAmountInput = bill.toWalletAmount?.let { toMeta?.toPlainString(it) ?: "" } ?: "",
                feeInput = if (bill.type == BillType.TRANSFER && bill.feeAmount > 0) {
                    billMeta.toPlainString(bill.feeAmount)
                } else {
                    ""
                },
                createdAt = bill.createdAt,
                isEditing = true
            )
        }
    }

    /**
     * @param initialWalletId 预选账户（账户详情「记一笔」传入）。只在账户仍存在且启用时生效，
     *   否则回落到默认账户 / 第一个账户，避免表单挂在一个已停用/已删除的 id 上。
     */
    fun resetForm(selectedDate: Long? = null, initialWalletId: Long? = null) {
        pendingNewFiles.clear()
        // 消费来源账本：BillScreen FAB 传入用户当前选中的账本，避免新建 VM 时
        // selectedBookId 落回 ALL_BOOKS_ID 而被自动改成默认账本（issue#1 补充问题）
        val pendingBook = com.palmnote.PalmNoteApp.pendingAddBillBookId
        com.palmnote.PalmNoteApp.pendingAddBillBookId = null
        if (pendingBook != null && pendingBook != AccountBook.ALL_BOOKS_ID) {
            _selectedBookId.value = pendingBook
        }
        val date = selectedDate ?: System.currentTimeMillis()
        val preselected = initialWalletId?.takeIf { id -> cachedWallets.value.any { it.id == id } }
        val walletId = preselected
            ?: cachedWallets.value.find { it.isDefault }?.id
            ?: cachedWallets.value.firstOrNull()?.id
        _formState.value = AddBillFormState(date = date, type = BillType.from(defaultBillType), walletId = walletId)
    }

    fun updateForm(update: AddBillFormState.() -> AddBillFormState) {
        // 用户一改表单就撤掉上一次的保存失败提示：那是上一次尝试的结果，
        // 留着会让人以为「改了也还是存不上」
        _formState.update { update(it).copy(saveError = null) }
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod", "ReturnCount")
    fun saveBill() {
        val form = _formState.value
        // 同帧双击/连点：上一次保存尚未完成或已成功后直接忽略，避免重复入账与重复建周期规则
        if (form.isSaving || form.isSaved) return
        val preview = computeMoney(form, cachedWallets.value, exchangeRates.value, baseCurrency.value)
        val amount = preview.amountMinor
        if (form.amount.isBlank() || amount == null) {
            _formState.value = form.copy(amountError = context.getString(R.string.bill_error_amount_required))
            return
        }
        if (form.category.isBlank() && form.type != BillType.TRANSFER) {
            _formState.value = form.copy(categoryError = context.getString(R.string.bill_error_category_required))
            return
        }
        if (form.type == BillType.TRANSFER && form.walletId == null) {
            _formState.value = form.copy(amountError = context.getString(R.string.transfer_from_required))
            return
        }
        if (form.type == BillType.TRANSFER && form.toWalletId == null) {
            _formState.value = form.copy(amountError = context.getString(R.string.transfer_to_required))
            return
        }
        if (form.type == BillType.TRANSFER && form.walletId == form.toWalletId) {
            _formState.value = form.copy(amountError = context.getString(R.string.bill_error_transfer_same_wallet))
            return
        }
        val missingFrom = preview.missingRateFrom
        if (missingFrom != null) {
            val from = missingFrom
            val to = preview.missingRateTo ?: preview.baseCurrency
            val message = if (form.type == BillType.TRANSFER) {
                context.getString(R.string.bill_missing_transfer_rate, from, to)
            } else {
                context.getString(R.string.bill_missing_rate, from, to)
            }
            _formState.value = form.copy(saveError = message)
            return
        }
        if (form.type == BillType.TRANSFER && preview.toWalletAmountMinor == null) {
            _formState.value = form.copy(saveError = context.getString(R.string.bill_error_transfer_to_amount))
            return
        }
        val transferFeeMinor = if (form.type == BillType.TRANSFER && form.feeInput.isNotBlank()) {
            val parsed = CurrencyMeta.of(preview.walletCurrency).parseMinor(form.feeInput)
            if (parsed == null || parsed < 0) {
                _formState.value = form.copy(saveError = context.getString(R.string.bill_fee_invalid))
                return
            }
            parsed
        } else {
            0L
        }

        _formState.value = form.copy(isSaving = true, saveError = null)

        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                // 编辑时把表单里没有的原始字段原样带回去：导入单号/关联物品/拆单组/报销状态/
                // 演示与自动生成标记等，不能在「改个备注」时被默认值悄悄清掉。
                val original = if (form.isEditing) form.id?.let { billRepository.getBillById(it) } else null
                val sameType = original != null && original.type == form.type
                val bill = Bill(
                    id = form.id ?: 0L,
                    amount = amount,
                    type = form.type,
                    category = form.category,
                    subCategory = form.subCategory,
                    note = form.note.trim(),
                    date = form.date,
                    yearMonth = DateUtils.formatYearMonth(form.date),
                    // 直接读 _selectedBookId（权威来源）：combined state 依赖 init 里的 collect 链，
                    // 在未收集/未发射时读到的是默认值，可能把账单记错账本
                    accountBookId = _selectedBookId.value,
                    walletId = form.walletId,
                    toWalletId = if (form.type == BillType.TRANSFER) form.toWalletId else null,
                    paymentMethod = form.paymentMethod,
                    merchant = form.merchant.trim(),
                    transactionId = original?.transactionId ?: "",
                    location = form.location.trim(),
                    tags = form.tags,
                    images = form.images,
                    linkedAssetId = original?.linkedAssetId,
                    linkType = original?.linkType,
                    splitGroupId = original?.splitGroupId ?: "",
                    // 兜底：收入/转账不该带报销标记（录入页已隐藏开关，防止旧表单状态带过去）
                    isReimbursable = form.type == BillType.EXPENSE && form.isReimbursable,
                    isReimbursed = if (sameType) original?.isReimbursed ?: false else false,
                    reimbursedDate = if (sameType) original?.reimbursedDate else null,
                    reimbursedAmount = if (sameType) original?.reimbursedAmount ?: 0L else 0L,
                    reimbursedByBillId = if (sameType) original?.reimbursedByBillId else null,
                    isTaxDeductible = form.isTaxDeductible,
                    latitude = form.latitude,
                    longitude = form.longitude,
                    isAutoGenerated = original?.isAutoGenerated ?: false,
                    isDemo = original?.isDemo ?: false,
                    demoOrigin = original?.demoOrigin ?: com.palmnote.domain.model.DemoOrigin.NONE,
                    currency = preview.billCurrency,
                    walletCurrency = preview.walletCurrency,
                    walletAmount = preview.walletAmountMinor ?: amount,
                    toWalletAmount = if (form.type == BillType.TRANSFER) preview.toWalletAmountMinor else null,
                    toWalletCurrency = if (form.type == BillType.TRANSFER) preview.toWalletCurrency else null,
                    feeAmount = transferFeeMinor,
                    baseCurrency = preview.baseCurrency,
                    baseAmount = preview.baseAmountMinor ?: amount,
                    rateToWallet = preview.rateToWallet ?: "1",
                    rateWalletToBase = preview.rateWalletToBase ?: "1",
                    rateDate = preview.rateDate,
                    rateSource = preview.rateSource,
                    createdAt = if (form.isEditing) form.createdAt else now,
                    updatedAt = now
                )

                if (form.isEditing) {
                    billRepository.updateBillWithWalletAdjustment(bill)
                } else if (form.type == BillType.INCOME && form.category == REIMBURSEMENT_CATEGORY && form.linkedExpenseIds.isNotEmpty()) {
                    // 报销收入：记收入与分摊到各支出在同一事务里完成
                    billRepository.createReimbursementIncome(
                        income = bill,
                        allocations = buildReimbursementAllocations(form.linkedExpenseIds, amount)
                    )
                } else {
                    billRepository.createBillWithWalletAdjustment(bill)
                }

                val savedToAmount = preview.toWalletAmountMinor
                if (!form.isEditing && form.type == BillType.TRANSFER &&
                    form.recurringTransferEnabled && savedToAmount != null
                ) {
                    val frequency = form.recurringFrequency
                    val anchorDay = com.palmnote.domain.util.RecurringTransferSchedule.anchorDay(form.date)
                    val nextAt = com.palmnote.domain.util.RecurringTransferSchedule.firstAfter(
                        from = com.palmnote.domain.util.RecurringTransferSchedule.nextOccurrence(
                            from = form.date,
                            frequency = frequency,
                            anchorDay = anchorDay
                        ),
                        frequency = frequency,
                        anchorDay = anchorDay,
                        after = now
                    )
                    recurringTransferRepository.create(
                        com.palmnote.data.db.entity.RecurringTransfer(
                            fromWalletId = form.walletId ?: 0L,
                            toWalletId = form.toWalletId ?: 0L,
                            amount = preview.walletAmountMinor ?: amount,
                            currency = preview.walletCurrency,
                            toWalletAmount = savedToAmount,
                            toWalletCurrency = preview.toWalletCurrency ?: preview.walletCurrency,
                            feeAmount = transferFeeMinor,
                            frequency = frequency,
                            startAt = form.date,
                            anchorDay = anchorDay,
                            nextRunAt = nextAt,
                            note = form.note.trim(),
                            accountBookId = _selectedBookId.value,
                            isActive = true
                        )
                    )
                }

                cleanupImagesAfterSave(form.images)
                // 预算通知即时检查：跨越阈值/超支的那一刻就在这笔账单上，不必等每日任务
                runCatching { budgetAlertNotifier.checkAndNotify() }
                    .onFailure { com.palmnote.domain.util.AppLogger.e("BillViewModel", "budget alert check failed", it) }
                // 桌面组件即时刷新：新建/编辑账单会改钱包余额与本日/本月支出，别等 30 分钟周期
                com.palmnote.ui.widget.WidgetUpdateHelper.refreshBillWidgets()
                com.palmnote.ui.widget.WidgetUpdateHelper.refreshNetWorthWidgets()
                _formState.value = form.copy(isSaving = false, isSaved = true)
            } catch (e: Exception) {
                // 别静默吞掉：整条保存失败必须让用户看见，否则会以为自己已经记上了
                com.palmnote.domain.util.AppLogger.e("BillViewModel", "save bill failed", e)
                _formState.value = _formState.value.copy(
                    isSaving = false,
                    saveError = context.getString(R.string.bill_error_save_failed)
                )
            }
        }
    }

    /**
     * 把收入金额分摊到选中的待报销支出上：按支出日期先后依次吃满，直到收入分完。
     *
     * 收入金额可能小于待报总额（只报回来一部分），所以是「按顺序分配、用尽即停」，
     * 而不是按比例摊 —— 按比例会产生分币误差，且勾选顺序本身就是一种优先级表达。
     */
    private suspend fun buildReimbursementAllocations(
        expenseIds: List<Long>,
        incomeAmount: Long
    ): List<ReimbursementAllocation> {
        val pendingById = billRepository.getUnreimbursedBills().first().associateBy { it.id }
        val allocations = mutableListOf<ReimbursementAllocation>()
        var left = incomeAmount
        expenseIds.mapNotNull { pendingById[it] }
            .sortedBy { it.date }
            .forEach { expense ->
                if (left <= 0L) return@forEach
                val need = (expense.amount - expense.reimbursedAmount).coerceAtLeast(0L)
                val alloc = minOf(need, left)
                if (alloc > 0L) {
                    allocations += ReimbursementAllocation(expense.id, alloc)
                    left -= alloc
                }
            }
        return allocations
    }

    fun saveBudget(budget: Budget) {
        viewModelScope.launch {
            budgetRepository.saveBudget(budget)
            // 新建预算或调低额度可能当场就越过阈值，不能只等每日 Worker
            runCatching { budgetAlertNotifier.checkAndNotify() }
                .onFailure { com.palmnote.domain.util.AppLogger.e("BillViewModel", "budget alert check failed", it) }
        }
    }

    fun deleteBudget(id: Long) {
        viewModelScope.launch {
            budgetRepository.deleteBudget(id)
            // 预算没了，通知栏里那条预警也该一起撤掉
            budgetAlertNotifier.cancelForBudget(id)
        }
    }

    /**
     * 保存成功后清理本次会话新建但最终未保留的图片文件（避免取消编辑留下孤儿文件）。
     * 历史图片的删除由账单删除（hardDelete）统一处理。
     */
    private fun cleanupImagesAfterSave(savedImagesJson: String) {
        val savedPaths = savedImagesJson.toImageList().toSet()
        val filesToDelete = pendingNewFiles - savedPaths
        @Suppress("InjectDispatcher")
        viewModelScope.launch {
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                filesToDelete.forEach { path -> runCatching { File(path).delete() } }
            }
        }
        pendingNewFiles.clear()
    }

    // ============ Image management ============

    private fun updateImages(transform: MutableList<String>.() -> Unit) {
        val list = _formState.value.images.toImageList().toMutableList()
        list.transform()
        _formState.value = _formState.value.copy(images = list.toImageJson())
    }

    /** 裁剪后的图片已由裁剪页落到 images/ 目录，这里只登记路径并加入待清理名单。 */
    fun addImage(path: String) {
        if (path.isBlank()) return
        pendingNewFiles.add(path)
        updateImages { add(path) }
    }

    fun removeImage(index: Int) {
        val current = _formState.value.images.toImageList()
        if (index !in current.indices) return
        // 不立即删文件，保存成功后统一清理（避免编辑态取消时丢失图片）
        updateImages { removeAt(index) }
    }

    fun reorderImages(from: Int, to: Int) {
        updateImages {
            if (from in indices && to in indices) {
                add(to, removeAt(from))
            }
        }
    }
}
