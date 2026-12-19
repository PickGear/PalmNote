package com.palmnote.ui.settings

import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.repository.WalletRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WalletViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var walletRepository: WalletRepository
    private lateinit var viewModel: WalletViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        walletRepository = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        // ViewModel 持有 stateIn(viewModelScope, WhileSubscribed(5000)) 的分享协程。
        // 必须与各测试的 runTest 共用 testDispatcher.scheduler：否则 runTest 结束时
        // Main 调度器上残留的 5 秒延迟任务会漏到下一测，表现为 UncaughtExceptionsBeforeTest。
        if (::viewModel.isInitialized) {
            viewModel.viewModelScope.cancel()
            testDispatcher.scheduler.advanceUntilIdle()
        }
        Dispatchers.resetMain()
    }

    private fun createViewModel(): WalletViewModel {
        val prefs = mockk<com.palmnote.data.datastore.PreferencesManager>(relaxed = true)
        every { prefs.baseCurrency } returns MutableStateFlow("CNY")
        every { prefs.walletQuickPresetIds } returns MutableStateFlow(listOf("cash", "wechat", "alipay", "debit_card"))
        return WalletViewModel(walletRepository, prefs)
    }

    /** 全部测试共用 Main 的 scheduler，避免双调度器把协程残留给下一测。 */
    private fun runTestOnMain(block: suspend kotlinx.coroutines.test.TestScope.() -> Unit) =
        runTest(testDispatcher.scheduler, testBody = block)

    @Test
    fun `wallets exposes repository data`() = runTestOnMain {
        val wallets = listOf(
            Wallet(id = 1, name = "现金", type = "CASH"),
            Wallet(id = 2, name = "微信", type = "E_WALLET")
        )
        coEvery { walletRepository.getAllWallets() } returns MutableStateFlow(wallets)
        coEvery { walletRepository.getTotalBalance() } returns MutableStateFlow(null)

        viewModel = createViewModel()

        viewModel.wallets.test {
            assertEquals(emptyList<Wallet>(), awaitItem())
            val items = awaitItem()
            assertEquals(2, items.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `wallets emits updated list after add`() = runTestOnMain {
        val walletFlow = MutableStateFlow(emptyList<Wallet>())
        coEvery { walletRepository.getAllWallets() } returns walletFlow
        coEvery { walletRepository.getTotalBalance() } returns MutableStateFlow(null)

        viewModel = createViewModel()

        viewModel.wallets.test {
            assertEquals(emptyList<Wallet>(), awaitItem())
            walletFlow.value = listOf(Wallet(id = 1, name = "新钱包", type = "CASH"))
            val items = awaitItem()
            assertEquals(1, items.size)
            assertEquals("新钱包", items[0].name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `totalBalance exposes repository data`() = runTestOnMain {
        coEvery { walletRepository.getAllWallets() } returns MutableStateFlow(emptyList())
        coEvery { walletRepository.getTotalBalance() } returns MutableStateFlow(250000L)

        viewModel = createViewModel()

        viewModel.totalBalance.test {
            assertEquals(null, awaitItem())
            val balance = awaitItem()
            assertEquals(250000L, balance)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `addWallet inserts wallet via repository`() = runTestOnMain {
        coEvery { walletRepository.getAllWallets() } returns MutableStateFlow(emptyList())
        coEvery { walletRepository.getTotalBalance() } returns MutableStateFlow(null)

        viewModel = createViewModel()

        val wallet = Wallet(name = "支付宝", type = "E_WALLET")
        viewModel.addWallet(wallet)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { walletRepository.insert(wallet) }
    }

    @Test
    fun `deleteWallet soft-deletes via repository`() = runTestOnMain {
        coEvery { walletRepository.getAllWallets() } returns MutableStateFlow(emptyList())
        coEvery { walletRepository.getTotalBalance() } returns MutableStateFlow(null)

        viewModel = createViewModel()

        viewModel.deleteWallet(1L)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { walletRepository.delete(1L) }
    }

    @Test
    fun `setDefault delegates to repository`() = runTestOnMain {
        coEvery { walletRepository.getAllWallets() } returns MutableStateFlow(emptyList())
        coEvery { walletRepository.getTotalBalance() } returns MutableStateFlow(null)

        viewModel = createViewModel()

        viewModel.setDefault(1L)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { walletRepository.setDefault(1L) }
    }

    @Test
    fun `updateWallet updates with new timestamp`() = runTestOnMain {
        coEvery { walletRepository.getAllWallets() } returns MutableStateFlow(emptyList())
        coEvery { walletRepository.getTotalBalance() } returns MutableStateFlow(null)

        viewModel = createViewModel()

        val wallet = Wallet(id = 1, name = "现金", type = "CASH")
        viewModel.updateWallet(wallet)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { walletRepository.update(match { it.name == "现金" && it.updatedAt > 0 }) }
    }
}
