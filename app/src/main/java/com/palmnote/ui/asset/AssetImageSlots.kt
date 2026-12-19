package com.palmnote.ui.asset

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.palmnote.app.R
import com.palmnote.ui.components.CropPurpose
import com.palmnote.ui.components.ImageCropDialog
import com.palmnote.ui.components.cameraCaptureFile
import com.palmnote.ui.components.cameraCaptureUri
import com.palmnote.ui.components.coverImagePath
import com.palmnote.ui.components.pressScale

private class AssetSlotLaunchers(
    val launchGallery: (Int) -> Unit,
    val launchCamera: (Int) -> Unit
)

@Composable
private fun rememberAssetSlotLaunchers(
    purpose: CropPurpose,
    onPicked: (String, Int) -> Unit
): AssetSlotLaunchers {
    val context = LocalContext.current
    var pendingCropUri by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    var pendingSlot by rememberSaveable { mutableIntStateOf(0) }
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        } else {
            pendingCameraPath?.let { runCatching { java.io.File(it).delete() } }
            pendingCameraPath = null
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingCameraPath
        pendingCameraPath = null
        if (success && path != null) {
            pendingCropUri = cameraCaptureUri(context, java.io.File(path))
        } else {
            path?.let { runCatching { java.io.File(it).delete() } }
        }
    }
    fun closeCrop() {
        pendingCropUri = null
        pendingCameraPath?.let { path -> runCatching { java.io.File(path).delete() } }
        pendingCameraPath = null
    }
    pendingCropUri?.let { uri ->
        ImageCropDialog(
            sourceUri = uri,
            purpose = purpose,
            onCancel = { closeCrop() },
            onDone = { path ->
                val slot = pendingSlot
                closeCrop()
                onPicked(path, slot)
            }
        )
    }
    return AssetSlotLaunchers(
        launchGallery = { slot ->
            pendingSlot = slot
            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        launchCamera = { slot ->
            pendingSlot = slot
            val file = cameraCaptureFile(context)
            pendingCameraPath = file.absolutePath
            cameraLauncher.launch(cameraCaptureUri(context, file))
        }
    )
}

/**
 * 首图（宽幅「大图区」）：浅暖底整块图位，右下角拍照胶囊，点图走相册。
 * 空态不用橙色虚线：浅底 + 细描边 + 主色圆形图标，安静但一眼看出可点。
 */
