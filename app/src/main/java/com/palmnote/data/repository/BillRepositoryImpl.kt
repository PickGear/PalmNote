package com.palmnote.data.repository
import javax.inject.Inject

import androidx.room.withTransaction
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.dao.BillDao
import com.palmnote.data.db.dao.BillRecycleBinDao
import com.palmnote.data.db.dao.CategoryTotal
import com.palmnote.data.db.dao.CategoryTotalWithCount
import com.palmnote.data.db.dao.ExpenseBreakdown
import com.palmnote.data.db.dao.MonthTotal
import com.palmnote.data.db.dao.ReimbursementSummary
import com.palmnote.data.db.dao.WalletDao
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.BillRecycleBin
import com.palmnote.data.db.entity.Wallet
import com.palmnote.data.db.entity.toBill
import com.palmnote.data.db.entity.toRecycleBin
import com.palmnote.domain.model.BillType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import com.palmnote.domain.repository.BillRepository
import com.palmnote.domain.repository.ReimbursementAllocation
import kotlinx.serialization.json.Json
import java.io.File

private val billImageJson = Json { ignoreUnknownKeys = true }

private fun String.toImagePathList(): List<String> {
    if (isEmpty()) return emptyList()
    return try {
        billImageJson.decodeFromString<List<String>>(this)
    } catch (_: Exception) {
        emptyList()
    }
}

