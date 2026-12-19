package com.palmnote.ui.asset

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SportsBasketball
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.R
import com.palmnote.domain.model.ShelfLifeUnit
import com.palmnote.ui.components.CategoryItem
import com.palmnote.ui.components.FormSaveButton
import com.palmnote.ui.theme.ColorResolver
import com.palmnote.ui.components.CompactTopAppBar
import com.palmnote.ui.theme.AccentOrange
import com.palmnote.ui.theme.Amber
import com.palmnote.ui.theme.CatBrightBlue
import com.palmnote.ui.theme.CatBrightPurple
import com.palmnote.ui.theme.CatBrightRed
import com.palmnote.ui.theme.CatBrightTeal
import com.palmnote.ui.theme.CatFreshGreen
import com.palmnote.ui.theme.CatGold
import com.palmnote.ui.theme.CatIndigo
import com.palmnote.ui.theme.CatLightPurple
import com.palmnote.ui.theme.CatLime
import com.palmnote.ui.theme.CatMint
import com.palmnote.ui.theme.CatPeach
import com.palmnote.ui.theme.CatPink
import com.palmnote.ui.theme.CatSkyBlue
import com.palmnote.ui.theme.CatWarmRose
import com.palmnote.ui.theme.LifeMoodHappy
import com.palmnote.ui.theme.StatusAway
import com.palmnote.ui.theme.StatusRetired
import com.palmnote.ui.theme.Warning

private val shelfLifeUnitOptions = listOf(
    ShelfLifeUnit.DAY.value to R.string.asset_shelf_life_unit_day,
    ShelfLifeUnit.MONTH.value to R.string.asset_shelf_life_unit_month,
    ShelfLifeUnit.YEAR.value to R.string.asset_shelf_life_unit_year
)

