package com.palmnote.ui.settings

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.R
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.DateUtils
import com.palmnote.domain.util.WalletGroups
import com.palmnote.ui.bills.walletTypeResIds
import com.palmnote.ui.components.AppDialog
import com.palmnote.ui.components.CategoryItem
import com.palmnote.ui.components.CompactTopAppBar
import com.palmnote.ui.components.ModuleCard
import com.palmnote.ui.components.WalletAppleCard
import com.palmnote.ui.components.getLocalizedWalletDisplayName
import com.palmnote.ui.components.walletUsageTagsLabel
import com.palmnote.ui.theme.AccentOrange
import com.palmnote.ui.theme.ErrorLight
import com.palmnote.ui.theme.ExpenseRed
import com.palmnote.ui.theme.StatusActive
import com.palmnote.ui.theme.TypeScale
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** 「最近账单」最多展示几行（更多走「全部」）。 */
private const val RECENT_BILL_LIMIT = 5

/** 详情页大卡面宽高比（比实卡 1.586 略扁一点，整屏宽 361dp 时约 223dp 高）。 */
private const val DETAIL_CARD_ASPECT_RATIO = 1.62f

/**
 * 账户详情（全屏页）。结构（自上而下）：
 * 1. 大卡面：图标 + 名称 + 类型行，左下余额/当前待还，右下用途胶囊（信用卡为「可用额度」）；
 * 2. 操作行：记一笔（主色）/ 调整余额·欠款（次色）；
 * 3. 信用卡专属「信用与账期」卡：可用额度 + 进度条 + 已用比例，账单日/还款日与下次日期倒计时；
 * 4. 本月收支卡：三列统计 + 近 6 个月趋势 + 累计收支；
 * 5. 最近账单卡（最多 5 条 + 全部入口，空态给「记一笔」）；
 * 6. 账户信息卡。
 */