private fun deleteImageFiles(images: String) {
    images.toImagePathList().forEach { path ->
        runCatching { File(path).delete() }
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class BillRepositoryImpl @Inject constructor(
    private val billDao: BillDao,
    private val walletDao: WalletDao,
    private val recycleBinDao: BillRecycleBinDao,
    private val appDatabase: AppDatabase,
    private val accountBookDao: com.palmnote.data.db.dao.AccountBookDao,
    private val preferencesManager: com.palmnote.data.datastore.PreferencesManager
) : BillRepository {
    override fun getAllBills(): Flow<List<Bill>> = billDao.getAllBills()

    override fun userBillsInDemoBookFlow(): Flow<Int> = billDao.userBillsInDemoBookFlow()

    override suspend fun getBillById(id: Long): Bill? = billDao.getBillById(id)

    override fun getBillsByMonth(yearMonth: String): Flow<List<Bill>> = billDao.getBillsByMonth(yearMonth)

    override fun getBillsByMonthAndType(yearMonth: String, type: BillType): Flow<List<Bill>> =
        billDao.getBillsByMonthAndType(yearMonth, type)

    override fun getMonthlyBillCount(yearMonth: String): Flow<Int> = billDao.getMonthlyBillCount(yearMonth)

    // 月收支合计的演示口径与钱包 getTotalBalance 同款：演示模式只算演示账单
    override fun getMonthlyExpense(yearMonth: String): Flow<Long?> =
        preferencesManager.demoMode.flatMapLatest { billDao.getMonthlyExpense(yearMonth, it) }

    override fun getMonthlyIncome(yearMonth: String): Flow<Long?> =
        preferencesManager.demoMode.flatMapLatest { billDao.getMonthlyIncome(yearMonth, it) }

    override fun getTotalExpense(): Flow<Long?> = billDao.getTotalExpense()

    override fun getTotalIncome(): Flow<Long?> = billDao.getTotalIncome()

    override fun getExpenseByCategory(yearMonth: String): Flow<List<CategoryTotal>> =
        billDao.getExpenseByCategory(yearMonth)

    override fun getIncomeByCategory(yearMonth: String): Flow<List<CategoryTotal>> =
        billDao.getIncomeByCategory(yearMonth)

    override fun getMonthlyExpenseTrend(): Flow<List<MonthTotal>> = billDao.getMonthlyExpenseTrend()

    override fun getMonthlyIncomeTrend(): Flow<List<MonthTotal>> = billDao.getMonthlyIncomeTrend()

    override fun getBillsByDate(date: Long): Flow<List<Bill>> = billDao.getBillsByDate(date)
    override fun getBillsByDateRange(startDate: Long, endDate: Long): Flow<List<Bill>> = billDao.getBillsByDateRange(startDate, endDate)
    override fun getBillsByDateRangeByBook(bookId: Long, startDate: Long, endDate: Long): Flow<List<Bill>> = billDao.getBillsByDateRangeByBook(bookId, startDate, endDate)


    override fun getAllYearMonths(): Flow<List<String>> = billDao.getAllYearMonths()

    /**
     * 演示模式下新建的账单自动归入演示数据集并标 `USER`：
     * 它出现在示例列表里、可改可删，关闭演示时会被迁回真实账本（不会丢）。
     */
    override suspend fun insertBill(bill: Bill): Long {
        val demo = preferencesManager.demoMode.first()
        val saved = if (demo) bill.copy(isDemo = true, demoOrigin = com.palmnote.domain.model.DemoOrigin.USER) else bill
        return billDao.insertBill(saved)
    }

    /**
     * 编辑口径与 [insertBill] 一致：演示模式下编辑示例行（SEED/USER）必须**原地保持示例身份**。
     * 编辑表单重建的实体不带 isDemo/demoOrigin（默认真实行）——原样写库会让该行静默
     * 「毕业」：演示账单列表瞬间丢行、真实数据凭空多行，与物品侧同一缺陷（2026-11-02）。
     */
    override suspend fun updateBill(bill: Bill) {
        val aligned = if (preferencesManager.demoMode.first()) {
            val existing = billDao.getBillById(bill.id)
            if (existing?.isDemo == true) {
                bill.copy(isDemo = true, demoOrigin = existing.demoOrigin)
            } else bill
        } else bill
        billDao.updateBill(aligned)
    }

    override suspend fun createBillWithWalletAdjustment(bill: Bill): Long = appDatabase.withTransaction {
        val id = billDao.insertBill(bill)
        applyNewBalance(bill)
        id
    }

    override suspend fun createBillsWithWalletAdjustment(bills: List<Bill>): List<Long> =
        appDatabase.withTransaction {
            bills.map { bill ->
                val id = billDao.insertBill(bill)
                applyNewBalance(bill)
                id
            }
        }

    override suspend fun updateBillWithWalletAdjustment(newBill: Bill) = appDatabase.withTransaction {
        val oldBill = billDao.getBillById(newBill.id)
        billDao.updateBill(newBill)
        if (oldBill != null) {
            val amountChanged = oldBill.walletAmount != newBill.walletAmount ||
                oldBill.walletCurrency != newBill.walletCurrency ||
                oldBill.toWalletAmount != newBill.toWalletAmount ||
                oldBill.toWalletCurrency != newBill.toWalletCurrency ||
                oldBill.feeAmount != newBill.feeAmount
            val typeChanged = oldBill.type != newBill.type
            val walletChanged = oldBill.walletId != newBill.walletId || oldBill.toWalletId != newBill.toWalletId
            if (amountChanged || typeChanged || walletChanged) {
                revertOldBalance(oldBill)
                applyNewBalance(newBill)
            }
        }
    }

    /**
     * 记账联动钱包余额。
     * [signedDelta] 是「普通钱包」该加的数（支出为负、收入为正）；信用卡钱包（[Wallet.TYPE_CREDIT_CARD]）
     * 的余额字段存「欠款」（正数 = 欠钱，见 [Wallet] KDoc），方向相反，此处统一翻转。
     * apply/revert 必须经由同一入口保持镜像，信用卡方向才不会漏配。
     */
    private suspend fun adjustWalletBalance(walletId: Long?, signedDelta: Long) {
        walletId ?: return
        val wallet = walletDao.getWalletById(walletId) ?: return
        val delta = if (wallet.type == Wallet.TYPE_CREDIT_CARD) -signedDelta else signedDelta
        walletDao.adjustBalance(walletId, delta)
    }

    /**
     * 钱包只认自己的币种：支出/收入用账户入账金额 walletAmount（最小单位），
     * 跨币种转账到账侧用 toWalletAmount（同币种/旧数据回退到 walletAmount）。
     */
    private suspend fun revertOldBalance(bill: Bill) {
        when (bill.type) {
            BillType.EXPENSE -> adjustWalletBalance(bill.walletId, bill.walletAmount)
            BillType.INCOME -> adjustWalletBalance(bill.walletId, -bill.walletAmount)
            BillType.TRANSFER -> {
                adjustWalletBalance(bill.walletId, bill.walletAmount + bill.feeAmount)
                adjustWalletBalance(bill.toWalletId, -(bill.toWalletAmount ?: bill.walletAmount))
            }
        }
    }

    private suspend fun applyNewBalance(bill: Bill) {
        when (bill.type) {
            BillType.EXPENSE -> adjustWalletBalance(bill.walletId, -bill.walletAmount)
            BillType.INCOME -> adjustWalletBalance(bill.walletId, bill.walletAmount)
            BillType.TRANSFER -> {
                adjustWalletBalance(bill.walletId, -(bill.walletAmount + bill.feeAmount))
                adjustWalletBalance(bill.toWalletId, bill.toWalletAmount ?: bill.walletAmount)
            }
        }
    }

    override suspend fun deleteBill(id: Long) = appDatabase.withTransaction {
        val bill = billDao.getBillById(id) ?: return@withTransaction
        detachReimbursementOnDelete(bill)
        recycleBinDao.insert(bill.toRecycleBin())
        billDao.deleteById(id)
        revertOldBalance(bill)
    }

    /**
     * 账单移入回收站前的连带处理：删掉的是报销收入时，把指向它的支出整体退回待报销。
     *
     * 不必先判断这笔收入「是不是报销收入」—— [BillDao.clearReimbursementBySource] 的
     * WHERE 已按 `reimbursedByBillId = :billId` 收窄，没有支出指向它就是空操作。
     */
    private suspend fun detachReimbursementOnDelete(bill: Bill) {
        if (bill.type == BillType.INCOME) {
            billDao.clearReimbursementBySource(bill.id)
        }
    }

    override suspend fun restoreBill(id: Long) = appDatabase.withTransaction {
        val item = recycleBinDao.getById(id) ?: return@withTransaction
        val bill = item.toBill()
        billDao.insertBill(bill)
        recycleBinDao.deleteById(id)
        applyNewBalance(bill)
    }

    override suspend fun hardDeleteBill(id: Long) {
        // 与批量删除同款：事务内只动数据库，图片文件等事务提交后再删。
        // 若在事务内删图，后续 pruneDangling 抛异常回滚时数据库行还在、图却被物理删除，
        // 账单会显示成无图状态且不可恢复。
        val images = appDatabase.withTransaction {
            val item = recycleBinDao.getById(id) ?: return@withTransaction null
            recycleBinDao.deleteById(id)
            // 彻底删除后修剪悬挂链接（生活侧关联到该账单的记录不再指向幽灵行）
            appDatabase.crossLinkDao().pruneDangling()
            item.images
        }
        images?.let { deleteImageFiles(it) }
    }

    // ---------------- 报销管理 ----------------

    /**
     * 报销口径是**全局查询**（没有账本参数），演示模式下不拦就会把真实待报销账单翻出来。
     * 这里按示例账本收口——与账单页、报表「口径唯一」同一条规则。
     */
    private suspend fun scopedToDemoBook(
        source: Flow<List<Bill>>,
        demo: Boolean
    ): Flow<List<Bill>> =
        if (!demo) {
            source
        } else {
            val demoBook = accountBookDao.demoBookId()
            source.map { list ->
                if (demoBook == null) emptyList() else list.filter { it.accountBookId == demoBook }
            }
        }

    // 报销 v1 只列本位币：币种从 PreferencesManager 注入，查询与汇总同源同参。
    // 接口签名不变，调用方（报销页/小组件/测试）无需感知。
    // 做成函数而非字段：字段会在构造期读取 baseCurrency，逼所有只 stub demoMode 的
    // mock 测试也必须补 stub；函数则在方法被调用时才取，保持既有测试契约。
    private fun reimbursementCurrency() =
        preferencesManager.baseCurrency.flatMapLatest { currency ->
            preferencesManager.demoMode.map { demo -> currency to demo }
        }

    override fun getUnreimbursedBills(): Flow<List<Bill>> =
        reimbursementCurrency().flatMapLatest { (currency, demo) ->
            scopedToDemoBook(billDao.getUnreimbursedBills(currency), demo)
        }

    override fun getReimbursedBills(): Flow<List<Bill>> =
        reimbursementCurrency().flatMapLatest { (currency, demo) ->
            scopedToDemoBook(billDao.getReimbursedBills(currency), demo)
        }

    override fun getPendingReimbursementSummary(): Flow<ReimbursementSummary?> =
        reimbursementCurrency().flatMapLatest { (currency, demo) ->
            val book = if (demo) accountBookDao.demoBookId() else null
            // 演示模式却拿不到示例账本 → 给空，绝不回落到真实数据
            if (demo && book == null) flowOf(null) else billDao.getPendingReimbursementSummaryIn(book, currency)
        }

    override fun getTotalReimbursedAmount(): Flow<Long?> =
        reimbursementCurrency().flatMapLatest { (currency, demo) ->
            val book = if (demo) accountBookDao.demoBookId() else null
            if (demo && book == null) flowOf(null) else billDao.getTotalReimbursedAmountIn(book, currency)
        }

    override suspend fun getBillsReimbursedBy(billId: Long): List<Bill> =
        billDao.getBillsReimbursedBy(billId)

    override suspend fun applyReimbursement(expenseId: Long, paid: Long, date: Long, byBillId: Long?) {
        val expense = billDao.getBillById(expenseId) ?: return
        // 累计额封顶到原金额：多报出来的钱不属于这笔支出，不能让它溢出成负的待报额
        val capped = paid.coerceAtMost(expense.amount)
        billDao.applyReimbursement(
            id = expenseId,
            paid = capped,
            done = capped >= expense.amount,
            date = date,
            byBillId = byBillId
        )
    }

    /**
     * 撤销整笔报销：支出退回待报销，**并删掉系统代记的那笔报销收入**（进回收站，可恢复）。
     *
     * 那笔收入只是这笔支出的账面投影 —— 只清标记不删收入，收支就被凭空抬高了一笔
     * （2026-10-10 用户反馈：「记账报销撤销后，记账的报销收入记录没有撤销」）。
     * 这条路径与 [detachReimbursementOnDelete]（删报销收入 → 关联支出退回待报销）
     * 互为一对反向操作，两边保持对称。
     *
     * 例外：这笔收入若还分摊给了别的支出（录入页勾多笔时会出现「一收入对多支出」），
     * 删掉会连带抹掉那些支出的已报销状态 —— 此时只解绑本笔，收入留给用户自己处置。
     */
    override suspend fun clearReimbursement(expenseId: Long) = appDatabase.withTransaction {
        val expense = billDao.getBillById(expenseId) ?: return@withTransaction
        // 顺序要紧：先解绑本笔（清掉 reimbursedByBillId），再回头看那笔收入是否还有别的支出指着
        billDao.clearReimbursement(expenseId)

        val incomeId = expense.reimbursedByBillId ?: return@withTransaction
        if (billDao.getBillsReimbursedBy(incomeId).isEmpty()) {
            deleteBill(incomeId)
        }
    }

    override suspend fun createReimbursementIncome(
        income: Bill,
        allocations: List<ReimbursementAllocation>
    ): Long = appDatabase.withTransaction {
        val incomeId = billDao.insertBill(income)
        applyNewBalance(income)
        // 分摊与记收入同一事务：中途失败不会留下「收入记了、支出没标」的半截状态
        allocations.forEach { allocation ->
            val expense = billDao.getBillById(allocation.expenseId) ?: return@forEach
            val paid = (expense.reimbursedAmount + allocation.amount).coerceAtMost(expense.amount)
            if (paid > 0) {
                billDao.applyReimbursement(
                    id = expense.id,
                    paid = paid,
                    done = paid >= expense.amount,
                    date = income.date,
                    byBillId = incomeId
                )
            }
        }
        incomeId
    }

    override fun getMonthlyExpenseBreakdown(yearMonth: String): Flow<ExpenseBreakdown?> =
        billDao.getMonthlyExpenseBreakdown(yearMonth)

    override fun getMonthlyExpenseBreakdownByBook(bookId: Long, yearMonth: String): Flow<ExpenseBreakdown?> =
        billDao.getMonthlyExpenseBreakdownByBook(bookId, yearMonth)

    override fun getWeeklyExpenseBreakdown(startDate: Long, endDate: Long): Flow<ExpenseBreakdown?> =
        billDao.getWeeklyExpenseBreakdown(startDate, endDate)

    override fun getWeeklyExpenseBreakdownByBook(bookId: Long, startDate: Long, endDate: Long): Flow<ExpenseBreakdown?> =
        billDao.getWeeklyExpenseBreakdownByBook(bookId, startDate, endDate)

    override fun getYearlyExpenseBreakdown(year: String): Flow<ExpenseBreakdown?> =
        billDao.getYearlyExpenseBreakdown(year)

    override fun getYearlyExpenseBreakdownByBook(bookId: Long, year: String): Flow<ExpenseBreakdown?> =
        billDao.getYearlyExpenseBreakdownByBook(bookId, year)

    override suspend fun search(query: String): List<Bill> = billDao.search(query)

    override fun getYearlyExpenseByCategory(year: String): Flow<List<CategoryTotalWithCount>> =
        billDao.getYearlyExpenseByCategory(year)

    override fun getYearlyIncomeByCategory(year: String): Flow<List<CategoryTotalWithCount>> =
        billDao.getYearlyIncomeByCategory(year)

    override fun getYearlyExpense(year: String): Flow<Long?> = billDao.getYearlyExpense(year)

    override fun getYearlyIncome(year: String): Flow<Long?> = billDao.getYearlyIncome(year)

    override fun getYearlyExpenseTrend(year: String): Flow<List<MonthTotal>> =
        billDao.getYearlyExpenseTrend(year)

    override fun getYearlyIncomeTrend(year: String): Flow<List<MonthTotal>> =
        billDao.getYearlyIncomeTrend(year)

    override fun getWeeklyExpense(startDate: Long, endDate: Long): Flow<Long?> =
        billDao.getWeeklyExpense(startDate, endDate)

    override fun getWeeklyIncome(startDate: Long, endDate: Long): Flow<Long?> =
        billDao.getWeeklyIncome(startDate, endDate)

    override fun getWeeklyBillCount(startDate: Long, endDate: Long): Flow<Int> =
        billDao.getWeeklyBillCount(startDate, endDate)

    override fun getWeeklyExpenseByCategory(startDate: Long, endDate: Long): Flow<List<CategoryTotal>> =
        billDao.getWeeklyExpenseByCategory(startDate, endDate)

    override fun getWeeklyIncomeByCategory(startDate: Long, endDate: Long): Flow<List<CategoryTotal>> =
        billDao.getWeeklyIncomeByCategory(startDate, endDate)

    override fun getBillsByBookAndMonth(bookId: Long, yearMonth: String): Flow<List<Bill>> =
        billDao.getBillsByBookAndMonth(bookId, yearMonth)

    override fun getMonthlyBillCountByBook(bookId: Long, yearMonth: String): Flow<Int> =
        billDao.getMonthlyBillCountByBook(bookId, yearMonth)

    override fun getMonthlyExpenseByBook(bookId: Long, yearMonth: String): Flow<Long?> =
        billDao.getMonthlyExpenseByBook(bookId, yearMonth)

    override fun getMonthlyIncomeByBook(bookId: Long, yearMonth: String): Flow<Long?> =
        billDao.getMonthlyIncomeByBook(bookId, yearMonth)

    override fun getExpenseByCategoryByBook(bookId: Long, yearMonth: String): Flow<List<CategoryTotal>> =
        billDao.getExpenseByCategoryByBook(bookId, yearMonth)

    override fun getIncomeByCategoryByBook(bookId: Long, yearMonth: String): Flow<List<CategoryTotal>> =
        billDao.getIncomeByCategoryByBook(bookId, yearMonth)

    override fun getWeeklyExpenseByBook(bookId: Long, startDate: Long, endDate: Long): Flow<Long?> =
        billDao.getWeeklyExpenseByBook(bookId, startDate, endDate)

    override fun getWeeklyIncomeByBook(bookId: Long, startDate: Long, endDate: Long): Flow<Long?> =
        billDao.getWeeklyIncomeByBook(bookId, startDate, endDate)

    override fun getWeeklyBillCountByBook(bookId: Long, startDate: Long, endDate: Long): Flow<Int> =
        billDao.getWeeklyBillCountByBook(bookId, startDate, endDate)

    override fun getWeeklyExpenseByCategoryByBook(bookId: Long, startDate: Long, endDate: Long): Flow<List<CategoryTotal>> =
        billDao.getWeeklyExpenseByCategoryByBook(bookId, startDate, endDate)

    override fun getWeeklyIncomeByCategoryByBook(bookId: Long, startDate: Long, endDate: Long): Flow<List<CategoryTotal>> =
        billDao.getWeeklyIncomeByCategoryByBook(bookId, startDate, endDate)

    override fun getYearlyExpenseByBook(bookId: Long, year: String): Flow<Long?> =
        billDao.getYearlyExpenseByBook(bookId, year)

    override fun getYearlyIncomeByBook(bookId: Long, year: String): Flow<Long?> =
        billDao.getYearlyIncomeByBook(bookId, year)

    override fun getYearlyExpenseTrendByBook(bookId: Long, year: String): Flow<List<MonthTotal>> =
        billDao.getYearlyExpenseTrendByBook(bookId, year)

    override fun getYearlyIncomeTrendByBook(bookId: Long, year: String): Flow<List<MonthTotal>> =
        billDao.getYearlyIncomeTrendByBook(bookId, year)

    override fun getYearlyExpenseByCategoryByBook(bookId: Long, year: String): Flow<List<CategoryTotalWithCount>> =
        billDao.getYearlyExpenseByCategoryByBook(bookId, year)

    override fun getYearlyIncomeByCategoryByBook(bookId: Long, year: String): Flow<List<CategoryTotalWithCount>> =
        billDao.getYearlyIncomeByCategoryByBook(bookId, year)

    override fun getCategoryUsageCounts(type: String): Flow<List<CategoryTotalWithCount>> =
        billDao.getCategoryUsageCounts(BillType.from(type))

    override suspend fun updateCategoryNameInBills(oldName: String, newName: String) =
        appDatabase.withTransaction {
            billDao.updateCategoryName(oldName, newName)
            // 预算的分类维度存的是名字：不同步会让改名后的分类预算进度恒为 0
            appDatabase.budgetDao().renameCategory(oldName, newName)
        }

    override suspend fun countByCategory(category: String): Int =
        billDao.countByCategory(category)

    /**
     * 批量删除账单（按分类/钱包/账本）：与单条 [deleteBill] 保持一致 ——
     * 进回收站、回滚钱包余额，事务提交后再删除图片文件。
     */
    private suspend fun deleteBillsToRecycleBin(
        select: suspend () -> List<Bill>,
        delete: suspend () -> Unit
    ) {
        // 查询必须在事务内：先查后删的两段式会让"查询之后、删除之前"新写入的
        // 目标账单被硬删（无回收站行、余额不回滚）
        val bills = appDatabase.withTransaction {
            val selected = select()
            selected.forEach { bill ->
                detachReimbursementOnDelete(bill)
                recycleBinDao.insert(bill.toRecycleBin())
                revertOldBalance(bill)
            }
            delete()
            selected
        }
        // 事务提交成功后再清理图片文件，避免回滚时误删
        bills.forEach { deleteImageFiles(it.images) }
    }

    // 分类名在演示与真实之间共享，删分类连带删账单必须按演示态隔离，
    // 否则演示期删分类会把用户的真实账单卷进回收站并回滚余额
    override suspend fun deleteByCategory(category: String) {
        val demo = preferencesManager.demoMode.first()
        deleteBillsToRecycleBin({ billDao.getBillsByCategoryOnce(category, demo) }) {
            billDao.deleteByCategory(category, demo)
        }
    }

    override suspend fun countByWallet(walletId: Long): Int =
        billDao.countByWallet(walletId)

    override suspend fun deleteByWallet(walletId: Long) =
        deleteBillsToRecycleBin({ billDao.getBillsByWalletOnce(walletId) }) {
            billDao.deleteByWallet(walletId)
        }

    override suspend fun countByBook(bookId: Long): Int =
        billDao.countByBook(bookId)

    override suspend fun deleteByBook(bookId: Long) =
        deleteBillsToRecycleBin({ billDao.getBillsByBookOnce(bookId) }) {
            billDao.deleteByBook(bookId)
        }
}
