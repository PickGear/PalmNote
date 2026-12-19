package com.palmnote.ui.bills

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.palmnote.app.R
import com.palmnote.data.db.entity.RecurringTransfer
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.model.RecurringFrequency
import com.palmnote.domain.repository.RecurringTransferRepository
import com.palmnote.domain.repository.WalletRepository
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.DateUtils
import com.palmnote.domain.util.RecurringTransferSchedule
import com.palmnote.ui.components.AppBottomSheet
import com.palmnote.ui.components.COMPACT_DRAG_HANDLE_PADDING
import com.palmnote.ui.components.ModuleCard
import com.palmnote.ui.components.toComposeColor
import com.palmnote.ui.theme.InfoBlue
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Composable
internal fun recurringFrequencyLabel(frequency: RecurringFrequency): String = stringResource(
    when (frequency) {
        RecurringFrequency.DAILY -> R.string.recurring_freq_daily
        RecurringFrequency.WEEKLY -> R.string.recurring_freq_weekly
        RecurringFrequency.MONTHLY -> R.string.recurring_freq_monthly
        RecurringFrequency.YEARLY -> R.string.recurring_freq_yearly
    }
)

/** 在记一笔页开启 / 修改周期转账用的配置弹层。 */
@Composable
internal fun RecurringTransferConfigSheet(
    initialFrequency: RecurringFrequency,
    date: Long,
    alreadyEnabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (RecurringFrequency) -> Unit
) {
    var selected by remember { mutableStateOf(initialFrequency) }
    val anchorDay = remember(date) { RecurringTransferSchedule.anchorDay(date) }
    val nextOccurrence = remember(date, selected) {
        val first = RecurringTransferSchedule.nextOccurrence(date, selected, anchorDay)
        RecurringTransferSchedule.firstAfter(first, selected, anchorDay, System.currentTimeMillis())
    }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        Text(
            text = stringResource(R.string.recurring_transfer_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.recurring_transfer_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecurringFrequency.entries.forEach { frequency ->
                FrequencyOption(
                    label = recurringFrequencyLabel(frequency),
                    selected = selected == frequency,
                    onClick = { selected = frequency },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = InfoBlue.copy(alpha = 0.09f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.recurring_transfer_next_label),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = DateUtils.formatDisplayDateTime(nextOccurrence),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = InfoBlue
                    )
                }
                Text(
                    text = recurringFrequencyLabel(selected),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InfoBlue
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.recurring_transfer_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Surface(
            onClick = { onConfirm(selected) },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primary
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(
                        if (alreadyEnabled) R.string.recurring_transfer_save else R.string.recurring_transfer_enable
                    ),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
internal fun FrequencyOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val active = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) active.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(1.5.dp, if (selected) active else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) active else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@HiltViewModel
class RecurringTransfersViewModel @Inject constructor(
    private val repository: RecurringTransferRepository,
    walletRepository: WalletRepository
) : ViewModel() {

    val rules: StateFlow<List<RecurringTransfer>> = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val wallets: StateFlow<List<Wallet>> = walletRepository.getAllWallets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { runCatching { repository.processDue() } }
    }

    fun setActive(id: Long, active: Boolean) {
        viewModelScope.launch { repository.setActive(id, active) }
    }

    fun skipNext(id: Long) {
        viewModelScope.launch { repository.skipNext(id) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun update(rule: RecurringTransfer) {
        viewModelScope.launch { repository.update(rule) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringTransfersScreen(
    onNavigateBack: () -> Unit,
    viewModel: RecurringTransfersViewModel = androidx.hilt.navigation.compose.hiltViewModel()
) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val wallets by viewModel.wallets.collectAsStateWithLifecycle()
    val walletById = remember(wallets) { wallets.associateBy { it.id } }
    var editingRule by remember { mutableStateOf<RecurringTransfer?>(null) }
    var deletingRule by remember { mutableStateOf<RecurringTransfer?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.recurring_transfer_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        if (rules.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(InfoBlue.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Repeat,
                        contentDescription = null,
                        tint = InfoBlue,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.recurring_transfer_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.recurring_transfer_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(rules, key = { it.id }) { rule ->
                    RecurringTransferRuleCard(
                        rule = rule,
                        fromWallet = walletById[rule.fromWalletId],
                        toWallet = walletById[rule.toWalletId],
                        onToggle = { viewModel.setActive(rule.id, it) },
                        onSkip = { viewModel.skipNext(rule.id) },
                        onEdit = { editingRule = rule },
                        onDelete = { deletingRule = rule }
                    )
                }
            }
        }
    }

    editingRule?.let { rule ->
        RecurringTransferEditSheet(
            rule = rule,
            onDismiss = { editingRule = null },
            onConfirm = { updated ->
                viewModel.update(updated)
                editingRule = null
            }
        )
    }

    deletingRule?.let { rule ->
        AlertDialog(
            onDismissRequest = { deletingRule = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.recurring_transfer_delete), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.recurring_transfer_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(rule.id)
                    deletingRule = null
                }) {
                    Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingRule = null }) {
                    Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun RecurringTransferRuleCard(
    rule: RecurringTransfer,
    fromWallet: Wallet?,
    toWallet: Wallet?,
    onToggle: (Boolean) -> Unit,
    onSkip: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    ModuleCard(tint = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WalletDot(fromWallet)
                    Text(
                        text = fromWallet?.name ?: stringResource(R.string.recurring_transfer_error_wallet),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        Icons.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    WalletDot(toWallet)
                    Text(
                        text = toWallet?.name ?: stringResource(R.string.recurring_transfer_error_wallet),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = CurrencyUtils.formatCurrency(context, rule.amount, rule.currency),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (rule.feeAmount > 0) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                R.string.bill_fee_custom,
                                CurrencyUtils.formatCurrency(context, rule.feeAmount, rule.currency)
                            ),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val scheduleText = if (rule.isActive) {
                    stringResource(
                        R.string.recurring_transfer_next,
                        DateUtils.formatDisplayDateTime(rule.nextRunAt)
                    )
                } else {
                    stringResource(R.string.recurring_transfer_paused)
                }
                Text(
                    text = "${recurringFrequencyLabel(rule.frequency)} · $scheduleText",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = rule.isActive, onCheckedChange = onToggle)
        }
        if (rule.lastError.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
            ) {
                Text(
                    text = stringResource(
                        if (rule.lastError == RecurringTransfer.ERROR_INSUFFICIENT_BALANCE) {
                            R.string.recurring_transfer_error_insufficient
                        } else {
                            R.string.recurring_transfer_error_wallet
                        }
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            if (rule.isActive) {
                TextButton(onClick = onSkip) {
                    Text(stringResource(R.string.recurring_transfer_skip), fontSize = 12.sp)
                }
            }
            TextButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.recurring_transfer_edit), fontSize = 12.sp)
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.recurring_transfer_delete),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun WalletDot(wallet: Wallet?) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(wallet?.color?.toComposeColor() ?: MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun RecurringTransferEditSheet(
    rule: RecurringTransfer,
    onDismiss: () -> Unit,
    onConfirm: (RecurringTransfer) -> Unit
) {
    val meta = CurrencyMeta.ofOrNull(rule.currency) ?: CurrencyMeta.CNY
    val toMeta = CurrencyMeta.ofOrNull(rule.toWalletCurrency)
    val crossCurrency = toMeta != null && rule.toWalletCurrency != rule.currency
    var amountInput by remember(rule.id) { mutableStateOf(meta.toPlainString(rule.amount)) }
    var toAmountInput by remember(rule.id) {
        mutableStateOf(toMeta?.toPlainString(rule.toWalletAmount) ?: "")
    }
    var feeInput by remember(rule.id) { mutableStateOf(if (rule.feeAmount > 0) meta.toPlainString(rule.feeAmount) else "") }
    var frequency by remember(rule.id) { mutableStateOf(rule.frequency) }
    var note by remember(rule.id) { mutableStateOf(rule.note) }
    val amountMinor = meta.parseMinor(amountInput)
    val toAmountMinor = if (crossCurrency) toMeta?.parseMinor(toAmountInput) else rule.toWalletAmount
    val feeMinor = if (feeInput.isBlank()) 0L else meta.parseMinor(feeInput)
    val valid = amountMinor != null && amountMinor > 0 &&
        feeMinor != null && feeMinor >= 0 &&
        toAmountMinor != null && toAmountMinor > 0
    // 改频率后下次执行时间按新周期重算，预览不能继续展示旧 nextRunAt
    val previewNextRunAt = remember(rule.id, rule.frequency, rule.startAt, rule.anchorDay, rule.nextRunAt, frequency) {
        if (frequency == rule.frequency) {
            rule.nextRunAt
        } else {
            val first = RecurringTransferSchedule.nextOccurrence(
                from = rule.startAt,
                frequency = frequency,
                anchorDay = rule.anchorDay
            )
            RecurringTransferSchedule.firstAfter(
                from = first,
                frequency = frequency,
                anchorDay = rule.anchorDay,
                after = System.currentTimeMillis()
            )
        }
    }

    AppBottomSheet(onDismissRequest = onDismiss, dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING) {
        Text(
            text = stringResource(R.string.recurring_transfer_edit),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecurringFrequency.entries.forEach { f ->
                FrequencyOption(
                    label = recurringFrequencyLabel(f),
                    selected = frequency == f,
                    onClick = { frequency = f },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = amountInput,
            onValueChange = { raw -> amountInput = raw.filter { it.isDigit() || it == '.' } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.recurring_transfer_amount)) },
            prefix = { Text(meta.symbol) },
            singleLine = true,
            isError = amountInput.isNotBlank() && amountMinor == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(8.dp))
        if (crossCurrency && toMeta != null) {
            OutlinedTextField(
                value = toAmountInput,
                onValueChange = { raw -> toAmountInput = raw.filter { it.isDigit() || it == '.' } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.recurring_transfer_to_amount, rule.toWalletCurrency)) },
                prefix = { Text(toMeta.symbol) },
                singleLine = true,
                isError = toAmountInput.isNotBlank() && toAmountMinor == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(
            value = feeInput,
            onValueChange = { raw -> feeInput = raw.filter { it.isDigit() || it == '.' } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.bill_fee_amount_label)) },
            placeholder = { Text("0") },
            prefix = { Text(meta.symbol) },
            singleLine = true,
            isError = feeInput.isNotBlank() && feeMinor == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.recurring_transfer_note)) },
            maxLines = 3,
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = buildString {
                append(stringResource(R.string.recurring_transfer_next_label)).append("：")
                append(DateUtils.formatDisplayDateTime(previewNextRunAt))
                if (toMeta != null) {
                    append(" · ")
                    append(CurrencyUtils.formatCurrency(LocalContext.current, rule.toWalletAmount, rule.toWalletCurrency))
                }
            },
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        Surface(
            onClick = {
                if (valid) {
                    onConfirm(
                        rule.copy(
                            amount = amountMinor!!,
                            toWalletAmount = toAmountMinor!!,
                            feeAmount = feeMinor!!,
                            frequency = frequency,
                            note = note.trim()
                        )
                    )
                }
            },
            enabled = valid,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.recurring_transfer_save),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (valid) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
