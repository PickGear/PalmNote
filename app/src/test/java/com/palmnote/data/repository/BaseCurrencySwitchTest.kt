package com.palmnote.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.entity.Asset
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.Budget
import com.palmnote.data.db.entity.ExchangeRate
import com.palmnote.data.db.entity.PlanList
import com.palmnote.data.db.entity.PlanListItem
import com.palmnote.domain.model.BillType
import com.palmnote.domain.util.CurrencyUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 切换本位币：随时可切，切换时同步重算所有以本位币存储的历史数据，原币/钱包金额不动。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BaseCurrencySwitchTest {

    private lateinit var db: AppDatabase
    private lateinit var prefs: PreferencesManager
    private lateinit var repo: ExchangeRateRepository

    @Before
    fun setUp() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesManager(context, CoroutineScope(SupervisorJob() + Dispatchers.IO))
        prefs.setBaseCurrency("CNY")
        db.exchangeRateDao().clearAll()
        repo = ExchangeRateRepository(context, db.exchangeRateDao(), prefs, db)
    }

    @After
    fun tearDown() {
        CurrencyUtils.baseCurrency = "CNY"
        db.close()
    }

    @Suppress("LongMethod")
    @Test
    fun `切换本位币同步换算账单预算资产计划清单`() = runBlocking {
        val today = LocalDate.now().toEpochDay()
        db.exchangeRateDao().upsert(
            ExchangeRate("USD", "7.2", today, ExchangeRate.SOURCE_MANUAL, 0L)
        )

        val billId = db.billDao().insertBill(
            Bill(
                amount = 10000,
                type = BillType.EXPENSE,
                category = "餐饮",
                date = System.currentTimeMillis(),
                yearMonth = "2026-12",
                walletId = 1,
                currency = "CNY",
                walletCurrency = "CNY",
                walletAmount = 10000,
                baseCurrency = "CNY",
                baseAmount = 10000,
                rateToWallet = "1",
                rateWalletToBase = "1"
            )
        )
        db.billRecycleBinDao().insert(
            com.palmnote.data.db.entity.BillRecycleBin(
                originalId = 2,
                amount = 7200,
                type = BillType.EXPENSE,
                category = "交通",
                date = System.currentTimeMillis(),
                yearMonth = "2026-12",
                accountBookId = 1,
                currency = "CNY",
                walletCurrency = "CNY",
                walletAmount = 7200,
                baseCurrency = "CNY",
                baseAmount = 7200,
                rateToWallet = "1",
                rateWalletToBase = "1"
            )
        )
        db.budgetDao().insertBudget(Budget(totalBudget = 50000))
        db.assetDao().insertAsset(
            Asset(name = "手机", category = "数码", purchasePrice = 20000, currentValue = 15000)
        )
        val listId = db.planListDao().insertList(PlanList(title = "清单"))
        db.planListItemDao().insertItem(
            PlanListItem(listId = listId, content = "耳机", unitPrice = 7200)
        )

        val result = repo.changeBaseCurrency("USD")
        assertTrue(result.isSuccess)
        assertEquals("USD", prefs.baseCurrency.first())

        // 账单：base 从 CNY(100.00) 换算成 USD(13.89)，原币/钱包金额与币种不动
        val bill = db.billDao().getBillById(billId)!!
        assertEquals("CNY", bill.currency)
        assertEquals(10000L, bill.amount)
        assertEquals("CNY", bill.walletCurrency)
        assertEquals(10000L, bill.walletAmount)
        assertEquals("USD", bill.baseCurrency)
        assertEquals(1389L, bill.baseAmount)
        assertEquals("1", bill.rateToWallet)
        assertEquals("0.138888888889", bill.rateWalletToBase)

        // 回收站账单
        val recycled = db.billRecycleBinDao().getAll().first().first()
        assertEquals("USD", recycled.baseCurrency)
        assertEquals(1000L, recycled.baseAmount)
        assertEquals(7200L, recycled.amount)

        // 预算
        val budget = db.budgetDao().getAllBudgetsOnce().first()
        assertEquals(6944L, budget.totalBudget)

        // 资产
        val asset = db.assetDao().getAllAssetsOnce().first()
        assertEquals(2778L, asset.purchasePrice)
        assertEquals(2083L, asset.currentValue)

        // 计划清单
        val planItem = db.planListItemDao().getAllItemsOnce().first()
        assertEquals(1000L, planItem.unitPrice)

        // 汇率表以固定锚点 CNY 保存，切换本位币不会清空或改写历史
        val rates = db.exchangeRateDao().getAllOnce()
        assertTrue(rates.none { it.currency == "CNY" })
        assertEquals("7.2", rates.first { it.currency == "USD" }.rateToAnchor)
    }

    @Suppress("LongMethod")
    @Test
    fun `切换本位币按账单当天历史汇率重算且反复切换不漂移`() = runBlocking {
        val today = LocalDate.now().toEpochDay()
        val billDay = today - 10
        val billMillis = LocalDate.ofEpochDay(billDay)
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        db.exchangeRateDao().upsertAll(
            listOf(
                ExchangeRate("USD", "7.0", billDay, ExchangeRate.SOURCE_AUTO, 0L),
                ExchangeRate("USD", "7.2", today, ExchangeRate.SOURCE_AUTO, 0L)
            )
        )
        val billId = db.billDao().insertBill(
            Bill(
                amount = 10000,
                type = BillType.EXPENSE,
                category = "餐饮",
                date = billMillis,
                yearMonth = "2026-12",
                walletId = 1,
                currency = "CNY",
                walletCurrency = "CNY",
                walletAmount = 10000,
                baseCurrency = "CNY",
                baseAmount = 10000,
                rateToWallet = "1",
                rateWalletToBase = "1"
            )
        )

        assertTrue(repo.changeBaseCurrency("USD").isSuccess)
        val first = db.billDao().getBillById(billId)!!
        // 按账单当天 USD=7.0 折算：100.00 CNY = 14.2857 USD -> 1429 美分
        assertEquals("USD", first.baseCurrency)
        assertEquals(1429L, first.baseAmount)
        assertEquals("0.142857142857", first.rateWalletToBase)
        assertEquals(billDay, first.rateDate)

        // 切回 CNY：从不可变 walletAmount 重算，回到精确原值，无连续舍入漂移
        assertTrue(repo.changeBaseCurrency("CNY").isSuccess)
        val back = db.billDao().getBillById(billId)!!
        assertEquals("CNY", back.baseCurrency)
        assertEquals(10000L, back.baseAmount)
        assertEquals("1", back.rateWalletToBase)
    }
}
