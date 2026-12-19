package com.palmnote.ui.bills

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.palmnote.app.R
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.BillType
import com.palmnote.domain.util.BillMoneyCalculator
import com.palmnote.ui.components.toImageList
import com.palmnote.ui.theme.ErrorLight

internal data class BillFormUi(
    val isEditing: Boolean,
    val formState: AddBillFormState,
    val moneyPreview: BillMoneyCalculator.BillMoneyResult,
    val wallets: List<Wallet>,
    val autoUpdateRate: Boolean,
    val categoryUi: BillCategoryUi,
    val pendingReimbursements: List<Bill>,
    val walletPickerTarget: Boolean? = null
)

internal class BillFormActions(
    val onNavigateBack: () -> Unit,
    val onNavigateToWallet: () -> Unit,
    val onNavigateToCategory: (String) -> Unit,
    val onNavigateToCurrency: () -> Unit,
    val setShowCurrencyPicker: (Boolean) -> Unit,
    val setWalletPickerTarget: (Boolean?) -> Unit,
    val setShowMoreSheet: (Boolean) -> Unit,
    val setShowExpensePicker: (Boolean) -> Unit
)

@Composable
internal fun AddBillFormScaffold(
    ui: BillFormUi,
    actions: BillFormActions,
    viewModel: BillViewModel
) {
    Scaffold(
        topBar = { BillTopBar(ui.isEditing, actions.onNavigateBack) },
        bottomBar = {
            BillSaveBar(ui.isEditing, ui.formState, ui.moneyPreview) { viewModel.saveBill() }
        }
    ) { padding ->
        BillFormList(ui = ui, actions = actions, viewModel = viewModel, padding = padding)
    }
}

