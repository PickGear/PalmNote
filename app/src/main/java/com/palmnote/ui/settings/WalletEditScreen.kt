@file:Suppress("LongMethod", "CyclomaticComplexMethod")

package com.palmnote.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.palmnote.app.R
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.WalletGroups
import com.palmnote.ui.bills.WalletPreset
import com.palmnote.ui.bills.resolveQuickPresets
import com.palmnote.ui.bills.walletPresetSupportsBankIcon
import com.palmnote.ui.bills.walletPresets
import com.palmnote.ui.components.*
import com.palmnote.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** 以 TypeScale 字号为基准按倍数换行高（如 1.35 倍）。 */
private fun TextUnit.leading(factor: Float): TextUnit = (value * factor).sp

private data class WalletGroupOption(
    val key: String,
    val label: String,
    val isAdd: Boolean = false
)

/** 添加 / 编辑账户：实时预览卡（点卡设背景/颜色）+ 分组表单（点头像设图标/颜色）。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WalletEditScreen(
    walletId: Long? = null,
    onNavigateBack: () -> Unit = {},
    viewModel: WalletViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val isEditing = walletId != null && walletId > 0
    val existingWallet by remember(walletId) {
        if (isEditing) viewModel.getWalletByIdFlow(walletId!!) else flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    val baseCurrency by viewModel.baseCurrency.collectAsStateWithLifecycle()
    val allWallets by viewModel.wallets.collectAsStateWithLifecycle()
    val quickPresetIds by viewModel.quickPresetIds.collectAsStateWithLifecycle()
    val quickPresets = remember(quickPresetIds) { resolveQuickPresets(quickPresetIds) }

    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(Wallet.TYPE_CASH) }
    var icon by rememberSaveable { mutableStateOf(AppIcon.WalletCash) }
    var color by rememberSaveable { mutableStateOf("#E0A93B") }
    var iconColor by rememberSaveable { mutableStateOf("#E0A93B") }
    var iconImage by rememberSaveable { mutableStateOf("") }
    var bankName by rememberSaveable { mutableStateOf("") }
    var cardNumber by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var usageTagsRaw by rememberSaveable { mutableStateOf("") }
    var initialBalance by rememberSaveable { mutableStateOf("0") }
    var backgroundImage by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf(CurrencyMeta.CNY.code) }
    // 信用卡专用（v26）：信用额度文本（空 = 未设置）、账单日/还款日（0 = 未设置，1..28）
    var creditLimit by rememberSaveable { mutableStateOf("") }
    var billingDay by rememberSaveable { mutableStateOf(0) }
    var repayDay by rememberSaveable { mutableStateOf(0) }
    var creditLimitError by rememberSaveable { mutableStateOf<String?>(null) }
    var showBillingDayDialog by rememberSaveable { mutableStateOf(false) }
    var showRepayDayDialog by rememberSaveable { mutableStateOf(false) }
    var groupName by rememberSaveable { mutableStateOf(WalletGroups.DEFAULT) }
    var extraGroups by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var showCurrencySheet by rememberSaveable { mutableStateOf(false) }
    var showAppearanceSheet by rememberSaveable { mutableStateOf(false) }
    var showBackgroundSheet by rememberSaveable { mutableStateOf(false) }
    var showGroupDialog by rememberSaveable { mutableStateOf(false) }
    var newGroupName by rememberSaveable { mutableStateOf("") }
    var showGroupSheet by rememberSaveable { mutableStateOf(false) }
    var showTagDialog by rememberSaveable { mutableStateOf(false) }
    var newTagName by rememberSaveable { mutableStateOf("") }
    var extraTags by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var nameError by rememberSaveable { mutableStateOf<String?>(null) }
    var balanceError by rememberSaveable { mutableStateOf<String?>(null) }
    var initialized by rememberSaveable { mutableStateOf(false) }
    var defaultCurrencySet by rememberSaveable { mutableStateOf(false) }
    var showPresetMoreSheet by rememberSaveable { mutableStateOf(false) }
    var showQuickPresetSheet by rememberSaveable { mutableStateOf(false) }
    // 记录账户所属的预设类型，用于在更换图标/颜色后仍保留“是否可选银行图标”的判定。
    var originPresetId by rememberSaveable { mutableStateOf<String?>(if (isEditing) null else "cash") }

    LaunchedEffect(existingWallet) {
        if (isEditing && existingWallet != null && !initialized) {
            val w = existingWallet!!
            name = w.name
            type = w.type
            icon = w.icon
            color = w.color
            iconColor = w.iconColor.ifBlank { w.color }
            iconImage = w.iconImage.takeIf { it.isNotBlank() && File(it).exists() }.orEmpty()
            bankName = w.bankName
            cardNumber = w.cardNumber
            description = w.description
            usageTagsRaw = w.usageTags.ifBlank { w.description }
            backgroundImage = w.backgroundImage
            currency = w.currency
            groupName = WalletGroups.normalize(w.groupName)
            initialBalance = (CurrencyMeta.ofOrNull(w.currency) ?: CurrencyMeta.CNY)
                .toPlainString(w.initialBalance)
            creditLimit = if (w.creditLimit > 0L) {
                (CurrencyMeta.ofOrNull(w.currency) ?: CurrencyMeta.CNY).toPlainString(w.creditLimit)
            } else {
                ""
            }
            billingDay = w.billingDay
            repayDay = w.repayDay
            originPresetId = walletPresets.firstOrNull {
                it.type == w.type && it.icon == w.icon && it.colorHex().equals(w.color, ignoreCase = true)
            }?.id ?: walletPresets.firstOrNull { it.type == w.type && it.icon == w.icon }?.id
                ?: when {
                    w.type == Wallet.TYPE_BANK_CARD -> "debit_card"
                    w.type == Wallet.TYPE_CREDIT_CARD &&
                        walletPaymentBrandIcons.none { it.icon == w.icon } -> "credit_card"
                    else -> null
                }
            initialized = true
        }
    }
    LaunchedEffect(baseCurrency) {
        if (!isEditing && !defaultCurrencySet) {
            currency = CurrencyMeta.ofOrNull(baseCurrency)?.code ?: CurrencyMeta.CNY.code
            defaultCurrencySet = true
        }
    }

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val balanceFocusRequester = remember { FocusRequester() }
    val cardFocusRequester = remember { FocusRequester() }
    // 选图后先进全屏裁剪页（图标 1:1、卡面背景 16:9），确认后拿到已落盘路径；
    // saveable：旋转/进程重建后带着已选图片回到裁剪页。
    var pendingIconCropUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingBackgroundCropUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingBackgroundCropUri = uri
    }

    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingIconCropUri = uri
    }

    pendingBackgroundCropUri?.let { uri ->
        ImageCropDialog(
            sourceUri = uri,
            purpose = CropPurpose.WALLET_BACKGROUND,
            onCancel = { pendingBackgroundCropUri = null },
            onDone = { path ->
                pendingBackgroundCropUri = null
                val old = backgroundImage
                val persisted = existingWallet?.backgroundImage.orEmpty()
                backgroundImage = path
                // 仅清理本次编辑里尚未保存的临时旧图；已保存的旧图等保存成功后再删，取消编辑时不破坏原背景。
                if (old.isNotBlank() && old != path && old != persisted) runCatching { File(old).delete() }
            }
        )
    }

    pendingIconCropUri?.let { uri ->
        ImageCropDialog(
            sourceUri = uri,
            purpose = CropPurpose.WALLET_ICON,
            onCancel = { pendingIconCropUri = null },
            onDone = { path ->
                pendingIconCropUri = null
                val old = iconImage
                val persisted = existingWallet?.iconImage.orEmpty()
                iconImage = path
                if (old.isNotBlank() && old != path && old != persisted) runCatching { File(old).delete() }
            }
        )
    }

    val walletColor = color.toComposeColor()
    val iconTint = iconColor.toComposeColor()
    val currencyMeta = CurrencyMeta.ofOrNull(currency) ?: CurrencyMeta.CNY
    // 信用额度输入合法格式（0..9 位整数 + 可选小数位）
    val creditLimitPattern = remember(currencyMeta.decimals) {
        if (currencyMeta.decimals > 0) {
            Regex("^\\d{0,9}(\\.\\d{0,${currencyMeta.decimals}})?$")
        } else {
            Regex("^\\d{0,9}$")
        }
    }
    val walletNameRequired = stringResource(R.string.wallet_name_required)
    val balanceInvalidMsg = stringResource(R.string.wallet_balance_invalid)
    val balanceNegativeMsg = stringResource(R.string.wallet_balance_negative)
    val creditLimitInvalidMsg = stringResource(R.string.wallet_credit_limit_invalid)
    val presetGroups = remember(context) { WalletGroupLabels.presets(context) }
    val existingCustomGroups = remember(allWallets) {
        WalletGroups.derive(allWallets)
            .map { it.name }
            .filter { it.isNotEmpty() && !WalletGroups.isPreset(it) }
    }
    val customGroups = (
        existingCustomGroups + extraGroups +
            listOf(WalletGroups.normalize(groupName)).filter {
                it.isNotEmpty() && !WalletGroups.isPreset(it)
            }
        ).distinct()
    val groupOptions = presetGroups.map { WalletGroupOption(it.first, it.second) } +
        customGroups.map { WalletGroupOption(it, it) } +
        WalletGroupOption("__add__", stringResource(R.string.wallet_group_add), isAdd = true)

    val presetTagOptions = remember(context) {
        WALLET_PRESET_USAGE_TAG_IDS.map { it to WalletUsageTagLabels.label(context, it) }
    }
    val existingCustomTags = remember(allWallets) {
        allWallets
            .flatMap { walletUsageTags(it) }
            .filter { it !in WALLET_PRESET_USAGE_TAG_IDS }
            .distinct()
    }
    val tagOptions = presetTagOptions + (existingCustomTags + extraTags).distinct().map { it to it }
    val selectedTagIds = parseWalletUsageTags(usageTagsRaw)
    fun setSelectedTagIds(ids: List<String>) {
        usageTagsRaw = ids.distinct().joinToString(",")
    }
    val normalizedGroup = WalletGroups.normalize(groupName)
    val currentGroupLabel = groupOptions.firstOrNull { !it.isAdd && it.key == normalizedGroup }?.label
        ?: WalletGroupLabels.label(context, normalizedGroup)

    // 仅当类型、图标、颜色（新增时还包括名称）都与预设一致才高亮；手动换图标或背景色后自动取消高亮。
    val selectedPresetId = walletPresets.firstOrNull { preset ->
        preset.type == type &&
            preset.icon == icon &&
            preset.colorHex().equals(color, ignoreCase = true) &&
            (isEditing || name.isBlank() || context.getString(preset.nameRes) == name)
    }?.id

    // 仅储蓄卡/信用卡等银行卡类预设可选择银行图标；微信、支付宝、花呗等只能用通用图标库。
    val allowsBankIcons = walletPresetSupportsBankIcon(selectedPresetId ?: originPresetId)

    fun applyPreset(preset: WalletPreset) {
        type = preset.type
        icon = preset.icon
        color = preset.colorHex()
        iconColor = preset.colorHex()
        iconImage = ""
        originPresetId = preset.id
        if (!isEditing) {
            name = context.getString(preset.nameRes)
        }
        if (preset.type != Wallet.TYPE_BANK_CARD && preset.type != Wallet.TYPE_CREDIT_CARD) {
            bankName = ""
        }
        nameError = null
    }

    fun save() {
        if (name.isBlank()) {
            nameError = walletNameRequired
            return
        }
        val balance = currencyMeta.parseMinor(initialBalance)
        if (balance == null) {
            balanceError = balanceInvalidMsg
            return
        }
        if (balance < 0) {
            balanceError = balanceNegativeMsg
            return
        }
        val isCredit = type == Wallet.TYPE_CREDIT_CARD
        // 信用额度选填：留空 = 未设置（0）；填了就必须是合法非负金额
        val creditLimitMinor = if (creditLimit.isBlank()) 0L else currencyMeta.parseMinor(creditLimit)
        if (isCredit && (creditLimitMinor == null || creditLimitMinor < 0)) {
            creditLimitError = creditLimitInvalidMsg
            return
        }
        val effectiveCurrency = if (isEditing) existingWallet?.currency ?: currency else currency
        val now = System.currentTimeMillis()
        val wallet = Wallet(
            id = existingWallet?.id ?: 0L,
            name = name.trim(),
            type = type,
            icon = icon,
            color = color,
            iconColor = iconColor.ifBlank { color },
            iconImage = iconImage,
            bankName = bankName.trim(),
            cardNumber = cardNumber.trim(),
            initialBalance = balance,
            currentBalance = existingWallet?.let { it.currentBalance + (balance - it.initialBalance) } ?: balance,
            currency = effectiveCurrency,
            isDefault = existingWallet?.isDefault ?: false,
            isEnabled = existingWallet?.isEnabled ?: true,
            sortOrder = existingWallet?.sortOrder ?: 0,
            description = "",
            usageTags = parseWalletUsageTags(usageTagsRaw).joinToString(","),
            backgroundImage = backgroundImage,
            groupName = WalletGroups.normalize(groupName),
            creditLimit = if (isCredit) creditLimitMinor ?: 0L else 0L,
            billingDay = if (isCredit) billingDay else 0,
            repayDay = if (isCredit) repayDay else 0,
            createdAt = existingWallet?.createdAt ?: now,
            updatedAt = now
        )
        if (isEditing) viewModel.updateWallet(wallet) else viewModel.addWallet(wallet)
        val oldBackground = existingWallet?.backgroundImage.orEmpty()
        if (oldBackground.isNotBlank() && oldBackground != backgroundImage) {
            runCatching { File(oldBackground).delete() }
        }
        val oldIconImage = existingWallet?.iconImage.orEmpty()
        if (oldIconImage.isNotBlank() && oldIconImage != iconImage) {
            runCatching { File(oldIconImage).delete() }
        }
        onNavigateBack()
    }

    val parsedInitial = currencyMeta.parseMinor(initialBalance)
    val previewBalance = if (isEditing && existingWallet != null && parsedInitial != null) {
        existingWallet!!.currentBalance + (parsedInitial - existingWallet!!.initialBalance)
    } else {
        parsedInitial ?: 0L
    }
    val previewWallet = Wallet(
        id = existingWallet?.id ?: 0L,
        name = name.trim().ifBlank { stringResource(R.string.wallet_name) },
        type = type,
        icon = icon,
        color = color,
        iconColor = iconColor.ifBlank { color },
        iconImage = iconImage,
        bankName = bankName.trim(),
        cardNumber = cardNumber.trim(),
        initialBalance = parsedInitial ?: 0L,
        currentBalance = previewBalance,
        currency = currency,
        isDefault = existingWallet?.isDefault ?: false,
        isEnabled = existingWallet?.isEnabled ?: true,
        sortOrder = existingWallet?.sortOrder ?: 0,
        description = description.trim(),
        usageTags = parseWalletUsageTags(usageTagsRaw).joinToString(","),
        backgroundImage = backgroundImage,
        groupName = WalletGroups.normalize(groupName),
        creditLimit = if (type == Wallet.TYPE_CREDIT_CARD) currencyMeta.parseMinor(creditLimit)?.coerceAtLeast(0L) ?: 0L else 0L,
        billingDay = if (type == Wallet.TYPE_CREDIT_CARD) billingDay else 0,
        repayDay = if (type == Wallet.TYPE_CREDIT_CARD) repayDay else 0
    )

    Scaffold(
        topBar = {
            CompactTopAppBar(
                title = if (isEditing) stringResource(R.string.wallet_edit) else stringResource(R.string.wallet_add),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Button(
                            onClick = { save() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isEditing) {
                                    stringResource(R.string.save_changes)
                                } else {
                                    stringResource(R.string.wallet_add)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ── 实时预览卡：点击设置背景图片与颜色 ──
            WalletAppleCard(
                wallet = previewWallet,
                onClick = { showBackgroundSheet = true },
                large = true,
                badge = stringResource(R.string.wallet_new_card_preview),
                balanceLabelOverride = stringResource(R.string.wallet_current_balance),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            )

            // ── 表单卡：常用账户 / 名称 / 币种+余额 / 类型 / 银行尾号 / 分组 ──
            ModuleCard(
                modifier = Modifier.fillMaxWidth(),
                tint = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(14.dp)
            ) {
                WalletPresetSection(
                    presets = quickPresets,
                    selectedId = selectedPresetId,
                    showCustomize = !isEditing,
                    onSelect = { applyPreset(it) },
                    onMore = { showPresetMoreSheet = true },
                    onCustomize = { showQuickPresetSheet = true }
                )
                Spacer(Modifier.height(12.dp))

                // 头像（点击设置图标/颜色）+ 名称
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = { showAppearanceSheet = true },
                        shape = RoundedCornerShape(18.dp),
                        color = iconTint.copy(alpha = 0.14f),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            WalletIconGraphic(
                                icon = icon,
                                name = name,
                                iconImage = iconImage,
                                tint = iconTint,
                                size = 30.dp
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        WalletFieldLabel(text = stringResource(R.string.wallet_name))
                        Spacer(Modifier.height(5.dp))
                        WalletFilledField(
                            value = name,
                            onValueChange = { name = it; nameError = null },
                            placeholder = stringResource(R.string.wallet_name_placeholder),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = {
                                balanceFocusRequester.requestFocus()
                            }),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = TypeScale.bodyRead,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
                // 校验报错放到整行下方，避免把名称列撑高带偏头像底对齐
                nameError?.let { err ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 68.dp, end = 8.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))

                // 币种 + 初始余额：同一行 50/50 等宽
                val isCreditCard = type == Wallet.TYPE_CREDIT_CARD
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        WalletFieldLabel(
                            text = stringResource(R.string.wallet_currency),
                            icon = Icons.Outlined.CurrencyExchange
                        )
                        Spacer(Modifier.height(5.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (!isEditing) {
                                        Modifier.clickable { showCurrencySheet = true }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(DopamineAmber.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = currencyMeta.symbol,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = TypeScale.bodyRead,
                                            lineHeight = TypeScale.bodyRead.leading(1.1f)
                                        ),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = DopamineAmber,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = "${currencyMeta.code}·${currencyMeta.nameZh}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = TypeScale.bodyRead),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (isEditing) Icons.Outlined.Lock else Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        WalletFieldLabel(
                            text = stringResource(
                                if (isCreditCard) R.string.wallet_initial_debt else R.string.wallet_initial_balance
                            ),
                            icon = Icons.Outlined.AccountBalance
                        )
                        Spacer(Modifier.height(5.dp))
                        WalletFilledField(
                            value = initialBalance,
                            onValueChange = { raw ->
                                if (raw.length <= 16 && raw.all { it.isDigit() || it == '.' }) {
                                    initialBalance = raw
                                    balanceError = null
                                }
                            },
                            error = balanceError,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = {
                                focusManager.clearFocus()
                            }),
                            focusRequester = balanceFocusRequester,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontSize = TypeScale.titleM,
                                lineHeight = TypeScale.titleM.leading(1.25f),
                                fontWeight = FontWeight.ExtraBold
                            ),
                            prefix = {
                                Text(
                                    text = currencyMeta.symbol,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = TypeScale.titleM,
                                        lineHeight = TypeScale.titleM.leading(1.25f)
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DopamineAmber
                                )
                                Spacer(Modifier.width(3.dp))
                            }
                        )
                    }
                }
                if (isEditing) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.wallet_currency_locked),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isEditing && existingWallet != null) {
                    Spacer(Modifier.height(4.dp))
                    val balanceLabel = stringResource(
                        if (isCreditCard) R.string.wallet_current_debt else R.string.wallet_current_balance
                    )
                    Text(
                        text = balanceLabel + ": " + CurrencyUtils.formatCurrency(
                            context,
                            existingWallet!!.currentBalance,
                            existingWallet!!.currency
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (type == Wallet.TYPE_BANK_CARD || type == Wallet.TYPE_CREDIT_CARD) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            WalletFieldLabel(text = stringResource(R.string.wallet_bank))
                            Spacer(Modifier.height(5.dp))
                            WalletFilledField(
                                value = bankName,
                                onValueChange = { bankName = it },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = {
                                    cardFocusRequester.requestFocus()
                                }),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = TypeScale.bodyRead)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            WalletFieldLabel(text = stringResource(R.string.wallet_card_last_four))
                            Spacer(Modifier.height(5.dp))
                            WalletFilledField(
                                value = cardNumber,
                                onValueChange = { cardNumber = it },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    focusManager.clearFocus()
                                }),
                                focusRequester = cardFocusRequester,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = TypeScale.bodyRead)
                            )
                        }
                    }
                }

                if (isCreditCard) {
                    // 信用卡专属：信用额度（选填）+ 账单日 / 还款日（每月 1..28，可不设置）
                    Spacer(Modifier.height(12.dp))
                    Column(modifier = Modifier.fillMaxWidth()) {
                        WalletFieldLabel(text = stringResource(R.string.wallet_credit_limit))
                        Spacer(Modifier.height(5.dp))
                        WalletFilledField(
                            value = creditLimit,
                            onValueChange = { raw ->
                                if (raw.isEmpty() || creditLimitPattern.matches(raw)) {
                                    creditLimit = raw
                                    creditLimitError = null
                                }
                            },
                            placeholder = stringResource(R.string.wallet_credit_limit_placeholder),
                            error = creditLimitError,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = {
                                focusManager.clearFocus()
                            }),
                            prefix = { Text(currencyMeta.symbol) },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = TypeScale.bodyRead)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WalletDaySelector(
                            label = stringResource(R.string.wallet_billing_day),
                            day = billingDay,
                            onClick = { showBillingDayDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                        WalletDaySelector(
                            label = stringResource(R.string.wallet_repay_day),
                            day = repayDay,
                            onClick = { showRepayDayDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.wallet_usage_tag),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = TypeScale.note),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            tagOptions.forEach { (tagId, label) ->
                                WalletUsageTagChip(
                                    label = label,
                                    selected = tagId in selectedTagIds,
                                    onClick = {
                                        if (tagId in selectedTagIds) {
                                            setSelectedTagIds(selectedTagIds - tagId)
                                        } else {
                                            setSelectedTagIds(selectedTagIds + tagId)
                                        }
                                    }
                                )
                            }
                        }
                        WalletAddTagChip(onClick = {
                            newTagName = ""
                            showTagDialog = true
                        })
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.wallet_group_title),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = TypeScale.note),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                WalletGroupSelectorRow(
                    label = currentGroupLabel,
                    onClick = { showGroupSheet = true }
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showCurrencySheet && !isEditing) {
        WalletCurrencyPickerSheet(
            selected = currency,
            onSelect = {
                currency = it
                showCurrencySheet = false
            },
            onDismiss = { showCurrencySheet = false }
        )
    }
    if (showAppearanceSheet) {
        WalletAppearanceSheet(
            icon = icon,
            iconColor = iconColor,
            iconImage = iconImage,
            previewName = name,
            allowBankIcons = allowsBankIcons,
            onIconSelected = { selectedIcon ->
                icon = selectedIcon
                iconImage = ""
            },
            onBankIconSelected = { selectedIcon ->
                icon = selectedIcon
                iconImage = ""
                walletBankLabelResForIcon(selectedIcon)?.let { bankName = context.getString(it) }
            },
            onIconColorSelected = { iconColor = it },
            onPickImage = { iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onRemoveImage = { iconImage = "" },
            onDismiss = { showAppearanceSheet = false }
        )
    }
    if (showPresetMoreSheet) {
        WalletPresetMoreSheet(
            selectedId = selectedPresetId,
            onSelect = { preset ->
                showPresetMoreSheet = false
                applyPreset(preset)
            },
            onDismiss = { showPresetMoreSheet = false }
        )
    }
    if (showQuickPresetSheet) {
        WalletQuickPresetSheet(
            selectedIds = quickPresetIds,
            onSave = { ids ->
                showQuickPresetSheet = false
                viewModel.setQuickPresetIds(ids)
            },
            onDismiss = { showQuickPresetSheet = false }
        )
    }
    if (showBackgroundSheet) {
        WalletBackgroundSheet(
            color = color,
            backgroundImage = backgroundImage,
            onColorSelected = { color = it },
            onPickImage = {
                showBackgroundSheet = false
                backgroundPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRemoveImage = {
                backgroundImage = ""
            },
            onDismiss = { showBackgroundSheet = false }
        )
    }
    if (showGroupDialog) {
        val normalizedInput = WalletGroups.normalize(newGroupName)
        val reservedName = normalizedInput.startsWith("@") || normalizedInput == "__add__"
        val canConfirm = normalizedInput.isNotEmpty() && !reservedName
        AppDialog(
            onDismissRequest = {
                showGroupDialog = false
                newGroupName = ""
            },
            title = { Text(stringResource(R.string.wallet_group_dialog_title), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newGroupName,
                    onValueChange = { if (it.length <= 16) newGroupName = it },
                    label = { Text(stringResource(R.string.wallet_group_name_hint)) },
                    singleLine = true,
                    isError = reservedName,
                    supportingText = if (reservedName) {
                        { Text(stringResource(R.string.wallet_group_name_invalid)) }
                    } else {
                        null
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (canConfirm) {
                            val matchedPreset = presetGroups.firstOrNull { it.second == normalizedInput }?.first
                            if (matchedPreset != null) {
                                groupName = matchedPreset
                            } else {
                                if (normalizedInput !in existingCustomGroups &&
                                    normalizedInput !in extraGroups
                                ) {
                                    extraGroups = extraGroups + normalizedInput
                                }
                                groupName = normalizedInput
                            }
                            showGroupDialog = false
                            newGroupName = ""
                        }
                    },
                    enabled = canConfirm
                ) {
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.Bold,
                        color = if (canConfirm) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showGroupDialog = false
                    newGroupName = ""
                }) {
                    Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showGroupSheet) {
        WalletGroupPickerSheet(
            options = groupOptions.filterNot { it.isAdd },
            selectedGroup = normalizedGroup,
            onSelect = {
                groupName = it
                showGroupSheet = false
            },
            onAdd = {
                showGroupSheet = false
                newGroupName = ""
                showGroupDialog = true
            },
            onDismiss = { showGroupSheet = false }
        )
    }
    if (showTagDialog) {
        val trimmedTag = newTagName.trim()
        val canConfirmTag = trimmedTag.isNotEmpty() && trimmedTag.length <= 12
        AppDialog(
            onDismissRequest = {
                showTagDialog = false
                newTagName = ""
            },
            title = { Text(stringResource(R.string.wallet_usage_tag_add_title), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { input ->
                        newTagName = input.replace(",", "").replace("，", "").take(12)
                    },
                    label = { Text(stringResource(R.string.wallet_usage_tag_name_hint)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (canConfirmTag) {
                            val presetMatch = presetTagOptions.firstOrNull { it.second == trimmedTag }?.first
                            if (presetMatch != null) {
                                if (presetMatch !in selectedTagIds) {
                                    setSelectedTagIds(selectedTagIds + presetMatch)
                                }
                            } else {
                                if (trimmedTag !in selectedTagIds) {
                                    setSelectedTagIds(selectedTagIds + trimmedTag)
                                }
                                if (trimmedTag !in existingCustomTags && trimmedTag !in extraTags) {
                                    extraTags = extraTags + trimmedTag
                                }
                            }
                            showTagDialog = false
                            newTagName = ""
                        }
                    },
                    enabled = canConfirmTag
                ) {
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.Bold,
                        color = if (canConfirmTag) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showTagDialog = false
                    newTagName = ""
                }) {
                    Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showBillingDayDialog) {
        WalletDayPickerDialog(
            title = stringResource(R.string.wallet_billing_day),
            selected = billingDay,
            onSelect = {
                billingDay = it
                showBillingDayDialog = false
            },
            onDismiss = { showBillingDayDialog = false }
        )
    }
    if (showRepayDayDialog) {
        WalletDayPickerDialog(
            title = stringResource(R.string.wallet_repay_day),
            selected = repayDay,
            onSelect = {
                repayDay = it
                showRepayDayDialog = false
            },
            onDismiss = { showRepayDayDialog = false }
        )
    }
}

/** 账单日/还款日选择框：44dp 高、圆角 12、与其它表单字段同底色，点击弹每月日期选择。 */
@Composable
private fun WalletDaySelector(
    label: String,
    day: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        WalletFieldLabel(text = label)
        Spacer(Modifier.height(5.dp))
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (day > 0) {
                        stringResource(R.string.wallet_day_of_month, day)
                    } else {
                        stringResource(R.string.wallet_day_not_set)
                    },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = TypeScale.bodyRead),
                    color = if (day > 0) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** 每月日期选择弹窗（1..28 网格 + 「不设置」）。 */
