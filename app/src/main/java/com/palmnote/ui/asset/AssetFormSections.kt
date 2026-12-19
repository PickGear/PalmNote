package com.palmnote.ui.asset

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palmnote.ui.components.ModuleCard

/**
 * 物品表单的基础件：分区卡片、字段标签、胶囊选择器。
 *
 * 口径与「记一笔」一致：白色 ModuleCard（1dp outlineVariant 描边 + shapes.large），
 * 胶囊圆角 50 / 高 30dp / 12sp。表单内部不再放区块标题，靠卡片的顺序与字段标签区分。
 */

/** 表单分区卡片：默认内边距 14dp，卡片之间由外层 8dp 间距分开。 */
@Composable
internal fun FormSectionCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    ModuleCard(
        tint = MaterialTheme.colorScheme.surface,
        contentPadding = padding,
        modifier = modifier.fillMaxWidth(),
        content = content
    )
}

/** 字段上方的小标签：12sp Medium onSurfaceVariant，可带前置小图标（如价格/估值）。 */
@Composable
internal fun FormFieldLabel(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textStyle: TextStyle = MaterialTheme.typography.labelMedium
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = textStyle,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 胶囊选择器：圆角 50、高 30dp、水平内边距 11dp、12sp。
 * 选中态 = 主题色 13% 透明底 + 同色文字；未选中 = surfaceVariant 55% 底。
 */
@Composable
internal fun FormCapsule(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: Color = MaterialTheme.colorScheme.primary,
    leadingIcon: ImageVector? = null
) {
    val shape = RoundedCornerShape(50)
    val backgroundColor =
        if (selected) tone.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val textColor = if (selected) tone else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .height(30.dp)
            .clip(shape)
            .background(backgroundColor)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClick() }
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, null, tint = textColor, modifier = Modifier.size(12.dp))
        }
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
