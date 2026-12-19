package com.palmnote.ui.asset
import kotlin.jvm.JvmSuppressWildcards
import com.palmnote.domain.model.AssetStatus
import android.content.Context
import java.io.File
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.palmnote.app.R
import com.palmnote.data.datastore.PreferencesManager
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import com.palmnote.data.db.dao.CategoryCount
import com.palmnote.data.db.entity.Asset
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.CategoryConfig
import com.palmnote.data.db.entity.UsageRecord
import com.palmnote.domain.model.Money
import com.palmnote.domain.model.toYuanString
import com.palmnote.domain.repository.AssetRepository
import com.palmnote.domain.repository.BillRepository
import com.palmnote.domain.repository.UsageRecordRepository
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.components.EMPTY_IMAGE_SLOT
import com.palmnote.ui.components.coverImagePath
import com.palmnote.ui.components.imagePaths
import com.palmnote.ui.components.toComposeColor
import com.palmnote.ui.components.toImageJson
import com.palmnote.ui.components.toImageList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


enum class AssetFilter { ALL, HELD, AWAY, REMOVED }
enum class SortOption { NAME, PRICE, DAILY_COST, DATE, RECENT }

private data class AssetValues(
    val assets: List<Asset>,
    val totalValue: Long,
    val heldValue: Long,
    val removedValue: Long,
    val distribution: List<CategoryCount>
)

private data class StatusCounts(
    val held: Int,
    val away: Int,
    val removed: Int
)

@Stable
data class AssetState(
    val assets: List<Asset> = emptyList(),
    val filteredAssets: List<Asset> = emptyList(),
    val selectedCategory: String? = null,
    val selectedStatus: AssetFilter = AssetFilter.ALL,
    val selectedSort: SortOption = SortOption.RECENT,
    val sortAscending: Boolean = false,
    val searchQuery: String = "",
    val isGridView: Boolean = false,
    val categoryDistribution: List<CategoryCount> = emptyList(),
    val totalValue: Long = 0,
    val heldValue: Long = 0,
    val removedValue: Long = 0,
    val heldCount: Int = 0,
    val awayCount: Int = 0,
    val removedCount: Int = 0
)

@Stable
data class AssetDetailState(
    val asset: Asset? = null,
    val usageRecords: List<UsageRecord> = emptyList(),
    val linkedBill: Bill? = null,
    val costPerDay: Double = 0.0,
    val costPerUse: Double = 0.0,
    val daysOwned: Int = 0,
    val isLoading: Boolean = true
)

@Stable
@kotlinx.serialization.Serializable
data class AddAssetFormState(
    val id: Long? = null,
    val name: String = "",
    val category: String = "",
    val subCategory: String = "",
    val brand: String = "",
    val model: String = "",
    val acquisitionType: String = "PURCHASE",
    val customAcquisitionLabel: String = "",
    val quantity: String = "1",
    val purchasePrice: String = "",
    val acquisitionDate: Long? = null,
    val purchaseChannel: String = "",
    val location: String = "",
    val room: String = "",
    val warrantyExpireDate: Long? = null,
    val shelfLifeExpireDate: Long? = null,
    val shelfLifeMode: String = SHELF_LIFE_MODE_DATE,
    val shelfLifeProducedDate: Long? = null,
    val shelfLifeDurationValue: String = "",
    val shelfLifeDurationUnit: String = SHELF_LIFE_DURATION_DEFAULT_UNIT,
    val costMode: String = "DAILY",
    val description: String = "",
    val images: String = "",
    val status: AssetStatus = AssetStatus.HELD,
    val condition: String = "GOOD",
    val conditionTouched: Boolean = false,
    val serialNumber: String = "",
    val isFavorite: Boolean = false,
    val depreciationRate: String = "",
    val currentValue: String = "",
    val maintenanceIntervalDays: String = "",
    val lastMaintenanceDate: Long? = null,
    val nextMaintenanceDate: Long? = null,
    val maintenanceNotes: String = "",
    val insuranceExpireDate: Long? = null,
    val insuranceCompany: String = "",
    val insurancePolicyNo: String = "",
    val receiptPath: String = "",
    val totalUsageHours: String = "",
    val linkedBillId: Long? = null,
    val linkedMomentId: Long? = null,
    val sortOrder: String = "0",
    val tags: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isEditing: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val nameError: String? = null,
    val categoryError: String? = null,
    val dateError: String? = null,
    val saveError: String? = null
)