@Composable
private fun BillFormList(
    ui: BillFormUi,
    actions: BillFormActions,
    viewModel: BillViewModel,
    padding: PaddingValues
) {
    val formState = ui.formState
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        billMainItems(ui, actions, viewModel)
        billMetaItems(ui = ui, actions = actions, viewModel = viewModel)
        if (formState.type == BillType.INCOME && formState.category == REIMBURSEMENT_CATEGORY) {
            item {
                BillReimbursementCard(
                    formState = formState,
                    pendingReimbursements = ui.pendingReimbursements,
                    currency = ui.moneyPreview.billCurrency,
                    onOpenPicker = { actions.setShowExpensePicker(true) }
                )
            }
        }
        if (formState.saveError != null) {
            item {
                Text(
                    text = formState.saveError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorLight,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun LazyListScope.billMainItems(ui: BillFormUi, actions: BillFormActions, viewModel: BillViewModel) {
    val formState = ui.formState
    item { BillTypeItem(type = formState.type, viewModel = viewModel) }
    item {
        val fromWallet = ui.wallets.find { it.id == formState.walletId }
        val toWallet = ui.wallets.find { it.id == formState.toWalletId }
        Column {
            if (formState.type == BillType.TRANSFER) {
                BillAmountTransferCard(
                    type = formState.type,
                    amount = formState.amount,
                    currency = ui.moneyPreview.billCurrency,
                    error = formState.amountError,
                    fromWallet = fromWallet,
                    toWallet = toWallet,
                    moneyPreview = ui.moneyPreview,
                    feeInput = formState.feeInput,
                    activeTransferTarget = ui.walletPickerTarget,
                    onAmountChange = { viewModel.updateForm { copy(amount = it, amountError = null) } },
                    onCurrencyClick = { actions.setShowCurrencyPicker(true) },
                    onFeeChange = { viewModel.updateForm { copy(feeInput = it) } },
                    onFromClick = { actions.setWalletPickerTarget(false) },
                    onToClick = { actions.setWalletPickerTarget(true) },
                    onSwap = { viewModel.updateForm { swappedTransferForm(this) } }
                )
            } else {
                BillAmountWalletCard(
                    type = formState.type,
                    amount = formState.amount,
                    currency = ui.moneyPreview.billCurrency,
                    error = formState.amountError,
                    wallet = fromWallet,
                    placeholder = stringResource(R.string.wallet_select),
                    onAmountChange = { viewModel.updateForm { copy(amount = it, amountError = null) } },
                    onCurrencyClick = { actions.setShowCurrencyPicker(true) },
                    onWalletClick = { actions.setWalletPickerTarget(false) }
                )
            }
            BillRateSection(
                formState = formState,
                moneyPreview = ui.moneyPreview,
                autoUpdateRate = ui.autoUpdateRate,
                viewModel = viewModel,
                onNavigateToCurrency = actions.onNavigateToCurrency
            )
        }
    }
    if (formState.type != BillType.TRANSFER) {
        item {
            BillCategoryCard(
                formState = formState,
                categories = ui.categoryUi.categories,
                presetOverrides = ui.categoryUi.presetOverrides,
                viewModel = viewModel,
                onNavigateToCategory = actions.onNavigateToCategory
            )
        }
    }
}

@Composable
private fun BillTypeItem(type: BillType, viewModel: BillViewModel) {
    BillTypeSelector(
        type = type,
        onSelect = { newType ->
            viewModel.updateForm {
                copy(
                    type = newType,
                    category = "",
                    toWalletId = null,
                    isReimbursable = if (newType == BillType.EXPENSE) isReimbursable else false,
                    linkedExpenseIds = if (newType == BillType.INCOME) linkedExpenseIds else emptyList(),
                    amountError = null
                )
            }
        }
    )
}

private fun LazyListScope.billMetaItems(ui: BillFormUi, actions: BillFormActions, viewModel: BillViewModel) {
    val formState = ui.formState
    if (formState.type == BillType.TRANSFER) {
        item {
            TransferMetaCard(
                date = formState.date,
                note = formState.note,
                onDateChange = { viewModel.updateForm { copy(date = it) } },
                onNoteChange = { viewModel.updateForm { copy(note = it) } }
            )
        }
        item {
            BillMoreInfoRow(
                note = formState.note,
                merchant = "",
                location = "",
                imageCount = formState.images.toImageList().count { it.isNotBlank() },
                reimbursable = false,
                showReimbursable = false,
                recurringEnabled = formState.recurringTransferEnabled,
                isTransfer = true,
                onClick = { actions.setShowMoreSheet(true) }
            )
        }
        return
    }
    item {
        BillDateTimeCard(
            date = formState.date,
            onDateChange = { viewModel.updateForm { copy(date = it) } }
        )
    }
    item {
        BillMoreInfoRow(
            note = formState.note,
            merchant = formState.merchant,
            location = formState.location,
            imageCount = formState.images.toImageList().count { it.isNotBlank() },
            reimbursable = formState.isReimbursable,
            showReimbursable = formState.type == BillType.EXPENSE,
            onClick = { actions.setShowMoreSheet(true) }
        )
    }
}

@Composable
internal fun BillFormDialogs(
    ui: BillFormUi,
    actions: BillFormActions,
    viewModel: BillViewModel,
    showCurrencyPicker: Boolean,
    walletPickerTarget: Boolean?,
    showMoreSheet: Boolean,
    showExpensePicker: Boolean
) {
    if (showMoreSheet) {
        BillMoreSheet(
            formState = ui.formState,
            categories = ui.categoryUi.categories,
            viewModel = viewModel,
            onDismiss = { actions.setShowMoreSheet(false) }
        )
    }
    if (showExpensePicker) {
        ReimbursementExpensePickerDialog(
            expenses = ui.pendingReimbursements,
            currencyCode = ui.moneyPreview.billCurrency,
            selectedIds = ui.formState.linkedExpenseIds,
            onDismiss = { actions.setShowExpensePicker(false) },
            onConfirm = { ids ->
                viewModel.updateForm { copy(linkedExpenseIds = ids) }
                actions.setShowExpensePicker(false)
            }
        )
    }
    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            current = ui.moneyPreview.billCurrency,
            onDismiss = { actions.setShowCurrencyPicker(false) },
            onPick = { code ->
                viewModel.updateForm {
                    copy(currency = code, rateToWalletInput = "", rateEditable = false, amountError = null)
                }
                actions.setShowCurrencyPicker(false)
            }
        )
    }
    walletPickerTarget?.let { targetTo ->
        WalletPickerHost(
            formState = ui.formState,
            wallets = ui.wallets,
            targetTo = targetTo,
            viewModel = viewModel,
            onManage = {
                actions.setWalletPickerTarget(null)
                actions.onNavigateToWallet()
            },
            onDismiss = { actions.setWalletPickerTarget(null) }
        )
    }
}

@Composable
private fun WalletPickerHost(
    formState: AddBillFormState,
    wallets: List<Wallet>,
    targetTo: Boolean,
    viewModel: BillViewModel,
    onManage: () -> Unit,
    onDismiss: () -> Unit
) {
    val titleRes = when {
        targetTo -> R.string.wallet_select_to
        formState.type == BillType.TRANSFER -> R.string.wallet_select_from
        else -> R.string.wallet_select
    }
    val candidates = if (targetTo && formState.type == BillType.TRANSFER) {
        wallets.filter { it.id != formState.walletId }
    } else {
        wallets
    }
    WalletPickerSheet(
        title = stringResource(titleRes),
        wallets = candidates,
        selectedId = if (targetTo) formState.toWalletId else formState.walletId,
        onSelect = { wallet -> applyWalletPick(viewModel, formState, targetTo, wallet) },
        onManage = onManage,
        onDismiss = onDismiss
    )
}

private fun applyWalletPick(
    viewModel: BillViewModel,
    formState: AddBillFormState,
    targetTo: Boolean,
    wallet: Wallet
) {
    if (targetTo) {
        if (formState.toWalletId != wallet.id) {
            viewModel.updateForm { copy(toWalletId = wallet.id, toWalletAmountInput = "", amountError = null) }
        }
        return
    }
    val sameWallet = formState.walletId == wallet.id
    viewModel.updateForm {
        copy(
            walletId = wallet.id,
            toWalletId = if (formState.type == BillType.TRANSFER && formState.toWalletId == wallet.id) {
                null
            } else {
                formState.toWalletId
            },
            currency = if (sameWallet) formState.currency else "",
            rateToWalletInput = if (sameWallet) formState.rateToWalletInput else "",
            toWalletAmountInput = if (sameWallet) formState.toWalletAmountInput else "",
            rateEditable = if (sameWallet) formState.rateEditable else false,
            amountError = null
        )
    }
}
