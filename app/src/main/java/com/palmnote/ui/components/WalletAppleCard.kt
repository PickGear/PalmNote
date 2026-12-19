@file:Suppress("LongMethod", "LongParameterList", "CyclomaticComplexMethod")

package com.palmnote.ui.components

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.palmnote.app.R
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.ui.bills.walletTypeResIds
import com.palmnote.ui.theme.TypeScale
import com.palmnote.ui.theme.WalletCardPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/** 卡面文字：有卡号尾号用「类型 · 尾号 xxxx」，否则「类型 · 币种」。 */
@Composable
internal fun walletCardTypeLine(wallet: Wallet, withCurrencyFallback: Boolean = true): String {
    val context = LocalContext.current
    val typeLabel = context.getString(walletTypeResIds[wallet.type] ?: R.string.wallet_type_other)
    return when {
        wallet.cardNumber.isNotBlank() -> typeLabel + " · " +
            context.getString(R.string.wallet_card_tail_suffix, wallet.cardNumber)
        withCurrencyFallback -> "$typeLabel · ${wallet.currency}"
        else -> typeLabel
    }
}

/** 余额小标：信用卡「当前待还」、投资「当前估值」、其余「当前余额」。 */
@Composable
internal fun walletBalanceLabel(wallet: Wallet): String = stringResource(
    when (wallet.type) {
        Wallet.TYPE_CREDIT_CARD -> R.string.wallet_current_due
        Wallet.TYPE_INVESTMENT -> R.string.wallet_current_value
        else -> R.string.wallet_current_balance
    }
)

/** 卡面脱敏卡号：取后 4 位拼成 4 组 ••••；无卡号返回 null。 */
private fun maskedCardNumber(cardNumber: String): String? {
    val trimmed = cardNumber.trim()
    if (trimmed.isEmpty()) return null
    return "••••  ••••  ••••  " + trimmed.takeLast(4)
}

@Composable
private fun CardPillBadge(text: String, backgroundAlpha: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = backgroundAlpha))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.chip),
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun WalletIconBlock(wallet: Wallet, size: Dp, corner: Dp, iconSize: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        WalletIconGraphic(wallet = wallet, size = iconSize)
    }
}

private fun Modifier.cardGlow(alpha: Float = 0.30f): Modifier = drawBehind {
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = alpha), Color.Transparent),
            center = Offset(size.width * 0.86f, -size.height * 0.06f),
            radius = size.width * 0.55f
        )
    )
}

/** 账户卡彩底 + 柔光 + 可选背景图 + 停用遮罩；返回内层内容容器。 */
@Composable
private fun WalletCardSurface(
    wallet: Wallet,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    lift: Float = 0f,
    drawShadow: Boolean = true,
    content: @Composable () -> Unit
) {
    val hasImage = wallet.backgroundImage.isNotBlank()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val rawPressScale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "wallet_card_press"
    )
    // 堆叠模式下阴影是独立兄弟图层，禁用内层按压缩放，保证卡片与阴影变换始终一致
    val pressScale = if (drawShadow) rawPressScale else 1f
    Box(modifier = modifier.graphicsLayer { scaleX = pressScale; scaleY = pressScale }) {
        if (drawShadow) {
            WalletCardBlurShadow(
                shape = shape,
                kind = if (large) WalletShadowKind.LARGE else WalletShadowKind.COMPACT,
                lift = lift,
                modifier = Modifier.matchParentSize()
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
        ) {
            if (hasImage) {
                AsyncImage(
                    model = File(wallet.backgroundImage),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.42f), Color.Black.copy(alpha = 0.22f))
                            )
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Brush.linearGradient(WalletCardPalette.gradient(wallet.color)))
                )
            }
            Box(modifier = Modifier.matchParentSize().cardGlow())
            if (!wallet.isEnabled) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            )
            content()
        }
    }
}

/**
 * 账户卡（新版彩底渐变视觉）：
 * - 大卡：白图标块 + 名称/类型 + 右上徽标（主卡 n/N 或新卡预览）+ 余额 + 用途胶囊；
 * - 紧凑卡（large = false）：白图标块 + 名称/类型 + 右侧余额，用于记账页账户选择。
 * 有自定义背景图时铺满图片并叠加深色渐变；颜色档由 [WalletCardPalette] 按账户颜色映射。
 */
