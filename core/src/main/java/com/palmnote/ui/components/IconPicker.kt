package com.palmnote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palmnote.R
import com.palmnote.ui.theme.AppIcon

/**
 * 图标选择器 —— 分类胶囊 + 方形网格。
 *
 * 视觉口径与「我的账户 › 图标外观」里的选择器完全一致：
 * - 分类：高 32dp、圆角 10dp，选中态 primary 10% 底 + primary 文字，未选中透明底；
 * - 磁贴：5 列、1:1、间距 8dp、圆角 13dp，未选中 surfaceVariant 42%，选中 primary 10% + 1.5dp primary 描边；
 * - 选中：图标染 primary，右下角 14dp 对勾徽标（白勾 9dp，内边距 3dp）；
 * - 高度按整行计算，永远不露出被裁掉一半的图标行。
 *
 * @param visibleRows 可见整行数；超出部分网格内部滚动。
 * @param customImage 用户自定义上传的图标图片（本地文件路径）；非空且文件存在时显示在「全部」首格并作为选中态。
 * @param onPickCustomImage 传入后在「全部」页签首格显示「上传」磁贴，点击回调由调用方拉起相册选图。
 */
@Composable
fun IconPickerGrid(
    selectedIcon: AppIcon,
    onSelected: (AppIcon) -> Unit,
    modifier: Modifier = Modifier,
    visibleRows: Int = 2,
    customImage: String = "",
    onPickCustomImage: (() -> Unit)? = null
) {
    val allLabel = stringResource(R.string.icon_category_all)
    val studyLabel = stringResource(R.string.icon_category_study)
    val sportsLabel = stringResource(R.string.icon_category_sports)
    val lifeLabel = stringResource(R.string.icon_category_life)
    val workLabel = stringResource(R.string.icon_category_work)
    val healthLabel = stringResource(R.string.icon_category_health)
    val travelLabel = stringResource(R.string.icon_category_travel)
    val creativeLabel = stringResource(R.string.icon_category_creative)
    val financeLabel = stringResource(R.string.icon_category_finance)
    val goalsLabel = stringResource(R.string.icon_category_goals)
    val moodLabel = stringResource(R.string.icon_category_mood)
    val otherLabel = stringResource(R.string.icon_category_other)

    val categories = remember {
        val genericIcons = AppIcon.entries.filter { it.walletBrand == null }
        mapOf(
            allLabel to genericIcons,
            studyLabel to listOf(AppIcon.MenuBook, AppIcon.School, AppIcon.Edit, AppIcon.Psychology, AppIcon.Flag, AppIcon.Lightbulb, AppIcon.PushPin, AppIcon.Note, AppIcon.Star),
            sportsLabel to listOf(AppIcon.DirectionsRun, AppIcon.FitnessCenter, AppIcon.SelfImprovement, AppIcon.DirectionsBike, AppIcon.SportsSoccer, AppIcon.SportsBasketball, AppIcon.SportsEsports),
            lifeLabel to listOf(AppIcon.Home, AppIcon.Restaurant, AppIcon.Coffee, AppIcon.CleaningServices, AppIcon.ShoppingCart, AppIcon.Pets, AppIcon.ContentCut, AppIcon.ChildCare, AppIcon.Chair, AppIcon.Kitchen, AppIcon.Checkroom, AppIcon.Face, AppIcon.Cookie, AppIcon.LocalCafe),
            workLabel to listOf(AppIcon.Work, AppIcon.Payments, AppIcon.BusinessCenter, AppIcon.Build, AppIcon.Receipt, AppIcon.Devices, AppIcon.Code, AppIcon.PhoneAndroid),
            healthLabel to listOf(AppIcon.WaterDrop, AppIcon.Medication, AppIcon.WbSunny, AppIcon.SmokingRooms, AppIcon.Bedtime, AppIcon.Eco),
            travelLabel to listOf(AppIcon.Flight, AppIcon.DirectionsCar, AppIcon.BeachAccess, AppIcon.DirectionsCarFilled, AppIcon.LocalShipping),
            creativeLabel to listOf(AppIcon.Palette, AppIcon.MusicNote, AppIcon.Movie, AppIcon.Mic, AppIcon.CameraAlt, AppIcon.VideogameAsset, AppIcon.Brush, AppIcon.Headphones, AppIcon.Tv),
            financeLabel to listOf(AppIcon.Savings, AppIcon.TrendingUp, AppIcon.AccountBalance, AppIcon.CreditCard, AppIcon.Percent, AppIcon.HealthAndSafety),
            goalsLabel to listOf(AppIcon.CheckCircle, AppIcon.LocalFireDepartment, AppIcon.Repeat, AppIcon.CalendarMonth, AppIcon.Today, AppIcon.Assignment, AppIcon.EmojiEvents, AppIcon.Celebration),
            moodLabel to listOf(AppIcon.SentimentVerySatisfied, AppIcon.SentimentSatisfied, AppIcon.SentimentNeutral, AppIcon.SentimentDissatisfied, AppIcon.SentimentVeryDissatisfied, AppIcon.Mood, AppIcon.Favorite),
            otherLabel to listOf(AppIcon.Timer, AppIcon.Settings, AppIcon.MoreHoriz, AppIcon.Inventory2, AppIcon.PieChart, AppIcon.BarChart, AppIcon.ShowChart, AppIcon.Analytics, AppIcon.CardGiftcard, AppIcon.Redeem, AppIcon.VolunteerActivism, AppIcon.Groups, AppIcon.Group, AppIcon.Gavel, AppIcon.Shield, AppIcon.Casino, AppIcon.FamilyRestroom, AppIcon.HouseSiding, AppIcon.Workspaces, AppIcon.RecordVoiceOver, AppIcon.Air, AppIcon.AcUnit, AppIcon.Cloud, AppIcon.Handshake, AppIcon.SwapHoriz, AppIcon.LocalHospital, AppIcon.LocalBar, AppIcon.Star)
        )
    }
    var selectedCategory by remember { mutableStateOf(allLabel) }
    val icons = categories[selectedCategory] ?: AppIcon.entries.toList()
    val customActive = hasCustomIconImage(customImage)
    val showUploadTile = onPickCustomImage != null && selectedCategory == allLabel
    val uploadLabel = stringResource(R.string.icon_picker_upload)
    val uploadDesc = stringResource(R.string.icon_picker_upload_desc)

    Column(modifier = modifier) {
        // 分类：与账户图标弹层同样的 32dp 胶囊，分类多所以横向滚动
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.keys.forEach { category ->
                val active = selectedCategory == category
                Box(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                            else Color.Transparent
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { selectedCategory = category }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = category,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // 高度 = 整行磁贴数 × 行数 + 行间距，避免出现半行
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val spacing = 8.dp
            val columns = 5
            val tileSize = (maxWidth - spacing * (columns - 1)) / columns
            val rows = visibleRows.coerceAtLeast(1)
            val gridHeight = tileSize * rows + spacing * (rows - 1)

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalArrangement = Arrangement.spacedBy(spacing),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridHeight)
            ) {
                if (showUploadTile) {
                    item(key = "custom_icon_upload") {
                        IconUploadTile(
                            customImage = customImage,
                            active = customActive,
                            label = uploadLabel,
                            contentDescription = uploadDesc,
                            onClick = { onPickCustomImage?.invoke() }
                        )
                    }
                }
                items(icons.size, key = { icons[it] }) { index ->
                    val icon = icons[index]
                    val isSelected = !customActive && selectedIcon == icon
                    val shape = RoundedCornerShape(13.dp)
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(shape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = shape
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelected(icon) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon.imageVector,
                            contentDescription = icon.name,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else icon.tint,
                            modifier = Modifier.size(21.dp)
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(3.dp)
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 「全部」页签首格的上传磁贴：
 * - 未上传：浅底 + 细描边 + 主色「图片加号」与「上传」小字；
 * - 已上传：裁掉 3dp 内衬后显示自定义图片，选中描边 + 右下角对勾角标与内置图标磁贴同规格，点击可重新选图。
 */
@Composable
private fun IconUploadTile(
    customImage: String,
    active: Boolean,
    label: String,
    contentDescription: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(
                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
            )
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                shape = shape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (active) {
            CustomIconImage(
                path = customImage,
                contentDescription = contentDescription,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Outlined.AddPhotoAlternate,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = label,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
        if (active) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(9.dp)
                )
            }
        }
    }
}
