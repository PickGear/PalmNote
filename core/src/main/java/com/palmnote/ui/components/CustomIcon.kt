package com.palmnote.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import java.io.File

/**
 * 自定义上传图标（账本 / 分类）：本地文件存在才算数，路径失效时自动回退内置矢量图标。
 */
fun hasCustomIconImage(path: String): Boolean = path.isNotBlank() && File(path).exists()

/** 直接画自定义图标图片（原色、不染色、铺满并裁圆角）。调用前先用 [hasCustomIconImage] 判断。 */
@Composable
fun CustomIconImage(
    path: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = null
) {
    AsyncImage(
        model = File(path),
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier
    )
}

/**
 * 实体图标统一渲染口径（账本 / 分类的列表、详情、徽标等）：
 * 1. [iconImage] 非空且文件存在 → 画用户上传的图片（等比裁满方形、裁圆角）；
 * 2. 否则回退内置矢量图标 [icon]，按 [tint] 染色。
 */
@Composable
fun EntityIcon(
    icon: ImageVector,
    iconImage: String,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = size * 0.18f,
    contentDescription: String? = null
) {
    if (hasCustomIconImage(iconImage)) {
        CustomIconImage(
            path = iconImage,
            contentDescription = contentDescription,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
        )
    } else {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier.size(size)
        )
    }
}