@Composable
internal fun AssetCoverHero(
    images: List<String>,
    onAddImage: (String) -> Unit,
    onRemoveImage: () -> Unit
) {
    val coverPath = images.coverImagePath()
    val launchers = rememberAssetSlotLaunchers(CropPurpose.ASSET) { path, _ -> onAddImage(path) }
    val shape = RoundedCornerShape(16.dp)
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        if (coverPath != null) {
            AsyncImage(
                model = coverPath,
                contentDescription = stringResource(R.string.asset_cover_change),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { launchers.launchGallery(0) }
            )
            CoverCircleButton(
                icon = Icons.Filled.Close,
                contentDescription = stringResource(R.string.search_clear),
                tint = Color.White,
                background = Color.Black.copy(alpha = 0.42f),
                buttonSize = 22.dp,
                iconSize = 13.dp,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                onClick = onRemoveImage
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { launchers.launchGallery(0) },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(primary.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.AddPhotoAlternate,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.asset_add_cover),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = stringResource(R.string.asset_cover_hint),
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        // 拍照胶囊钉在右下：空态/有图都在，动作位置固定
        val pillSource = remember { MutableInteractionSource() }
        val pillContent = if (coverPath != null) Color(0xFF33302C) else primary
        Surface(
            onClick = { launchers.launchCamera(0) },
            shape = CircleShape,
            color = if (coverPath != null) Color.White.copy(alpha = 0.92f)
            else MaterialTheme.colorScheme.surface,
            border = if (coverPath != null) null
            else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            interactionSource = pillSource,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .pressScale(pillSource, 0.94f)
                .height(28.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Outlined.PhotoCamera,
                    contentDescription = null,
                    tint = pillContent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(com.palmnote.R.string.crop_camera),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pillContent,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun AssetCoverSlot(
    images: List<String>,
    accentColor: Color,
    onAddImage: (String) -> Unit,
    onRemoveImage: () -> Unit
) {
    val coverPath = images.coverImagePath()
    val launchers = rememberAssetSlotLaunchers(CropPurpose.ASSET) { path, _ -> onAddImage(path) }
    if (coverPath != null) {
        FilledCoverContent(
            coverPath = coverPath,
            onGallery = { launchers.launchGallery(0) },
            onCamera = { launchers.launchCamera(0) },
            onRemove = onRemoveImage
        )
    } else {
        EmptyCoverContent(
            accentColor = accentColor,
            onGallery = { launchers.launchGallery(0) },
            onCamera = { launchers.launchCamera(0) }
        )
    }
}

@Composable
private fun FilledCoverContent(
    coverPath: String,
    onGallery: () -> Unit,
    onCamera: () -> Unit,
    onRemove: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Box(modifier = Modifier.size(96.dp)) {
        AsyncImage(
            model = coverPath,
            contentDescription = stringResource(R.string.asset_cover_change),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onGallery() }
        )
        CoverCircleButton(
            icon = Icons.Filled.Close,
            contentDescription = stringResource(R.string.search_clear),
            tint = Color.White,
            background = Color.Black.copy(alpha = 0.45f),
            buttonSize = 20.dp,
            iconSize = 12.dp,
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
            onClick = onRemove
        )
        CoverCircleButton(
            icon = Icons.Outlined.PhotoCamera,
            contentDescription = stringResource(com.palmnote.R.string.crop_camera),
            tint = Color.White,
            background = Color.Black.copy(alpha = 0.45f),
            buttonSize = 22.dp,
            iconSize = 12.dp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
            onClick = onCamera
        )
    }
}

@Composable
private fun EmptyCoverContent(
    accentColor: Color,
    onGallery: () -> Unit,
    onCamera: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Box(modifier = Modifier.size(96.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(accentColor.copy(alpha = 0.08f))
                .dashedRoundBorder(color = accentColor.copy(alpha = 0.55f), cornerRadius = 18.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onGallery() },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    Icons.Outlined.AddPhotoAlternate,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = stringResource(R.string.asset_add_cover),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    maxLines = 1
                )
                Text(
                    text = stringResource(R.string.asset_cover_ratio),
                    fontSize = 8.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        CoverCircleButton(
            icon = Icons.Outlined.PhotoCamera,
            contentDescription = stringResource(com.palmnote.R.string.crop_camera),
            tint = accentColor,
            background = accentColor.copy(alpha = 0.18f),
            buttonSize = 24.dp,
            iconSize = 12.dp,
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
            onClick = onCamera
        )
    }
}

@Composable
private fun CoverCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    background: Color,
    buttonSize: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(background)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

private fun Modifier.dashedRoundBorder(color: Color, cornerRadius: Dp): Modifier = drawBehind {
    val strokeWidth = 1.dp.toPx()
    val dash = floatArrayOf(6.dp.toPx(), 4.dp.toPx())
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = Stroke(width = strokeWidth, pathEffect = PathEffect.dashPathEffect(dash))
    )
}

@Composable
internal fun AssetExtraSlots(
    images: List<String>,
    onAddImage: (String, Int) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onReorderImages: (Int, Int) -> Unit
) {
    val extraPaths = remember(images) { images.drop(1).filter { it.isNotBlank() } }
    val launchers = rememberAssetSlotLaunchers(CropPurpose.ASSET_DETAIL) { path, slot -> onAddImage(path, slot) }
    ExtraSlotsRow(
        extraPaths = extraPaths,
        onGallery = launchers.launchGallery,
        onCamera = launchers.launchCamera,
        onRemoveImage = onRemoveImage,
        onReorderImages = onReorderImages
    )
}

@Composable
private fun ExtraSlotsRow(
    extraPaths: List<String>,
    onGallery: (Int) -> Unit,
    onCamera: (Int) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onReorderImages: (Int, Int) -> Unit
) {
    val density = LocalDensity.current
    val slotPx = remember(density) { with(density) { 42.dp.toPx() } }
    val spacingPx = remember(density) { with(density) { 6.dp.toPx() } }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ExtraSlotsHeader(count = extraPaths.size, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(6.dp))
        ExtraSlotsThumbs(
            extraPaths = extraPaths,
            draggedIndex = draggedIndex,
            onGallery = onGallery,
            onCamera = onCamera,
            onRemove = onRemoveImage,
            modifier = Modifier.extraSlotsDrag(
                extraPaths = extraPaths,
                slotPx = slotPx,
                spacingPx = spacingPx,
                draggedIndex = draggedIndex,
                onDragStart = {
                    draggedIndex = it
                    dragTotal = 0f
                },
                onDragDelta = { delta ->
                    val step = slotPx + spacingPx
                    dragTotal += delta
                    val target = (draggedIndex + (dragTotal / step).toInt())
                        .coerceIn(0, extraPaths.lastIndex.coerceAtLeast(0))
                    if (target != draggedIndex && draggedIndex in extraPaths.indices) {
                        onReorderImages(draggedIndex + 1, target + 1)
                        draggedIndex = target
                        dragTotal = 0f
                    }
                },
                onDragEnd = {
                    draggedIndex = -1
                    dragTotal = 0f
                }
            )
        )
    }
}

@Composable
private fun ExtraSlotsHeader(count: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.asset_more_images),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = stringResource(R.string.asset_more_images_count, count, 3),
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
        )
    }
}

