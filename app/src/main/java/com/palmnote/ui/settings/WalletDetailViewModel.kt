package com.palmnote.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.dao.BillDao
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.CategoryConfig
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.repository.WalletRepository
import com.palmnote.ui.components.CategoryItem
import com.palmnote.ui.components.toComposeColor
import com.palmnote.ui.widget.WidgetUpdateHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 账户详情页 / 账户账单页共用：单账户 Flow + 该账户流水 Flow + 分类样式 + 账户操作。
 * 与 [WalletViewModel] 分开，是为了不把账单查询塞进账户列表页的 ViewModel（列表页只关心账户与分布）。
 */
@HiltViewModel
class WalletDetailViewModel @Inject constructor(
    private val walletRepository: WalletRepository,
    private val billDao: BillDao,
    private val preferencesManager: PreferencesManager,
    private val cachedWallets: @JvmSuppressWildcards StateFlow<List<Wallet>>,
    private val cachedCategoryConfigs: @JvmSuppressWildcards StateFlow<List<CategoryConfig>>
) : ViewModel() {

    val wallets: StateFlow<List<Wallet>> = cachedWallets

    val presetCategoryOverrides: StateFlow<Map<String, String>> =
        preferencesManager.presetCategoryOverrides
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val customExpenseCategories: StateFlow<List<CategoryItem>> = cachedCategoryConfigs
        .map { configs ->
            configs.filter { it.type == "BILL_EXPENSE" && it.isEnabled }
                .map { CategoryItem(it.name, it.icon.imageVector, it.color.toComposeColor(), it.iconImage) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customIncomeCategories: StateFlow<List<CategoryItem>> = cachedCategoryConfigs
        .map { configs ->
            configs.filter { it.type == "BILL_INCOME" && it.isEnabled }
                .map { CategoryItem(it.name, it.icon.imageVector, it.color.toComposeColor(), it.iconImage) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun walletFlow(walletId: Long): Flow<Wallet?> = walletRepository.getWalletByIdFlow(walletId)

    fun billsFlow(walletId: Long): Flow<List<Bill>> = billDao.observeBillsByWallet(walletId)

    /** 手动调整余额（绝对金额）。与编辑页保存同款：同时刷新净值与概览小组件。 */
    fun adjustBalance(walletId: Long, newBalance: Long) {
        viewModelScope.launch {
            walletRepository.updateBalance(walletId, newBalance)
            WidgetUpdateHelper.refreshNetWorthWidgets()
            WidgetUpdateHelper.refreshDashboardWidgets()
        }
    }

    fun setDefault(walletId: Long) {
        viewModelScope.launch { walletRepository.setDefault(walletId) }
    }

    fun setEnabled(walletId: Long, enabled: Boolean) {
        viewModelScope.launch { walletRepository.setEnabled(walletId, enabled) }
    }

    /** 删除账户及其账单（账单进回收站），与列表页旧弹层的删除口径一致。 */
    fun deleteWallet(walletId: Long) {
        viewModelScope.launch {
            walletRepository.deleteWalletWithData(walletId)
            WidgetUpdateHelper.refreshBillWidgets()
            WidgetUpdateHelper.refreshNetWorthWidgets()
        }
    }
}
