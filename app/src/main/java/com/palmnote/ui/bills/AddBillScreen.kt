package com.palmnote.ui.bills
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.R
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.BillType
import com.palmnote.domain.model.toMoney
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.DateUtils
import com.palmnote.domain.util.WalletGroups
import com.palmnote.ui.settings.WalletGroupLabels
import com.palmnote.ui.components.*
import com.palmnote.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBillScreen(
    billId: Long? = null,
    selectedDate: Long? = null,
    /** 从账户详情「记一笔」进入时预选的账户；null = 默认账户。 */
    initialWalletId: Long? = null,
    onNavigateBack: () -> Unit = {},
    onBillDateSaved: (Long) -> Unit = {},
    onNavigateToWallet: () -> Unit = {},
    onNavigateToCategory: (String) -> Unit = {},
    onNavigateToCurrency: () -> Unit = {},
    viewModel: BillViewModel = hiltViewModel()
) {
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val isEditing = billId != null
    LaunchedEffect(billId) {
        if (billId != null) {
            viewModel.initFormForEdit(billId)
        } else {
            viewModel.resetForm(selectedDate, initialWalletId)
        }
    }
    LaunchedEffect(formState.isSaved) {
        if (formState.isSaved) {
            onBillDateSaved(formState.date)
            onNavigateBack()
        }
    }
    AddBillForm(
        isEditing = isEditing,
        onNavigateBack = onNavigateBack,
        onNavigateToWallet = onNavigateToWallet,
        onNavigateToCategory = onNavigateToCategory,
        onNavigateToCurrency = onNavigateToCurrency,
        viewModel = viewModel
    )
}

