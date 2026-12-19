package com.palmnote.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.palmnote.app.R
import com.palmnote.data.db.entity.Bill
import com.palmnote.domain.model.BillType
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.bills.expenseCategoryItems
import com.palmnote.ui.bills.incomeCategoryItems
import com.palmnote.ui.bills.resolvePresetCategoryName
import com.palmnote.ui.components.CategoryItem
import com.palmnote.ui.components.CustomIconImage
import com.palmnote.ui.components.hasCustomIconImage
import com.palmnote.ui.theme.ColorResolver
import com.palmnote.ui.theme.ExpenseRed
import com.palmnote.ui.theme.InfoBlue
import com.palmnote.ui.theme.StatusActive
import com.palmnote.ui.theme.TypeScale

/**
 * 账户维度的一行流水（账户详情「最近账单」与账户账单页共用）。
 * 与账单页的 BillListItem 区别：不带左滑删除、不重复展示钱包名（整页都是同一个账户），
 * 金额按账户币种的入账金额计（支出/收入取 walletAmount，转入取 toWalletAmount）。
 */
@Composable
internal fun WalletBillRow(
    bill: Bill,
    walletId: Long,
    walletCurrency: String,
    walletNames: Map<Long, String>,
    presetOverrides: Map<String, String>,
    customExpense: List<CategoryItem>,
    customIncome: List<CategoryItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    val context = LocalContext.current
    val isTransfer = bill.type == BillType.TRANSFER
    val categoryItem = remember(bill.category, bill.type, customExpense, customIncome, presetOverrides) {
        val isExpense = bill.type == BillType.EXPENSE
        val presets = if (isExpense) expenseCategoryItems else incomeCategoryItems
        presets.find { it.name == bill.category }?.let {
            it.copy(color = ColorResolver.resolve(it.name, it.color))
        } ?: (if (isExpense) customExpense else customIncome).find { it.name == bill.category }
    }
    val accent = if (isTransfer) InfoBlue else (categoryItem?.color ?: MaterialTheme.colorScheme.error)
    val icon = if (isTransfer) Icons.Outlined.SwapVert else (categoryItem?.icon ?: Icons.Outlined.Cancel)
    val title = if (isTransfer) {
        stringResource(R.string.bill_transfer)
    } else {
        resolvePresetCategoryName(presetOverrides, bill.category, bill.type.value, context)
    }

    val dateText = DateUtils.formatDisplayDate(context, bill.date)
    val detail = when {
        isTransfer -> listOfNotNull(
            bill.walletId?.let { walletNames[it] },
            bill.toWalletId?.let { walletNames[it] }
        ).filter { it.isNotBlank() }.joinToString(" → ").takeIf { it.isNotBlank() }

        bill.merchant.isNotBlank() -> bill.merchant
        bill.note.isNotBlank() -> bill.note
        else -> null
    }
    val subtitle = listOfNotNull(dateText, detail).joinToString(" · ")

    val outgoing = bill.walletId == walletId
    val amountMinor: Long
    val prefix: String
    when (bill.type) {
        BillType.EXPENSE -> {
            amountMinor = bill.walletAmount
            prefix = "-"
        }

        BillType.INCOME -> {
            amountMinor = bill.walletAmount
            prefix = "+"
        }

        BillType.TRANSFER -> {
            if (outgoing) {
                amountMinor = bill.walletAmount
                prefix = "-"
            } else {
                amountMinor = bill.toWalletAmount ?: bill.walletAmount
                prefix = "+"
            }
        }
    }
    val amountColor = when {
        isTransfer -> InfoBlue
        bill.type == BillType.EXPENSE -> ExpenseRed
        else -> StatusActive
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                val customIconImage = if (isTransfer) "" else categoryItem?.iconImage.orEmpty()
                if (hasCustomIconImage(customIconImage)) {
                    CustomIconImage(path = customIconImage, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = prefix + CurrencyUtils.formatCompact(context, amountMinor, walletCurrency),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = amountColor,
                maxLines = 1
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 46.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}
