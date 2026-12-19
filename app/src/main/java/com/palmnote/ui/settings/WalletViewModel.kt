package com.palmnote.ui.settings
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.repository.WalletRepository
import com.palmnote.ui.bills.DEFAULT_WALLET_QUICK_PRESET_IDS
import com.palmnote.ui.widget.WidgetUpdateHelper
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch


@HiltViewModel
class WalletViewModel @Inject constructor(
    private val walletRepository: WalletRepository,
    private val preferencesManager: com.palmnote.data.datastore.PreferencesManager
) : ViewModel() {

    val baseCurrency: StateFlow<String> = preferencesManager.baseCurrency
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "CNY")

    val quickPresetIds: StateFlow<List<String>> = preferencesManager.walletQuickPresetIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DEFAULT_WALLET_QUICK_PRESET_IDS)

    val wallets: StateFlow<List<Wallet>> = walletRepository.getAllWallets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalBalance: StateFlow<Long?> = walletRepository.getTotalBalance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 信用卡钱包「欠款」合计（正数=欠钱）；null = 没有启用的信用卡钱包，顶部汇总不显示该行。 */
    val creditCardDebt: StateFlow<Long?> = walletRepository.getTotalCreditCardBalance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 总览卡资产分布（按类型折算本位币；无数据/金额为 0 时为空，不展示分布条）。 */
    val walletDistribution: StateFlow<List<com.palmnote.domain.util.WalletDistribution.Slice>> =
        walletRepository.getWalletDistribution()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun getWalletByIdFlow(walletId: Long): Flow<Wallet?> =
        walletRepository.getWalletByIdFlow(walletId)

    fun setQuickPresetIds(ids: List<String>) {
        viewModelScope.launch {
            preferencesManager.setWalletQuickPresetIds(ids)
        }
    }

    fun addWallet(wallet: Wallet) {
        viewModelScope.launch {
            walletRepository.insert(wallet)
            WidgetUpdateHelper.refreshNetWorthWidgets()
            WidgetUpdateHelper.refreshDashboardWidgets()
        }
    }

    fun updateWallet(wallet: Wallet) {
        viewModelScope.launch {
            walletRepository.update(wallet.copy(updatedAt = System.currentTimeMillis()))
            // 编辑含改期初/当前余额：净值与概览 hero 都吃它
            WidgetUpdateHelper.refreshNetWorthWidgets()
            WidgetUpdateHelper.refreshDashboardWidgets()
        }
    }

    fun deleteWallet(id: Long) {
        viewModelScope.launch {
            walletRepository.delete(id)
        }
    }

    fun deleteWalletWithData(walletId: Long) {
        viewModelScope.launch {
            walletRepository.deleteWalletWithData(walletId)
            // 账单进回收站 + 钱包行消失：账单/净值/概览三路都要跟
            WidgetUpdateHelper.refreshBillWidgets()
            WidgetUpdateHelper.refreshNetWorthWidgets()
        }
    }

    fun setDefault(id: Long) {
        viewModelScope.launch {
            walletRepository.setDefault(id)
        }
    }

    fun setEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            walletRepository.setEnabled(id, enabled)
        }
    }
}