val assetCategoryItems = listOf(
    CategoryItem("DIGITAL", Icons.Outlined.Devices, CatSkyBlue),
    CategoryItem("APPLIANCE", Icons.Outlined.Kitchen, CatMint),
    CategoryItem("FURNITURE", Icons.Outlined.Chair, Amber),
    CategoryItem("CLOTHING", Icons.Outlined.Checkroom, LifeMoodHappy),
    CategoryItem("SPORTS", Icons.Outlined.SportsBasketball, CatLime),
    CategoryItem("BOOKS", Icons.AutoMirrored.Outlined.MenuBook, CatBrightPurple),
    CategoryItem("COSMETICS", Icons.Outlined.Face, CatLightPurple),
    CategoryItem("FOOD", Icons.Outlined.Restaurant, AccentOrange),
    CategoryItem("TOOLS", Icons.Outlined.Build, CatBrightBlue),
    CategoryItem("BABY", Icons.Outlined.ChildCare, CatPink),
    CategoryItem("PET", Icons.Outlined.Pets, CatPeach),
    CategoryItem("TRANSPORT", Icons.Outlined.DirectionsCar, StatusAway),
    CategoryItem("MEDICAL", Icons.Outlined.LocalHospital, CatBrightRed),
    CategoryItem("STATIONERY", Icons.Outlined.Edit, CatBrightTeal),
    CategoryItem("MUSICAL", Icons.Outlined.MusicNote, CatIndigo),
    CategoryItem("PHOTOGRAPHY", Icons.Outlined.CameraAlt, Warning),
    CategoryItem("COLLECTION", Icons.Outlined.Star, CatGold),
    CategoryItem("JEWELRY", Icons.Outlined.Watch, CatWarmRose),
    CategoryItem("PLANTS", Icons.Outlined.Eco, CatFreshGreen),
    CategoryItem("OTHER", Icons.Outlined.Inventory2, StatusRetired)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAssetScreen(
    assetId: Long? = null,
    onNavigateBack: () -> Unit = {},
    onNavigateToCategory: (String) -> Unit = {},
    viewModel: AssetViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val isEditing = assetId != null

    LaunchedEffect(assetId) {
        if (assetId != null) viewModel.initFormForEdit(assetId) else viewModel.resetForm()
    }
    LaunchedEffect(formState.isSaved) { if (formState.isSaved) onNavigateBack() }
    LaunchedEffect(formState.saveError) {
        formState.saveError?.let {
            android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    val customAssetCategories by viewModel.customCategories.collectAsStateWithLifecycle()
    val presetOverrides by viewModel.presetCategoryOverrides.collectAsStateWithLifecycle()
    val enrichedPresets = remember(presetOverrides) { resolvePresetCategories(presetOverrides) }
    val allAssetCategories = remember(customAssetCategories, enrichedPresets) { enrichedPresets + customAssetCategories }
    fun presetDisplayName(key: String): String = resolvePresetDisplayName(key, presetOverrides, context)

    var showWarrantyDialog by remember { mutableStateOf(false) }
    var showMaintenanceDialog by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showAcquisitionSheet by remember { mutableStateOf(false) }
    var metaSheet by remember { mutableStateOf<AssetMetaSheet?>(null) }

    Scaffold(
        topBar = {
            CompactTopAppBar(
                title = if (isEditing) stringResource(R.string.asset_edit_title) else stringResource(R.string.asset_add_title),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        },
        bottomBar = {
            AssetSaveButton(isEditing, formState.isSaving) { viewModel.saveAsset() }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(padding),
            // 与「记一笔」同一套节奏：16dp 页边距、顶部 12dp、卡间 8dp
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                // 封面 + 更多图片 + 名称 + 数量合并为一张「身份主卡」：强调色统一回主题主色
                val coverAccent = allAssetCategories
                    .firstOrNull { it.name == formState.category }
                    ?.color
                    ?: MaterialTheme.colorScheme.primary
                AssetIdentityCard(
                    formState = formState,
                    viewModel = viewModel,
                    coverAccent = coverAccent
                )
            }
            item {
                AssetCategoryCard(
                    formState = formState,
                    viewModel = viewModel,
                    allAssetCategories = allAssetCategories,
                    presetDisplayName = ::presetDisplayName,
                    onNavigateToCategory = onNavigateToCategory
                )
            }
            item { AssetValueCard(formState, viewModel, onOpenAcquisition = { showAcquisitionSheet = true }) }
            item {
                AssetMetaCard(
                    formState = formState,
                    viewModel = viewModel,
                    onOpenLocation = { metaSheet = AssetMetaSheet.LOCATION },
                    onOpenShelfLife = { metaSheet = AssetMetaSheet.SHELF_LIFE },
                    onOpenWarranty = { showWarrantyDialog = true }
                )
            }
            item {
                AssetMoreInfoRow(
                    filledCount = formState.moreInfoFilledCount(),
                    onClick = { showMoreSheet = true }
                )
            }
        }

        metaSheet?.let { section ->
            AssetRemindersSheet(formState, viewModel, section) { metaSheet = null }
        }
        if (showAcquisitionSheet) {
            AssetAcquisitionSheet(formState, viewModel) { showAcquisitionSheet = false }
        }
        if (showMoreSheet) {
            AssetMoreSheet(
                formState,
                viewModel,
                onOpenMaintenance = { showMaintenanceDialog = true }
            ) { showMoreSheet = false }
        }
        if (showWarrantyDialog) {
            AssetWarrantyDialog(formState, viewModel) { showWarrantyDialog = false }
        }
        if (showMaintenanceDialog) {
            MaintenanceIntervalDialog(
                initial = formState.maintenanceIntervalDays,
                onDismiss = { showMaintenanceDialog = false },
                onConfirm = { value ->
                    // 0 天不是有效维护间隔：按清空处理，避免存成 0 后仍显示「每 0 天维护」并被计入已填项
                    viewModel.updateFormField {
                        copy(maintenanceIntervalDays = normalizeMaintenanceIntervalDays(value))
                    }
                    showMaintenanceDialog = false
                }
            )
        }
    }
}

@Composable
private fun AssetSaveButton(isEditing: Boolean, isSaving: Boolean, onSave: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    // 与卡片左右 16dp 对齐：按钮比卡片宽 4dp 会明显“探出来”
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // 与添加账户页同款主色保存按钮（48dp / 12dp 圆角 / 加粗 + 对勾）
                FormSaveButton(
                    text = if (isEditing) stringResource(R.string.save_changes) else stringResource(R.string.asset_add_button),
                    onClick = onSave,
                    loading = isSaving
                )
            }
        }
    }
}

private fun resolvePresetCategories(overrides: Map<String, String>): List<CategoryItem> =
    assetCategoryItems.filter { item ->
        val json = overrides["preset_${item.name}"]
        if (json != null) {
            try {
                org.json.JSONObject(json).optBoolean("enabled", true)
            } catch (_: Exception) {
                true
            }
        } else {
            true
        }
    }.map { item ->
        val resolvedColor = ColorResolver.resolve(item.name, item.color)
        if (resolvedColor != item.color) item.copy(color = resolvedColor) else item
    }

private fun resolvePresetDisplayName(
    key: String,
    overrides: Map<String, String>,
    context: android.content.Context
): String {
    val json = overrides["preset_$key"]
    if (json != null) {
        try {
            val obj = org.json.JSONObject(json)
            if (obj.has("name")) return obj.getString("name")
        } catch (_: Exception) {
            // 解析失败时回退到预设名称
        }
    }
    return if (assetCategoryItems.any { it.name == key }) {
        com.palmnote.ui.components.getCategoryName(key, context)
    } else {
        key
    }
}
