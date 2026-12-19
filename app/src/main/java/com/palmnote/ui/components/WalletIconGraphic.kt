package com.palmnote.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.palmnote.data.db.entity.Wallet
import com.palmnote.ui.theme.AppIcon
import java.io.File

/** 图标颜色独立于卡片背景色；旧数据未写入 iconColor 时回退到卡片色。 */
fun Wallet.resolvedIconColorHex(): String = iconColor.ifBlank { color }

/** 账户自定义图标（本地文件）存在时返回 true。 */
fun Wallet.hasCustomIcon(): Boolean = iconImage.isNotBlank() && File(iconImage).exists()

/**
 * 统一账户图标渲染：
 * 1. 自定义上传图片（原色，不染色）
 * 2. 品牌 / 银行内置矢量图标（原色）
 * 3. 通用单色图标（按 [tint] 染色）
 */
@Composable
fun WalletIconGraphic(
    wallet: Wallet,
    size: Dp,
    modifier: Modifier = Modifier
) {
    WalletIconGraphic(
        icon = wallet.icon,
        name = wallet.name,
        iconImage = wallet.iconImage,
        tint = wallet.resolvedIconColorHex().toComposeColor(),
        size = size,
        modifier = modifier
    )
}

@Composable
fun WalletIconGraphic(
    icon: AppIcon,
    name: String,
    iconImage: String,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val customFile = iconImage.takeIf { it.isNotBlank() }?.let(::File)
    if (customFile != null && customFile.exists()) {
        AsyncImage(
            model = customFile,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.18f))
        )
        return
    }
    val brandRes = walletBrandIconResFor(icon, name)
    if (brandRes != null) {
        Image(
            painter = painterResource(brandRes),
            contentDescription = null,
            modifier = modifier.size(size)
        )
    } else {
        Icon(
            imageVector = icon.imageVector,
            contentDescription = null,
            tint = tint,
            modifier = modifier.size(size)
        )
    }
}
