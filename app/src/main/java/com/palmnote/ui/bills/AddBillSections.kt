package com.palmnote.ui.bills

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.palmnote.app.R
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.BillType
import com.palmnote.domain.util.BillMoneyCalculator
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.ui.components.AppBottomSheet
import com.palmnote.ui.components.CapsuleSwitch
import com.palmnote.ui.components.COMPACT_DRAG_HANDLE_PADDING
import com.palmnote.ui.components.CategoryItem
import com.palmnote.ui.components.CategoryPicker
import com.palmnote.ui.components.CompactTopAppBar
import com.palmnote.ui.components.CropPurpose
import com.palmnote.ui.components.ImageGridPicker
import com.palmnote.ui.components.ModuleCard
import com.palmnote.ui.components.toImageList
import com.palmnote.ui.theme.AccentOrange
import com.palmnote.ui.theme.DopamineAmber
import com.palmnote.ui.theme.ErrorLight
import com.palmnote.ui.theme.ExpenseRed
import com.palmnote.ui.theme.InfoBlue
import com.palmnote.ui.theme.StatusActive

@Composable
internal fun BillTopBar(isEditing: Boolean, onNavigateBack: () -> Unit) {
    CompactTopAppBar(
        title = if (isEditing) stringResource(R.string.bill_edit_bill) else stringResource(R.string.bill_add),
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        }
    )
}

@Composable
internal fun BillSaveBar(
    isEditing: Boolean,
    formState: AddBillFormState,
    moneyPreview: BillMoneyCalculator.BillMoneyResult,
    onSave: () -> Unit
) {
    val context = LocalContext.current
    val saveAmountText = moneyPreview.amountMinor?.let {
        CurrencyUtils.formatCurrency(context, it, moneyPreview.billCurrency)
    }
    val saveLabel = when {
        isEditing -> stringResource(R.string.save_changes)
        formState.type == BillType.TRANSFER && saveAmountText != null ->
            stringResource(R.string.bill_confirm_transfer_with_amount, saveAmountText)
        formState.type == BillType.TRANSFER -> stringResource(R.string.bill_confirm_transfer)
        saveAmountText != null -> stringResource(
            R.string.bill_save_with_amount,
            stringResource(if (formState.type == BillType.EXPENSE) R.string.bill_expense else R.string.bill_income),
            saveAmountText
        )
        else -> stringResource(R.string.save)
    }
    val buttonColor = when (formState.type) {
        BillType.EXPENSE -> ExpenseRed
        BillType.TRANSFER -> InfoBlue
        else -> StatusActive
    }
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            Button(
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .height(48.dp),
                enabled = !formState.isSaving,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = buttonColor)
            ) {
                if (formState.isSaving) {
                    CircularProgressIndicator(Modifier.size(22.dp), Color.White, 2.dp)
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Filled.Check, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            saveLabel,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BillCategoryCard(
    formState: AddBillFormState,
    categories: List<CategoryItem>,
    presetOverrides: Map<String, String>,
    viewModel: BillViewModel,
    onNavigateToCategory: (String) -> Unit
) {
    val context = LocalContext.current
    val categoryType = if (formState.type == BillType.EXPENSE) "BILL_EXPENSE" else "BILL_INCOME"
    ModuleCard(tint = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.bill_category),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }
        if (formState.categoryError != null) {
            Text(
                formState.categoryError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = ErrorLight,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        CategoryPicker(
            selected = formState.category,
            onSelected = { viewModel.updateForm { copy(category = it, categoryError = null) } },
            categories = categories,
            onManageCategories = { onNavigateToCategory(categoryType) },
            getDisplayName = { key ->
                resolvePresetCategoryName(presetOverrides, key, formState.type.value, context)
            }
        )
    }
}

internal fun swappedTransferForm(form: AddBillFormState): AddBillFormState = form.copy(
    walletId = form.toWalletId,
    toWalletId = form.walletId,
    currency = "",
    rateToWalletInput = "",
    toWalletAmountInput = "",
    rateEditable = false,
    amountError = null
)

@Composable
internal fun BillReimbursementCard(
    formState: AddBillFormState,
    pendingReimbursements: List<Bill>,
    currency: String,
    onOpenPicker: () -> Unit
) {
    val context = LocalContext.current
    val selectedPendingTotal = pendingReimbursements
        .filter { it.id in formState.linkedExpenseIds }
        .sumOf { (it.amount - it.reimbursedAmount).coerceAtLeast(0L) }
    ModuleCard(tint = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(14.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.reimbursement_income_section),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = reimbursementSummary(formState, selectedPendingTotal, currency, context),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = onOpenPicker) {
                Text(stringResource(R.string.reimbursement_select_expense))
            }
        }
    }
}