@Composable
private fun AddBillForm(
    isEditing: Boolean,
    onNavigateBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    onNavigateToCategory: (String) -> Unit,
    onNavigateToCurrency: () -> Unit,
    viewModel: BillViewModel
) {
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val moneyPreview by viewModel.moneyPreview.collectAsStateWithLifecycle()
    val wallets by viewModel.wallets.collectAsStateWithLifecycle()
    val autoUpdateRate by viewModel.exchangeRateAutoUpdate.collectAsStateWithLifecycle()
    val categoryUi = rememberBillCategoryUi(viewModel, formState.type)
    val pendingReimbursements = rememberPendingReimbursements(viewModel, moneyPreview.billCurrency)
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var walletPickerTarget by remember { mutableStateOf<Boolean?>(null) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showExpensePicker by remember { mutableStateOf(false) }
    val ui = BillFormUi(
        isEditing = isEditing,
        formState = formState,
        moneyPreview = moneyPreview,
        wallets = wallets,
        autoUpdateRate = autoUpdateRate,
        categoryUi = categoryUi,
        pendingReimbursements = pendingReimbursements,
        walletPickerTarget = walletPickerTarget
    )
    val actions = BillFormActions(
        onNavigateBack = onNavigateBack,
        onNavigateToWallet = onNavigateToWallet,
        onNavigateToCategory = onNavigateToCategory,
        onNavigateToCurrency = onNavigateToCurrency,
        setShowCurrencyPicker = { showCurrencyPicker = it },
        setWalletPickerTarget = { walletPickerTarget = it },
        setShowMoreSheet = { showMoreSheet = it },
        setShowExpensePicker = { showExpensePicker = it }
    )
    AddBillFormScaffold(ui = ui, actions = actions, viewModel = viewModel)
    BillFormDialogs(
        ui = ui,
        actions = actions,
        viewModel = viewModel,
        showCurrencyPicker = showCurrencyPicker,
        walletPickerTarget = walletPickerTarget,
        showMoreSheet = showMoreSheet,
        showExpensePicker = showExpensePicker
    )
}
@Composable
internal fun BillTypeSelector(type: BillType, onSelect: (BillType) -> Unit) {
    val items = listOf(
        Triple(BillType.EXPENSE, R.string.bill_expense, Icons.Filled.ArrowUpward),
        Triple(BillType.INCOME, R.string.bill_income, Icons.Filled.ArrowDownward),
        Triple(BillType.TRANSFER, R.string.bill_transfer, Icons.Filled.SwapHoriz)
    )
    val selectedIndex = items.indexOfFirst { it.first == type }.coerceAtLeast(0)
    val pillShape = RoundedCornerShape(50)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(pillShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
    ) {
        val itemWidth = maxWidth / items.size
        val pillOffset by animateDpAsState(
            targetValue = itemWidth * selectedIndex,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            label = "billTypeSelectorOffset"
        )
        val pillColor by animateColorAsState(
            targetValue = billTypeActiveColor(items[selectedIndex].first),
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            label = "billTypeSelectorColor"
        )
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(itemWidth)
                .fillMaxHeight()
                .clip(pillShape)
                .background(pillColor)
        )
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, (itemType, labelRes, _) ->
                val active = index == selectedIndex
                BillTypeSegment(
                    type = itemType,
                    label = stringResource(labelRes),
                    active = active,
                    activeColor = billTypeActiveColor(itemType),
                    onClick = { if (!active) onSelect(itemType) },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun BillTypeSegment(
    type: BillType,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "billTypeSegmentPress"
    )
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BillTypeIcon(type = type, active = active, activeColor = activeColor)
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

private fun billTypeActiveColor(itemType: BillType): Color = when (itemType) {
    BillType.EXPENSE -> ExpenseRed
    BillType.INCOME -> StatusActive
    else -> InfoBlue
}

@Composable
private fun BillTypeIcon(type: BillType, active: Boolean, activeColor: Color) {
    val glyphModifier = if (active) {
        Modifier
            .size(21.dp)
            .background(Color.White, androidx.compose.foundation.shape.CircleShape)
            .padding(4.5.dp)
    } else {
        Modifier.size(18.dp)
    }
    Canvas(modifier = glyphModifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = if (active) 2.1.dp.toPx() else 2.0.dp.toPx()
        val path = Path()
        when (type) {
            BillType.EXPENSE -> {
                path.moveTo(w * 0.5f, h * 0.92f)
                path.lineTo(w * 0.5f, h * 0.12f)
                path.moveTo(w * 0.16f, h * 0.42f)
                path.lineTo(w * 0.5f, h * 0.10f)
                path.lineTo(w * 0.84f, h * 0.42f)
            }
            BillType.INCOME -> {
                path.moveTo(w * 0.5f, h * 0.08f)
                path.lineTo(w * 0.5f, h * 0.88f)
                path.moveTo(w * 0.16f, h * 0.58f)
                path.lineTo(w * 0.5f, h * 0.90f)
                path.lineTo(w * 0.84f, h * 0.58f)
            }
            else -> {
                // 转账：双横线加粗箭头
                path.moveTo(w * 0.08f, h * 0.32f)
                path.lineTo(w * 0.92f, h * 0.32f)
                path.moveTo(w * 0.66f, h * 0.08f)
                path.lineTo(w * 0.92f, h * 0.32f)
                path.lineTo(w * 0.66f, h * 0.56f)
                path.moveTo(w * 0.92f, h * 0.70f)
                path.lineTo(w * 0.08f, h * 0.70f)
                path.moveTo(w * 0.34f, h * 0.46f)
                path.lineTo(w * 0.08f, h * 0.70f)
                path.lineTo(w * 0.34f, h * 0.94f)
            }
        }
        drawPath(
            path = path,
            color = activeColor,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun BillAmountCardShell(
    type: BillType,
    amount: String,
    currency: String,
    error: String?,
    onAmountChange: (String) -> Unit,
    onCurrencyClick: () -> Unit,
    feeLabel: String? = null,
    onFeeClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val billMeta = com.palmnote.domain.model.CurrencyMeta.ofOrNull(currency)
    val isTransfer = type == BillType.TRANSFER
    var showCalculator by remember { mutableStateOf(false) }
    ModuleCard(tint = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(14.dp)) {
        BillAmountHeader(
            isTransfer = isTransfer,
            currency = currency,
            billMeta = billMeta,
            onCurrencyClick = onCurrencyClick,
            feeLabel = feeLabel,
            onFeeClick = onFeeClick
        )
        Spacer(Modifier.height(8.dp))
        BillAmountFieldRow(
            amount = amount,
            symbol = billMeta?.symbol ?: "¥",
            decimals = billMeta?.decimals ?: 2,
            onAmountChange = onAmountChange,
            onCalculatorClick = { showCalculator = true }
        )
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = ErrorLight,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        Spacer(Modifier.height(10.dp))
        content()
    }
    if (showCalculator) {
        BillCalculatorSheet(
            initialAmount = amount,
            onDismiss = { showCalculator = false },
            onApply = {
                onAmountChange(it)
                showCalculator = false
            }
        )
    }
}

/** 支出 / 收入：金额与账户合并为一张卡片。 */
@Composable
internal fun BillAmountWalletCard(
    type: BillType,
    amount: String,
    currency: String,
    error: String?,
    wallet: Wallet?,
    placeholder: String,
    onAmountChange: (String) -> Unit,
    onCurrencyClick: () -> Unit,
    onWalletClick: () -> Unit
) {
    BillAmountCardShell(
        type = type,
        amount = amount,
        currency = currency,
        error = error,
        onAmountChange = onAmountChange,
        onCurrencyClick = onCurrencyClick
    ) {
        Text(
            text = stringResource(R.string.bill_wallet),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(7.dp))
        WalletAccountRow(
            wallet = wallet,
            placeholder = placeholder,
            onClick = onWalletClick
        )
    }
}

/** 转账：金额与转出 / 转入账户合并为一张卡片。 */
@Composable
internal fun BillAmountTransferCard(
    type: BillType,
    amount: String,
    currency: String,
    error: String?,
    fromWallet: Wallet?,
    toWallet: Wallet?,
    moneyPreview: com.palmnote.domain.util.BillMoneyCalculator.BillMoneyResult,
    feeInput: String,
    activeTransferTarget: Boolean? = null,
    onAmountChange: (String) -> Unit,
    onCurrencyClick: () -> Unit,
    onFeeChange: (String) -> Unit,
    onFromClick: () -> Unit,
    onToClick: () -> Unit,
    onSwap: () -> Unit
) {
    var showFeeDialog by remember { mutableStateOf(false) }
    val feeMinor = parseTransferFeeMinor(feeInput, moneyPreview.walletCurrency)
    val feeLabel = transferFeeLabel(feeInput, feeMinor, moneyPreview.walletCurrency)
    BillAmountCardShell(
        type = type,
        amount = amount,
        currency = currency,
        error = error,
        onAmountChange = onAmountChange,
        onCurrencyClick = onCurrencyClick,
        feeLabel = feeLabel,
        onFeeClick = { showFeeDialog = true }
    ) {
        TransferWalletsContent(
            amountRaw = amount,
            fromWallet = fromWallet,
            toWallet = toWallet,
            moneyPreview = moneyPreview,
            feeMinor = feeMinor ?: 0L,
            activeTarget = activeTransferTarget,
            onFromClick = onFromClick,
            onToClick = onToClick,
            onSwap = onSwap
        )
    }
    if (showFeeDialog) {
        TransferFeeDialog(
            initialFeeInput = feeInput,
            currency = moneyPreview.walletCurrency,
            onDismiss = { showFeeDialog = false },
            onConfirm = {
                onFeeChange(it)
                showFeeDialog = false
            }
        )
    }
}

@Composable
private fun transferFeeLabel(feeInput: String, feeMinor: Long?, currency: String): String {
    val context = LocalContext.current
    return when {
        feeInput.isBlank() -> stringResource(R.string.bill_fee_free)
        feeMinor != null -> stringResource(
            R.string.bill_fee_custom,
            CurrencyUtils.formatCurrency(context, feeMinor, currency)
        )
        else -> stringResource(R.string.bill_fee_invalid_short)
    }
}

/** 手续费选择弹层：免手续费 / 自定义金额（与转出账户同币种）。 */
@Composable
private fun TransferFeeDialog(
    initialFeeInput: String,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val meta = com.palmnote.domain.model.CurrencyMeta.ofOrNull(currency)
    val symbol = meta?.symbol ?: "¥"
    val decimals = meta?.decimals ?: 2
    var customMode by remember { mutableStateOf(initialFeeInput.isNotBlank()) }
    var input by remember { mutableStateOf(initialFeeInput) }
    val parsed = if (input.isBlank()) null else parseTransferFeeMinor(input, currency)
    val confirmEnabled = !customMode || parsed != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.bill_fee_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeeModeOption(
                        label = stringResource(R.string.bill_fee_option_free),
                        selected = !customMode,
                        onClick = { customMode = false },
                        modifier = Modifier.weight(1f)
                    )
                    FeeModeOption(
                        label = stringResource(R.string.bill_fee_option_custom),
                        selected = customMode,
                        onClick = { customMode = true },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (customMode) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            input = if (decimals == 0) filtered.filter { it.isDigit() } else filtered
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.bill_fee_amount_label)) },
                        placeholder = { Text(if (decimals == 0) "0" else "0.${"0".repeat(decimals)}") },
                        prefix = { Text(symbol) },
                        singleLine = true,
                        isError = input.isNotBlank() && parsed == null,
                        supportingText = if (input.isNotBlank() && parsed == null) {
                            { Text(stringResource(R.string.bill_fee_invalid)) }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(if (customMode) input.trim() else "") },
                enabled = confirmEnabled
            ) {
                Text(stringResource(R.string.confirm), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun FeeModeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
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

@Composable
private fun BillAmountHeader(
    isTransfer: Boolean,
    currency: String,
    billMeta: com.palmnote.domain.model.CurrencyMeta?,
    onCurrencyClick: () -> Unit,
    feeLabel: String?,
    onFeeClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(if (isTransfer) R.string.bill_transfer_amount else R.string.bill_amount),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (isTransfer) {
            TransferFeePill(
                label = feeLabel ?: stringResource(R.string.bill_fee_free),
                onClick = onFeeClick ?: {}
            )
        } else {
            BillCurrencyPill(currency = currency, currencyName = billMeta?.nameZh.orEmpty(), onClick = onCurrencyClick)
        }
    }
}

@Composable
private fun TransferFeePill(label: String, onClick: () -> Unit) {
    val isDark = LocalIsDarkTheme.current
    val isFree = label == stringResource(R.string.bill_fee_free)
    val green = if (isDark) Color(0xFF6FD98A) else Color(0xFF34A853)
    val accent = if (isFree) green else if (isDark) Color(0xFF8FB6FF) else InfoBlue
    val background = if (isFree) {
        Color(0xFF34A853).copy(alpha = if (isDark) 0.24f else 0.13f)
    } else {
        InfoBlue.copy(alpha = if (isDark) 0.24f else 0.12f)
    }
    Row(
        modifier = Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.1.sp,
            color = accent,
            maxLines = 1
        )
        Icon(
            Icons.Outlined.ExpandMore,
            contentDescription = stringResource(R.string.bill_fee_dialog_title),
            tint = accent,
            modifier = Modifier.size(13.dp)
        )
    }
}

@Composable
private fun BillCurrencyPill(currency: String, currencyName: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(DopamineAmber.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = currency,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = DopamineAmber
        )
        Text(
            text = currencyName,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = DopamineAmber,
            maxLines = 1
        )
        Icon(
            Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = DopamineAmber,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun BillAmountFieldRow(
    amount: String,
    symbol: String,
    decimals: Int,
    onAmountChange: (String) -> Unit,
    onCalculatorClick: () -> Unit
) {
    val amountStyle = MaterialTheme.typography.headlineLarge.copy(
        fontSize = 34.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.3.sp
    )
    val placeholder = if (decimals == 0) "0" else "0.${"0".repeat(decimals)}"
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(6.dp))
        BasicTextField(
            value = amount,
            onValueChange = onAmountChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = amountStyle.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (amount.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = amountStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                        )
                    }
                    inner()
                }
            }
        )
        Spacer(Modifier.width(6.dp))
        Surface(
            onClick = onCalculatorClick,
            modifier = Modifier.size(36.dp),
            shape = androidx.compose.foundation.shape.CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.Calculate,
                    contentDescription = stringResource(R.string.bill_calculator),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
@Composable
internal fun WalletAccountRow(
    wallet: Wallet?,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    if (wallet == null) {
        WalletAccountEmptyRow(placeholder, onClick, modifier)
    } else {
        WalletAccountFilledRow(wallet, onClick, modifier, selected)
    }
}

@Composable
private fun WalletAccountEmptyRow(placeholder: String, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = onClick,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        modifier = modifier.fillMaxWidth().height(66.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun WalletAccountFilledRow(
    wallet: Wallet,
    onClick: () -> Unit,
    modifier: Modifier,
    selected: Boolean
) {
    val context = LocalContext.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(66.dp)
            .clip(shape)
            .background(Brush.linearGradient(WalletCardPalette.gradient(wallet.color)))
            .then(if (selected) Modifier.border(2.dp, Color.White.copy(alpha = 0.92f), shape) else Modifier)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClick() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WalletAccountBadge(wallet)
            Spacer(Modifier.width(10.dp))
            WalletAccountTitles(wallet, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            WalletAccountBalance(context, wallet)
            Spacer(Modifier.width(4.dp))
            WalletAccountStateIcon(selected)
        }
    }
}

@Composable
private fun WalletAccountBadge(wallet: Wallet) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        WalletIconGraphic(wallet = wallet, size = 25.dp)
    }
}

@Composable
private fun WalletAccountTitles(wallet: Wallet, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = wallet.name,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = walletCardTypeLine(wallet),
            fontSize = 11.5.sp,
            color = Color.White.copy(alpha = 0.84f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WalletAccountBalance(context: android.content.Context, wallet: Wallet) {
    Text(
        text = CurrencyUtils.formatCurrency(context, wallet.currentBalance, wallet.currency),
        fontSize = 15.sp,
        fontWeight = FontWeight.ExtraBold,
        color = Color.White,
        maxLines = 1
    )
}

@Composable
private fun WalletAccountStateIcon(selected: Boolean) {
    if (selected) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .background(Color.White.copy(alpha = 0.28f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    } else {
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.82f),
            modifier = Modifier.size(18.dp)
        )
    }
}
@Composable
internal fun BillMoreInfoRow(
    note: String,
    merchant: String,
    location: String,
    imageCount: Int,
    reimbursable: Boolean,
    showReimbursable: Boolean,
    onClick: () -> Unit,
    isTransfer: Boolean = false,
    recurringEnabled: Boolean = false
) {
    val filledCount = listOf(note.isNotBlank(), merchant.isNotBlank(), location.isNotBlank(), imageCount > 0).count { it } +
        (if (showReimbursable && reimbursable) 1 else 0) +
        (if (isTransfer && recurringEnabled) 1 else 0)
    ModuleCard(tint = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onClick() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            BillMoreInfoIcon(isTransfer = isTransfer)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.bill_more_info),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(if (isTransfer) R.string.bill_more_transfer_sub else R.string.bill_more_info_sub),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                if (filledCount > 0) {
                    Text(
                        text = stringResource(R.string.bill_more_filled_count, filledCount),
                        fontSize = 10.5.sp,
                        color = if (isTransfer) InfoBlue else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BillMoreInfoIcon(isTransfer: Boolean = false) {
    val tint = if (isTransfer) InfoBlue else AccentOrange
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (isTransfer) Icons.Outlined.AttachFile else Icons.Outlined.Notes,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
internal fun CurrencyPickerDialog(
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    AppDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.bill_currency_picker_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                com.palmnote.domain.model.CurrencyMeta.supported.forEach { meta ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(meta.code) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${meta.symbol} ${meta.code} · ${meta.nameZh}",
                                fontWeight = if (meta.code == current) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                text = meta.nameEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (meta.code == current) {
                            Text(
                                text = "✓",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * 报销收入「选择要报销的支出」对话框。
 *
 * 只列待报销的（含部分未报完的），多选。收入金额与选中总额不要求相等 ——
 * 差额在保存时按日期顺序分摊，剩余部分仍留在待报销里。
 */
@Suppress("LongMethod")
@Composable
internal fun ReimbursementExpensePickerDialog(
    expenses: List<Bill>,
    currencyCode: String,
    selectedIds: List<Long>,
    onDismiss: () -> Unit,
    onConfirm: (List<Long>) -> Unit
) {
    val context = LocalContext.current
    // 不带 key：对话框是条件组合的，每次打开都是一次全新的 remember，
    // 带 key 反而会在待报销列表刷新时把用户已勾的选择清掉
    var selection by remember { mutableStateOf(selectedIds.toSet()) }
    val selectedTotal = expenses.filter { it.id in selection }
        .sumOf { (it.amount - it.reimbursedAmount).coerceAtLeast(0L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reimbursement_select_expense)) },
        text = {
            if (expenses.isEmpty()) {
                Text(stringResource(R.string.reimbursement_no_pending_expense))
            } else {
                Column {
                    Text(
                        text = stringResource(
                            R.string.reimbursement_selected_total,
                            selection.size,
                            CurrencyUtils.formatCurrency(context, selectedTotal, currencyCode)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(expenses, key = { it.id }) { expense ->
                            val remaining = (expense.amount - expense.reimbursedAmount).coerceAtLeast(0L)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selection = if (expense.id in selection) {
                                            selection - expense.id
                                        } else {
                                            selection + expense.id
                                        }
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = expense.id in selection,
                                    onCheckedChange = { checked ->
                                        selection = if (checked) selection + expense.id else selection - expense.id
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = expense.note.ifBlank { expense.category },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = DateUtils.formatDisplayDate(context, expense.date),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = CurrencyUtils.formatCurrency(context, remaining, currencyCode),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(expenses.filter { it.id in selection }.map { it.id }) },
                enabled = expenses.isNotEmpty()
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun PickerModeToggle(listMode: Boolean, onChange: (Boolean) -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(false to R.string.wallet_picker_mode_stack, true to R.string.wallet_picker_mode_list).forEach { (mode, label) ->
            val active = listMode == mode
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(44.dp)
                    .clip(shape)
                    .background(if (active) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onChange(mode) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(label),
                    fontSize = 11.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WalletPickerSheet(
    title: String,
    wallets: List<Wallet>,
    selectedId: Long?,
    onSelect: (Wallet) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var listMode by remember { mutableStateOf(false) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    val groups = remember(wallets) { WalletGroups.derive(wallets) }
    LaunchedEffect(groups) {
        if (selectedGroup != null && groups.none { it.name == selectedGroup }) {
            selectedGroup = null
        }
    }
    val filtered = remember(wallets, query, selectedGroup) {
        filterWalletsForPicker(wallets, query).filter { wallet ->
            selectedGroup == null || WalletGroups.normalize(wallet.groupName) == selectedGroup
        }
    }
    val listContent = listMode || query.isNotBlank()
    AppBottomSheet(
        onDismissRequest = onDismiss,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING,
        // 列表 / 搜索结果使用固定分段的底部弹窗，内部独立滚动，避免撑成全屏
        heightFraction = if (listContent) 0.72f else null
    ) {
        WalletPickerHeader(
            title = title,
            listMode = listMode,
            isFiltered = query.isNotBlank() || selectedGroup != null,
            filteredCount = filtered.size,
            totalCount = wallets.size,
            onChangeMode = { listMode = it }
        )
        WalletPickerSearchField(query = query, onQueryChange = { query = it })
        if (groups.size > 1) {
            WalletPickerGroupRow(
                groups = groups,
                selectedGroup = selectedGroup,
                onSelect = { selectedGroup = it }
            )
        }
        if (listContent) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                WalletPickerContent(
                    wallets = wallets,
                    filtered = filtered,
                    query = query,
                    listMode = listMode,
                    selectedId = selectedId,
                    onSelect = onSelect,
                    onDismiss = onDismiss,
                    listModifier = Modifier.fillMaxSize()
                )
            }
        } else {
            WalletPickerContent(
                wallets = wallets,
                filtered = filtered,
                query = query,
                listMode = listMode,
                selectedId = selectedId,
                onSelect = onSelect,
                onDismiss = onDismiss
            )
        }
        OutlinedButton(
            onClick = onManage,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.wallet_manage), fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun WalletPickerHeader(
    title: String,
    listMode: Boolean,
    isFiltered: Boolean,
    filteredCount: Int,
    totalCount: Int,
    onChangeMode: (Boolean) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        PickerModeToggle(listMode = listMode, onChange = onChangeMode)
    }
    val hint = when {
        isFiltered -> stringResource(R.string.wallet_picker_result_count, filteredCount)
        listMode -> stringResource(R.string.wallet_picker_list_hint, totalCount)
        else -> stringResource(R.string.wallet_picker_stack_hint, totalCount)
    }
    Text(
        text = hint,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun WalletPickerSearchField(query: String, onQueryChange: (String) -> Unit) {
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.wallet_picker_search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.search_clear),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { onQueryChange("") }
                )
            }
        }
    }
}

/** 搜索框下方账户分组切换行：全部 + 当前已有分组，横向滚动。 */
@Composable
private fun WalletPickerGroupRow(
    groups: List<WalletGroups.Group>,
    selectedGroup: String?,
    onSelect: (String?) -> Unit
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WalletPickerGroupChip(
            label = stringResource(R.string.wallet_picker_group_all),
            selected = selectedGroup == null,
            onClick = { onSelect(null) }
        )
        groups.forEach { group ->
            WalletPickerGroupChip(
                label = WalletGroupLabels.label(context, group.name),
                selected = selectedGroup == group.name,
                onClick = { onSelect(group.name) }
            )
        }
    }
}

@Composable
private fun WalletPickerGroupChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(shape)
            .background(
                if (selected) primary.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            )
            .then(
                if (selected) Modifier.border(1.dp, primary.copy(alpha = 0.35f), shape) else Modifier
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun WalletPickerContent(
    wallets: List<Wallet>,
    filtered: List<Wallet>,
    query: String,
    listMode: Boolean,
    selectedId: Long?,
    onSelect: (Wallet) -> Unit,
    onDismiss: () -> Unit,
    listModifier: Modifier = Modifier
) {
    when {
        wallets.isEmpty() -> PickerMessage(stringResource(R.string.wallet_empty))
        filtered.isEmpty() -> PickerMessage(stringResource(R.string.wallet_picker_no_result))
        query.isNotBlank() || listMode -> WalletPickerList(
            wallets = filtered,
            selectedId = selectedId,
            onSelect = onSelect,
            onDismiss = onDismiss,
            modifier = listModifier
        )
        else -> WalletAppleCardPager(
            wallets = filtered,
            selectedId = selectedId,
            onPageChanged = {},
            onCardClick = { wallet ->
                onSelect(wallet)
                onDismiss()
            },
            selectedBadgeText = stringResource(R.string.wallet_picker_selected)
        )
    }
}

@Composable
private fun PickerMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 16.dp)
    )
}

@Composable
private fun WalletPickerList(
    wallets: List<Wallet>,
    selectedId: Long?,
    onSelect: (Wallet) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 4.dp)
    ) {
        items(wallets, key = { it.id }) { wallet ->
            WalletAccountRow(
                wallet = wallet,
                placeholder = "",
                selected = wallet.id == selectedId,
                onClick = {
                    onSelect(wallet)
                    onDismiss()
                }
            )
        }
    }
}
