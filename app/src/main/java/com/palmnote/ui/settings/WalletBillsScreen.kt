package com.palmnote.ui.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.R
import com.palmnote.data.db.entity.Bill
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.components.CompactTopAppBar
import com.palmnote.ui.components.EmptyState
import com.palmnote.ui.components.ModuleCard
import com.palmnote.ui.components.getLocalizedWalletDisplayName
import com.palmnote.ui.theme.ExpenseRed
import com.palmnote.ui.theme.StatusActive
import com.palmnote.ui.theme.TypeScale
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

/**
 * 账户账单：某账户的全部流水，按月份分组（月份头带本月小计），点开单条进账单详情。
 * 入口是账户详情「最近账单 → 全部」。
 */
@Composable
fun WalletBillsScreen(
    walletId: Long,
    onNavigateBack: () -> Unit = {},
    onNavigateToBillDetail: (Long) -> Unit = {},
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    val stats = remember(bills, walletId) {
        WalletDetailCalculator.compute(bills, walletId, YearMonth.now())
    }
    val walletNames = remember(allWallets, current, context) {
        (allWallets + current).associate { it.id to getLocalizedWalletDisplayName(it, context) }
    }
    // bills 已按日期倒序，groupBy 保序 → 月份从新到旧
    val monthGroups = remember(bills) { bills.groupBy { it.yearMonth }.toList() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CompactTopAppBar(
                title = stringResource(R.string.wallet_bills_title),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (bills.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    icon = Icons.Outlined.ReceiptLong,
                    title = stringResource(R.string.wallet_detail_bills_empty),
                    subtitle = stringResource(R.string.wallet_detail_bills_empty_hint)
                )
            }
        } else {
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
                item(key = "summary") {
                    WalletBillsSummaryCard(
                        walletName = getLocalizedWalletDisplayName(current, context),
                        billCount = stats.billCount,
                        stats = stats,
                        currency = current.currency
                    )
                }
                monthGroups.forEach { (yearMonth, monthBills) ->
                    item(key = "month_header_$yearMonth") {
                        WalletMonthHeader(
                            yearMonth = yearMonth,
                            totals = WalletDetailCalculator.monthTotals(monthBills, walletId, yearMonth),
                            currency = current.currency
                        )
                    }
                    item(key = "month_card_$yearMonth") {
                        ModuleCard(
                            modifier = Modifier.fillMaxWidth(),
                            tint = MaterialTheme.colorScheme.surface,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp)
                        ) {
                            monthBills.forEachIndexed { index, bill: Bill ->
                                WalletBillRow(
                                    bill = bill,
                                    walletId = walletId,
                                    walletCurrency = current.currency,
                                    walletNames = walletNames,
                                    presetOverrides = presetOverrides,
                                    customExpense = customExpense,
                                    customIncome = customIncome,
                                    onClick = { onNavigateToBillDetail(bill.id) },
                                    showDivider = index != monthBills.lastIndex
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletBillsSummaryCard(
    walletName: String,
    billCount: Int,
    stats: WalletDetailStats,
    currency: String
) {
    val context = LocalContext.current
    ModuleCard(
        modifier = Modifier.fillMaxWidth(),
        tint = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = walletName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.wallet_bills_count, billCount),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            WalletBillsSummaryCell(
                label = stringResource(R.string.bill_expense),
                value = CurrencyUtils.formatCompact(context, stats.totalExpense, currency),
                valueColor = ExpenseRed,
                modifier = Modifier.weight(1f)
            )
            WalletBillsSummaryCell(
                label = stringResource(R.string.bill_income),
                value = CurrencyUtils.formatCompact(context, stats.totalIncome, currency),
                valueColor = StatusActive,
                modifier = Modifier.weight(1f)
            )
            WalletBillsSummaryCell(
                label = stringResource(R.string.bill_balance),
                value = CurrencyUtils.formatCompact(context, stats.totalIncome - stats.totalExpense, currency),
                valueColor = if (stats.totalIncome < stats.totalExpense) ExpenseRed else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun WalletBillsSummaryCell(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = TypeScale.titleL),
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WalletMonthHeader(yearMonth: String, totals: WalletFlowTotals, currency: String) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val monthName = remember(yearMonth, locale) {
        runCatching {
            YearMonth.parse(yearMonth).month.getDisplayName(JavaTextStyle.SHORT, locale)
        }.getOrDefault(yearMonth)
    }
    val year = yearMonth.take(4)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.wallet_bills_month_header, year, monthName),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        Text(
            text = stringResource(
                R.string.wallet_bills_month_summary,
                CurrencyUtils.formatCompact(context, totals.expense, currency),
                CurrencyUtils.formatCompact(context, totals.income, currency)
            ),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