@Composable
private fun reimbursementSummary(
    formState: AddBillFormState,
    selectedPendingTotal: Long,
    currency: String,
    context: android.content.Context
): String = if (formState.linkedExpenseIds.isEmpty()) {
    stringResource(R.string.reimbursement_select_expense_hint)
} else {
    stringResource(
        R.string.reimbursement_selected_total,
        formState.linkedExpenseIds.size,
        CurrencyUtils.formatCurrency(context, selectedPendingTotal, currency)
    )
}

@Composable
internal fun BillMoreSheet(
    formState: AddBillFormState,
    categories: List<CategoryItem>,
    viewModel: BillViewModel,
    onDismiss: () -> Unit
) {
    val accentColor = if (formState.type == BillType.TRANSFER) {
        InfoBlue
    } else {
        categories.find { it.name == formState.category }?.color ?: AccentOrange
    }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        BillMoreSheetHeader(onDismiss = onDismiss)
        if (formState.type != BillType.TRANSFER) {
            BillMerchantLocationFields(
                merchant = formState.merchant,
                location = formState.location,
                onMerchantChange = { viewModel.updateForm { copy(merchant = it) } },
                onLocationChange = { viewModel.updateForm { copy(location = it) } }
            )
        }
        BillNoteField(
            note = formState.note,
            onNoteChange = { viewModel.updateForm { copy(note = it) } }
        )
        if (formState.type == BillType.TRANSFER && !formState.isEditing) {
            BillRecurringTransferRow(
                enabled = formState.recurringTransferEnabled,
                frequency = formState.recurringFrequency,
                date = formState.date,
                onToggle = { enabled ->
                    viewModel.updateForm { copy(recurringTransferEnabled = enabled) }
                },
                onFrequencyChange = { frequency ->
                    viewModel.updateForm { copy(recurringFrequency = frequency) }
                }
            )
        }
        if (formState.type == BillType.EXPENSE) {
            BillReimbursableRow(
                checked = formState.isReimbursable,
                onCheckedChange = { viewModel.updateForm { copy(isReimbursable = it) } }
            )
        }
        BillImageSection(
            images = formState.images.toImageList(),
            accentColor = accentColor,
            isTransfer = formState.type == BillType.TRANSFER,
            viewModel = viewModel
        )
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.bill_more_done), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BillMoreSheetHeader(onDismiss: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.bill_more_info),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.bill_more_done), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BillMerchantLocationFields(
    merchant: String,
    location: String,
    onMerchantChange: (String) -> Unit,
    onLocationChange: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = merchant,
            onValueChange = onMerchantChange,
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.merchant), maxLines = 1) },
            placeholder = { Text(stringResource(R.string.merchant_short_hint), maxLines = 1) },
            shape = MaterialTheme.shapes.medium,
            singleLine = true
        )
        OutlinedTextField(
            value = location,
            onValueChange = onLocationChange,
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.bill_location), maxLines = 1) },
            placeholder = { Text(stringResource(R.string.location_short_hint), maxLines = 1) },
            shape = MaterialTheme.shapes.medium,
            singleLine = true
        )
    }
}

@Composable
private fun BillNoteField(note: String, onNoteChange: (String) -> Unit) {
    OutlinedTextField(
        value = note,
        onValueChange = onNoteChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.bill_note_optional)) },
        placeholder = { Text(stringResource(R.string.note_hint)) },
        shape = MaterialTheme.shapes.medium,
        maxLines = 4
    )
}

