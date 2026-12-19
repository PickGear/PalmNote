package com.palmnote.ui.bills

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.palmnote.app.R
import com.palmnote.domain.model.BillType
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.util.BillMoneyCalculator
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.ui.components.CapsuleSwitch
import com.palmnote.ui.theme.DopamineAmber
import com.palmnote.ui.theme.ErrorLight

internal fun isDecimalInput(raw: String): Boolean {
    val cleaned = raw.replace(",", "").trim()
    if (cleaned.isEmpty()) return true
    if (cleaned.length > 16) return false
    return cleaned.all { it.isDigit() || it == '.' } && cleaned.count { it == '.' } <= 1
}

@Composable
internal fun BillRateSection(
    formState: AddBillFormState,
    moneyPreview: BillMoneyCalculator.BillMoneyResult,
    autoUpdateRate: Boolean,
    viewModel: BillViewModel,
    onNavigateToCurrency: () -> Unit
) {
    val showRateSection = formState.type != BillType.TRANSFER &&
        moneyPreview.billCurrency != moneyPreview.walletCurrency
    val needsBasePreview = formState.type != BillType.TRANSFER &&
        moneyPreview.walletCurrency != moneyPreview.baseCurrency
    val toCurrency = if (formState.type == BillType.TRANSFER) moneyPreview.toWalletCurrency else null
    val showTransferCrossSection = toCurrency != null && toCurrency != moneyPreview.walletCurrency
    val hasMissingRate = formState.type != BillType.TRANSFER && moneyPreview.missingRateFrom != null
    if (!showRateSection && !needsBasePreview && !showTransferCrossSection) return
    Spacer(modifier = Modifier.height(10.dp))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            if (showRateSection) {
                RateToWalletBlock(formState, moneyPreview, autoUpdateRate, viewModel, onNavigateToCurrency)
            }
            if (needsBasePreview) {
                BaseAmountPreviewRow(
                    baseAmount = moneyPreview.baseAmountMinor,
                    baseCurrency = moneyPreview.baseCurrency,
                    addTopSpace = showRateSection
                )
            }
            if (hasMissingRate) {
                MissingRateBlock(moneyPreview, onNavigateToCurrency)
            }
            if (showTransferCrossSection && toCurrency != null) {
                TransferToAmountField(formState, moneyPreview, toCurrency, viewModel)
            }
        }
    }
}

@Composable
private fun RateToWalletBlock(
    formState: AddBillFormState,
    moneyPreview: BillMoneyCalculator.BillMoneyResult,
    autoUpdateRate: Boolean,
    viewModel: BillViewModel,
    onNavigateToCurrency: () -> Unit
) {
    Text(
        text = stringResource(
            R.string.bill_wallet_currency_diff,
            moneyPreview.billCurrency,
            moneyPreview.walletCurrency
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(6.dp))
    val displayedRate = if (formState.rateToWalletInput.isBlank()) {
        moneyPreview.rateToWallet.orEmpty()
    } else {
        formState.rateToWalletInput
    }
    RateInputRow(
        displayedRate = displayedRate,
        editable = formState.rateEditable,
        billCurrency = moneyPreview.billCurrency,
        walletCurrency = moneyPreview.walletCurrency,
        viewModel = viewModel
    )
    if (displayedRate.isNotBlank()) {
        RateAutoUpdateHint(autoUpdateRate = autoUpdateRate, onNavigateToCurrency = onNavigateToCurrency)
    }
    moneyPreview.walletAmountMinor?.let { walletMinor ->
        Spacer(modifier = Modifier.height(10.dp))
        AccountAmountPill(walletMinor, moneyPreview.walletCurrency)
    }
}

@Composable
private fun RateInputRow(
    displayedRate: String,
    editable: Boolean,
    billCurrency: String,
    walletCurrency: String,
    viewModel: BillViewModel
) {
    val mutedText = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = displayedRate,
            onValueChange = { raw ->
                if (isDecimalInput(raw)) {
                    viewModel.updateForm { copy(rateToWalletInput = raw, amountError = null) }
                }
            },
            readOnly = !editable,
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.bill_rate_to_wallet, billCurrency, walletCurrency)) },
            placeholder = { Text(stringResource(R.string.bill_rate_missing_short)) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = if (editable) MaterialTheme.colorScheme.onSurface else mutedText,
                unfocusedTextColor = if (editable) MaterialTheme.colorScheme.onSurface else mutedText,
                focusedLabelColor = if (editable) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedBorderColor = if (editable) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true
        )
        Spacer(modifier = Modifier.width(10.dp))
        CapsuleSwitch(
            checked = editable,
            onCheckedChange = { on -> viewModel.updateForm { copy(rateEditable = on) } }
        )
    }
}