@Composable
private fun ExtraSlotsThumbs(
    extraPaths: List<String>,
    draggedIndex: Int,
    onGallery: (Int) -> Unit,
    onCamera: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until 3) {
            ExtraSlotThumb(
                path = extraPaths.getOrNull(i),
                active = draggedIndex == i,
                onGallery = { onGallery(i + 1) },
                onCamera = { onCamera(i + 1) },
                onRemove = { onRemove(i + 1) }
            )
        }
    }
}

@Composable
private fun ExtraSlotThumb(
    path: String?,
    active: Boolean,
    onGallery: () -> Unit,
    onCamera: () -> Unit,
    onRemove: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(42.dp)
            .graphicsLayer {
                alpha = if (active) 0.55f else 1f
                scaleX = if (active) 1.06f else 1f
                scaleY = if (active) 1.06f else 1f
            }
    ) {
        if (path != null) {
            AsyncImage(
                model = path,
                contentDescription = stringResource(R.string.asset_extra_image),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { onGallery() }
            )
            CoverCircleButton(
                icon = Icons.Filled.Close,
                contentDescription = stringResource(R.string.search_clear),
                tint = Color.White,
                background = Color.Black.copy(alpha = 0.45f),
                buttonSize = 16.dp,
                iconSize = 9.dp,
                modifier = Modifier.align(Alignment.TopEnd).padding(2.dp),
                onClick = onRemove
            )
        } else {
            // 空槽点开选图菜单（相册 / 拍照），不再在标题行另放一颗「拍照」按钮
            var menuOpen by remember { mutableStateOf(false) }
            val source = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pressScale(source, 0.93f)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape)
                    .clickable(interactionSource = source, indication = null) { menuOpen = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(R.string.asset_extra_image),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    modifier = Modifier.size(17.dp)
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.wallpaper_from_gallery)) },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onGallery()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(com.palmnote.R.string.crop_camera)) },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onCamera()
                    }
                )
            }
        }
    }
}

/**
 * 身份主卡顶部的图片区（参考用户给的卡片版式）：
 * 左侧 1:1 正方形「添加首图」磁贴（与右侧图片矩阵整体同高），右侧上方是「更多图片 n/3」标题
 * + 「拍照」胶囊，下方 3 个等大方形图片槽（空槽虚线细边 + 主色加号，点开可选相册/拍照）。
 * 尺寸由卡片内宽推导（BoxWithConstraints），窄屏/宽屏都不会挤出边界或半截。
 */