@Composable
private fun BillReimbursableRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.VerifiedUser,
            contentDescription = null,
            tint = StatusActive,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.bill_reimbursable),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.bill_reimbursable_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        CapsuleSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun BillRecurringTransferRow(
    enabled: Boolean,
    frequency: com.palmnote.domain.model.RecurringFrequency,
    date: Long,
    onToggle: (Boolean) -> Unit,
    onFrequencyChange: (com.palmnote.domain.model.RecurringFrequency) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(InfoBlue.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Repeat,
                    contentDescription = null,
                    tint = InfoBlue,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.recurring_transfer_title),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                val summary = if (enabled) {
                    val anchorDay = remember(date) {
                        com.palmnote.domain.util.RecurringTransferSchedule.anchorDay(date)
                    }
                    val next = remember(date, frequency, anchorDay) {
                        val first = com.palmnote.domain.util.RecurringTransferSchedule.nextOccurrence(
                            from = date,
                            frequency = frequency,
                            anchorDay = anchorDay
                        )
                        com.palmnote.domain.util.RecurringTransferSchedule.firstAfter(
                            from = first,
                            frequency = frequency,
                            anchorDay = anchorDay,
                            after = System.currentTimeMillis()
                        )
                    }
                    stringResource(
                        R.string.recurring_transfer_sub_on,
                        recurringFrequencyLabel(frequency),
                        com.palmnote.domain.util.DateUtils.formatDisplayDateTime(next)
                    )
                } else {
                    stringResource(R.string.recurring_transfer_sub)
                }
                Text(
                    text = summary,
                    fontSize = 11.sp,
                    color = if (enabled) InfoBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CapsuleSwitch(checked = enabled, onCheckedChange = onToggle)
        }
        if (enabled) {
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                com.palmnote.domain.model.RecurringFrequency.entries.forEach { option ->
                    FrequencyOption(
                        label = recurringFrequencyLabel(option),
                        selected = option == frequency,
                        onClick = { onFrequencyChange(option) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.recurring_transfer_hint),
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

internal data class BillCategoryUi(
    val categories: List<CategoryItem>,
    val presetOverrides: Map<String, String>
)

@Composable
internal fun rememberBillCategoryUi(viewModel: BillViewModel, type: BillType): BillCategoryUi {
    val customExpenseCategories by viewModel.customExpenseCategories.collectAsStateWithLifecycle()
    val customIncomeCategories by viewModel.customIncomeCategories.collectAsStateWithLifecycle()
    val categoryUsageCounts by viewModel.categoryUsageCounts.collectAsStateWithLifecycle()
    val presetOverrides by viewModel.presetCategoryOverrides.collectAsStateWithLifecycle()
    val categories = remember(type, customExpenseCategories, customIncomeCategories, categoryUsageCounts, presetOverrides) {
        if (type == BillType.EXPENSE) {
            resolveExpenseCategoryItems(customExpenseCategories, presetOverrides, categoryUsageCounts)
        } else {
            resolveIncomeCategoryItems(customIncomeCategories, presetOverrides, categoryUsageCounts)
        }
    }
    return BillCategoryUi(categories = categories, presetOverrides = presetOverrides)
}

@Composable
internal fun rememberPendingReimbursements(viewModel: BillViewModel, billCurrency: String): List<Bill> {
    val allPending by viewModel.pendingReimbursements.collectAsStateWithLifecycle()
    return remember(allPending, billCurrency) {
        allPending.filter { it.currency == billCurrency }
    }
}

@Composable
private fun BillImageSection(
    images: List<String>,
    accentColor: Color,
    viewModel: BillViewModel,
    isTransfer: Boolean = false
) {
    ImageGridPicker(
        title = stringResource(if (isTransfer) R.string.bill_voucher_section else R.string.bill_image_section),
        images = images,
        accentColor = accentColor,
        hint = stringResource(if (isTransfer) R.string.bill_voucher_hint else R.string.bill_image_hint),
        cropPurpose = CropPurpose.BILL,
        onAddImage = { path, _ -> viewModel.addImage(path) },
        onRemoveImage = { viewModel.removeImage(it) },
        onReorderImages = { from, to -> viewModel.reorderImages(from, to) }
    )
}