@Composable
fun WalletDetailScreen(
    walletId: Long,
    onNavigateBack: () -> Unit = {},
    onNavigateToEdit: (Long) -> Unit = {},
    onNavigateToAddBill: (Long) -> Unit = {},
    onNavigateToBillDetail: (Long) -> Unit = {},
    onNavigateToAllBills: (Long) -> Unit = {},
    viewModel: WalletDetailViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val wallet by remember(walletId) { viewModel.walletFlow(walletId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val bills by remember(walletId) { viewModel.billsFlow(walletId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allWallets by viewModel.wallets.collectAsStateWithLifecycle()
    val presetOverrides by viewModel.presetCategoryOverrides.collectAsStateWithLifecycle()
    val customExpense by viewModel.customExpenseCategories.collectAsStateWithLifecycle()
    val customIncome by viewModel.customIncomeCategories.collectAsStateWithLifecycle()

    val current = wallet
    if (current == null) {
        // 首帧未到或刚删除账户（马上返回上一页）：只铺底色，不闪「找不到」错误态
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    val today = remember { LocalDate.now() }
    val thisMonth = remember(today) { YearMonth.from(today) }
    // 月度收支卡可选月份（默认本月，只允许选到今天所在月；切到别的月份时趋势/三列统计都跟着走）
    var selectedMonthKey by rememberSaveable(walletId) { mutableStateOf(thisMonth.toString()) }
    val selectedMonth = remember(selectedMonthKey, thisMonth) {
        runCatching { YearMonth.parse(selectedMonthKey) }.getOrNull()
            ?.takeIf { it <= thisMonth } ?: thisMonth
    }
    val stats = remember(bills, walletId, selectedMonth) {
        WalletDetailCalculator.compute(bills, walletId, selectedMonth)
    }
    val insight = remember(current, today) {
        WalletDetailCalculator.creditCardInsight(current, today)
    }
    val walletNames = remember(allWallets, current, context) {
        (allWallets + current).associate { it.id to getLocalizedWalletDisplayName(it, context) }
    }

    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAdjustDialog by remember { mutableStateOf(false) }
    val defaultToastText = stringResource(R.string.wallet_default_set)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CompactTopAppBar(
                title = stringResource(R.string.wallet_detail_title),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onNavigateToEdit(walletId) }) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.wallet_edit),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                Icons.Outlined.MoreVert,
                                contentDescription = stringResource(R.string.more),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            if (!current.isDefault) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.wallet_set_default_account)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.Star,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.setDefault(walletId)
                                        Toast.makeText(context, defaultToastText, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(if (current.isEnabled) R.string.wallet_disable else R.string.wallet_enabled))
                                },
                                leadingIcon = {
                                    Icon(
                                        if (current.isEnabled) Icons.Outlined.RemoveCircleOutline else Icons.Outlined.AddCircleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    viewModel.setEnabled(walletId, !current.isEnabled)
                                }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.wallet_delete_title), color = ErrorLight) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = ErrorLight
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    showDeleteDialog = true
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "card") {
                WalletDetailHeroCard(
                    wallet = current,
                    insight = insight,
                    onClick = { onNavigateToEdit(walletId) }
                )
            }
            item(key = "actions") {
                WalletDetailActionRow(
                    isCredit = current.type == Wallet.TYPE_CREDIT_CARD,
                    onAddBill = { onNavigateToAddBill(walletId) },
                    onAdjust = { showAdjustDialog = true }
                )
            }
            if (current.type == Wallet.TYPE_CREDIT_CARD) {
                item(key = "credit") {
                    WalletCreditCardSection(
                        insight = insight,
                        currency = current.currency,
                        onSetup = { onNavigateToEdit(walletId) }
                    )
                }
            }
            item(key = "month") {
                WalletMonthOverviewCard(
                    stats = stats,
                    currency = current.currency,
                    selectedMonth = selectedMonth,
                    thisMonth = thisMonth,
                    onSelectMonth = { selectedMonthKey = it.toString() }
                )
            }
            item(key = "recent") {
                WalletRecentBillsCard(
                    wallet = current,
                    bills = bills,
                    walletNames = walletNames,
                    presetOverrides = presetOverrides,
                    customExpense = customExpense,
                    customIncome = customIncome,
                    onBillClick = onNavigateToBillDetail,
                    onViewAll = { onNavigateToAllBills(walletId) },
                    onAddBill = { onNavigateToAddBill(walletId) }
                )
            }
            item(key = "info") {
                WalletInfoCard(wallet = current)
            }
        }
    }

    if (showDeleteDialog) {
        AppDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.wallet_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.wallet_delete_confirm, current.name)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteWallet(walletId)
                    onNavigateBack()
                }) {
                    Text(stringResource(R.string.delete), color = ErrorLight)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
    if (showAdjustDialog) {
        WalletBalanceAdjustDialog(
            wallet = current,
            onDismiss = { showAdjustDialog = false },
            onConfirm = { newBalance ->
                showAdjustDialog = false
                if (newBalance != current.currentBalance) {
                    viewModel.adjustBalance(walletId, newBalance)
                }
            }
        )
    }
}