@Composable
internal fun AssetImageMatrix(
    images: List<String>,
    onAddImage: (String, Int) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onReorderImages: (Int, Int) -> Unit,
    coverAccent: Color = MaterialTheme.colorScheme.primary
) {
    val coverPath = images.coverImagePath()
    val extraPaths = remember(images) { images.drop(1).filter { it.isNotBlank() } }
    val coverLaunchers = rememberAssetSlotLaunchers(CropPurpose.ASSET) { path, _ -> onAddImage(path, 0) }
    val extraLaunchers = rememberAssetSlotLaunchers(CropPurpose.ASSET_DETAIL) { path, slot -> onAddImage(path, slot) }
    // 拍照按空位依次填：先首图（1:1 裁），再第 1/2/3 张附图；4 张全满时「拍照」置灰不可点
    val nextCameraSlot: Int? = when {
        coverPath == null -> 0
        extraPaths.size < 3 -> extraPaths.size + 1
        else -> null
    }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gap = 10.dp
        val slotGap = 8.dp
        // 首图固定 1:1 正方形，且与右侧「标题行(28) + 间距(8) + 图片槽」整体等高：
        // 设方槽边长为 s，则首图边长 = s + 36，总宽 = (s + 36) + gap + 3s + 2*slotGap → 解出 s
        val slotSize = (maxWidth - 36.dp - gap - slotGap * 2) / 4
        val coverSize = slotSize + 36.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            AssetCoverTile(
                coverPath = coverPath,
                accent = coverAccent,
                onClick = { coverLaunchers.launchGallery(0) },
                onRemove = { onRemoveImage(0) },
                modifier = Modifier.size(coverSize)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExtraSlotsHeader(count = extraPaths.size, modifier = Modifier.weight(1f))
                    AssetCameraPill(
                        enabled = nextCameraSlot != null,
                        accent = coverAccent,
                        onClick = {
                            when (nextCameraSlot) {
                                null -> Unit
                                0 -> coverLaunchers.launchCamera(0)
                                else -> extraLaunchers.launchCamera(nextCameraSlot)
                            }
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                AssetExtraSlotsGrid(
                    extraPaths = extraPaths,
                    slotSize = slotSize,
                    spacing = slotGap,
                    accent = coverAccent,
                    onGallery = extraLaunchers.launchGallery,
                    onRemoveImage = onRemoveImage,
                    onReorderImages = onReorderImages
                )
            }
        }
    }
}

