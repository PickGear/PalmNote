package com.palmnote.ui.bills

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palmnote.app.R
import com.palmnote.ui.components.AppBottomSheet
import com.palmnote.ui.components.COMPACT_DRAG_HANDLE_PADDING
import java.math.BigDecimal
import java.math.RoundingMode

/** 金额计算器面板的不可变状态（四则运算，边算边显示，支持小数与连续运算）。 */
data class BillCalcState(
    val display: String = "0",
    val accumulator: BigDecimal? = null,
    val pendingOp: Char? = null,
    val startNew: Boolean = true,
    val error: Boolean = false
)

data class BillCalcResult(val state: BillCalcState, val applyValue: String?)

private const val CALC_MAX_INPUT = 12
private const val CALC_DIVIDE_SCALE = 8

internal fun initialBillCalcState(raw: String): BillCalcState {
    val value = raw.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
    return BillCalcState(display = formatCalcNumber(value), startNew = true)
}

internal fun formatCalcNumber(value: BigDecimal): String {
    val rounded = value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
    return if (rounded.signum() == 0) "0" else rounded.toPlainString()
}

internal fun billCalcInputDigit(state: BillCalcState, digit: Char): BillCalcState {
    if (state.error) return BillCalcState(display = digit.toString(), startNew = false, error = false)
    if (state.startNew) return state.copy(display = digit.toString(), startNew = false, error = false)
    if (state.display.length >= CALC_MAX_INPUT) return state
    val next = if (state.display == "0") digit.toString() else state.display + digit
    return state.copy(display = next)
}

internal fun billCalcInputDecimal(state: BillCalcState): BillCalcState = when {
    state.error -> BillCalcState(display = "0.", startNew = false, error = false)
    state.startNew -> state.copy(display = "0.", startNew = false)
    state.display.contains('.') || state.display.length >= CALC_MAX_INPUT -> state
    else -> state.copy(display = state.display + ".")
}

internal fun billCalcBackspace(state: BillCalcState): BillCalcState {
    if (state.error) return BillCalcState()
    if (state.startNew) return state
    val next = state.display.dropLast(1)
    return if (next.isEmpty() || next == "-") {
        state.copy(display = "0", startNew = true)
    } else {
        state.copy(display = next)
    }
}

internal fun billCalcInputOperator(state: BillCalcState, op: Char): BillCalcState {
    if (state.error) return BillCalcState()
    val current = state.display.toBigDecimalOrNull() ?: BigDecimal.ZERO
    if (state.pendingOp != null && !state.startNew && state.accumulator != null) {
        val result = applyCalcOperation(state.accumulator, current, state.pendingOp) ?: return BillCalcState(error = true)
        return BillCalcState(
            display = formatCalcNumber(result),
            accumulator = result,
            pendingOp = op,
            startNew = true
        )
    }
    return state.copy(accumulator = current, pendingOp = op, startNew = true)
}

internal fun billCalcEquals(state: BillCalcState): BillCalcResult {
    if (state.error) return BillCalcResult(BillCalcState(), null)
    val current = state.display.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val result = if (state.pendingOp != null && state.accumulator != null) {
        applyCalcOperation(state.accumulator, current, state.pendingOp) ?: return BillCalcResult(BillCalcState(error = true), null)
    } else {
        current
    }
    val text = formatCalcNumber(result)
    val next = BillCalcState(display = text, startNew = true)
    return BillCalcResult(next, text)
}

private fun applyCalcOperation(left: BigDecimal, right: BigDecimal, op: Char): BigDecimal? = when (op) {
    '+' -> left.add(right)
    '-' -> left.subtract(right)
    '×' -> left.multiply(right)
    '÷' -> if (right.signum() == 0) null else left.divide(right, CALC_DIVIDE_SCALE, RoundingMode.HALF_UP)
    else -> right
}