@Composable
fun WalletAppleCard(
    wallet: Wallet,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    badge: String? = null,
    badgeAlpha: Float = 1f,
    badgeScale: Float = 1f,
    lift: Float = 0f,
    drawShadow: Boolean = true,
    balanceLabelOverride: String? = null,
    /** 大卡是否在卡面底部显示余额。默认显示；传 false 可当纯卡面展示。 */
    showBalance: Boolean = true,
    /**
     * 整宽大卡（账户详情页）：放大内边距 / 图标 / 标题 / 余额字号，让整屏宽的卡面不显空。
     * 分页卡、编辑预览、记账页紧凑卡都不传，保持原尺寸。
     */
    prominent: Boolean = false,
    /** 卡面右下角第二组信息（如信用卡「可用额度」+ 金额）；有值时替代右下角的用途胶囊。 */
    trailingLabel: String? = null,
    trailingValue: String? = null
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(if (large) 22.dp else 16.dp)
    val amount = CurrencyUtils.formatCurrency(context, wallet.currentBalance, wallet.currency)
    val name = getLocalizedWalletDisplayName(wallet, context)
    val typeLine = walletCardTypeLine(wallet)
    val balanceLabel = balanceLabelOverride ?: walletBalanceLabel(wallet)

    if (large) {
        WalletCardSurface(
            wallet = wallet,
            shape = shape,
            onClick = onClick,
            modifier = modifier,
            large = true,
            lift = lift,
            drawShadow = drawShadow
        ) {
            val cardHPadding = if (prominent) 20.dp else 16.dp
            val cardVPadding = if (prominent) 18.dp else 15.dp
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = cardHPadding, vertical = cardVPadding),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    WalletIconBlock(
                        wallet,
                        size = if (prominent) 48.dp else 40.dp,
                        corner = if (prominent) 14.dp else 12.dp,
                        iconSize = if (prominent) 29.dp else 24.dp
                    )
                    Spacer(Modifier.width(if (prominent) 12.dp else 10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = if (prominent) TypeScale.headlineS else TypeScale.metricValue
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = typeLine,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = if (prominent) TypeScale.note else TypeScale.chip
                            ),
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (badge != null) {
                        Spacer(Modifier.width(6.dp))
                        CardPillBadge(
                            text = badge,
                            backgroundAlpha = 0.22f,
                            modifier = Modifier.graphicsLayer {
                                alpha = badgeAlpha
                                scaleX = badgeScale
                                scaleY = badgeScale
                            }
                        )
                    }
                }
                // 整宽详情卡：卡面中段补一行脱敏卡号，填满卡面空白（无卡号账户如实留白）
                if (prominent) {
                    val masked = maskedCardNumber(wallet.cardNumber)
                    if (masked != null) {
                        Text(
                            text = masked,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = TypeScale.titleM,
                                letterSpacing = 2.sp
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1
                        )
                    }
                }
                if (showBalance) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = balanceLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (prominent) TypeScale.labelM else TypeScale.note
                                ),
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = amount,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = if (prominent) TypeScale.displayM else TypeScale.displayS
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (trailingValue != null) {
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                if (trailingLabel != null) {
                                    Text(
                                        text = trailingLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = if (prominent) TypeScale.note else TypeScale.chip
                                        ),
                                        color = Color.White.copy(alpha = 0.80f),
                                        maxLines = 1
                                    )
                                    Spacer(Modifier.height(2.dp))
                                }
                                Text(
                                    text = trailingValue,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = if (prominent) TypeScale.titleM else TypeScale.titleS
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        } else {
                            val tagBadge = walletUsageTagsBadgeLabel(context, wallet)
                            if (tagBadge.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                CardPillBadge(text = tagBadge, backgroundAlpha = 0.20f)
                            }
                        }
                    }
                }
            }
        }
    } else {
        WalletCardSurface(wallet = wallet, shape = shape, onClick = onClick, modifier = modifier, large = false) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WalletIconBlock(wallet, 42.dp, 12.dp, 24.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = TypeScale.bodyM),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = typeLine,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = amount,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = TypeScale.headlineS),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

/** 平铺视图迷你卡：2 列网格用，主卡（默认账户）右上显示「主卡」徽标。 */
@Composable
fun WalletMiniCard(
    wallet: Wallet,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showMainBadge: Boolean = wallet.isDefault
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(16.dp)
    val amount = CurrencyUtils.formatCurrency(context, wallet.currentBalance, wallet.currency)
    val name = getLocalizedWalletDisplayName(wallet, context)
    val contextLabel = context.getString(walletTypeResIds[wallet.type] ?: R.string.wallet_type_other)
    val typeLine = if (wallet.cardNumber.isNotBlank()) "$contextLabel · ${wallet.cardNumber}" else contextLabel
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "wallet_mini_press"
    )
    Box(modifier = modifier.heightIn(min = 106.dp).graphicsLayer { scaleX = pressScale; scaleY = pressScale }) {
        WalletCardBlurShadow(shape = shape, kind = WalletShadowKind.MINI, modifier = Modifier.matchParentSize())
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
        ) {
            if (wallet.backgroundImage.isNotBlank()) {
                AsyncImage(
                    model = File(wallet.backgroundImage),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.42f), Color.Black.copy(alpha = 0.22f))
                            )
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Brush.linearGradient(WalletCardPalette.gradient(wallet.color)))
                )
            }
            Box(modifier = Modifier.matchParentSize().cardGlow())
            if (!wallet.isEnabled) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            )
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    WalletIconBlock(wallet, 28.dp, 9.dp, 17.dp)
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = TypeScale.bodyRead),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = typeLine,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.footer),
                            color = Color.White.copy(alpha = 0.76f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (showMainBadge) {
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.18f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.wallet_main_card),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.footer),
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
                Column {
                    Text(
                        text = walletBalanceLabel(wallet),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.footer),
                        color = Color.White.copy(alpha = 0.74f),
                        maxLines = 1
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = amount,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = TypeScale.metricValue),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