/** 附图（首图以外的「更多图片」）最多 3 张：首图 1 + 附图 3 = 总计 4 张。 */
private const val MAX_EXTRA_IMAGES = 3

/** 表单固定的 6 种获取方式；旧值编辑时尽量映射，无法映射的保留原值。 */
private val FORM_ACQUISITION_TYPES = setOf(
    "PURCHASE", "SELF_MADE", "EXCHANGE", "GIFT", "RENT_SHARE", "REWARD"
)

/**
 * 旧版固定代码 / 旧版界面文案 → 新的 6 类。
 * 只做精确匹配，不对用户自定义文本做关键词猜测：自定义值如「朋友代购」「自制香薰」
 * 必须原样留在自定义里，不能因为含「购」「自制」被误判成购买或自制。
 */
private val LEGACY_ACQUISITION_ALIASES = mapOf(
    "LOTTERY" to "REWARD",
    "PRIZE" to "REWARD",
    "OTHER" to "REWARD",
    "INHERITANCE" to "GIFT",
    "抽奖" to "REWARD",
    "奖品" to "REWARD",
    "其他" to "REWARD",
    "奖励" to "REWARD",
    "兑换" to "REWARD",
    "继承" to "GIFT",
    "赠送" to "GIFT",
    "自制" to "SELF_MADE",
    "交换" to "EXCHANGE",
    "租借" to "RENT_SHARE",
    "共享" to "RENT_SHARE",
    "购买" to "PURCHASE"
)

/** 旧获取方式 → 新的 6 类；无法合理映射返回 null（原值保留，不强行归类）。 */
internal fun nearestAcquisitionType(assetType: String): String? {
    val normalized = assetType.trim().uppercase()
    if (normalized in FORM_ACQUISITION_TYPES) return normalized
    return LEGACY_ACQUISITION_ALIASES[normalized]
}

/** 编辑态初始化：可映射的旧值显示到新类别并记录原值；无法映射的归入自定义并带出原值。 */
internal fun acquisitionEditFields(assetType: String): Pair<String, String> {
    val trimmed = assetType.trim()
    if (trimmed in FORM_ACQUISITION_TYPES) return trimmed to ""
    if (trimmed.isBlank()) return "PURCHASE" to ""
    // 空自定义保存过的占位值不能当成自定义文案回填
    if (trimmed == "CUSTOM") return "CUSTOM" to ""
    val mapped = nearestAcquisitionType(trimmed)
    return if (mapped != null) mapped to trimmed else "CUSTOM" to trimmed
}

/** 保存时：用户未重新选择类别则保留原值，主动选择类别后保存新值。 */
internal fun resolveAcquisitionSaveValue(acquisitionType: String, preservedOriginal: String): String =
    preservedOriginal.trim().ifBlank { acquisitionType }

/** 只有「购买」才把购买价格写入资产并参与成本计算；其他获取方式一律按 0 处理。 */
internal fun resolvePurchasePriceCents(acquisitionType: String, purchasePrice: String): Long =
    if (acquisitionType == "PURCHASE") Money.parse(purchasePrice)?.cents ?: 0L else 0L

