package com.palmnote.ui.settings

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.BillType
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.theme.PalmNoteTheme
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * 账户详情 / 账户账单页的渲染钉：有数据时各分区（余额主卡 / 本月收支 / 最近账单 / 账户信息）
 * 都能按账户维度正确聚合与展示；空态给「记一笔」入口；信用卡走欠款口径。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], application = Application::class, qualifiers = "zh")
class WalletDetailScreenRenderTest {

    @get:Rule
    val compose = createComposeRule()

    private val walletId = 7L
    private val currentMonth = YearMonth.now().toString()
    private val now = System.currentTimeMillis()

    private val bankWallet = Wallet(
        id = walletId,
        name = "招商银行储蓄卡",
        type = Wallet.TYPE_BANK_CARD,
        bankName = "招商银行",
        cardNumber = "8888",
        initialBalance = 0L,
        currentBalance = 93200L,
        isDefault = true,
        description = "工资卡",
        createdAt = now
    )

    private val otherWallet = Wallet(id = 9L, name = "现金", type = Wallet.TYPE_CASH, currentBalance = 0L)

    private val bills = listOf(
        Bill(
            id = 1L,
            amount = 3200L,
            type = BillType.EXPENSE,
            category = "餐饮",
            date = now,
            yearMonth = currentMonth,
            walletId = walletId,
            walletAmount = 3200L,
            merchant = "瑞幸咖啡"
        ),
        Bill(
            id = 2L,
            amount = 100000L,
            type = BillType.INCOME,
            category = "工资",
            date = now - 86_400_000L,
            yearMonth = currentMonth,
            walletId = walletId,
            walletAmount = 100000L
        ),
        Bill(
            id = 3L,
            amount = 5000L,
            type = BillType.TRANSFER,
            category = "",
            date = now - 2 * 86_400_000L,
            yearMonth = currentMonth,
            walletId = walletId,
            toWalletId = otherWallet.id,
            walletAmount = 5000L,
            toWalletAmount = 5000L
        )
    )

    private fun vmOf(wallet: Wallet, bills: List<Bill>): WalletDetailViewModel {
        val vm = mockk<WalletDetailViewModel>(relaxed = true)
        every { vm.walletFlow(any()) } returns flowOf(wallet)
        every { vm.billsFlow(any()) } returns flowOf(bills)
        every { vm.wallets } returns MutableStateFlow(listOf(wallet, otherWallet))
        every { vm.presetCategoryOverrides } returns MutableStateFlow(emptyMap())
        every { vm.customExpenseCategories } returns MutableStateFlow(emptyList())
        every { vm.customIncomeCategories } returns MutableStateFlow(emptyList())
        return vm
    }

    private fun scrollToText(text: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    }