internal enum class WalletShadowKind { LARGE, COMPACT, MINI }

@Composable
internal fun WalletCardBlurShadow(
    shape: Shape,
    kind: WalletShadowKind,
    modifier: Modifier = Modifier,
    lift: Float = 0f
) {
    val liftC = lift.coerceIn(0f, 1f)
    val shadowTint = Color(0xFF0B1620)
    // Android 11 及以下没有 RenderEffect 模糊，退回系统 elevation 阴影
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        val baseElevation = when (kind) {
            WalletShadowKind.LARGE -> 10.dp
            WalletShadowKind.COMPACT -> 5.dp
            WalletShadowKind.MINI -> 4.dp
        } + 4.dp * liftC
        Box(
            modifier = modifier.shadow(
                elevation = baseElevation,
                shape = shape,
                clip = false,
                ambientColor = shadowTint.copy(alpha = 0.12f),
                spotColor = shadowTint.copy(alpha = 0.24f + 0.10f * liftC)
            )
        )
        return
    }

    val corner = when (kind) {
        WalletShadowKind.LARGE -> 22.dp
        WalletShadowKind.COMPACT, WalletShadowKind.MINI -> 16.dp
    }
    // 直接按方案 0 的 CSS box-shadow 来做：
    // 0 14px 28px -10px rgba(0,0,0,.26) + 0 4px 10px -4px rgba(0,0,0,.15)
    // 使用外扩留白的离屏模糊层，避免被图层矩形边界裁出硬边；圆角矩形向下偏移并内缩，
    // 自然只会露出底部软阴影，两端跟随卡片圆角收圆。
    val pad = 52.dp
    BoxWithConstraints(modifier = modifier) {
        val cardW = maxWidth
        val cardH = maxHeight
        Box(
            modifier = Modifier.requiredSize(cardW + pad * 2, cardH + pad * 2)
        ) {
            if (kind == WalletShadowKind.LARGE) {
                PaddedBlurShadowLayer(
                    cardWidth = cardW,
                    cardHeight = cardH,
                    pad = pad,
                    corner = corner,
                    inset = 10.dp,
                    offsetY = 14.dp,
                    blur = 14.dp,
                    color = shadowTint,
                    alpha = 0.26f
                )
                PaddedBlurShadowLayer(
                    cardWidth = cardW,
                    cardHeight = cardH,
                    pad = pad,
                    corner = corner,
                    inset = 4.dp,
                    offsetY = 4.dp,
                    blur = 5.dp,
                    color = shadowTint,
                    alpha = 0.15f
                )
            } else {
                val compact = kind == WalletShadowKind.COMPACT
                PaddedBlurShadowLayer(
                    cardWidth = cardW,
                    cardHeight = cardH,
                    pad = pad,
                    corner = corner,
                    inset = if (compact) 4.dp else 3.dp,
                    offsetY = if (compact) 5.dp else 4.dp,
                    blur = if (compact) 7.dp else 6.dp,
                    color = shadowTint,
                    alpha = if (compact) 0.20f else 0.15f
                )
            }
        }
    }
}

/** 方案 0 的圆角矩形模糊投影层（外扩留白避免模糊被图层边界裁切）。 */
@Composable
private fun PaddedBlurShadowLayer(
    cardWidth: Dp,
    cardHeight: Dp,
    pad: Dp,
    corner: Dp,
    inset: Dp,
    offsetY: Dp,
    blur: Dp,
    color: Color,
    alpha: Float
) {
    val density = LocalDensity.current
    val blurPx = with(density) { blur.toPx() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                renderEffect = BlurEffect(blurPx, blurPx, TileMode.Decal)
            }
            .drawBehind {
                val padPx = pad.toPx()
                val insetPx = inset.toPx()
                val shadowLeft = padPx + insetPx
                val shadowTop = padPx + insetPx + offsetY.toPx()
                val shadowW = (cardWidth - inset * 2).coerceAtLeast(0.dp).toPx()
                val shadowH = (cardHeight - inset * 2).coerceAtLeast(0.dp).toPx()
                val radius = (corner - inset).coerceAtLeast(0.dp).toPx()
                drawRoundRect(
                    color = color.copy(alpha = alpha.coerceIn(0f, 1f)),
                    topLeft = Offset(shadowLeft, shadowTop),
                    size = androidx.compose.ui.geometry.Size(shadowW, shadowH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
                )
            }
    )
}

/** 堆叠卡位姿：中心保持 3 卡原样，第 2 层退后只露窄边（最多同屏 5 张）。 */
private data class WalletCardPose(
    val x: Dp,
    val yExtra: Dp,
    val scale: Float,
    val rotation: Float,
    val alpha: Float
)