@HiltViewModel
class AssetViewModel @Inject constructor(
    @ApplicationContext private val application: Context,
    private val savedStateHandle: androidx.lifecycle.SavedStateHandle,
    private val assetRepository: AssetRepository,
    private val usageRecordRepository: UsageRecordRepository,
    private val billRepository: BillRepository,
    private val cachedCategoryConfigs: @JvmSuppressWildcards StateFlow<List<CategoryConfig>>,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    private val _state = MutableStateFlow(AssetState())
    val state: StateFlow<AssetState> = _state.asStateFlow()

    private val _detailState = MutableStateFlow(AssetDetailState())
    val detailState: StateFlow<AssetDetailState> = _detailState.asStateFlow()

    private val _formState = MutableStateFlow(AddAssetFormState())
    val formState: StateFlow<AddAssetFormState> = _formState.asStateFlow()

    val customCategories: StateFlow<List<com.palmnote.ui.components.CategoryItem>> = cachedCategoryConfigs
        .map { configs -> configs.filter { it.type == "ASSET" && it.isEnabled }
            .map { com.palmnote.ui.components.CategoryItem(it.name, it.icon.imageVector, it.color.toComposeColor(), it.iconImage) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val presetCategoryOverrides: StateFlow<Map<String, String>> =
        preferencesManager.presetCategoryOverrides
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // 资产汇总卡面板展开/收起状态的持久化：首帧初始值（同步读 DataStore）+ 写入方法。
    // panelExpandedInitial 是构造时的同步快照（首帧用）；panelExpanded 是 DataStore 的实时
    // StateFlow，页面切换后回到本页时读它拿**用户最新**的收起/展开状态（构造快照会过期）。
    val panelExpandedInitial: Boolean = preferencesManager.assetPanelExpandedInitial
    val panelExpanded: StateFlow<Boolean> = preferencesManager.assetPanelExpanded
        .stateIn(viewModelScope, SharingStarted.Eagerly, panelExpandedInitial)
    fun setPanelExpanded(expanded: Boolean) {
        // 值未变不落盘：松手吸附每次滚动手势结束都会结算一次，不挡重复写会把
        // DataStore 当成逐帧写字
        if (panelExpanded.value == expanded) return
        viewModelScope.launch { preferencesManager.setAssetPanelExpanded(expanded) }
    }

    val categoryConfigs: StateFlow<List<CategoryConfig>> = cachedCategoryConfigs

    /**
     * 网格视图的卡片样式（小图 / 大图），只在设置页切换、全局一套。
     *
     * 初始值取**同步快照**而不是常量「小图」：从设置页切完返回物品页时，若首帧先按小图渲染，
     * 下一帧才切到大图，整屏卡片会跳一下（同 `panelExpanded` 的首帧处理）。
     * 用 Eagerly：物品页是用户反复进出的主页面，订阅成本远小于每次重建再拉一次 DataStore。
     */
    val gridCardStyle: StateFlow<String> = preferencesManager.assetGridCardStyle
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            preferencesManager.assetGridCardStyleInitial
        )

    /** 列表视图卡片样式（横向小图 / 左大图），同样全局一套、首帧取同步快照。 */
    val listCardStyle: StateFlow<String> = preferencesManager.assetListCardStyle
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            preferencesManager.assetListCardStyleInitial
        )

    enum class DialogType { AWAY, CLEAR, DELETE }

    private val _dialogType = MutableStateFlow<DialogType?>(null)
    val showAwayDialog: StateFlow<Boolean> = _dialogType.map { it == DialogType.AWAY }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val showClearDialog: StateFlow<Boolean> = _dialogType.map { it == DialogType.CLEAR }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val showDeleteDialog: StateFlow<Boolean> = _dialogType.map { it == DialogType.DELETE }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        savedStateHandle.get<String>("asset_selected_category")?.let { v -> _state.update { it.copy(selectedCategory = v.ifEmpty { null }) } }
        savedStateHandle.get<String>("asset_selected_status")?.let { v -> _state.update { it.copy(selectedStatus = runCatching { AssetFilter.valueOf(v) }.getOrDefault(AssetFilter.ALL)) } }
        savedStateHandle.get<String>("asset_selected_sort")?.let { v -> _state.update { it.copy(selectedSort = runCatching { SortOption.valueOf(v) }.getOrDefault(SortOption.RECENT)) } }
        savedStateHandle.get<Boolean>("asset_sort_ascending")?.let { v -> _state.update { it.copy(sortAscending = v) } }
        savedStateHandle.get<String>("asset_search_query")?.let { v -> _state.update { it.copy(searchQuery = v) } }
        savedStateHandle.get<Boolean>("asset_is_grid_view")?.let { v -> _state.update { it.copy(isGridView = v) } }
        // 恢复上次未提交的资产表单草稿（进程被杀重建后）
        savedStateHandle.get<String>("asset_draft")?.let { json ->
            try {
                val draft = kotlinx.serialization.json.Json.decodeFromString<AddAssetFormState>(json)
                if (draft.id == null && draft.name.isNotBlank()) {
                    _formState.value = draft.copy(
                        isEditing = false, isSaving = false, isSaved = false,
                        nameError = null, categoryError = null, dateError = null
                    )
                }
            } catch (_: Exception) { savedStateHandle.remove<String>("asset_draft") }
        }
        // 自动保存新建资产表单草稿（防抖）
        viewModelScope.launch {
            _formState.debounce(500).collect { form ->
                val hasContent = form.name.isNotBlank() || form.brand.isNotBlank() ||
                    form.model.isNotBlank() || form.purchasePrice.isNotBlank() || form.description.isNotBlank()
                if (form.isSaved || form.isEditing || !hasContent) {
                    savedStateHandle.remove<String>("asset_draft")
                } else {
                    savedStateHandle["asset_draft"] = kotlinx.serialization.json.Json.encodeToString(form)
                }
            }
        }
        loadAssets()
        loadViewMode()
    }

    private fun loadViewMode() {
        viewModelScope.launch {
            preferencesManager.assetViewMode.collect { isGrid ->
                _state.update { it.copy(isGridView = isGrid) }
            }
        }
    }

    private fun loadAssets() {
        viewModelScope.launch {
            val assetsFlow = combine(
                assetRepository.getAllAssetsSortedByStatus(),
                assetRepository.getTotalAssetValue(),
                assetRepository.getHeldAssetValue(),
                assetRepository.getTotalSoldValue(),
                assetRepository.getCategoryDistribution()
            ) { assets, totalValue, heldValue, removedValue, distribution ->
                AssetValues(
                    assets = assets,
                    totalValue = totalValue ?: 0L,
                    heldValue = heldValue ?: 0L,
                    removedValue = removedValue ?: 0L,
                    distribution = distribution
                )
            }

            val countsFlow = combine(
                assetRepository.getAssetCountByStatus(AssetStatus.HELD),
                assetRepository.getAssetCountByStatus(AssetStatus.AWAY),
                assetRepository.getAssetCountByStatus(AssetStatus.REMOVED)
            ) { held, away, removed ->
                StatusCounts(held, away, removed)
            }

            combine(assetsFlow, countsFlow) { assetValues, counts ->
                val s = _state.value
                AssetState(
                    assets = assetValues.assets,
                    filteredAssets = withContext(Dispatchers.Default) {
                        filterAssets(assetValues.assets, s.selectedCategory, s.selectedStatus, s.selectedSort, s.sortAscending, s.searchQuery)
                    },
                    selectedCategory = s.selectedCategory,
                    selectedStatus = s.selectedStatus,
                    selectedSort = s.selectedSort,
                    sortAscending = s.sortAscending,
                    searchQuery = s.searchQuery,
                    isGridView = s.isGridView,
                    categoryDistribution = assetValues.distribution,
                    totalValue = assetValues.totalValue,
                    heldValue = assetValues.heldValue,
                    removedValue = assetValues.removedValue,
                    heldCount = counts.held,
                    awayCount = counts.away,
                    removedCount = counts.removed
                )
            }.collect { state ->
                _state.value = state
                savedStateHandle["asset_selected_category"] = state.selectedCategory ?: ""
                savedStateHandle["asset_selected_status"] = state.selectedStatus.name
                savedStateHandle["asset_selected_sort"] = state.selectedSort.name
                savedStateHandle["asset_sort_ascending"] = state.sortAscending
                savedStateHandle["asset_search_query"] = state.searchQuery
                savedStateHandle["asset_is_grid_view"] = state.isGridView
            }
        }
    }

    private fun filterAssets(
        assets: List<Asset>,
        category: String?,
        statusFilter: AssetFilter,
        sortOption: SortOption,
        ascending: Boolean,
        query: String
    ): List<Asset> {
        val filtered = assets.filter { asset ->
            val matchesCategory = category == null || asset.category == category
            val matchesStatus = when (statusFilter) {
                AssetFilter.ALL -> true
                AssetFilter.HELD -> asset.status == AssetStatus.HELD
                AssetFilter.AWAY -> asset.status == AssetStatus.AWAY
                AssetFilter.REMOVED -> asset.status == AssetStatus.REMOVED
            }
            val matchesSearch = query.isEmpty() ||
                asset.name.contains(query, ignoreCase = true) ||
                asset.category.contains(query, ignoreCase = true) ||
                asset.description.contains(query, ignoreCase = true)
            matchesCategory && matchesStatus && matchesSearch
        }
        val sorted = when (sortOption) {
            SortOption.NAME -> filtered.sortedBy { it.name }
            SortOption.PRICE -> filtered.sortedBy { it.purchasePrice }
            SortOption.DAILY_COST -> filtered.sortedBy { it.dailyCost }
            SortOption.DATE -> filtered.sortedBy { it.effectiveDate }
            SortOption.RECENT -> filtered.sortedBy { it.id }
        }
        return if (ascending) sorted else sorted.reversed()
    }

    private var searchJob: Job? = null
    
    fun setSearchQuery(query: String) {
        _state.value = _state.value.copy(searchQuery = query)
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            _state.value = _state.value.copy(
                filteredAssets = filterAssets(_state.value.assets, _state.value.selectedCategory, _state.value.selectedStatus, _state.value.selectedSort, _state.value.sortAscending, query)
            )
        }
    }

    fun toggleViewMode() {
        val newIsGrid = !_state.value.isGridView
        _state.value = _state.value.copy(isGridView = newIsGrid)
        viewModelScope.launch { preferencesManager.setAssetViewMode(newIsGrid) }
    }

    fun setCategoryFilter(category: String?) {
        _state.value = _state.value.copy(
            selectedCategory = category,
            filteredAssets = filterAssets(_state.value.assets, category, _state.value.selectedStatus, _state.value.selectedSort, _state.value.sortAscending, _state.value.searchQuery)
        )
    }

    fun setStatusFilter(filter: AssetFilter) {
        _state.value = _state.value.copy(
            selectedStatus = filter,
            filteredAssets = filterAssets(_state.value.assets, _state.value.selectedCategory, filter, _state.value.selectedSort, _state.value.sortAscending, _state.value.searchQuery)
        )
    }

    fun setSortFilter(sortOption: SortOption) {
        val current = _state.value
        val ascending = if (sortOption == current.selectedSort) !current.sortAscending else false
        _state.value = current.copy(
            selectedSort = sortOption,
            sortAscending = ascending,
            filteredAssets = filterAssets(current.assets, current.selectedCategory, current.selectedStatus, sortOption, ascending, current.searchQuery)
        )
    }

    // Asset Detail
    private var detailJob: Job? = null

    fun loadAssetDetail(assetId: Long) {
        detailJob?.cancel()
        _detailState.update { it.copy(isLoading = true) }
        detailJob = viewModelScope.launch {
            combine(
                assetRepository.getAssetByIdFlow(assetId),
                usageRecordRepository.getUsageRecordsByAsset(assetId)
            ) { asset, records ->
                Pair(asset, records)
            }.collect { (asset, records) ->
                // 自愈：修复前的版本删除使用记录只删行、不减 useCount，存量物品计数漂移
                // （记录已空仍显示「共 N 次」）。以记录表为准回填；写回触发资产流重发，
                // 重入时计数已一致、不再写入，自然收敛。
                if (asset != null && asset.useCount != records.size) {
                    assetRepository.setUseCount(asset.id, records.size)
                }
                val daysOwned = asset?.let { DateUtils.getDaysSince(it.effectiveDate).coerceAtLeast(1) } ?: 1
                val costPerDay = if (daysOwned > 0) (asset?.purchasePrice ?: 0L) / 100.0 / daysOwned else 0.0
                val costPerUse = if ((asset?.useCount ?: 0) > 0) {
                    (asset?.purchasePrice ?: 0L) / 100.0 / (asset?.useCount ?: 1)
                } else 0.0

                val linkedBill = asset?.linkedBillId?.let { billRepository.getBillById(it) }

                _detailState.update {
                    AssetDetailState(
                        asset = asset,
                        usageRecords = records,
                        linkedBill = linkedBill,
                        costPerDay = costPerDay,
                        costPerUse = costPerUse,
                        daysOwned = daysOwned,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun addUsageRecord(assetId: Long, note: String = "") {
        viewModelScope.launch {
            val record = UsageRecord(
                assetId = assetId,
                usedAt = System.currentTimeMillis(),
                note = note
            )
            // 只写记录行：useCount 由详情页自愈以记录表为准回填（双写会竞态漂移）
            usageRecordRepository.insertUsageRecord(record)
        }
    }

    fun deleteUsageRecord(id: Long) {
        viewModelScope.launch {
            // 只删记录行：useCount 由详情页自愈回填（旧版只增不减导致计数漂移）
            usageRecordRepository.deleteUsageRecordById(id)
        }
    }

    fun updateUsageRecord(id: Long, usedAt: Long, note: String) {
        viewModelScope.launch {
            usageRecordRepository.updateUsageRecord(
                UsageRecord(id = id, assetId = _detailState.value.asset?.id ?: return@launch, usedAt = usedAt, note = note)
            )
        }
    }

    fun showDialog(type: DialogType) { _dialogType.value = type }
    fun hideDialog() { _dialogType.value = null }
    fun showAwayDialog() { showDialog(DialogType.AWAY) }
    fun hideAwayDialog() { hideDialog() }
    fun showClearDialog() { showDialog(DialogType.CLEAR) }
    fun hideClearDialog() { hideDialog() }
    fun showDeleteDialog() { showDialog(DialogType.DELETE) }
    fun hideDeleteDialog() { hideDialog() }

    fun awayAsset(id: Long, tags: String, reason: String) {
        viewModelScope.launch {
            assetRepository.awayAsset(id, tags, reason)
            hideDialog()
        }
    }

    fun retireAsset(id: Long, reason: String, date: Long) {
        viewModelScope.launch {
            assetRepository.retireAsset(id, reason, date)
            hideDialog()
        }
    }

    fun markAssetLost(id: Long, reason: String, date: Long) {
        viewModelScope.launch {
            assetRepository.markAssetLost(id, reason, date)
            hideDialog()
        }
    }

    fun sellAsset(id: Long, price: Long, channel: String, date: Long) {
        viewModelScope.launch {
            assetRepository.sellAsset(id, price, channel, "", date)
            hideDialog()
        }
    }

    fun reactivateAsset(id: Long) {
        viewModelScope.launch {
            assetRepository.reactivateAsset(id)
        }
    }

    fun completeMaintenance(id: Long) {
        viewModelScope.launch {
            val asset = assetRepository.getAssetById(id) ?: return@launch
            val now = System.currentTimeMillis()
            val nextDate = if (asset.maintenanceIntervalDays > 0) {
                now + (asset.maintenanceIntervalDays * DateUtils.MILLIS_PER_DAY)
            } else null
            assetRepository.completeMaintenance(id, now, nextDate, "")
        }
    }

    fun deleteAsset(id: Long) {
        viewModelScope.launch {
            assetRepository.deleteAsset(id)
            hideDialog()
        }
    }

    // Form management
    fun initFormForEdit(assetId: Long) {
        viewModelScope.launch {
            pendingNewFiles.clear()
            val asset = assetRepository.getAssetById(assetId) ?: return@launch
            val (acquisitionType, customAcquisitionLabel) = acquisitionFormFields(asset.acquisitionType)
            _formState.value = AddAssetFormState(
                id = asset.id,
                name = asset.name,
                category = asset.category,
                subCategory = asset.subCategory,
                brand = asset.brand,
                model = asset.model,
                acquisitionType = acquisitionType,
                customAcquisitionLabel = customAcquisitionLabel,
                quantity = if (asset.quantity > 0) asset.quantity.toString() else "1",
                purchasePrice = if (asset.purchasePrice > 0) asset.purchasePrice.toYuanString() else "",
                acquisitionDate = asset.acquisitionDate,
                purchaseChannel = asset.purchaseChannel,
                location = asset.location,
                room = asset.room,
                warrantyExpireDate = asset.warrantyExpireDate,
                shelfLifeExpireDate = asset.shelfLifeExpireDate,
                shelfLifeMode = if (asset.shelfLifeDurationValue != null && asset.shelfLifeDurationUnit != null) {
                    SHELF_LIFE_MODE_PERIOD
                } else {
                    SHELF_LIFE_MODE_DATE
                },
                shelfLifeProducedDate = asset.shelfLifeProducedDate,
                shelfLifeDurationValue = asset.shelfLifeDurationValue?.toString() ?: "",
                shelfLifeDurationUnit = asset.shelfLifeDurationUnit ?: SHELF_LIFE_DURATION_DEFAULT_UNIT,
                costMode = asset.costMode,
                description = asset.description,
                images = asset.images,
                status = asset.status,
                condition = asset.condition,
                conditionTouched = asset.condition != "GOOD",
                serialNumber = asset.serialNumber,
                isFavorite = asset.isFavorite,
                depreciationRate = if (asset.depreciationRate > 0) asset.depreciationRate.toString() else "",
                currentValue = if (asset.currentValue > 0) asset.currentValue.toYuanString() else "",
                maintenanceIntervalDays = if (asset.maintenanceIntervalDays > 0) asset.maintenanceIntervalDays.toString() else "",
                lastMaintenanceDate = asset.lastMaintenanceDate,
                nextMaintenanceDate = asset.nextMaintenanceDate,
                maintenanceNotes = asset.maintenanceNotes,
                insuranceExpireDate = asset.insuranceExpireDate,
                insuranceCompany = asset.insuranceCompany,
                insurancePolicyNo = asset.insurancePolicyNo,
                receiptPath = asset.receiptPath,
                totalUsageHours = if (asset.totalUsageHours > 0) asset.totalUsageHours.toString() else "",
                linkedBillId = asset.linkedBillId,
                linkedMomentId = asset.linkedMomentId,
                sortOrder = asset.sortOrder.toString(),
                tags = asset.tags,
                createdAt = asset.createdAt,
                isEditing = true
            )
        }
    }

    private fun acquisitionFormFields(assetType: String): Pair<String, String> = acquisitionEditFields(assetType)

    fun resetForm() {
        pendingNewFiles.clear()
        _formState.value = AddAssetFormState()
    }

    fun updateFormField(update: AddAssetFormState.() -> AddAssetFormState) {
        _formState.value = _formState.value.update()
    }

    fun saveAsset() {
        val form = _formState.value

        var hasError = false
        if (form.name.isBlank()) {
            _formState.value = form.copy(nameError = application.getString(R.string.asset_error_name_required))
            hasError = true
        }
        if (form.category.isBlank()) {
            _formState.value = _formState.value.copy(categoryError = application.getString(R.string.asset_error_category_required))
            hasError = true
        }
        if (form.acquisitionType == "PURCHASE" && form.acquisitionDate == null) {
            _formState.value = _formState.value.copy(dateError = application.getString(R.string.asset_error_date_required))
            hasError = true
        }
        if (hasError) return

        _formState.value = form.copy(isSaving = true, saveError = null)

        viewModelScope.launch {
            try {
            val price = resolvePurchasePriceCents(form.acquisitionType, form.purchasePrice)
            val now = System.currentTimeMillis()

            // 保质期两种录法 → 落库的四列，规则见 resolveShelfLife（有单测）
            val shelfLife = form.resolveShelfLife()

            val asset = Asset(
                id = form.id ?: 0L,
                name = form.name.trim(),
                category = form.category,
                subCategory = form.subCategory.trim(),
                brand = form.brand.trim(),
                model = form.model.trim(),
                quantity = form.quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                purchasePrice = price,
                acquisitionType = resolveAcquisitionSaveValue(form.acquisitionType, form.customAcquisitionLabel),
                acquisitionDate = form.acquisitionDate,
                status = form.status,
                condition = form.condition,
                serialNumber = form.serialNumber.trim(),
                isFavorite = form.isFavorite,
                depreciationRate = form.depreciationRate.toDoubleOrNull() ?: 0.0,
                currentValue = Money.parse(form.currentValue)?.cents ?: 0L,
                maintenanceIntervalDays = form.maintenanceIntervalDays.toIntOrNull() ?: 0,
                lastMaintenanceDate = form.lastMaintenanceDate,
                nextMaintenanceDate = form.nextMaintenanceDate,
                maintenanceNotes = form.maintenanceNotes.trim(),
                insuranceExpireDate = form.insuranceExpireDate,
                insuranceCompany = form.insuranceCompany.trim(),
                insurancePolicyNo = form.insurancePolicyNo.trim(),
                receiptPath = form.receiptPath,
                totalUsageHours = form.totalUsageHours.toDoubleOrNull() ?: 0.0,
                linkedBillId = form.linkedBillId,
                linkedMomentId = form.linkedMomentId,
                sortOrder = form.sortOrder.toIntOrNull() ?: 0,
                tags = form.tags,
                costMode = form.costMode,
                purchaseChannel = form.purchaseChannel.trim(),
                location = form.location.trim(),
                room = form.room.trim(),
                warrantyExpireDate = form.warrantyExpireDate,
                shelfLifeExpireDate = shelfLife.expireDate,
                shelfLifeProducedDate = shelfLife.producedDate,
                shelfLifeDurationValue = shelfLife.durationValue,
                shelfLifeDurationUnit = shelfLife.durationUnit,
                description = form.description.trim(),
                images = form.images,
                createdAt = if (form.isEditing) form.createdAt else now,
                updatedAt = now
            )

            if (form.isEditing && form.id != null) {
                assetRepository.updateAsset(asset)
            } else {
                assetRepository.insertAsset(asset)
            }

            _formState.value = form.copy(isSaving = false, isSaved = true)
            cleanupImagesAfterSave(form.images)
            // 桌面组件即时刷新：物品新增/编辑会改分布与净资产合计，别等 30 分钟周期
            com.palmnote.ui.widget.WidgetUpdateHelper.refreshAssetWidgets()
            com.palmnote.ui.widget.WidgetUpdateHelper.refreshNetWorthWidgets()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // 保存失败必须复位 isSaving 并提示，否则按钮永久禁用、用户无感知
                _formState.value = _formState.value.copy(isSaving = false, saveError = e.message ?: e.javaClass.simpleName)
            }
        }
    }

    /** 本次会话新加、尚未保存的图片；保存后删掉没被留下的那些，避免 images/ 堆积孤儿。 */
    private val pendingNewFiles = mutableSetOf<String>()

    /**
     * 裁剪后的图片已由裁剪页落到 images/ 目录，这里只登记路径并加入待清理名单。
     *
     * [slot] 是用户点的那一格：0 = 首图位，1.. = 后面的图。首图是**独立槽位**，
     * 空着时不会被后面的图顶替，所以必须按格号回填，不能一律追加到末尾。
     */
    fun addImage(path: String, slot: Int) {
        if (path.isBlank()) return
        val (cover, extras) = splitImages(_formState.value.images)
        if (slot <= 0) {
            pendingNewFiles.add(path)
            storeImages(path, extras)
            return
        }
        val index = (slot - 1).coerceAtLeast(0)
        when {
            // 点已有图 = 替换该格，不能插入把后面的图往后顶（3 张满格时会挤出第 4 张隐藏图）
            index < extras.size -> {
                pendingNewFiles.add(path)
                extras[index] = path
                storeImages(cover, extras)
            }
            extras.size < MAX_EXTRA_IMAGES -> {
                pendingNewFiles.add(path)
                extras.add(index.coerceAtMost(extras.size), path)
                storeImages(cover, extras)
            }
        }
    }

    /** 列表 →（首图, 其余图）：首图位空着时首位是空串，其余位置不会有空。 */
    private fun splitImages(json: String): Pair<String?, MutableList<String>> {
        val list = json.toImageList()
        return list.coverImagePath() to list.drop(1).filter { it.isNotBlank() }.toMutableList()
    }

    /**
     * （首图, 其余图）→ JSON。一张图都没有时存空串而不是 "[]"：详情页与三张卡片都靠
     * `isEmpty()` 判断空态。首图空着但还有别的图时，首位保留 [EMPTY_IMAGE_SLOT]，
     * 重新进编辑页首图位才还是空的。
     */
    private fun storeImages(cover: String?, extras: List<String>) {
        val value = if (cover == null && extras.isEmpty()) {
            ""
        } else {
            // 首图 1 张 + 附图最多 3 张，存储层再兜一道上限，防止任何调用方写出第 5 张
            (listOf(cover ?: EMPTY_IMAGE_SLOT) + extras.take(MAX_EXTRA_IMAGES)).toImageJson()
        }
        _formState.value = _formState.value.copy(images = value)
    }

    /**
     * 保存成功后清理本次新建但最终未保留的图片（加了又删、删了又加都会走到这里）。
     * 历史图片的删除由物品删除统一处理，不在这里碰。
     *
     * 与 [BillViewModel.cleanupImagesAfterSave] 同一口径：账单侧一直有这道清理，
     * 物品侧此前缺失 —— 用户删掉一张再保存，文件会永久留在 images/ 里。
     */
    private fun cleanupImagesAfterSave(savedImagesJson: String) {
        // imagePaths 过滤掉首图位的空占位，否则空串会被当成一个「路径」参与差集
        val savedPaths = savedImagesJson.toImageList().imagePaths().toSet()
        val stale = pendingNewFiles - savedPaths
        pendingNewFiles.clear()
        if (stale.isEmpty()) return
        @Suppress("InjectDispatcher")
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                stale.forEach { path -> runCatching { File(path).delete() } }
            }
        }
    }

    fun removeImage(slot: Int) {
        val (cover, extras) = splitImages(_formState.value.images)
        if (slot <= 0) {
            // 删首图只清空首图位：后面的图留在各自的格子里，不往上补位
            storeImages(null, extras)
        } else if (slot - 1 in extras.indices) {
            extras.removeAt(slot - 1)
            storeImages(cover, extras)
        }
    }

    /**
     * 换位只发生在第 1 格起的这一段：首图不能被拖走、也不能被后面的图顶替——
     * 要换封面就删了在第一格重挑，这样它一定是按 1:1 裁出来的。
     */
    fun reorderImages(from: Int, to: Int) {
        if (from < 1 || to < 1) return
        val (cover, extras) = splitImages(_formState.value.images)
        val source = from - 1
        val target = to - 1
        if (source in extras.indices && target in extras.indices) {
            extras.add(target, extras.removeAt(source))
            storeImages(cover, extras)
        }
    }
}
