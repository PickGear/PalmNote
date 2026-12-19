package com.palmnote.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.hilt.navigation.compose.hiltViewModel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.palmnote.app.R
import com.palmnote.data.db.entity.CategoryConfig
import com.palmnote.ui.components.AppBottomSheet
import com.palmnote.ui.components.AppDialog
import com.palmnote.ui.components.COMPACT_DRAG_HANDLE_PADDING
import com.palmnote.ui.components.CapsuleSwitch
import com.palmnote.ui.components.ColorPalettePicker
import com.palmnote.ui.components.CompactTopAppBar
import com.palmnote.ui.components.CropPurpose
import com.palmnote.ui.components.CustomIconImage
import com.palmnote.ui.components.EmptyState
import com.palmnote.ui.components.hasCustomIconImage
import com.palmnote.ui.components.ImageCropDialog
import com.palmnote.ui.components.FormFieldLabel
import com.palmnote.ui.components.FormInputField
import com.palmnote.ui.components.FormSaveButton
import com.palmnote.ui.components.FormTonalButton
import com.palmnote.ui.components.IdentityPreviewCard
import com.palmnote.ui.components.IconPickerGrid
import com.palmnote.ui.components.ModuleCard
import com.palmnote.ui.components.PreviewChip
import com.palmnote.ui.components.SlidingSegmentedOption
import com.palmnote.ui.components.SlidingSegmentedToggle
import com.palmnote.ui.components.getCategoryName
import com.palmnote.ui.theme.AccentOrange
import com.palmnote.ui.theme.ErrorLight
import com.palmnote.ui.theme.InfoBlue
import com.palmnote.ui.theme.StatusActive
import com.palmnote.ui.components.toComposeColor
import java.io.File

private fun getPresetDisplayName(name: String, context: android.content.Context): String =
    if (com.palmnote.ui.asset.assetCategoryItems.any { it.name == name })
        getCategoryName(name, context)
    else name