private fun walletCardPose(d: Float, sideOffset: Dp, outerOffset: Dp): WalletCardPose {
    val a = abs(d)
    val sign = if (d < 0f) -1f else 1f
    return when {
        a <= 1f -> WalletCardPose(
            x = sideOffset * a * sign,
            yExtra = 0.dp,
            scale = 1f - 0.12f * a,
            rotation = sign * 4f * a,
            alpha = 1f
        )
        a <= 2f -> {
            val t = a - 1f
            WalletCardPose(
                x = (sideOffset + (outerOffset - sideOffset) * t) * sign,
                yExtra = 2.dp * t,
                scale = 0.88f - 0.08f * t,
                rotation = sign * (4f + 3f * t),
                alpha = 1f
            )
        }
        else -> {
            val t = (a - 2f).coerceAtMost(1f)
            WalletCardPose(
                x = outerOffset * (1f + 0.18f * t) * sign,
                yExtra = 2.dp + 2.dp * t,
                scale = 0.80f - 0.10f * t,
                rotation = sign * (7f + 3f * t),
                alpha = 1f - t
            )
        }
    }
}

private data class WalletRenderCard(val walletIndex: Int, val slot: Int, val d: Float)

private fun rotatedHalfWidth(
    cardWidth: Dp,
    cardHeight: Dp,
    scale: Float,
    rotationDeg: Float
): Dp {
    val rad = Math.toRadians(rotationDeg.toDouble())
    return (((cardWidth.value / 2f) * cos(rad).toFloat() +
        (cardHeight.value / 2f) * sin(rad).toFloat()) * scale).dp
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t
private fun lerpDp(a: Dp, b: Dp, t: Float): Dp = a + (b - a) * t

private fun lerpWalletPose(a: WalletCardPose, b: WalletCardPose, t: Float): WalletCardPose =
    WalletCardPose(
        x = lerpDp(a.x, b.x, t),
        yExtra = lerpDp(a.yExtra, b.yExtra, t),
        scale = lerpFloat(a.scale, b.scale, t),
        rotation = lerpFloat(a.rotation, b.rotation, t),
        alpha = lerpFloat(a.alpha, b.alpha, t)
    )

/** 循环轮播中，把目标钱包索引换算成离当前位置最近的等价整数位，避免设置默认账户时跨多圈回滚。 */
private fun nearestEquivalentIndex(target: Int, current: Float, count: Int): Int {
    if (count <= 0) return target
    var t = target + ((current.roundToInt() - target) / count) * count
    while (t - current > count / 2f) t -= count
    while (current - t > count / 2f) t += count
    return t
}

/**
 * 4 张专用位姿：1+2 布局（中心 + 左 1 + 右 2），
 * 左右外缘按旋转后的外接边界对齐内容区 12dp 边距；
 * 左邻卡切换到下一张时从中心卡背后穿到右外卡，避免跨边跳变。
 */
private fun fourCardPose(
    role: Int,
    t: Float,
    leftOffset: Dp,
    rightInnerOffset: Dp,
    rightOuterOffset: Dp
): WalletCardPose = when (role) {
    0 -> WalletCardPose( // 中心 -> 左邻
        x = lerpDp(0.dp, -leftOffset, t),
        yExtra = 0.dp,
        scale = lerpFloat(1f, 0.88f, t),
        rotation = lerpFloat(0f, -4f, t),
        alpha = 1f
    )
    1 -> WalletCardPose( // 右邻 -> 中心
        x = lerpDp(rightInnerOffset, 0.dp, t),
        yExtra = 0.dp,
        scale = lerpFloat(0.88f, 1f, t),
        rotation = lerpFloat(4f, 0f, t),
        alpha = 1f
    )
    2 -> WalletCardPose( // 右外 -> 右邻
        x = lerpDp(rightOuterOffset, rightInnerOffset, t),
        yExtra = lerpDp(2.dp, 0.dp, t),
        scale = lerpFloat(0.80f, 0.88f, t),
        rotation = lerpFloat(7f, 4f, t),
        alpha = 1f
    )
    else -> WalletCardPose( // 左邻 -> 从中心背后穿到右外
        x = lerpDp(-leftOffset, rightOuterOffset, t),
        yExtra = lerpDp(0.dp, 2.dp, t),
        scale = lerpFloat(0.88f, 0.80f, t),
        rotation = lerpFloat(-4f, 7f, t),
        alpha = 1f
    )
}

private fun fourCardZ(role: Int, t: Float): Float = when (role) {
    0 -> lerpFloat(6f, 4f, t)
    1 -> lerpFloat(4f, 6f, t) + 0.15f
    2 -> lerpFloat(2f, 4f, t)
    else -> lerpFloat(1f, 2f, t)
}

private fun badgeVisibility(focus: Float): Float {
    val raw = ((focus - 0.3f) / 0.7f).coerceIn(0f, 1f)
    return raw * raw * (3f - 2f * raw)
}

/** 堆叠卡投影参数：卡片相对卡位中心的位移、缩放、旋转与渐隐透明度。 */
private data class WalletShadowSpec(
    val x: Dp,
    val yExtra: Dp,
    val scale: Float,
    val rotation: Float,
    val alpha: Float
)

/**
 * 整组卡片的统一底部投影：固定画布上按同一组位姿一次性绘制所有卡片投影，
 * 画布节点本身不增删、不做逐帧 transform，避免吸附落位时阴影图层重建/重采样造成跳动。
 */
@Composable
private fun WalletDeckShadows(
    specs: List<WalletShadowSpec>,
    maxWidth: Dp,
    cardWidth: Dp,
    cardHeight: Dp,
    deckHeight: Dp,
    modifier: Modifier = Modifier
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val density = LocalDensity.current
    val pad = 32.dp
    val farBlurPx = with(density) { 14.dp.toPx() }
    val nearBlurPx = with(density) { 5.dp.toPx() }
    Box(modifier = modifier.requiredSize(maxWidth + pad * 2, deckHeight + pad * 2)) {
        Canvas(
            modifier = Modifier.matchParentSize().graphicsLayer {
                renderEffect = BlurEffect(farBlurPx, farBlurPx, TileMode.Decal)
            }
        ) {
            drawDeckShadowPass(
                specs = specs,
                pad = pad,
                maxWidth = maxWidth,
                cardWidth = cardWidth,
                cardHeight = cardHeight,
                inset = 10.dp,
                offsetY = 14.dp,
                corner = 22.dp,
                alpha = 0.26f
            )
        }
        Canvas(
            modifier = Modifier.matchParentSize().graphicsLayer {
                renderEffect = BlurEffect(nearBlurPx, nearBlurPx, TileMode.Decal)
            }
        ) {
            drawDeckShadowPass(
                specs = specs,
                pad = pad,
                maxWidth = maxWidth,
                cardWidth = cardWidth,
                cardHeight = cardHeight,
                inset = 4.dp,
                offsetY = 4.dp,
                corner = 22.dp,
                alpha = 0.15f
            )
        }
    }
}

private fun DrawScope.drawDeckShadowPass(
    specs: List<WalletShadowSpec>,
    pad: Dp,
    maxWidth: Dp,
    cardWidth: Dp,
    cardHeight: Dp,
    inset: Dp,
    offsetY: Dp,
    corner: Dp,
    alpha: Float
) {
    val centerX = (pad + maxWidth / 2).toPx()
    val centerY = (pad + 6.dp + cardHeight / 2).toPx()
    val cw = cardWidth.toPx()
    val ch = cardHeight.toPx()
    val insetPx = inset.toPx()
    val offPx = offsetY.toPx()
    val radiusPx = (corner - inset).toPx().coerceAtLeast(0f)
    val w = (cw - insetPx * 2).coerceAtLeast(0f)
    val h = (ch - insetPx * 2).coerceAtLeast(0f)
    val tint = Color(0xFF0B1620)
    specs.forEach { spec ->
        if (spec.alpha <= 0.001f) return@forEach
        val sx = centerX + spec.x.toPx()
        val sy = centerY + spec.yExtra.toPx()
        withTransform({
            translate(left = sx, top = sy)
            rotate(degrees = spec.rotation, pivot = Offset.Zero)
            scale(scaleX = spec.scale, scaleY = spec.scale, pivot = Offset.Zero)
        }) {
            drawRoundRect(
                color = tint.copy(alpha = (alpha * spec.alpha).coerceIn(0f, 1f)),
                topLeft = Offset(-cw / 2f + insetPx, -ch / 2f + insetPx + offPx),
                size = Size(w, h),
                cornerRadius = CornerRadius(radiusPx, radiusPx)
            )
        }
    }
}

/**
 * 账户卡组轮播（组内切换，支持循环）：
 * - 2 张：无限循环，前卡 + 左后卡露出左上角，整体水平居中对齐；
 * - 3 张：中心 + 左右各 1 张邻卡（沿用 3 卡比例）；
 * - 4 张：1+2 布局，左右外缘对齐内容边距，左邻卡从中心背后穿到右外卡；
 * - 5 张及以上：中心 + 两侧各两层，最多同屏 5 张；
 * - 1 张不响应滑动；
 * - 左右拖拽切换，松手弹簧吸附；拖动中可接管回弹，中心卡轻抬并加深阴影，吸附后轻震反馈。
 */
@Composable
fun WalletAppleCardPager(
    wallets: List<Wallet>,
    selectedId: Long?,
    onPageChanged: (Wallet) -> Unit,
    onCardClick: (Wallet) -> Unit,
    modifier: Modifier = Modifier,
    selectedBadgeText: String? = null
) {
    if (wallets.isEmpty()) return
    val initialIndex = remember {
        wallets.indexOfFirst { it.id == selectedId }.takeIf { it >= 0 } ?: 0
    }
    val positionState = remember(wallets.size) { mutableFloatStateOf(initialIndex.toFloat()) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val realFocusIndex = Math.floorMod(positionState.floatValue.roundToInt(), wallets.size)

    // 首次挂载不回调：选择器只是打开、还没滑/点，不能把当前居中卡当成用户选择
    // （否则打开账户选择器又点关闭，也会重置表单里的币种/汇率/到账金额）。
    var reportedFocusIndex by remember(wallets.size) { mutableIntStateOf(realFocusIndex) }
    LaunchedEffect(realFocusIndex, wallets.size) {
        if (realFocusIndex != reportedFocusIndex) {
            reportedFocusIndex = realFocusIndex
            wallets.getOrNull(realFocusIndex)?.let(onPageChanged)
        }
    }

    val settleTo: (Int, Boolean) -> Unit = { index, fast ->
        settleJob?.cancel()
        settleJob = scope.launch {
            val distance = abs(index - positionState.floatValue)
            val spec = when {
                distance > 1.2f -> spring<Float>(dampingRatio = 1f, stiffness = 260f)
                fast -> spring<Float>(dampingRatio = 1f, stiffness = 520f)
                wallets.size <= 2 -> spring<Float>(dampingRatio = 1f, stiffness = 380f)
                else -> spring<Float>(dampingRatio = 1f, stiffness = 320f)
            }
            animate(
                initialValue = positionState.floatValue,
                targetValue = index.toFloat(),
                animationSpec = spec
            ) { value, _ -> positionState.floatValue = value }
        }
    }

    // 外部主卡（默认账户）变化时，把新默认账户滚到中间；普通左右滑动不触发
    var lastSelectedId by remember(wallets.size) { mutableStateOf(selectedId) }
    var isDragging by remember { mutableStateOf(false) }
    LaunchedEffect(selectedId) {
        // 手指还在拖时 selectedId 会跟着焦点变化，此时不要再起吸附动画抢 positionState，
        // 交给 onDragEnd 统一按速度和距离吸附；否则滑动中途会被程序动画拽回去。
        if (!isDragging && selectedId != null && selectedId != lastSelectedId) {
            val target = wallets.indexOfFirst { it.id == selectedId }
            val centeredId = wallets.getOrNull(
                Math.floorMod(positionState.floatValue.roundToInt(), wallets.size)
            )?.id
            // 滑动吸附过程中 onPageChanged 会把 selectedId 同步到正在经过的卡，
            // 这时它本来就已经是当前焦点，不能再起一次 settleTo 把原来的目标动画打断。
            if (target >= 0 && selectedId != centeredId) {
                settleTo(
                    nearestEquivalentIndex(target, positionState.floatValue, wallets.size),
                    false
                )
            }
        }
        lastSelectedId = selectedId
    }

    val density = LocalDensity.current
    val dragLift by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 520f),
        label = "wallet_drag_lift"
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // 比例对齐设计稿：卡片宽约屏宽 74%（上限 300dp），避免宽屏上卡片偏小、两侧留白过大
        val cardWidth = (maxWidth * 0.74f).coerceIn(200.dp, 300.dp)
        val cardHeight = cardWidth / 1.586f
        val sideOffset = (cardWidth * 0.14f).coerceIn(28.dp, 42.dp)
        // 4 张 / 5 张及以上：按旋转后的外接宽度计算位移，最左/最右边缘对齐上方总览卡的 12dp 内容边距
        val contentMargin = 12.dp
        val fourSideHalfW = rotatedHalfWidth(cardWidth, cardHeight, 0.88f, 4f)
        val fourOuterHalfW = rotatedHalfWidth(cardWidth, cardHeight, 0.80f, 7f)
        val outerOffset = (maxWidth / 2 - contentMargin - fourOuterHalfW).coerceAtLeast(0.dp)
        // 5 张及以上：内层邻卡略内收，保证外卡对齐 12dp 边距后仍露出约 12dp 细边
        val fiveSideOffset = (maxWidth / 2 - contentMargin - 12.dp - fourSideHalfW).coerceAtLeast(0.dp)
        val fourLeftOffset = (maxWidth / 2 - contentMargin - fourSideHalfW).coerceAtLeast(0.dp)
        val fourRightOuterOffset = outerOffset
        val fourVisibleHalf = ((maxWidth - contentMargin * 2 - cardWidth) / 2).coerceAtLeast(0.dp) / 2
        val fourRightInnerOffset = (cardWidth / 2 + fourVisibleHalf - fourSideHalfW).coerceAtLeast(0.dp)
        // 2 张：前卡 + 左后卡（露出左上角，露出宽度与 4 张左邻一致），
        // 同时整体水平居中，使左右外缘留白相等，避免只有左侧背卡时构图偏左。
        val twoBackHalfW = fourSideHalfW
        val twoPeek = fourVisibleHalf * 2
        val twoFrontOffset = twoPeek / 2
        val twoBackOffset = twoBackHalfW - cardWidth / 2 - twoPeek / 2
        val twoFrontPose = WalletCardPose(
            x = twoFrontOffset, yExtra = 0.dp, scale = 1f, rotation = 0f, alpha = 1f
        )
        val twoBackPose = WalletCardPose(
            x = twoBackOffset, yExtra = 0.dp, scale = 0.88f, rotation = -4f, alpha = 1f
        )
        val stepPx = with(density) { (cardWidth * 0.55f).toPx() }
        val deckWidth = maxWidth
        val deckHeight = cardHeight + 40.dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(deckHeight)
                .pointerInput(wallets.size, stepPx) {
                    if (wallets.size <= 1) return@pointerInput
                    val tracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            settleJob?.cancel()
                            isDragging = true
                            tracker.resetTracking()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            positionState.floatValue -= dragAmount / stepPx
                        },
                        onDragEnd = {
                            isDragging = false
                            val from = positionState.floatValue.roundToInt()
                            val vx = tracker.calculateVelocity().x
                            val velocity = (-vx / stepPx).coerceIn(-2.2f, 2.2f)
                            val target = (positionState.floatValue + velocity * 0.18f).roundToInt()
                            if (target != from) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            settleTo(target, abs(velocity) > 0.65f)
                        },
                        onDragCancel = {
                            isDragging = false
                            settleTo(positionState.floatValue.roundToInt(), false)
                        }
                    )
                }
        ) {
            val position = positionState.floatValue
            val count = wallets.size
            if (count == 1) {
                val wallet = wallets.first()
                WalletAppleCard(
                    wallet = wallet,
                    large = true,
                    badge = selectedBadgeText?.takeIf { selectedId == wallet.id }
                        ?: if (wallet.isDefault) stringResource(R.string.wallet_main_card) else null,
                    onClick = { onCardClick(wallet) },
                    modifier = Modifier
                        .align(Alignment.TopCenter).offset(y = 6.dp).size(cardWidth, cardHeight)
                )
            } else if (count == 2) {
                // 2 张：无限循环 + 左后卡露出左上角；前卡右移半个露出宽度使整体视觉居中。
                val base = floor(position).toInt()
                val t = (position - base).coerceIn(0f, 1f)
                val frontIndex = Math.floorMod(base, count)
                val shadowSpecs = ArrayList<WalletShadowSpec>(count)
                wallets.forEachIndexed { wi, wallet ->
                    val isLeavingFront = wi == frontIndex
                    val pose = if (isLeavingFront) {
                        lerpWalletPose(twoFrontPose, twoBackPose, t)
                    } else {
                        lerpWalletPose(twoBackPose, twoFrontPose, t)
                    }
                    val z = if (isLeavingFront) lerpFloat(6f, 4f, t) else lerpFloat(4f, 6f, t) + 0.15f
                    val focus = if (isLeavingFront) 1f - t else t
                    val badgeVis = badgeVisibility(focus)
                    val lift = dragLift * focus
                    val poseXPx = with(density) { pose.x.toPx() }
                    val poseYPx = with(density) { pose.yExtra.toPx() }
                    val isCenter = (isLeavingFront && t < 0.04f) || (!isLeavingFront && t > 0.96f)
                    val target = nearestEquivalentIndex(wi, positionState.floatValue, count)
                    shadowSpecs += WalletShadowSpec(pose.x, pose.yExtra, pose.scale, pose.rotation, pose.alpha)
                    key(wi) {
                        val badgeText = when {
                            !isCenter && badgeVis <= 0.001f -> null
                            selectedBadgeText != null && selectedId == wallet.id -> selectedBadgeText
                            wallet.isDefault -> stringResource(R.string.wallet_main_card_position, wi + 1, count)
                            else -> stringResource(R.string.wallet_card_position, wi + 1, count)
                        }
                        val liftScale = 1f
                        WalletAppleCard(
                            wallet = wallet,
                            large = true,
                            drawShadow = Build.VERSION.SDK_INT < Build.VERSION_CODES.S,
                            badge = badgeText,
                            badgeAlpha = badgeVis,
                            badgeScale = 0.88f + 0.12f * badgeVis,
                            lift = lift,
                            onClick = {
                                if (isCenter) onCardClick(wallet) else settleTo(target, false)
                            },
                            modifier = Modifier
                                .align(Alignment.TopCenter).offset(y = 6.dp).size(cardWidth, cardHeight)
                                .graphicsLayer {
                                    scaleX = pose.scale * liftScale
                                    scaleY = pose.scale * liftScale
                                    rotationZ = pose.rotation
                                    translationX = poseXPx
                                    translationY = poseYPx
                                    alpha = pose.alpha
                                }
                                .zIndex(z)
                        )
                    }
                }
                WalletDeckShadows(
                    specs = shadowSpecs,
                    maxWidth = deckWidth,
                    cardWidth = cardWidth,
                    cardHeight = cardHeight,
                    deckHeight = deckHeight,
                    modifier = Modifier.align(Alignment.TopCenter).zIndex(-1f)
                )
            } else if (count == 4) {
                val base = floor(position).toInt()
                val t = (position - base).coerceIn(0f, 1f)
                val shadowSpecs = ArrayList<WalletShadowSpec>(count)
                wallets.forEachIndexed { wi, wallet ->
                    val role = Math.floorMod(wi - base, count)
                    val pose = fourCardPose(
                        role = role,
                        t = t,
                        leftOffset = fourLeftOffset,
                        rightInnerOffset = fourRightInnerOffset,
                        rightOuterOffset = fourRightOuterOffset
                    )
                    val focus = when (role) {
                        0 -> 1f - t
                        1 -> t
                        else -> 0f
                    }
                    val badgeVis = badgeVisibility(focus)
                    val lift = dragLift * focus
                    val poseXPx = with(density) { pose.x.toPx() }
                    val poseYPx = with(density) { pose.yExtra.toPx() }
                    val isCenter = (role == 0 && t < 0.04f) || (role == 1 && t > 0.96f)
                    var target = wi
                    while (target - positionState.floatValue > count / 2f) target -= count
                    while (positionState.floatValue - target > count / 2f) target += count
                    shadowSpecs += WalletShadowSpec(pose.x, pose.yExtra, pose.scale, pose.rotation, pose.alpha)
                    key(wi) {
                        val positionIndex = wi + 1
                        val badgeText = when {
                            !isCenter && badgeVis <= 0.001f -> null
                            selectedBadgeText != null && selectedId == wallet.id -> selectedBadgeText
                            wallet.isDefault -> stringResource(R.string.wallet_main_card_position, positionIndex, count)
                            else -> stringResource(R.string.wallet_card_position, positionIndex, count)
                        }
                        val liftScale = 1f
                        WalletAppleCard(
                            wallet = wallet,
                            large = true,
                            drawShadow = Build.VERSION.SDK_INT < Build.VERSION_CODES.S,
                            badge = badgeText,
                            badgeAlpha = badgeVis,
                            badgeScale = 0.88f + 0.12f * badgeVis,
                            lift = lift,
                            onClick = {
                                if (isCenter) onCardClick(wallet) else settleTo(target, false)
                            },
                            modifier = Modifier
                                .align(Alignment.TopCenter).offset(y = 6.dp).size(cardWidth, cardHeight)
                                .graphicsLayer {
                                    scaleX = pose.scale * liftScale
                                    scaleY = pose.scale * liftScale
                                    rotationZ = pose.rotation
                                    translationX = poseXPx
                                    translationY = poseYPx
                                    alpha = pose.alpha
                                }
                                .zIndex(fourCardZ(role, t))
                        )
                    }
                }
                WalletDeckShadows(
                    specs = shadowSpecs,
                    maxWidth = deckWidth,
                    cardWidth = cardWidth,
                    cardHeight = cardHeight,
                    deckHeight = deckHeight,
                    modifier = Modifier.align(Alignment.TopCenter).zIndex(-1f)
                )
            } else {
                val shadowSpecs = ArrayList<WalletShadowSpec>(wallets.size)
                val renderCards: List<WalletRenderCard> = when (count) {
                    3 -> {
                        // 3 张：固定三卡循环（中心 + 左右各 1），与当前 3 卡视觉一致
                        val baseSlot = floor(position).toInt()
                        ((baseSlot - 1)..(baseSlot + 2)).mapNotNull { slot ->
                            val d = slot - position
                            if (abs(d) > 1.55f) null
                            else WalletRenderCard(Math.floorMod(slot, count), slot, d)
                        }
                    }
                    else -> {
                        // 5 张及以上：始终保留全部钱包的卡片/阴影节点，每个钱包取离当前位置最近的循环槽位；
                        // 跨整数页时节点集合与顺序不变，避免阴影在吸附落位瞬间跳变。
                        wallets.indices.map { wi ->
                            val slot = nearestEquivalentIndex(wi, position, count)
                            WalletRenderCard(wi, slot, slot - position)
                        }
                    }
                }
                renderCards.forEach { card ->
                    val wallet = wallets[card.walletIndex]
                    val d = card.d
                    val pose = walletCardPose(
                        d = d,
                        sideOffset = if (count >= 5) fiveSideOffset else sideOffset,
                        outerOffset = outerOffset
                    )
                    val poseXPx = with(density) { pose.x.toPx() }
                    val poseYPx = with(density) { pose.yExtra.toPx() }
                    val z = 6f - abs(d) * 2f
                    val focus = (1f - abs(d)).coerceIn(0f, 1f)
                    val badgeVis = badgeVisibility(focus)
                    val lift = dragLift * focus
                    val isCenter = abs(d) < 0.04f
                    val badgeText = when {
                        !isCenter && badgeVis <= 0.001f -> null
                        selectedBadgeText != null && selectedId == wallet.id -> selectedBadgeText
                        wallet.isDefault -> stringResource(R.string.wallet_main_card_position, card.walletIndex + 1, count)
                        else -> stringResource(R.string.wallet_card_position, card.walletIndex + 1, count)
                    }
                    shadowSpecs += WalletShadowSpec(pose.x, pose.yExtra, pose.scale, pose.rotation, pose.alpha)
                    key(if (count == 3) card.slot else card.walletIndex) {
                        val liftScale = 1f
                        WalletAppleCard(
                            wallet = wallet,
                            large = true,
                            drawShadow = Build.VERSION.SDK_INT < Build.VERSION_CODES.S,
                            badge = badgeText,
                            badgeAlpha = badgeVis,
                            badgeScale = 0.88f + 0.12f * badgeVis,
                            lift = lift,
                            onClick = {
                                if (isCenter) onCardClick(wallet) else settleTo(card.slot, false)
                            },
                            modifier = Modifier
                                .align(Alignment.TopCenter).offset(y = 6.dp).size(cardWidth, cardHeight)
                                .graphicsLayer {
                                    scaleX = pose.scale * liftScale
                                    scaleY = pose.scale * liftScale
                                    rotationZ = pose.rotation
                                    translationX = poseXPx
                                    translationY = poseYPx
                                    alpha = pose.alpha
                                }
                                .zIndex(z)
                        )
                    }
                }
                WalletDeckShadows(
                    specs = shadowSpecs,
                    maxWidth = deckWidth,
                    cardWidth = cardWidth,
                    cardHeight = cardHeight,
                    deckHeight = deckHeight,
                    modifier = Modifier.align(Alignment.TopCenter).zIndex(-1f)
                )
            }
        }
    }
}
