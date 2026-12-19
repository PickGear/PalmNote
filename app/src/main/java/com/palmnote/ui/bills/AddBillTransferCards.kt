package com.palmnote.ui.bills

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palmnote.app.R
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.util.BillMoneyCalculator
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.ui.components.ModuleCard
import com.palmnote.ui.components.WalletIconGraphic
import com.palmnote.ui.theme.InfoBlue
import com.palmnote.ui.theme.LocalIsDarkTheme
import com.palmnote.ui.theme.WalletCardPalette

@Composable
internal fun TransferWalletsCard(
    amountRaw: String,
    fromWallet: Wallet?,
    toWallet: Wallet?,
    moneyPreview: BillMoneyCalculator.BillMoneyResult,
    feeMinor: Long = 0L,
    activeTarget: Boolean? = null,
    onFromClick: () -> Unit,
    onToClick: () -> Unit,
    onSwap: () -> Unit
) {
    ModuleCard(tint = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(12.dp)) {
        TransferWalletsContent(
            amountRaw = amountRaw,
            fromWallet = fromWallet,
            toWallet = toWallet,
            moneyPreview = moneyPreview,
            feeMinor = feeMinor,
            activeTarget = activeTarget,
            onFromClick = onFromClick,
            onToClick = onToClick,
            onSwap = onSwap
        )
    }
}

/** 转账账户内容（左右双卡，视觉与账户页卡片一致），供「金额 + 账户」合并卡片复用。 */
@Composable
internal fun TransferWalletsContent(
    amountRaw: String,
    fromWallet: Wallet?,
    toWallet: Wallet?,
    moneyPreview: BillMoneyCalculator.BillMoneyResult,
    feeMinor: Long = 0L,
    activeTarget: Boolean? = null,
    onFromClick: () -> Unit,
    onToClick: () -> Unit,
    onSwap: () -> Unit
) {
    val balancePreview = computeTransferBalancePreview(
        amountRaw = amountRaw,
        fromWallet = fromWallet,
        toWallet = toWallet,
        walletAmountMinor = moneyPreview.walletAmountMinor,
        toWalletAmountMinor = moneyPreview.toWalletAmountMinor,
        toWalletCurrency = moneyPreview.toWalletCurrency,
        feeMinor = feeMinor
    )
    val isDark = LocalIsDarkTheme.current
    val accentBorder = if (isDark) Color(0xFF5B8DEF) else InfoBlue
    val slotBackground = accentBorder.copy(alpha = if (isDark) 0.12f else 0.07f)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TransferAccountSlot(
                    caption = stringResource(R.string.bill_transfer_from_slot),
                    wallet = fromWallet,
                    placeholder = stringResource(R.string.wallet_select_from),
                    selected = activeTarget == false,
                    accentBorder = accentBorder,
                    background = slotBackground,
                    onClick = onFromClick,
                    modifier = Modifier.weight(1f)
                )
                TransferAccountSlot(
                    caption = stringResource(R.string.bill_transfer_to_slot),
                    wallet = toWallet,
                    placeholder = stringResource(R.string.wallet_select_to),
                    selected = activeTarget == true,
                    accentBorder = accentBorder,
                    background = slotBackground,
                    onClick = onToClick,
                    modifier = Modifier.weight(1f)
                )
            }
            TransferSwapButton(
                onClick = onSwap,
                modifier = Modifier.align(Alignment.Center).size(30.dp)
            )
        }
        if (balancePreview != null && fromWallet != null && toWallet != null) {
            Spacer(Modifier.height(1.dp))
            TransferAfterBalanceBand(
                preview = balancePreview,
                fromWallet = fromWallet,
                toWallet = toWallet
            )
        }
    }
}

@Composable
private fun TransferAccountSlot(
    caption: String,
    wallet: Wallet?,
    placeholder: String,
    selected: Boolean,
    accentBorder: Color,
    background: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) background else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
        border = BorderStroke(
            1.5.dp,
            if (selected) accentBorder else Color.Transparent
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = caption,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 2.dp)
            )
            TransferAccountCard(
                wallet = wallet,
                placeholder = placeholder,
                onClick = onClick,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
@Composable
private fun TransferAccountCard(
    wallet: Wallet?,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    if (wallet == null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
            modifier = modifier.height(90.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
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
                Spacer(Modifier.height(6.dp))
                Text(
                    text = placeholder,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        return
    }
    val context = LocalContext.current
    Box(
        modifier = modifier
            .height(90.dp)
            .clip(shape)
            .background(Brush.linearGradient(WalletCardPalette.gradient(wallet.color)))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    WalletIconGraphic(wallet = wallet, size = 27.dp)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = wallet.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = CurrencyUtils.formatCurrency(context, wallet.currentBalance, wallet.currency),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TransferSwapButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = InfoBlue,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                Icons.Outlined.SwapHoriz,
                contentDescription = stringResource(R.string.bill_transfer_swap),
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun TransferAfterBalanceBand(
    preview: TransferBalancePreview,
    fromWallet: Wallet,
    toWallet: Wallet
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val background = if (isDark) InfoBlue.copy(alpha = 0.18f) else InfoBlue.copy(alpha = 0.10f)
    val foreground = if (isDark) Color(0xFF8FB6FF) else InfoBlue
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = background
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransferAfterBalanceLine(
                label = stringResource(R.string.bill_transfer_after_from_label),
                amount = CurrencyUtils.formatCurrency(context, preview.fromAfterMinor, fromWallet.currency),
                color = foreground,
                alignEnd = false,
                modifier = Modifier.weight(1f).padding(end = 4.dp)
            )
            TransferAfterBalanceLine(
                label = stringResource(R.string.bill_transfer_after_to_label),
                amount = CurrencyUtils.formatCurrency(context, preview.toAfterMinor, toWallet.currency),
                color = foreground,
                alignEnd = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * 「标签 + 金额」组合：标签整体不拆行，只有金额在放不下时整体换到第二行，
 * 金额仍超宽则按步长缩字号，避免出现「转出后余 / 额：xxx」的断词。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferAfterBalanceLine(
    label: String,
    amount: String,
    color: Color,
    alignEnd: Boolean,
    modifier: Modifier = Modifier
) {
    val style = TextStyle(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.ExtraBold,
        color = color
    )
    FlowRow(
        modifier = modifier,
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
        verticalArrangement = Arrangement.Center
    ) {
        BasicText(
            text = label,
            style = style,
            maxLines = 1,
            softWrap = false
        )
        BasicText(
            text = amount,
            style = style,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 9.5.sp,
                maxFontSize = 13.sp,
                stepSize = 0.5.sp
            )
        )
    }
}