private data class PendingPresetData(
    val key: String,
    val name: String,
    val colorHex: String,
    val enabled: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    onNavigateBack: () -> Unit = {},
    initialType: String = "ASSET",
    viewModel: CategoryViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(initialType) {
        val index = CategoryState().categoryTypes.indexOfFirst { it.key == initialType }
        if (index >= 0 && index != state.selectedTypeIndex) {
            viewModel.selectType(index)
        }
    }

    var editingPreset by remember { mutableStateOf<CategoryEntry?>(null) }
    var editingCustom by remember { mutableStateOf<CategoryConfig?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var categoryToDelete by remember { mutableStateOf<CategoryConfig?>(null) }
    var detailPreset by remember { mutableStateOf<CategoryEntry?>(null) }
    var detailCustom by remember { mutableStateOf<CategoryEntry?>(null) }
    var showDeleteWarning by remember { mutableStateOf(false) }
    var deleteWarningData by remember { mutableStateOf<Triple<String, Long?, Pair<Int, Int>>?>(null) }
    var showMatchPrompt by remember { mutableStateOf(false) }
    var matchPromptData by remember { mutableStateOf<Pair<String, Pair<Int, Int>>?>(null) }
    var pendingSaveCategory by remember { mutableStateOf<CategoryConfig?>(null) }
    var pendingPresetData by remember { mutableStateOf<PendingPresetData?>(null) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    // 详情弹层里「类型」一栏的展示名，跟着当前页签走
    val currentTypeLabel = stringResource(
        state.categoryTypes[state.selectedTypeIndex.coerceIn(0, state.categoryTypes.lastIndex)].labelResId
    )

    // VM 的一次性操作反馈（如改名撞名拦截）走 Snackbar 呈现
    LaunchedEffect(Unit) {
        viewModel.feedbackRes.collect { res ->
            if (res != null) {
                snackbarHostState.showSnackbar(context.getString(res))
                viewModel.consumeFeedback()
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CompactTopAppBar(
                title = stringResource(R.string.category_manage_title),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingCustom = null; showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = MaterialTheme.shapes.large
            ) {
                Icon(Icons.Filled.Add, stringResource(R.string.category_manage_add))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            SlidingSegmentedToggle(
                options = state.categoryTypes.map {
                    SlidingSegmentedOption(label = stringResource(it.labelResId))
                },
                selectedIndex = state.selectedTypeIndex,
                onSelect = { viewModel.selectType(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.presetEntries.isNotEmpty()) {
                    item(key = "preset_section") {
                        Column {
                            // 分类页不做折叠：分组标题只是标题，内容全部直出，避免“看起来还有一层”的入口
                            CategorySectionTitle(
                                text = stringResource(R.string.cat_preset_section),
                                color = InfoBlue,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            ModuleCard(
                                tint = MaterialTheme.colorScheme.surface,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                state.presetEntries.forEachIndexed { index, entry ->
                                    CategoryRow(
                                        icon = entry.icon,
                                        accent = entry.color,
                                        name = getPresetDisplayName(entry.name, context),
                                        enabled = entry.isEnabled,
                                        iconImage = entry.iconImage,
                                        onClick = { detailPreset = entry },
                                        onToggleEnabled = { viewModel.togglePresetEnabled(entry.key) }
                                    )
                                    if (index != state.presetEntries.lastIndex) {
                                        CategoryDivider()
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.customEntries.isNotEmpty()) {
                    item(key = "custom_section") {
                        Column {
                            CategorySectionTitle(
                                text = stringResource(R.string.cat_custom_section),
                                color = AccentOrange,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            ModuleCard(
                                tint = MaterialTheme.colorScheme.surface,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                state.customEntries.forEachIndexed { index, entry ->
                                    CategoryRow(
                                        icon = entry.icon,
                                        accent = entry.color,
                                        name = entry.name,
                                        enabled = entry.isEnabled,
                                        iconImage = entry.iconImage,
                                        onClick = { detailCustom = entry },
                                        onToggleEnabled = {
                                            entry.configId?.let { viewModel.toggleCategoryEnabled(it) }
                                        }
                                    )
                                    if (index != state.customEntries.lastIndex) {
                                        CategoryDivider()
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.presetEntries.isEmpty() && state.customEntries.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Outlined.Category,
                            title = stringResource(R.string.category_manage_empty_title),
                            subtitle = stringResource(R.string.category_manage_empty_hint),
                            actionText = stringResource(R.string.category_manage_add),
                            onActionClick = { editingCustom = null; showAddSheet = true }
                        )
                    }
                }
            }
        }
    }

    detailPreset?.let { entry ->
        PresetCategoryDetailSheet(
            entry = entry,
            typeLabel = currentTypeLabel,
            onEdit = { editingPreset = entry; detailPreset = null },
            onDismiss = { detailPreset = null }
        )
    }

    detailCustom?.let { entry ->
        CustomCategoryDetailSheet(
            entry = entry,
            typeLabel = currentTypeLabel,
            onEdit = {
                entry.configId?.let { id ->
                    val config = CategoryConfig(
                        id = id, type = state.currentType, name = entry.name,
                        icon = entry.configIcon ?: com.palmnote.ui.theme.AppIcon.Restaurant,
                        iconImage = entry.iconImage,
                        color = "#%02X%02X%02X".format(
                            (entry.color.red * 255).toInt(),
                            (entry.color.green * 255).toInt(),
                            (entry.color.blue * 255).toInt()
                        ),
                        isEnabled = entry.isEnabled
                    )
                    editingCustom = config; showAddSheet = true; detailCustom = null
                }
            },
            onDelete = {
                val catName = entry.name
                val catId = entry.configId
                scope.launch {
                    val (billCount, assetCount) = viewModel.getCategoryUsageCount(catName)
                    if (billCount > 0 || assetCount > 0) {
                        deleteWarningData = Triple(catName, catId, billCount to assetCount)
                        showDeleteWarning = true
                    } else {
                        categoryToDelete = CategoryConfig(id = catId ?: 0L, name = catName, type = state.currentType)
                        showDeleteDialog = true
                    }
                    detailCustom = null
                }
            },
            onDismiss = { detailCustom = null }
        )
    }

    editingPreset?.let { entry ->
        PresetCategoryEditSheet(
            entry = entry,
            onSave = { name, colorHex, enabled ->
                if (name != entry.name) {
                    scope.launch {
                        val (billCount, assetCount) = viewModel.getCategoryUsageCount(name)
                        if (billCount > 0 || assetCount > 0) {
                            pendingPresetData = PendingPresetData(entry.key, name, colorHex, enabled)
                            matchPromptData = name to (billCount to assetCount)
                            showMatchPrompt = true
                        } else {
                            viewModel.savePresetOverride(entry.key, name, colorHex, enabled)
                            editingPreset = null
                        }
                    }
                } else {
                    viewModel.savePresetOverride(entry.key, name, colorHex, enabled)
                    editingPreset = null
                }
            },
            onReset = {
                viewModel.resetPresetOverride(entry.key)
                editingPreset = null
            },
            onDismiss = { editingPreset = null }
        )
    }

    if (showAddSheet) {
        CategoryEditSheet(
            category = editingCustom,
            type = state.currentType,
            typeLabel = currentTypeLabel,
            checkNameConflict = { name ->
                // 只改图标/颜色时不该被「历史同名」拦住：名字没变就跳过预检
                val original = editingCustom?.name
                if (original != null && original == name) {
                    false
                } else {
                    viewModel.isCategoryNameTaken(state.currentType, name, editingCustom?.id ?: -1L)
                }
            },
            onSave = { category ->
                val oldIconImage = editingCustom?.iconImage.orEmpty()
                val deleteOldIcon = {
                    if (oldIconImage.isNotBlank() && oldIconImage != category.iconImage) {
                        runCatching { File(oldIconImage).delete() }
                    }
                }
                if (editingCustom != null) {
                    val nameChanged = editingCustom?.name != category.name
                    if (nameChanged) {
                        scope.launch {
                            val (billCount, assetCount) = viewModel.getCategoryUsageCount(category.name)
                            if (billCount > 0 || assetCount > 0) {
                                pendingSaveCategory = category
                                matchPromptData = category.name to (billCount to assetCount)
                                showMatchPrompt = true
                            } else {
                                viewModel.updateCategory(category)
                                deleteOldIcon()
                                showAddSheet = false
                            }
                        }
                    } else {
                        viewModel.updateCategory(category)
                        deleteOldIcon()
                        showAddSheet = false
                    }
                } else {
                    scope.launch {
                        val (billCount, assetCount) = viewModel.getCategoryUsageCount(category.name)
                        if (billCount > 0 || assetCount > 0) {
                            pendingSaveCategory = category
                            matchPromptData = category.name to (billCount to assetCount)
                            showMatchPrompt = true
                        } else {
                            viewModel.addCategory(category)
                            showAddSheet = false
                        }
                    }
                }
            },
            onDismiss = { showAddSheet = false }
        )
    }

    deleteWarningData?.let { (name, catId, counts) ->
        if (showDeleteWarning) {
            val (billCount, assetCount) = counts
            val countText = when (state.currentType) {
                "ASSET" -> pluralStringResource(R.plurals.category_count_items, assetCount, assetCount)
                "BILL_EXPENSE", "BILL_INCOME" -> pluralStringResource(
                    R.plurals.category_count_bills, billCount, billCount
                )
                else -> stringResource(R.string.category_count_both, billCount, assetCount)
            }
            AppDialog(
                onDismissRequest = { showDeleteWarning = false; deleteWarningData = null },
                title = { Text(stringResource(R.string.category_delete_title, name), fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.category_delete_related_hint, countText))
                        Text(stringResource(R.string.category_delete_all_desc), color = ErrorLight, style = MaterialTheme.typography.bodySmall)
                        Text(stringResource(R.string.category_keep_records_desc), color = AccentOrange, style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            if (catId != null) viewModel.deleteCategoryWithData(name, catId)
                            showDeleteWarning = false; deleteWarningData = null
                        }) { Text(stringResource(R.string.category_delete_all), color = ErrorLight) }
                        TextButton(onClick = {
                            viewModel.deleteCategory(catId ?: 0L)
                            showDeleteWarning = false; deleteWarningData = null
                        }) { Text(stringResource(R.string.category_keep_records), color = AccentOrange) }
                    }
                },
                dismissButton = { TextButton(onClick = { showDeleteWarning = false; deleteWarningData = null }) { Text(stringResource(R.string.cancel)) } }
            )
        }
    }

    matchPromptData?.let { (name, counts) ->
        if (showMatchPrompt) {
            val (billCount, assetCount) = counts
            val countText = when (state.currentType) {
                "ASSET" -> pluralStringResource(R.plurals.category_count_items, assetCount, assetCount)
                "BILL_EXPENSE", "BILL_INCOME" -> pluralStringResource(
                    R.plurals.category_count_bills, billCount, billCount
                )
                else -> stringResource(R.string.category_count_both, billCount, assetCount)
            }
            val isPreset = pendingPresetData != null
            val isEdit = !isPreset && editingCustom != null
            AppDialog(
                onDismissRequest = { showMatchPrompt = false; matchPromptData = null; pendingSaveCategory = null; pendingPresetData = null },
                title = { Text(
                    stringResource(
                        when {
                            isPreset -> R.string.category_match_title_preset
                            isEdit -> R.string.category_match_title_edit
                            else -> R.string.category_match_title_create
                        }, name
                    ), fontWeight = FontWeight.Bold
                ) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.category_match_hint, countText, stringResource(
                            when {
                                isPreset -> R.string.category_adj_preset
                                isEdit -> R.string.category_adj_edit
                                else -> R.string.category_adj_new
                            }
                        )))
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            if (isPreset) {
                                pendingPresetData?.let { viewModel.savePresetOverride(it.key, it.name, it.colorHex, it.enabled); editingPreset = null }
                            } else if (isEdit) {
                                // 命中「分类名被使用」弹窗后确认：与直存分支同样清理被替换的旧自定义图标
                                pendingSaveCategory?.let { payload ->
                                    val oldIconImage = editingCustom?.iconImage.orEmpty()
                                    viewModel.updateCategory(payload)
                                    if (oldIconImage.isNotBlank() && oldIconImage != payload.iconImage) {
                                        runCatching { File(oldIconImage).delete() }
                                    }
                                }
                            } else {
                                pendingSaveCategory?.let { viewModel.addCategory(it) }
                            }
                            showMatchPrompt = false; matchPromptData = null; pendingSaveCategory = null; pendingPresetData = null
                            showAddSheet = false
                        }) { Text(stringResource(R.string.category_confirm_action, stringResource(
                            when {
                                isPreset -> R.string.category_action_rename
                                isEdit -> R.string.category_action_edit
                                else -> R.string.category_action_create
                            }
                        )), color = AccentOrange) }
                    }
                },
                dismissButton = { TextButton(onClick = { showMatchPrompt = false; matchPromptData = null; pendingSaveCategory = null; pendingPresetData = null }) { Text(stringResource(R.string.cancel)) } }
            )
        }
    }

    val categoryToDeleteSnapshot = categoryToDelete
    if (showDeleteDialog && categoryToDeleteSnapshot != null) {
        AppDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.category_manage_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.category_manage_delete_confirm, categoryToDeleteSnapshot.name)) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteCategory(categoryToDeleteSnapshot.id); showDeleteDialog = false }) {
                    Text(stringResource(R.string.delete), color = ErrorLight, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun CategorySectionTitle(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CategoryDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 60.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun CategoryRow(
    icon: ImageVector,
    accent: Color,
    name: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onToggleEnabled: () -> Unit,
    iconImage: String = ""
) {
    // 启停切换时颜色渐变 180ms：开关有滑块动画，底色/图标跟着走才不突兀
    val iconTint by animateColorAsState(
        targetValue = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "categoryIconTint"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (enabled) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(180),
        label = "categoryBadgeBg"
    )
    val nameAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.5f,
        animationSpec = tween(180),
        label = "categoryNameAlpha"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            if (hasCustomIconImage(iconImage)) {
                CustomIconImage(
                    path = iconImage,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (enabled) 1f else 0.45f)
                )
            } else {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = iconTint
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = name,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = nameAlpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        CapsuleSwitch(
            checked = enabled,
            onCheckedChange = { onToggleEnabled() },
            checkedTrackColor = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun CategorySheetHeader(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    statusText: String,
    statusColor: Color,
    iconImage: String = ""
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            if (hasCustomIconImage(iconImage)) {
                CustomIconImage(path = iconImage, modifier = Modifier.fillMaxSize())
            } else {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.13f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = statusText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CategorySheetAction(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.10f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
    }
}

@Composable
private fun CategoryMetaCard(typeLabel: String, sourceLabel: String) {
    ModuleCard(
        tint = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        CategoryMetaRow(label = stringResource(R.string.bill_type), value = typeLabel)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        CategoryMetaRow(label = stringResource(R.string.category_source_label), value = sourceLabel)
    }
}

@Composable
private fun CategoryMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PresetCategoryDetailSheet(
    entry: CategoryEntry,
    typeLabel: String,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val displayName = getPresetDisplayName(entry.name, context)
    val statusColor = if (entry.isEnabled) StatusActive else MaterialTheme.colorScheme.onSurfaceVariant
    AppBottomSheet(onDismissRequest = onDismiss) {
        CategorySheetHeader(
            icon = entry.icon,
            accent = entry.color,
            title = displayName,
            subtitle = "",
            statusText = stringResource(if (entry.isEnabled) R.string.cat_enabled else R.string.cat_disabled),
            statusColor = statusColor,
            iconImage = entry.iconImage
        )
        CategoryMetaCard(
            typeLabel = typeLabel,
            sourceLabel = stringResource(R.string.cat_preset_section)
        )
        CategorySheetAction(
            icon = Icons.Outlined.Edit,
            label = stringResource(R.string.cat_edit),
            color = InfoBlue,
            onClick = onEdit
        )
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.cat_close), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CustomCategoryDetailSheet(
    entry: CategoryEntry,
    typeLabel: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val statusColor = if (entry.isEnabled) StatusActive else MaterialTheme.colorScheme.onSurfaceVariant
    AppBottomSheet(onDismissRequest = onDismiss) {
        CategorySheetHeader(
            icon = entry.icon,
            accent = entry.color,
            title = entry.name,
            subtitle = "",
            statusText = stringResource(if (entry.isEnabled) R.string.cat_enabled else R.string.cat_disabled),
            statusColor = statusColor,
            iconImage = entry.iconImage
        )
        CategoryMetaCard(
            typeLabel = typeLabel,
            sourceLabel = stringResource(R.string.cat_custom_section)
        )
        CategorySheetAction(
            icon = Icons.Outlined.Edit,
            label = stringResource(R.string.cat_edit),
            color = InfoBlue,
            onClick = onEdit
        )
        CategorySheetAction(
            icon = Icons.Outlined.DeleteOutline,
            label = stringResource(R.string.delete),
            color = ErrorLight,
            onClick = onDelete
        )
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.cat_close), fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PresetCategoryEditSheet(
    entry: CategoryEntry,
    onSave: (String, String, Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val localizedName = getPresetDisplayName(entry.name, context)
    val defaultHex = "#%02X%02X%02X".format(
        (entry.color.red * 255).toInt(),
        (entry.color.green * 255).toInt(),
        (entry.color.blue * 255).toInt()
    )
    var name by remember { mutableStateOf(localizedName) }
    var colorHex by remember { mutableStateOf(defaultHex) }
    var nameError by remember { mutableStateOf<String?>(null) }
    val nameRequiredError = stringResource(R.string.cat_name_required)
    val accent = colorHex.toComposeColor(entry.color)

    AppBottomSheet(
        onDismissRequest = onDismiss,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        Text(
            text = stringResource(R.string.cat_edit_preset_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.cat_edit_preset_desc, localizedName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 实时预览：改名称 / 颜色时当场可见
        IdentityPreviewCard(
            accent = accent,
            title = name.trim().ifBlank { stringResource(R.string.cat_untitled) },
            titlePlaceholder = name.isBlank(),
            badge = { badgeColor ->
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(badgeColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(entry.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
                }
            },
            trailing = { chipColor -> PreviewChip(text = stringResource(R.string.cat_preset_label), color = chipColor) }
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FormFieldLabel(stringResource(R.string.cat_field_name))
            FormInputField(
                value = name,
                onValueChange = { name = it; nameError = null },
                placeholder = stringResource(R.string.cat_name_placeholder),
                error = nameError,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        Text(
            text = stringResource(R.string.cat_field_color),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        ColorPalettePicker(selectedColor = colorHex, onColorSelected = { colorHex = it })

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            FormTonalButton(
                text = stringResource(R.string.cat_reset_default),
                onClick = onReset,
                modifier = Modifier.weight(1f)
            )
            FormSaveButton(
                onClick = {
                    if (name.isBlank()) {
                        nameError = nameRequiredError
                        return@FormSaveButton
                    }
                    val saveName = if (name.trim() == localizedName) entry.name else name.trim()
                    onSave(saveName, colorHex, entry.isEnabled)
                },
                enabled = name.isNotBlank(),
                text = stringResource(R.string.cat_save),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditSheet(
    category: CategoryConfig?,
    type: String,
    typeLabel: String,
    checkNameConflict: (suspend (String) -> Boolean)? = null,
    onSave: (CategoryConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(category?.name ?: "") }
    var icon by remember { mutableStateOf(category?.icon ?: com.palmnote.ui.theme.AppIcon.Restaurant) }
    var color by remember { mutableStateOf(category?.color ?: "#4285F4") }
    // 用户上传的自定义图标（本地路径）；非空且文件存在时优先于内置图标显示
    var iconImage by remember { mutableStateOf(category?.iconImage?.takeIf { hasCustomIconImage(it) }.orEmpty()) }
    var pendingIconCropUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val customIconPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingIconCropUri = uri
    }
    pendingIconCropUri?.let { uri ->
        ImageCropDialog(
            sourceUri = uri,
            purpose = CropPurpose.CATEGORY_ICON,
            onCancel = { pendingIconCropUri = null },
            onDone = { path ->
                pendingIconCropUri = null
                val old = iconImage
                val persisted = category?.iconImage.orEmpty()
                iconImage = path
                if (old.isNotBlank() && old != path && old != persisted) runCatching { File(old).delete() }
            }
        )
    }
    fun clearCustomIconImage() {
        val old = iconImage
        if (old.isNotBlank() && old != category?.iconImage.orEmpty()) runCatching { File(old).delete() }
        iconImage = ""
    }
    var nameError by remember { mutableStateOf<String?>(null) }
    val nameRequiredError = stringResource(R.string.cat_name_required)
    val nameConflictError = stringResource(R.string.category_name_exists)
    val scope = rememberCoroutineScope()
    val accent = color.toComposeColor(MaterialTheme.colorScheme.primary)

    AppBottomSheet(
        onDismissRequest = {
            // 取消保存时回收本次裁剪产生、尚未入库的临时图标，避免孤儿文件
            val current = iconImage
            if (current.isNotBlank() && current != category?.iconImage.orEmpty()) {
                runCatching { File(current).delete() }
            }
            onDismiss()
        },
        heightFraction = 0.9f,
        dragHandlePadding = COMPACT_DRAG_HANDLE_PADDING
    ) {
        Text(
            text = if (category != null) {
                stringResource(R.string.cat_edit_category)
            } else {
                stringResource(R.string.cat_add_category)
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 实时预览：名称 / 图标 / 颜色改动即时可见
            IdentityPreviewCard(
                accent = accent,
                title = name.trim().ifBlank { stringResource(R.string.cat_untitled) },
                titlePlaceholder = name.isBlank(),
                badge = { badgeColor ->
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(badgeColor),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasCustomIconImage(iconImage)) {
                            CustomIconImage(path = iconImage, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(icon.imageVector, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
                        }
                    }
                },
                trailing = { chipColor -> PreviewChip(text = typeLabel, color = chipColor) }
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FormFieldLabel(stringResource(R.string.cat_field_name))
                FormInputField(
                    value = name,
                    onValueChange = { name = it; nameError = null },
                    placeholder = stringResource(R.string.cat_name_placeholder),
                    error = nameError,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            Text(
                text = stringResource(R.string.cat_field_icon),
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
                visibleRows = 4,
                customImage = iconImage,
                onPickCustomImage = {
                    customIconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            )

            Text(
                text = stringResource(R.string.cat_field_color),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            ColorPalettePicker(selectedColor = color, onColorSelected = { color = it })
            Spacer(Modifier.height(2.dp))
        }

        FormSaveButton(
            onClick = {
                if (name.isBlank()) {
                    nameError = nameRequiredError
                    return@FormSaveButton
                }
                val payload = CategoryConfig(
                    id = category?.id ?: 0L,
                    type = type,
                    name = name.trim(), icon = icon,
                    iconImage = iconImage,
                    color = color, sortOrder = category?.sortOrder ?: 0, isDefault = category?.isDefault ?: false,
                    isEnabled = category?.isEnabled ?: true
                )
                if (checkNameConflict == null) {
                    onSave(payload)
                } else {
                    // 同名预检是挂起操作（查库 + 读预置覆盖）：冲突时弹窗不关、就地报错，
                    // 否则弹窗先关再弹 Snackbar，用户刚输的名字就丢了
                    scope.launch {
                        if (checkNameConflict(name.trim())) {
                            nameError = nameConflictError
                        } else {
                            onSave(payload)
                        }
                    }
                }
            },
            enabled = name.isNotBlank(),
            text = stringResource(R.string.cat_save)
        )
    }
}