@Composable
private fun WalletDayPickerDialog(
    title: String,
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.wallet_day_pick_hint),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                for (rowStart in 1..28 step 7) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (day in rowStart until rowStart + 7) {
                            val isSelected = day == selected
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                    )
                                    .clickable { onSelect(day) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = day.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(0) }) {
                Text(stringResource(R.string.wallet_day_not_set), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
            }
        }
    )
}

/** 表单字段上方小标签（11sp、行高 1.35），可带前置 12dp 小图标。 */
@Composable
private fun WalletFieldLabel(text: String, icon: ImageVector? = null) {
    Row(
        modifier = Modifier.height(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(3.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = TypeScale.note,
                lineHeight = TypeScale.note.leading(1.35f)
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** 浅灰底圆角输入框（42dp 高，聚焦描边渐变），替代原先描边悬浮标签输入框以贴合定稿配色。 */
@Composable
private fun WalletFilledField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String? = null,
    error: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusRequester: FocusRequester? = null,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    prefix: (@Composable () -> Unit)? = null
) {
    val contentPaddingHorizontal = if (prefix != null) 8.dp else 12.dp
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(120),
        label = "wallet_field_border"
    )
    val fieldModifier = if (focusRequester != null) {
        Modifier.fillMaxWidth().focusRequester(focusRequester)
    } else {
        Modifier.fillMaxWidth()
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(horizontal = contentPaddingHorizontal),
                verticalAlignment = Alignment.CenterVertically
            ) {
                prefix?.invoke()
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            style = textStyle.copy(
                                fontSize = TypeScale.note,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = fieldModifier.onFocusChanged { focused = it.isFocused },
                        singleLine = true,
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
            )
        }
    }
}


@Composable
private fun WalletUsageTagChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        animationSpec = tween(150),
        label = "wallet_usage_tag_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        },
        animationSpec = tween(150),
        label = "wallet_usage_tag_border"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(150),
        label = "wallet_usage_tag_fg"
    )
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WalletAddTagChip(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.70f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "+",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun WalletGroupSelectorRow(
    label: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                shape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = TypeScale.bodyRead),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun WalletGroupPickerSheet(
    options: List<WalletGroupOption>,
    selectedGroup: String,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit
) {
    AppBottomSheet(
        onDismissRequest = onDismiss,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.wallet_group_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.done),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        LazyColumn(
            modifier = Modifier.heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(options, key = { it.key }) { option ->
                val selected = option.key == selectedGroup
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                            else Color.Transparent
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(option.key) }
                        )
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = TypeScale.bodyRead),
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onAdd
                ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.wallet_group_add),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletBackgroundSheet(
    color: String,
    backgroundImage: String,
    onColorSelected: (String) -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onDismiss: () -> Unit
) {
    val walletColor = color.toComposeColor()
    AppBottomSheet(
        onDismissRequest = onDismiss,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.wallet_background_image),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.done),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            text = stringResource(R.string.wallet_background_color),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ColorPicker(selectedColor = color, onColorSelected = onColorSelected)
        Spacer(Modifier.height(4.dp))
        Surface(
            onClick = onPickImage,
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 52.dp, height = 36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(walletColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (backgroundImage.isNotBlank()) {
                        AsyncImage(
                            model = File(backgroundImage),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Outlined.Image,
                            contentDescription = null,
                            tint = walletColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wallet_custom_image),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.wallet_background_image_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (backgroundImage.isNotBlank()) {
                    IconButton(onClick = onRemoveImage) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.wallet_background_remove),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletCurrencyPickerSheet(
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            CurrencyMeta.supported
        } else {
            CurrencyMeta.supported.filter {
                it.code.contains(q, ignoreCase = true) ||
                    it.nameZh.contains(q, ignoreCase = true) ||
                    it.nameEn.contains(q, ignoreCase = true)
            }
        }
    }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        heightFraction = 0.86f,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        Text(
            stringResource(R.string.wallet_select_currency),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.wallet_currency_search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium
        )
        if (filtered.isEmpty()) {
            Text(
                stringResource(R.string.search_no_results),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(filtered, key = { it.code }) { meta ->
                val isSelected = meta.code.equals(selected, true)
                Surface(
                    onClick = { onSelect(meta.code) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) DopamineAmber.copy(alpha = 0.12f) else Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            meta.symbol,
                            modifier = Modifier.width(44.dp),
                            fontWeight = FontWeight.Bold,
                            color = DopamineAmber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${meta.code} · ${meta.nameZh}",
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            Text(
                                meta.nameEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = DopamineAmber)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletAppearanceSheet(
    icon: AppIcon,
    iconColor: String,
    iconImage: String,
    previewName: String,
    allowBankIcons: Boolean,
    onIconSelected: (AppIcon) -> Unit,
    onBankIconSelected: (AppIcon) -> Unit,
    onIconColorSelected: (String) -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onDismiss: () -> Unit
) {
    val previewIconColor = iconColor.toComposeColor()
    val hasCustomImage = iconImage.isNotBlank()
    val usesOriginalColor = hasCustomImage || walletBrandIconResFor(icon, previewName) != null
    val selectedIconForPicker = icon.takeIf { !hasCustomImage }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.wallet_change_icon),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onDismiss) {
                Text(
                    stringResource(R.string.done),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(previewIconColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                WalletIconGraphic(
                    icon = icon,
                    name = previewName,
                    iconImage = iconImage,
                    tint = previewIconColor,
                    size = 28.dp
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    previewName.ifBlank { stringResource(R.string.wallet_add) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    stringResource(
                        if (hasCustomImage) R.string.wallet_icon_custom_label else R.string.wallet_icon
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onPickImage,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(
                    Icons.Outlined.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(
                        if (hasCustomImage) R.string.wallet_icon_change_upload else R.string.wallet_icon_upload
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (hasCustomImage) {
                IconButton(
                    onClick = onRemoveImage,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.wallet_icon_remove),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (allowBankIcons) {
                WalletBankIconPicker(
                    selectedIcon = selectedIconForPicker,
                    onSelected = onBankIconSelected
                )
            }
            WalletCategoryHeader(R.string.wallet_category_general)
            WalletIconPicker(selectedIcon = selectedIconForPicker, onSelected = onIconSelected)
            WalletCategoryHeader(R.string.wallet_icon_color)
            if (usesOriginalColor) {
                Text(
                    text = stringResource(R.string.wallet_icon_color_original),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                ColorPicker(selectedColor = iconColor, onColorSelected = onIconColorSelected)
            }
        }
    }
}