/** 卡面：整宽放大版 WalletAppleCard；信用卡有额度时右下角挂「可用额度」，右上角挂主卡/停用徽标。 */
@Composable
private fun WalletDetailHeroCard(
    wallet: Wallet,
    insight: CreditCardInsight?,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val badge = when {
        !wallet.isEnabled -> stringResource(R.string.wallet_detail_status_disabled)
        wallet.isDefault -> stringResource(R.string.wallet_main_card)
        else -> null
    }
    val hasAvailable = insight != null && insight.hasCreditLimit
    WalletAppleCard(
        wallet = wallet,
        onClick = onClick,
        large = true,
        prominent = true,
        badge = badge,
        trailingLabel = if (hasAvailable) stringResource(R.string.wallet_credit_available) else null,
        trailingValue = if (hasAvailable) {
            CurrencyUtils.formatCurrency(context, insight?.availableCredit ?: 0L, wallet.currency)
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(DETAIL_CARD_ASPECT_RATIO)
    )
}

/** 操作行：记一笔（主色实心）/ 调整余额·欠款（浅色描边），等宽并排贴着卡面。 */
@Composable
private fun WalletDetailActionRow(
    isCredit: Boolean,
    onAddBill: () -> Unit,
    onAdjust: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WalletDetailActionButton(
            icon = Icons.Outlined.AddCircleOutline,
            text = stringResource(R.string.bill_add),
            primary = true,
            onClick = onAddBill,
            modifier = Modifier.weight(1f)
        )
        WalletDetailActionButton(
            icon = Icons.Outlined.Tune,
            text = stringResource(
                if (isCredit) R.string.wallet_detail_adjust_debt_title else R.string.wallet_detail_adjust_title
            ),
            primary = false,
            onClick = onAdjust,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun WalletDetailActionButton(
    icon: ImageVector,
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 主按钮（记一笔）：白底青字，无描边；次按钮（调整）：白底深字 + 中性描边
    Surface(
        onClick = onClick,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        border = if (primary) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * 信用卡「信用与账期」卡。
 * - 额度/账期都没设置（[insight] 为 null）：一行引导卡 + 「去设置」；
 * - 有额度：可用额度大数字 + 总额度 + 使用进度条 + 已用金额/比例；
 * - 有账期：账单日/还款日两列 + 下次账单日/还款日与还款倒计时（≤1 天用橙色强调）。
 */
@Composable
private fun WalletCreditCardSection(
    insight: CreditCardInsight?,
    currency: String,
    onSetup: () -> Unit
) {
    val context = LocalContext.current
    if (insight == null) {
        ModuleCard(
            modifier = Modifier.fillMaxWidth(),
            tint = MaterialTheme.colorScheme.surface,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.CreditCard,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wallet_credit_setup_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.wallet_credit_setup_hint),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = onSetup,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = stringResource(R.string.wallet_credit_go_set),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
        return
    }

    val incomplete = !insight.hasCreditLimit || !insight.hasSchedule
    val usageColor = if (insight.usedRatio >= 0.8f) AccentOrange else MaterialTheme.colorScheme.primary

    ModuleCard(
        modifier = Modifier.fillMaxWidth(),
        tint = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.wallet_credit_section_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (incomplete) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onSetup)
                        .padding(start = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.wallet_credit_go_set),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (insight.hasCreditLimit) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wallet_credit_available),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    BasicText(
                        text = CurrencyUtils.formatCurrency(context, insight.availableCredit, currency),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = TypeScale.headlineL,
                            fontWeight = FontWeight.ExtraBold,
                            color = usageColor
                        ),
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = TypeScale.bodyS,
                            maxFontSize = TypeScale.headlineL,
                            stepSize = 1.sp
                        )
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.wallet_credit_total),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = CurrencyUtils.formatCurrency(context, insight.creditLimit, currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (insight.usedRatio > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(insight.usedRatio)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(usageColor)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(
                        R.string.wallet_credit_used,
                        CurrencyUtils.formatCurrency(context, insight.debt, currency)
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.wallet_credit_used_ratio,
                        (insight.usedRatio * 100f).roundToInt()
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        if (insight.hasSchedule) {
            if (insight.hasCreditLimit) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(14.dp))
            } else {
                Spacer(Modifier.height(12.dp))
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                WalletScheduleCell(
                    label = stringResource(R.string.wallet_billing_day),
                    value = if (insight.billingDay > 0) {
                        stringResource(R.string.wallet_day_of_month, insight.billingDay)
                    } else {
                        stringResource(R.string.wallet_day_not_set)
                    },
                    isSet = insight.billingDay > 0,
                    modifier = Modifier.weight(1f)
                )
                WalletScheduleCell(
                    label = stringResource(R.string.wallet_repay_day),
                    value = if (insight.repayDay > 0) {
                        stringResource(R.string.wallet_day_of_month, insight.repayDay)
                    } else {
                        stringResource(R.string.wallet_day_not_set)
                    },
                    isSet = insight.repayDay > 0,
                    modifier = Modifier.weight(1f)
                )
            }
            val nextBilling = insight.nextBillingDate
            val nextRepay = insight.nextRepayDate
            if (nextBilling != null || nextRepay != null) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.wallet_credit_next_billing),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = nextBilling?.let { formatMonthDay(context, it) } ?: "—",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.wallet_credit_next_repay),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val days = insight.daysToRepay
                                if (days != null) {
                                    Spacer(Modifier.width(4.dp))
                                    val countdown = when {
                                        days == 0L -> stringResource(R.string.wallet_credit_due_today)
                                        days == 1L -> stringResource(R.string.wallet_credit_due_tomorrow)
                                        else -> stringResource(R.string.wallet_credit_due_in_days, days.toInt())
                                    }
                                    Text(
                                        text = countdown,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (days <= 1L) AccentOrange else MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = nextRepay?.let { formatMonthDay(context, it) } ?: "—",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletScheduleCell(
    label: String,
    value: String,
    isSet: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (isSet) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun formatMonthDay(context: android.content.Context, date: LocalDate): String {
    val millis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return DateUtils.formatDisplayDate(context, millis)
}

/**
 * 月度收支卡：可切换月份（右上角月份胶囊弹年月选择，点趋势柱也能切）；三列统计与近 6 个月趋势
 * 都以 [selectedMonth] 为锚点（趋势 = 截至所选月的 6 个月），底部累计收支始终是全量。
 */
@Composable
private fun WalletMonthOverviewCard(
    stats: WalletDetailStats,
    currency: String,
    selectedMonth: YearMonth,
    thisMonth: YearMonth,
    onSelectMonth: (YearMonth) -> Unit
) {
    val context = LocalContext.current
    var showPicker by remember { mutableStateOf(false) }
    var pickerYear by remember { mutableIntStateOf(thisMonth.year) }
    val monthExpense = CurrencyUtils.formatCompact(context, stats.monthExpense, currency)
    val monthIncome = CurrencyUtils.formatCompact(context, stats.monthIncome, currency)
    val monthBalance = CurrencyUtils.formatCompact(context, stats.monthBalance, currency)

    ModuleCard(
        modifier = Modifier.fillMaxWidth(),
        tint = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.wallet_detail_month_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            // 月份选择胶囊：显示当前所选月 + 向下箭头
            Surface(
                onClick = {
                    pickerYear = selectedMonth.year
                    showPicker = true
                },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Row(
                    modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DateUtils.formatDisplayMonth(context, selectedMonth.toString()),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Outlined.ExpandMore,
                        contentDescription = stringResource(R.string.wallet_month_picker_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            WalletMonthStatCell(
                label = stringResource(R.string.bill_expense),
                value = monthExpense,
                dotColor = ExpenseRed,
                modifier = Modifier.weight(1f)
            )
            WalletMonthStatCell(
                label = stringResource(R.string.bill_income),
                value = monthIncome,
                dotColor = StatusActive,
                modifier = Modifier.weight(1f)
            )
            WalletMonthStatCell(
                label = stringResource(R.string.bill_balance),
                value = monthBalance,
                dotColor = MaterialTheme.colorScheme.primary,
                valueColor = if (stats.monthBalance < 0) ExpenseRed else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.wallet_detail_trend_title),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            // 所选月的支出读数挂在趋势标题右侧（柱顶放不下完整金额）
            val selectedExpense = stats.recentMonths.lastOrNull()?.expense ?: 0L
            if (selectedExpense > 0L) {
                Text(
                    text = CurrencyUtils.formatCompact(context, selectedExpense, currency),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        WalletExpenseTrend(
            months = stats.recentMonths,
            selectedMonthKey = selectedMonth.toString(),
            onSelectMonth = { key ->
                runCatching { YearMonth.parse(key) }.getOrNull()?.let(onSelectMonth)
            }
        )
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(
                R.string.wallet_detail_accumulated,
                CurrencyUtils.formatCompact(context, stats.totalExpense, currency),
                CurrencyUtils.formatCompact(context, stats.totalIncome, currency)
            ),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    if (showPicker) {
        MonthPickerDialog(
            initialYear = pickerYear,
            selectedMonth = selectedMonth,
            thisMonth = thisMonth,
            onSelect = {
                onSelectMonth(it)
                showPicker = false
            },
            onDismiss = { showPicker = false }
        )
    }
}

/** 年月选择弹窗：‹ 年份 › + 12 个月份 4×3 网格，未来月份禁用；确认按钮可一键回到本月。 */
@Composable
private fun MonthPickerDialog(
    initialYear: Int,
    selectedMonth: YearMonth,
    thisMonth: YearMonth,
    onSelect: (YearMonth) -> Unit,
    onDismiss: () -> Unit
) {
    var year by remember(initialYear) { mutableIntStateOf(initialYear) }
    val locale = Locale.getDefault()
    AppDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.wallet_month_picker_title), fontWeight = FontWeight.Bold)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { year -= 1 },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronLeft,
                            contentDescription = stringResource(R.string.wallet_month_prev_year),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = stringResource(R.string.wallet_year_label, year),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    IconButton(
                        onClick = { year += 1 },
                        modifier = Modifier.size(36.dp),
                        enabled = year < thisMonth.year
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = stringResource(R.string.wallet_month_next_year),
                            tint = if (year < thisMonth.year) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                            }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                for (rowStart in 1..12 step 4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (m in rowStart until rowStart + 4) {
                            val target = YearMonth.of(year, m)
                            val isFuture = target > thisMonth
                            val isSelected = target == selectedMonth
                            Surface(
                                onClick = { onSelect(target) },
                                enabled = !isFuture,
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                                contentColor = when {
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = target.month.getDisplayName(JavaTextStyle.SHORT, locale),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSelect(thisMonth)
                },
                enabled = selectedMonth != thisMonth
            ) {
                Text(stringResource(R.string.wallet_month_reset), fontWeight = FontWeight.Bold)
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
private fun WalletMonthStatCell(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier) {
        BasicText(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = TypeScale.headlineS,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = TypeScale.bodyS,
                maxFontSize = TypeScale.headlineS,
                stepSize = 1.sp
            )
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/** 近 6 个月支出柱状条：所选月用主题色，其余月份淡一档；点某根柱子可直接切到那个月。 */
@Composable
private fun WalletExpenseTrend(
    months: List<WalletMonthExpense>,
    selectedMonthKey: String,
    onSelectMonth: (String) -> Unit
) {
    val maxExpense = remember(months) { months.maxOfOrNull { it.expense } ?: 0L }
    val locale = Locale.getDefault()
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        months.forEach { month ->
            val isSelected = month.yearMonth == selectedMonthKey
            val ratio = if (maxExpense > 0L) month.expense.toFloat() / maxExpense else 0f
            val barHeight = if (month.expense > 0L) (54f * ratio).coerceAtLeast(6f).dp else 0.dp
            val monthLabel = remember(month.yearMonth, locale) {
                runCatching {
                    YearMonth.parse(month.yearMonth).month.getDisplayName(JavaTextStyle.SHORT, locale)
                }.getOrDefault(month.yearMonth.takeLast(2) + "月")
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectMonth(month.yearMonth) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 14.dp, height = 54.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(trackColor),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (barHeight > 0.dp) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(barHeight)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (isSelected) accent else accent.copy(alpha = 0.32f))
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = monthLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.note),
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1
                )
            }
        }
    }
}

/** 最近账单卡：空态给「记一笔」入口，有数据时最多 5 行 + 全部入口。 */
@Composable
private fun WalletRecentBillsCard(
    wallet: Wallet,
    bills: List<Bill>,
    walletNames: Map<Long, String>,
    presetOverrides: Map<String, String>,
    customExpense: List<CategoryItem>,
    customIncome: List<CategoryItem>,
    onBillClick: (Long) -> Unit,
    onViewAll: () -> Unit,
    onAddBill: () -> Unit
) {
    ModuleCard(
        modifier = Modifier.fillMaxWidth(),
        tint = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.wallet_detail_recent_bills),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (bills.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onViewAll)
                        .padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.wallet_detail_view_all, bills.size),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        if (bills.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.wallet_detail_bills_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.wallet_detail_bills_empty_hint),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Spacer(Modifier.height(6.dp))
            val recent = bills.take(RECENT_BILL_LIMIT)
            recent.forEachIndexed { index, bill ->
                WalletBillRow(
                    bill = bill,
                    walletId = wallet.id,
                    walletCurrency = wallet.currency,
                    walletNames = walletNames,
                    presetOverrides = presetOverrides,
                    customExpense = customExpense,
                    customIncome = customIncome,
                    onClick = { onBillClick(bill.id) },
                    showDivider = index != recent.lastIndex
                )
            }
        }
    }
}

/** 账户信息卡：类型 / 银行 / 卡号 / 分组 / 币种 / 初始金额 / 用途标签 / 创建时间（空值行不显示）。 */
@Composable
private fun WalletInfoCard(wallet: Wallet) {
    val context = LocalContext.current
    val isCredit = wallet.type == Wallet.TYPE_CREDIT_CARD
    val typeLabel = stringResource(walletTypeResIds[wallet.type] ?: R.string.wallet_type_other)
    val meta = CurrencyMeta.ofOrNull(wallet.currency) ?: CurrencyMeta.CNY
    val currencyName = if (Locale.getDefault().language == "zh") meta.nameZh else meta.nameEn
    val rows = buildList {
        add(stringResource(R.string.wallet_detail_info_type) to typeLabel)
        wallet.bankName.trim().takeIf { it.isNotEmpty() }?.let {
            add(stringResource(R.string.wallet_detail_info_bank) to it)
        }
        wallet.cardNumber.trim().takeIf { it.isNotEmpty() }?.let {
            add(
                stringResource(R.string.wallet_detail_info_card) to
                    stringResource(R.string.wallet_card_tail_suffix, it)
            )
        }
        add(
            stringResource(R.string.wallet_detail_info_group) to
                WalletGroupLabels.label(context, WalletGroups.normalize(wallet.groupName))
        )
        add(stringResource(R.string.wallet_detail_info_currency) to "${meta.code} · $currencyName")
        add(
            stringResource(
                if (isCredit) R.string.wallet_detail_initial_debt else R.string.wallet_initial_balance
            ) to CurrencyUtils.formatCurrency(context, wallet.initialBalance, wallet.currency)
        )
        walletUsageTagsLabel(context, wallet).takeIf { it.isNotEmpty() }?.let {
            add(stringResource(R.string.wallet_detail_info_note) to it)
        }
        add(
            stringResource(R.string.wallet_detail_info_created) to
                DateUtils.formatDisplayYearDate(context, wallet.createdAt)
        )
    }

    ModuleCard(
        modifier = Modifier.fillMaxWidth(),
        tint = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text(
            text = stringResource(R.string.wallet_detail_info_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        rows.forEach { (label, value) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = value,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 调整余额弹窗：绝对金额输入（预填当前值），保存后直接写 wallets.currentBalance。 */
@Composable
private fun WalletBalanceAdjustDialog(
    wallet: Wallet,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val context = LocalContext.current
    val meta = remember(wallet.currency) { CurrencyMeta.ofOrNull(wallet.currency) ?: CurrencyMeta.CNY }
    val isCredit = wallet.type == Wallet.TYPE_CREDIT_CARD
    var input by remember(wallet.id, wallet.currency) { mutableStateOf(meta.toPlainString(wallet.currentBalance)) }
    var error by remember { mutableStateOf<String?>(null) }
    val invalidMsg = stringResource(R.string.wallet_balance_invalid)
    val negativeMsg = stringResource(R.string.wallet_balance_negative)
    val inputPattern = remember(meta.decimals) {
        if (meta.decimals > 0) {
            Regex("^\\d{0,9}(\\.\\d{0,${meta.decimals}})?$")
        } else {
            Regex("^\\d{0,9}$")
        }
    }
    val preview = meta.parseMinor(input)
    val currentText = CurrencyUtils.formatCurrency(context, wallet.currentBalance, wallet.currency)
    val currentLabelRes = if (isCredit) R.string.wallet_detail_adjust_current_debt else R.string.wallet_detail_adjust_current

    AppDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (isCredit) R.string.wallet_detail_adjust_debt_title else R.string.wallet_detail_adjust_title
                ),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        if (raw.isEmpty() || inputPattern.matches(raw)) {
                            input = raw
                            error = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = error != null,
                    label = {
                        Text(
                            stringResource(
                                if (isCredit) R.string.wallet_detail_adjust_new_debt else R.string.wallet_detail_adjust_new_balance
                            )
                        )
                    },
                    prefix = { Text(meta.symbol) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    supportingText = {
                        Text(error ?: stringResource(currentLabelRes, currentText))
                    }
                )
                if (preview != null && preview != wallet.currentBalance) {
                    val diff = preview - wallet.currentBalance
                    val sign = if (diff > 0) "+" else "-"
                    Text(
                        text = stringResource(
                            R.string.wallet_detail_adjust_diff,
                            sign + CurrencyUtils.formatCurrency(context, abs(diff), wallet.currency)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = meta.parseMinor(input)
                when {
                    parsed == null -> error = invalidMsg
                    parsed < 0 -> error = negativeMsg
                    else -> onConfirm(parsed)
                }
            }) {
                Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
            }
        }
    )
}