    @Test
    fun `有数据时卡面与本月收支按账户聚合`() {
        compose.setContent {
            PalmNoteTheme {
                WalletDetailScreen(walletId = walletId, viewModel = vmOf(bankWallet, bills))
            }
        }
        // 顶栏统一标题「账户详情」，账户名在卡面上
        compose.onNodeWithText("账户详情").assertIsDisplayed()
        compose.onAllNodesWithText("招商银行储蓄卡").onFirst().assertIsDisplayed()
        compose.onNodeWithText("当前余额").assertIsDisplayed()
        compose.onNodeWithText("¥932.00").assertIsDisplayed()
        compose.onNodeWithText("主卡").assertIsDisplayed()
        compose.onNodeWithText("工资卡").assertIsDisplayed()
        compose.onNodeWithText("记一笔").assertIsDisplayed()
        compose.onNodeWithText("调整余额").assertIsDisplayed()
        scrollToText("累计支出 ¥32.00 · 累计收入 ¥1,000.00")
        compose.onNodeWithText("累计支出 ¥32.00 · 累计收入 ¥1,000.00").assertIsDisplayed()
        compose.onNodeWithText("月度收支").assertExists()
        // 本月支出：列内数字 + 趋势柱顶读数，两处都应出现
        assert(compose.onAllNodesWithText("¥32.00").fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithText("¥1,000.00").assertExists()
        compose.onNodeWithText("¥968.00").assertExists()
    }

    @Test
    fun `最近账单与账户信息在有数据时展示`() {
        compose.setContent {
            PalmNoteTheme {
                WalletDetailScreen(walletId = walletId, viewModel = vmOf(bankWallet, bills))
            }
        }
        scrollToText("最近账单")
        compose.onNodeWithText("最近账单").assertIsDisplayed()
        compose.onNodeWithText("全部 3 笔").assertIsDisplayed()
        compose.onAllNodesWithText("餐饮").onFirst().assertIsDisplayed()
        compose.onNodeWithText("转账").assertExists()

        scrollToText("账户信息")
        compose.onNodeWithText("账户信息").assertIsDisplayed()
        compose.onNodeWithText("招商银行").assertIsDisplayed()
        compose.onNodeWithText("尾号 8888").assertIsDisplayed()
        compose.onNodeWithText("工资卡").assertIsDisplayed()
    }

    @Test
    fun `空账户给记一笔入口而不是空白卡`() {
        compose.setContent {
            PalmNoteTheme {
                WalletDetailScreen(walletId = walletId, viewModel = vmOf(bankWallet, emptyList()))
            }
        }
        // 滚动前：操作行「记一笔」在首屏
        compose.onAllNodesWithText("记一笔").onFirst().assertIsDisplayed()
        scrollToText("还没有账单记录")
        compose.onNodeWithText("还没有账单记录").assertIsDisplayed()
        compose.onNodeWithText("记一笔后，这里会显示这个账户的近期流水").assertIsDisplayed()
    }

    @Test
    fun `信用卡走欠款口径并给额度设置引导`() {
        val credit = bankWallet.copy(
            name = "招商银行信用卡",
            type = Wallet.TYPE_CREDIT_CARD,
            currentBalance = 252410L,
            initialBalance = 0L
        )
        compose.setContent {
            PalmNoteTheme {
                WalletDetailScreen(walletId = credit.id, viewModel = vmOf(credit, emptyList()))
            }
        }
        compose.onNodeWithText("当前待还").assertIsDisplayed()
        compose.onNodeWithText("信用卡 · 尾号 8888").assertIsDisplayed()
        compose.onNodeWithText("¥2,524.10").assertIsDisplayed()
        compose.onNodeWithText("调整欠款").assertIsDisplayed()
        // 未配置额度/账期：渲染引导卡而不是空数据卡
        scrollToText("设置信用额度与账期")
        compose.onNodeWithText("设置信用额度与账期").assertIsDisplayed()
        compose.onNodeWithText("去设置").assertExists()
        scrollToText("账户信息")
        compose.onNodeWithText("初始欠款").assertExists()
    }

    @Test
    fun `已配置的信用卡展示额度进度与账期`() {
        val credit = bankWallet.copy(
            name = "招商银行信用卡",
            type = Wallet.TYPE_CREDIT_CARD,
            currentBalance = 252410L,
            initialBalance = 0L,
            creditLimit = 5000000L,
            billingDay = 25,
            repayDay = 13
        )
        compose.setContent {
            PalmNoteTheme {
                WalletDetailScreen(walletId = credit.id, viewModel = vmOf(credit, emptyList()))
            }
        }
        // 卡面右下角：可用额度（与下方额度卡重复出现）
        compose.onAllNodesWithText("可用额度").onFirst().assertIsDisplayed()
        scrollToText("信用与账期")
        compose.onNodeWithText("信用与账期").assertIsDisplayed()
        compose.onAllNodesWithText("¥47,475.90").onFirst().assertExists()
        compose.onNodeWithText("总额度").assertExists()
        compose.onNodeWithText("¥50,000.00").assertExists()
        compose.onNodeWithText("已用 ¥2,524.10").assertExists()
        compose.onNodeWithText("已用 5%").assertExists()
        compose.onNodeWithText("每月 25 日").assertExists()
        compose.onNodeWithText("每月 13 日").assertExists()
        compose.onNodeWithText("下次账单日").assertExists()
        compose.onNodeWithText("下次还款日").assertExists()
    }

    @Test
    fun `月度收支卡可切换月份`() {
        compose.setContent {
            PalmNoteTheme {
                WalletDetailScreen(walletId = walletId, viewModel = vmOf(bankWallet, bills))
            }
        }
        scrollToText("月度收支")
        compose.onNodeWithText("月度收支").assertIsDisplayed()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val thisMonth = YearMonth.now()
        compose.onNodeWithText(DateUtils.formatDisplayMonth(context, thisMonth.toString())).performClick()
        compose.onNodeWithText("选择月份").assertIsDisplayed()
        compose.onNodeWithText("回到本月").assertExists()
        // 选一个同一年、且不在近 6 个月趋势窗口内的月份（本月往前 6 个月；跨年场景跳过）
        val target = thisMonth.minusMonths(6).takeIf { it.year == thisMonth.year }
        if (target != null) {
            val monthLabel = Month.of(target.monthValue).getDisplayName(TextStyle.SHORT, Locale.getDefault())
            compose.onNodeWithText(monthLabel).performClick()
            compose.onNodeWithText(DateUtils.formatDisplayMonth(context, target.toString())).assertExists()
        }
    }

    @Test
    fun `账户账单页按月分组并给全量合计`() {
        compose.setContent {
            PalmNoteTheme {
                WalletBillsScreen(walletId = walletId, viewModel = vmOf(bankWallet, bills))
            }
        }
        scrollToText("共 3 笔")
        compose.onNodeWithText("共 3 笔").assertIsDisplayed()
        compose.onNodeWithText("餐饮").assertExists()
        // 月份头：2026年12月（当前月，小计支出 ¥32.00 · 收入 ¥1,000.00）
        assert(compose.onAllNodesWithText("支出 ¥32.00 · 收入 ¥1,000.00").fetchSemanticsNodes().isNotEmpty())
    }
}