@Composable
private fun AssetCoverTile(
    coverPath: String?,
    accent: Color,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier = modifier) {
        if (coverPath != null) {
            AsyncImage(
                model = coverPath,
                contentDescription = stringResource(R.string.asset_cover_change),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onClick() }
            )
            CoverCircleButton(
                icon = Icons.Filled.Close,
                contentDescription = stringResource(R.string.search_clear),
                tint = Color.White,
                background = Color.Black.copy(alpha = 0.42f),
                buttonSize = 20.dp,
                iconSize = 12.dp,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
                onClick = onRemove
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(accent.copy(alpha = 0.06f))
                    .dashedRoundBorder(color = accent.copy(alpha = 0.62f), cornerRadius = 16.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onClick() },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // 图片图标 + 右上角分类色小加号徽标
                    Box(modifier = Modifier.padding(start = 6.dp, top = 4.dp)) {
                        Icon(
                            Icons.Outlined.AddPhotoAlternate,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(26.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 6.dp, y = (-4).dp)
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(9.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.asset_add_cover),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun AssetCameraPill(enabled: Boolean, accent: Color, onClick: () -> Unit) {
    val content = accent.copy(alpha = if (enabled) 1f else 0.38f)
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        interactionSource = source,
        modifier = Modifier
            .pressScale(source, 0.94f)
            .height(28.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                Icons.Outlined.PhotoCamera,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(com.palmnote.R.string.crop_camera),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AssetExtraSlotsGrid(
    extraPaths: List<String>,
    slotSize: Dp,
    spacing: Dp,
    accent: Color,
    onGallery: (Int) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onReorderImages: (Int, Int) -> Unit
) {
    val density = LocalDensity.current
    val slotPx = with(density) { slotSize.toPx() }
    val spacingPx = with(density) { spacing.toPx() }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .extraSlotsDrag(
                extraPaths = extraPaths,
                slotPx = slotPx,
                spacingPx = spacingPx,
                draggedIndex = draggedIndex,
                onDragStart = {
                    draggedIndex = it
                    dragTotal = 0f
                },
                onDragDelta = { delta ->
                    val step = slotPx + spacingPx
                    dragTotal += delta
                    val target = (draggedIndex + (dragTotal / step).toInt())
                        .coerceIn(0, extraPaths.lastIndex.coerceAtLeast(0))
                    if (target != draggedIndex && draggedIndex in extraPaths.indices) {
                        onReorderImages(draggedIndex + 1, target + 1)
                        draggedIndex = target
                        dragTotal = 0f
                    }
                },
                onDragEnd = {
                    draggedIndex = -1
                    dragTotal = 0f
                }
            ),
        horizontalArrangement = Arrangement.spacedBy(spacing)
    ) {
        for (i in 0 until 3) {
            AssetExtraSlotTile(
                path = extraPaths.getOrNull(i),
                active = draggedIndex == i,
                accent = accent,
                onGallery = { onGallery(i + 1) },
                onRemove = { onRemoveImage(i + 1) },
                modifier = Modifier.size(slotSize)
            )
        }
    }
}

@Composable
private fun AssetExtraSlotTile(
    path: String?,
    active: Boolean,
    accent: Color,
    onGallery: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier.graphicsLayer {
            alpha = if (active) 0.55f else 1f
            scaleX = if (active) 1.06f else 1f
            scaleY = if (active) 1.06f else 1f
        }
    ) {
        if (path != null) {
            AsyncImage(
                model = path,
                contentDescription = stringResource(R.string.asset_extra_image),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onGallery() }
            )
            CoverCircleButton(
                icon = Icons.Filled.Close,
                contentDescription = stringResource(R.string.search_clear),
                tint = Color.White,
                background = Color.Black.copy(alpha = 0.45f),
                buttonSize = 18.dp,
                iconSize = 10.dp,
                modifier = Modifier.align(Alignment.TopEnd).padding(3.dp),
                onClick = onRemove
            )
        } else {
            // 空槽点击直接进相册选图（拍照统一走卡片右上角的「拍照」胶囊，按空位依次拍满 4 张）
            val source = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pressScale(source, 0.93f)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f))
                    .dashedRoundBorder(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.32f),
                        cornerRadius = 12.dp
                    )
                    .clickable(interactionSource = source, indication = null) { onGallery() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(R.string.asset_extra_image),
                    tint = accent.copy(alpha = 0.9f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun Modifier.extraSlotsDrag(
    extraPaths: List<String>,
    slotPx: Float,
    spacingPx: Float,
    draggedIndex: Int,
    onDragStart: (Int) -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit
): Modifier {
    val currentDragged by rememberUpdatedState(draggedIndex)
    val currentSlotPx by rememberUpdatedState(slotPx)
    val currentSpacingPx by rememberUpdatedState(spacingPx)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    return pointerInput(extraPaths.size) {
        detectDragGesturesAfterLongPress(
            onDragStart = { offset ->
                if (extraPaths.size > 1) {
                    val idx = (offset.x / (currentSlotPx + currentSpacingPx)).toInt()
                    if (idx in extraPaths.indices) currentOnDragStart(idx)
                }
            },
            onDrag = { change, dragAmount ->
                if (currentDragged >= 0) {
                    change.consume()
                    currentOnDragDelta(dragAmount.x)
                }
            },
            onDragEnd = { currentOnDragEnd() },
            onDragCancel = { currentOnDragEnd() }
        )
    }
}