@Composable
internal fun BillCalculatorSheet(
    initialAmount: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    var state by remember { mutableStateOf(initialBillCalcState(initialAmount)) }
    val primary = MaterialTheme.colorScheme.primary
    AppBottomSheet(
        onDismissRequest = onDismiss,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        // 标题行：左侧图标 + 标题，右侧显示当前运算表达式
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(primary.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Calculate,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(9.dp))
            Text(
                text = stringResource(R.string.bill_calculator),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            val pending = state.accumulator
            val op = state.pendingOp
            if (!state.error && pending != null && op != null) {
                Text(
                    text = "${formatCalcNumber(pending)} ${op.toDisplayOperator()}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(primary.copy(alpha = 0.10f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // 显示区：浅色圆角面板 + 右对齐大数字
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp)
            ) {
                Text(
                    text = if (state.error) stringResource(R.string.bill_calculator) else "金额",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (state.error) "—" else state.display,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End,
                    fontSize = 36.sp,
                    lineHeight = 42.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(2.dp))
        val rows = listOf(
            listOf("7", "8", "9", "÷"),
            listOf("4", "5", "6", "×"),
            listOf("1", "2", "3", "−"),
            listOf("0", ".", "⌫", "+")
        )
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            rows.forEach { row ->
                CalculatorKeyRow(
                    keys = row,
                    onKey = { key ->
                        state = when (key) {
                            "⌫" -> billCalcBackspace(state)
                            "÷", "×", "−", "+" -> billCalcInputOperator(state, key.toOperator())
                            else -> billCalcInputDigit(state, key[0])
                        }
                    }
                )
            }
        }
        CalculatorActionRow(
            onClear = { state = BillCalcState() },
            onEquals = {
                val result = billCalcEquals(state)
                state = result.state
                result.applyValue?.let(onApply)
            }
        )
        Spacer(Modifier.height(2.dp))
    }
}

private fun Char.toDisplayOperator(): String = if (this == '-') "−" else toString()

private fun String.toOperator(): Char = when (this) {
    "−" -> '-'
    else -> this[0]
}

@Composable
private fun CalculatorKeyRow(keys: List<String>, onKey: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        keys.forEach { key ->
            val isOperator = key in listOf("÷", "×", "−", "+")
            CalculatorKey(
                label = key,
                style = when {
                    isOperator -> CalcKeyStyle.OPERATOR
                    key == "⌫" -> CalcKeyStyle.FUNCTION
                    else -> CalcKeyStyle.NUMBER
                },
                modifier = Modifier.weight(1f),
                onClick = { onKey(key) }
            )
        }
    }
}

@Composable
private fun CalculatorActionRow(onClear: () -> Unit, onEquals: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        CalculatorKey(
            label = stringResource(R.string.bill_calc_clear),
            style = CalcKeyStyle.FUNCTION,
            modifier = Modifier.weight(1f),
            onClick = onClear
        )
        CalculatorKey(
            label = "=",
            style = CalcKeyStyle.PROMINENT,
            modifier = Modifier.weight(3f),
            onClick = onEquals
        )
    }
}

private enum class CalcKeyStyle { NUMBER, FUNCTION, OPERATOR, PROMINENT }

@Composable
private fun CalculatorKey(
    label: String,
    style: CalcKeyStyle,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val container = when (style) {
        CalcKeyStyle.PROMINENT -> primary
        CalcKeyStyle.OPERATOR -> primary.copy(alpha = 0.11f)
        CalcKeyStyle.FUNCTION -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
        CalcKeyStyle.NUMBER -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)
    }
    val content = when (style) {
        CalcKeyStyle.PROMINENT -> MaterialTheme.colorScheme.onPrimary
        CalcKeyStyle.OPERATOR -> primary
        CalcKeyStyle.FUNCTION -> MaterialTheme.colorScheme.onSurfaceVariant
        CalcKeyStyle.NUMBER -> onSurface
    }
    val shape = RoundedCornerShape(15.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 620f),
        label = "calcKeyPress"
    )
    val keyHeight = if (style == CalcKeyStyle.PROMINENT) 52.dp else 52.dp
    Box(
        modifier = modifier
            .height(keyHeight)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(container)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (label == "⌫") {
            Icon(
                Icons.AutoMirrored.Filled.Backspace,
                contentDescription = stringResource(R.string.bill_calc_backspace),
                tint = content,
                modifier = Modifier.size(19.dp)
            )
        } else {
            Text(
                text = label,
                fontSize = when (style) {
                    CalcKeyStyle.OPERATOR -> 21.sp
                    CalcKeyStyle.PROMINENT -> 23.sp
                    else -> 19.sp
                },
                fontWeight = if (style == CalcKeyStyle.NUMBER) FontWeight.SemiBold else FontWeight.Bold,
                color = content,
                maxLines = 1
            )
        }
    }
}