@Composable
private fun RateAutoUpdateHint(autoUpdateRate: Boolean, onNavigateToCurrency: () -> Unit) {
    Text(
        text = stringResource(if (autoUpdateRate) R.string.bill_rate_hint_auto else R.string.bill_rate_hint_off),
        style = MaterialTheme.typography.bodySmall,
        color = if (autoUpdateRate) MaterialTheme.colorScheme.onSurfaceVariant else DopamineAmber
    )
    if (!autoUpdateRate) {
        TextButton(
            onClick = onNavigateToCurrency,
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
        ) {
            Text(stringResource(R.string.bill_rate_go_update))
        }
    }
}

@Composable
private fun AccountAmountPill(walletMinor: Long, walletCurrency: String) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        color = DopamineAmber.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.bill_account_amount),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = DopamineAmber
            )
            Text(
                text = CurrencyUtils.formatCurrency(context, walletMinor, walletCurrency),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun BaseAmountPreviewRow(baseAmount: Long?, baseCurrency: String, addTopSpace: Boolean) {
    if (baseAmount == null) return
    val context = LocalContext.current
    if (addTopSpace) Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(
            R.string.bill_base_amount_preview,
            CurrencyUtils.formatCurrency(context, baseAmount, baseCurrency)
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun MissingRateBlock(
    moneyPreview: BillMoneyCalculator.BillMoneyResult,
    onNavigateToCurrency: () -> Unit
) {
    val missingFrom = moneyPreview.missingRateFrom
    val missingTo = moneyPreview.missingRateTo
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = if (missingFrom != null && missingTo != null) {
            stringResource(R.string.bill_missing_rate, missingFrom, missingTo)
        } else {
            stringResource(R.string.bill_rate_missing_short)
        },
        style = MaterialTheme.typography.bodySmall,
        color = ErrorLight
    )
    TextButton(
        onClick = onNavigateToCurrency,
        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
    ) {
        Text(stringResource(R.string.bill_go_currency_settings))
    }
}

@Composable
private fun TransferToAmountField(
    formState: AddBillFormState,
    moneyPreview: BillMoneyCalculator.BillMoneyResult,
    toCurrency: String,
    viewModel: BillViewModel
) {
    val toMeta = CurrencyMeta.ofOrNull(toCurrency)
    val autoToText = moneyPreview.toWalletAmountMinor?.let { toMeta?.toPlainString(it) }.orEmpty()
    val toDisplay = if (formState.toWalletAmountInput.isBlank()) autoToText else formState.toWalletAmountInput
    OutlinedTextField(
        value = toDisplay,
        onValueChange = { raw ->
            if (raw.length <= 16 && raw.all { it.isDigit() || it == '.' }) {
                viewModel.updateForm { copy(toWalletAmountInput = raw, amountError = null) }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.bill_to_amount)) },
        placeholder = { Text(stringResource(R.string.bill_rate_missing_short)) },
        prefix = { Text(toMeta?.symbol ?: "") },
        supportingText = { TransferToAmountHint(formState, moneyPreview, toCurrency) },
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true
    )
}

@Composable
private fun TransferToAmountHint(
    formState: AddBillFormState,
    moneyPreview: BillMoneyCalculator.BillMoneyResult,
    toCurrency: String
) {
    val missing = formState.toWalletAmountInput.isBlank() &&
        moneyPreview.toWalletAmountMinor == null &&
        moneyPreview.amountMinor != null
    Text(
        text = if (missing) {
            stringResource(
                R.string.bill_missing_transfer_rate,
                moneyPreview.walletCurrency,
                toCurrency
            )
        } else {
            stringResource(R.string.bill_transfer_auto_hint)
        }
    )
}
