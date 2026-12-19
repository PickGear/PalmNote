package com.palmnote.ui.bills

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.R
import com.palmnote.data.db.entity.AccountBook
import com.palmnote.data.db.entity.getDisplayDescription
import com.palmnote.data.db.entity.getDisplayName
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.components.AppBottomSheet
import com.palmnote.ui.components.AppDialog
import com.palmnote.ui.components.ColorPalettePicker
import com.palmnote.ui.components.COMPACT_DRAG_HANDLE_PADDING
import com.palmnote.ui.components.CompactTopAppBar
import com.palmnote.ui.components.CropPurpose
import com.palmnote.ui.components.CustomIconImage
import com.palmnote.ui.components.EmptyState
import com.palmnote.ui.components.FormFieldLabel
import com.palmnote.ui.components.FormInputField
import com.palmnote.ui.components.FormSaveButton
import com.palmnote.ui.components.hasCustomIconImage
import com.palmnote.ui.components.IdentityPreviewCard
import com.palmnote.ui.components.IconPickerGrid
import com.palmnote.ui.components.ImageCropDialog
import com.palmnote.ui.components.ModuleCard
import com.palmnote.ui.components.PreviewChip
import com.palmnote.ui.components.SectionHeader
import com.palmnote.ui.theme.AccentOrange
import com.palmnote.ui.theme.AppIcon
import com.palmnote.ui.theme.DopamineSky
import com.palmnote.ui.theme.ErrorLight
import com.palmnote.ui.theme.InfoBlue
import com.palmnote.ui.theme.LocalIsDarkTheme
import com.palmnote.ui.theme.StatusActive
import com.palmnote.ui.theme.TypeScale
import com.palmnote.ui.components.toComposeColor
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountBookManageScreen(
    onNavigateBack: () -> Unit,
    viewModel: BillViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showEditSheet by remember { mutableStateOf(false) }
    var editingBook by remember { mutableStateOf<AccountBook?>(null) }
    var detailBook by remember { mutableStateOf<AccountBook?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var bookToDelete by remember { mutableStateOf<AccountBook?>(null) }

    val books = state.allAccountBooks
    val defaultBook = books.firstOrNull { it.isDefault }

    Scaffold(
        topBar = {
            CompactTopAppBar(
                title = stringResource(R.string.account_book_manage_title),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                BookOverviewCard(
                    count = books.size,
                    hiddenCount = books.count { it.isHidden },
                    defaultName = defaultBook?.getDisplayName(context),
                    onCreate = { editingBook = null; showEditSheet = true }
                )
            }

            item {
                SectionHeader(
                    title = stringResource(R.string.account_book_my_books),
                    icon = Icons.Outlined.Book,
                    color = AccentOrange
                )
            }

            if (books.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.AccountBalance,
                        title = stringResource(R.string.account_book_empty),
                        subtitle = stringResource(R.string.account_book_empty_hint),
                        actionText = stringResource(R.string.account_book_new),
                        onActionClick = { editingBook = null; showEditSheet = true }
                    )
                }
            } else {
                item {
                    // 一行账本一个分隔：卡里只装可点的行，扫读节奏与分类管理一致
                    ModuleCard(
                        tint = MaterialTheme.colorScheme.surface,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        books.forEachIndexed { index, book ->
                            BookRow(book = book, onClick = { detailBook = book })
                            if (index != books.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 64.dp, end = 12.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    detailBook?.let { book ->
        BookDetailSheet(
            book = book,
            onEdit = { editingBook = book; showEditSheet = true; detailBook = null },
            onToggleHidden = {
                if (book.isHidden) viewModel.unhideAccountBook(book.id)
                else viewModel.hideAccountBook(book.id)
                detailBook = null
            },
            onSetDefault = { viewModel.setDefaultBook(book.id); detailBook = null },
            // 示例账本禁删（仓库层同样兜底）：入口直接不出现，避免「点了没反应」
            onDelete = if (book.isDemo || book.isAllBooks) {
                null
            } else {
                {
                    bookToDelete = book
                    showDeleteDialog = true
                    detailBook = null
                }
            },
            onDismiss = { detailBook = null }
        )
    }

    if (showEditSheet) {
        BookEditSheet(
            book = editingBook,
            onSave = { name, icon, color, desc, bookType, iconImage ->
                editingBook?.let { book ->
                    val oldIconImage = book.iconImage
                    viewModel.updateAccountBook(
                        book.copy(
                            name = name, icon = icon, color = color,
                            description = desc, bookType = bookType, iconImage = iconImage
                        )
                    )
                    // 新图已落盘并入库，旧图不再被引用，删掉避免占空间
                    if (oldIconImage.isNotBlank() && oldIconImage != iconImage) {
                        runCatching { File(oldIconImage).delete() }
                    }
                } ?: viewModel.addAccountBook(name, icon, color, desc, bookType, iconImage)
                showEditSheet = false
            },
            onDismiss = { showEditSheet = false }
        )
    }

    if (showDeleteDialog) {
        bookToDelete?.let { book ->
            AppDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text(stringResource(R.string.account_book_delete_title), fontWeight = FontWeight.Bold) },
                text = { Text(stringResource(R.string.account_book_delete_confirm, book.getDisplayName(context))) },
                confirmButton = {
                    TextButton(onClick = { viewModel.deleteAccountBookWithData(book.id); showDeleteDialog = false }) {
                        Text(stringResource(R.string.delete), color = ErrorLight, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    }
}

/**
 * 顶部总览：默认账本是这一页最该一眼看到的信息，字号压到最大；
 * 底色用「纸感」暖渐变（与我的账户总览同一套 token），
 * 避免管理页全是白卡时完全没有视觉锚点。
 */
@Composable
private fun BookOverviewCard(
    count: Int,
    hiddenCount: Int,
    defaultName: String?,
    onCreate: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(20.dp)
    val gradientColors = if (isDark) {
        listOf(Color(0xFF3B3229), Color(0xFF2D2520), Color(0xFF241E19))
    } else {
        listOf(Color(0xFFFFFEFA), Color(0xFFF9F2E6), Color(0xFFF3E8D7))
    }
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE9DFD0)
    val shadowTint = if (isDark) Color.Black else Color(0xFF8A6B4A)
    val labelColor = if (isDark) Color(0xFFF3ECE1).copy(alpha = 0.78f) else Color(0xFF5F5A53)
    val subColor = if (isDark) Color(0xFFF3ECE1).copy(alpha = 0.64f) else Color(0xFF6D675F)
    val valueColor = if (isDark) Color(0xFFFBF7F0) else Color(0xFF252421)
    val countPillBg = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFFEAE5DC)
    val countPillBorder = if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFFD9D2C6)
    val countPillText = if (isDark) Color(0xFFF6EFE5).copy(alpha = 0.92f) else Color(0xFF45413C)
    val addPillBg = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFFFDFBF6)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = shape,
                clip = false,
                ambientColor = shadowTint.copy(alpha = if (isDark) 0.24f else 0.08f),
                spotColor = shadowTint.copy(alpha = if (isDark) 0.36f else 0.14f)
            )
            .clip(shape)
            .background(Brush.linearGradient(gradientColors))
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.account_book_overview),
                fontSize = 12.5.sp,
                color = labelColor,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(countPillBg)
                    .border(1.dp, countPillBorder, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Text(
                    text = stringResource(R.string.account_book_total_count, count),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = countPillText,
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.account_book_default_label),
                    fontSize = 11.sp,
                    color = subColor,
                    maxLines = 1
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = defaultName ?: "—",
                    fontSize = 21.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hiddenCount > 0) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.account_book_hidden_count, hiddenCount),
                        fontSize = 11.sp,
                        color = subColor,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Surface(
                onClick = onCreate,
                shape = CircleShape,
                color = addPillBg,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.height(34.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        tint = AccentOrange,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.account_book_new),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentOrange,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun BookRow(book: AccountBook, onClick: () -> Unit) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccountBookBadge(
            icon = book.icon,
            colorHex = book.color,
            size = 40.dp,
            iconSize = 20.dp,
            iconImage = book.iconImage,
            modifier = Modifier.alpha(if (book.isHidden) 0.55f else 1f)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = book.getDisplayName(context),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (book.isHidden) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (book.isDefault) {
                    Spacer(Modifier.width(6.dp))
                    BookChip(text = stringResource(R.string.bill_default), color = AccentOrange)
                }
                if (book.isDemo) {
                    Spacer(Modifier.width(4.dp))
                    BookChip(text = stringResource(R.string.account_book_chip_demo), color = DopamineSky)
                }
                if (book.isHidden) {
                    Spacer(Modifier.width(4.dp))
                    BookChip(
                        text = stringResource(R.string.account_book_chip_hidden),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val desc = book.getDisplayDescription(context)
            if (desc.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = desc,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun BookChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun BookDetailSheet(
    book: AccountBook,
    onEdit: () -> Unit,
    onToggleHidden: () -> Unit,
    onSetDefault: () -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AppBottomSheet(onDismissRequest = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccountBookBadge(icon = book.icon, colorHex = book.color, size = 52.dp, iconSize = 26.dp, iconImage = book.iconImage)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.getDisplayName(context),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (book.isDefault) BookChip(stringResource(R.string.bill_default), AccentOrange)
                    if (book.isDemo) BookChip(stringResource(R.string.account_book_chip_demo), DopamineSky)
                    if (book.isHidden) {
                        BookChip(stringResource(R.string.account_book_chip_hidden), MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        ModuleCard(
            tint = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            BookInfoRow(
                label = stringResource(R.string.bill_type),
                value = bookTypeLabel(context, book)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            BookInfoRow(
                label = stringResource(R.string.account_book_desc),
                value = book.getDisplayDescription(context).ifBlank { "—" }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            BookInfoRow(
                label = stringResource(R.string.account_book_created_at),
                value = DateUtils.formatDisplayYearDate(context, book.createdAt)
            )
        }

        ModuleCard(
            tint = MaterialTheme.colorScheme.surface,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            var first = true
            if (!book.isDefault && !book.isAllBooks) {
                BookActionRow(
                    icon = Icons.Outlined.StarOutline,
                    label = stringResource(R.string.account_book_set_default),
                    color = StatusActive,
                    onClick = onSetDefault
                )
                first = false
            }
            if (!first) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 50.dp, end = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            }
            BookActionRow(
                icon = Icons.Outlined.Edit,
                label = stringResource(R.string.account_book_edit),
                color = InfoBlue,
                onClick = onEdit
            )
            if (!book.isAllBooks) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 50.dp, end = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                BookActionRow(
                    icon = if (book.isHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    label = stringResource(
                        if (book.isHidden) R.string.account_book_show else R.string.account_book_hide
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onToggleHidden
                )
            }
        }

        onDelete?.let { del ->
            ModuleCard(
                tint = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                BookActionRow(
                    icon = Icons.Outlined.DeleteOutline,
                    label = stringResource(R.string.account_book_delete_title),
                    color = ErrorLight,
                    onClick = del
                )
            }
        }

        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.close), fontWeight = FontWeight.SemiBold)
        }
    }
}

/** 账本类型的中文口径：模板名走本地化，CUSTOM / 全账本各有兜底，绝不把枚举名摆到界面上。 */
private fun bookTypeLabel(context: android.content.Context, book: AccountBook): String = when (book.bookType) {
    "ALL" -> context.getString(R.string.account_book_all_name)
    "CUSTOM" -> context.getString(R.string.account_book_custom)
    else -> AccountBook.BOOK_TEMPLATES
        .firstOrNull { it.type == book.bookType }
        ?.getDisplayName(context)
        ?: context.getString(R.string.account_book_custom)
}

@Composable
private fun BookInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

@Composable
private fun BookActionRow(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClick() }
            .padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(color.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BookEditSheet(
    book: AccountBook?,
    onSave: (name: String, icon: AppIcon, color: String, description: String, bookType: String, iconImage: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(book?.name ?: "") }
    var icon by remember { mutableStateOf(book?.icon ?: AppIcon.MenuBook) }
    var color by remember { mutableStateOf(book?.color ?: AccountBook.DEFAULT_COLOR) }
    var description by remember { mutableStateOf(book?.description ?: "") }
    var bookType by remember { mutableStateOf(book?.bookType ?: "CUSTOM") }
    // 用户上传的自定义图标（本地路径）；非空且文件存在时优先于内置图标显示
    var iconImage by remember { mutableStateOf(book?.iconImage?.takeIf { hasCustomIconImage(it) }.orEmpty()) }
    // 相册选图后先进 1:1 裁剪页，确认拿到落盘路径
    var pendingIconCropUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val customIconPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingIconCropUri = uri
    }
    pendingIconCropUri?.let { uri ->
        ImageCropDialog(
            sourceUri = uri,
            purpose = CropPurpose.BOOK_ICON,
            onCancel = { pendingIconCropUri = null },
            onDone = { path ->
                pendingIconCropUri = null
                val old = iconImage
                val persisted = book?.iconImage.orEmpty()
                iconImage = path
                // 只清理本次编辑里尚未保存的临时旧图；已保存的旧图等保存成功后再删
                if (old.isNotBlank() && old != path && old != persisted) runCatching { File(old).delete() }
            }
        )
    }
    // 换回内置图标：清掉自定义图（未保存的临时图立刻删，已入库的等保存成功后再删）
    fun clearCustomIconImage() {
        val old = iconImage
        if (old.isNotBlank() && old != book?.iconImage.orEmpty()) runCatching { File(old).delete() }
        iconImage = ""
    }
    var nameError by remember { mutableStateOf<String?>(null) }
    // 新建时先选模板；编辑既有账本直接进表单
    var showTemplatePicker by remember { mutableStateOf(book == null) }
    val nameRequiredError = stringResource(R.string.account_book_name_required)
    val accent = color.toComposeColor(Color.Gray)
    val typeLabel = when (bookType) {
        "ALL" -> context.getString(R.string.account_book_all_name)
        "CUSTOM" -> context.getString(R.string.account_book_custom)
        else -> AccountBook.BOOK_TEMPLATES
            .firstOrNull { it.type == bookType }
            ?.getDisplayName(context)
            ?: context.getString(R.string.account_book_custom)
    }

    AppBottomSheet(
        onDismissRequest = {
            // 取消保存时回收本次裁剪产生、尚未入库的临时图标，避免孤儿文件
            val current = iconImage
            if (current.isNotBlank() && current != book?.iconImage.orEmpty()) {
                runCatching { File(current).delete() }
            }
            onDismiss()
        },
        // 选模板这一步内容不多，让面板贴着内容收；进了表单再拉到近全高
        heightFraction = if (showTemplatePicker) null else 0.9f,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        Text(
            text = if (book != null) {
                stringResource(R.string.account_book_edit)
            } else {
                stringResource(R.string.account_book_new)
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        // 选模板态：内容自然高度，滚动交给外层 sheet（内层再套一层 verticalScroll
        // 会撞上「无限高约束」直接崩）；表单态：占满剩余高度、内部自己滚。
        val contentModifier = if (showTemplatePicker) {
            Modifier
        } else {
            Modifier.weight(1f).verticalScroll(rememberScrollState())
        }
        Column(
            modifier = contentModifier,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showTemplatePicker) {
                Text(
                    text = stringResource(R.string.account_book_select_type),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 2
                ) {
                    AccountBook.BOOK_TEMPLATES.forEach { template ->
                        BookTemplateTile(
                            icon = template.icon,
                            colorHex = template.color,
                            name = template.getDisplayName(context),
                            desc = template.getDisplayDescription(context),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                name = template.name
                                icon = template.icon
                                color = template.color
                                description = template.description
                                bookType = template.type
                                clearCustomIconImage()
                                showTemplatePicker = false
                            }
                        )
                    }
                }
                BookCustomRow(
                    name = stringResource(R.string.account_book_custom),
                    desc = stringResource(R.string.account_book_custom_hint),
                    onClick = { bookType = "CUSTOM"; showTemplatePicker = false }
                )
            } else {
                // 实时预览：改图标 / 颜色 / 名称 / 描述时当场可见，底色跟着账本强调色渐变
                IdentityPreviewCard(
                    accent = accent,
                    title = name.trim().ifBlank { stringResource(R.string.account_book_untitled) },
                    titlePlaceholder = name.isBlank(),
                    subtitle = description.trim().ifBlank { null },
                    badge = { badgeColor ->
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(badgeColor),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasCustomIconImage(iconImage)) {
                                CustomIconImage(
                                    path = iconImage,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = icon.imageVector,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                        }
                    },
                    trailing = { chipColor -> PreviewChip(text = typeLabel, color = chipColor) }
                )

                // 名称与描述并排一行，给下方的 4 行图标网格让出高度
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FormFieldLabel(stringResource(R.string.account_book_name))
                        FormInputField(
                            value = name,
                            onValueChange = { name = it; nameError = null },
                            placeholder = stringResource(R.string.account_book_name_placeholder),
                            error = nameError,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FormFieldLabel(stringResource(R.string.account_book_desc))
                        FormInputField(
                            value = description,
                            onValueChange = { description = it },
                            placeholder = stringResource(R.string.account_book_desc_hint)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.account_book_icon),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconPickerGrid(
                    selectedIcon = icon,
                    onSelected = {
                        icon = it
                        clearCustomIconImage()
                    },
                    // 与账户管理的图标选择同一规格（5 列方形磁贴），一次展示 4 整行
                    visibleRows = 4,
                    customImage = iconImage,
                    onPickCustomImage = {
                        customIconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )

                Text(
                    text = stringResource(R.string.account_book_color),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                ColorPalettePicker(selectedColor = color, onColorSelected = { color = it })

                if (book == null) {
                    TextButton(
                        onClick = { showTemplatePicker = true },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(stringResource(R.string.account_book_back_to_template), fontSize = TypeScale.bodyRead)
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        }

        if (!showTemplatePicker) {
            FormSaveButton(
                onClick = {
                    if (name.isBlank()) {
                        nameError = nameRequiredError
                        return@FormSaveButton
                    }
                    onSave(name.trim(), icon, color, description.trim(), bookType, iconImage)
                },
                enabled = name.isNotBlank(),
                text = stringResource(R.string.cat_save)
            )
        }
    }
}
/**
 * 「自定义账本」入口：模板是「选一个现成的」，这条是「从空白开始」，
 * 语义不同，所以做成通栏列表行而不是第 7 张同样大小的模板卡 —— 也顺手避免最后一行只剩半宽。
 */
@Composable
private fun BookCustomRow(name: String, desc: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccountBookBadge(icon = AppIcon.Edit, colorHex = AccountBook.DEFAULT_COLOR, size = 34.dp, iconSize = 18.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = desc,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BookTemplateTile(
    icon: AppIcon,
    colorHex: String,
    name: String,
    desc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            AccountBookBadge(icon = icon, colorHex = colorHex, size = 34.dp, iconSize = 18.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = desc,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 账本图标徽标：**全 App 唯一渲染口径** —— 圆角方块、账本色实底、白色图标。
 *
 * 列表卡片、详情弹层、新建时的模板选择、账单页的账本菜单统一走这里。此前四处各画一遍，
 * 详情弹窗那处漂成了「圆角方块 + 15% 透明底 + 图标自带色」，同一个账本点开前后长得不一样。
 *
 * @param size 方底边长
 * @param iconSize 图标边长（各调用点沿用各自的原有尺寸，免得顺带改版式）
 */
@Composable
fun AccountBookBadge(
    icon: AppIcon,
    colorHex: String,
    size: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    iconImage: String = ""
) {
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(colorHex.toComposeColor(Color.Gray)),
        contentAlignment = Alignment.Center
    ) {
        if (hasCustomIconImage(iconImage)) {
            CustomIconImage(
                path = iconImage,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(icon.imageVector, contentDescription = null, modifier = Modifier.size(iconSize), tint = Color.White)
        }
    }
}
