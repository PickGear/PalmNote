@file:Suppress("LongMethod")

package com.palmnote.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.R
import com.palmnote.data.db.entity.ExchangeRate
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.util.CurrencyConverter
import com.palmnote.ui.components.AppDialog
import com.palmnote.ui.components.CompactTopAppBar
import com.palmnote.ui.theme.LocalIsDarkTheme
import com.palmnote.ui.theme.TypeScale
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** ExchangeRate-API 开放接口要求署名（Rates By Exchange Rate API），链接到其主页。 */
private const val RATE_ATTRIBUTION_URL = "https://www.exchangerate-api.com"

/** 汇率表的本地筛选：全部 / 已同步 / 手动 / 未设置。 */
private enum class CurrencyRateFilter(val labelRes: Int) {
    ALL(R.string.currency_filter_all),
    SYNCED(R.string.currency_filter_synced),
    MANUAL(R.string.currency_filter_manual),
    MISSING(R.string.currency_filter_missing)
}

private fun CurrencyRateFilter.matches(rate: ExchangeRate?): Boolean = when (this) {
    CurrencyRateFilter.ALL -> true
    CurrencyRateFilter.SYNCED -> rate != null
    CurrencyRateFilter.MANUAL ->
        rate?.source == ExchangeRate.SOURCE_MANUAL || rate?.source == ExchangeRate.SOURCE_IMPORT
    CurrencyRateFilter.MISSING -> rate == null
}

/**
 * 设置 · 币种与汇率：本位币、汇率同步面板、搜索筛选与汇率表。
 *
 * 视觉参照「三段式顶部卡 + 搜索筛选 + 汇率清单」：主色统一取 [MaterialTheme.colorScheme.primary]
 * （默认青色主题），不使用绿色；每行点击切换正反向，缺汇率的行点击直接补录。
 */
@Composable
fun CurrencySettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: ExchangeRateViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf(CurrencyRateFilter.ALL.name) }
    var flippedCodes by rememberSaveable { mutableStateOf("") }
    var manualInitial by rememberSaveable { mutableStateOf<String?>(null) }
    var showBasePicker by rememberSaveable { mutableStateOf(false) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importUri(uri)
    }

    val latestByCode = remember(state.rates) {
        state.rates.groupBy { it.currency }.mapValues { it.value.maxByOrNull { r -> r.effectiveOn }!! }
    }
    val currencies = remember(state.baseCurrency) {
        CurrencyMeta.supported.filter { it.code != state.baseCurrency }
    }
    val filter = CurrencyRateFilter.entries.firstOrNull { it.name == filterName } ?: CurrencyRateFilter.ALL
    val flipped = remember(flippedCodes) {
        flippedCodes.split(',').filter { it.isNotEmpty() }.toSet()
    }
    val filteredCurrencies = remember(currencies, latestByCode, filter, searchQuery) {
        currencies.filter { meta ->
            filter.matches(latestByCode[meta.code]) && meta.matchesQuery(searchQuery)
        }
    }
    fun countFor(target: CurrencyRateFilter): Int =
        currencies.count { meta -> target.matches(latestByCode[meta.code]) }
    fun toggleDirection(code: String) {
        flippedCodes = if (code in flipped) {
            flippedCodes.split(',').filter { it.isNotEmpty() && it != code }.joinToString(",")
        } else {
            (flipped + code).joinToString(",")
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CompactTopAppBar(
                title = stringResource(R.string.currency_settings_title),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.settings_navigate_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { manualInitial = "" }) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.currency_manual_rate_title)
                        )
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
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                CurrencyOverviewCard(
                    baseCode = state.baseCurrency,
                    state = state,
                    onBaseChange = { showBasePicker = true },
                    onAutoChange = viewModel::setAutoUpdate,
                    onIntervalChange = viewModel::setIntervalDays,
                    onUpdateNow = viewModel::updateNow,
                    onImport = {
                        importLauncher.launch(arrayOf("text/*", "application/json", "text/csv"))
                    }
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CurrencySearchBox(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        modifier = Modifier.weight(1f)
                    )
                    CurrencyFilterButton(
                        filter = filter,
                        count = countFor(filter),
                        countFor = ::countFor,
                        onSelect = { filterName = it.name }
                    )
                }
            }
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.currency_rates_section, state.baseCurrency),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.currency_rates_toggle_hint),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column {
                            if (filteredCurrencies.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.currency_rates_no_match),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                filteredCurrencies.forEachIndexed { index, meta ->
                                    CurrencyRateRow(
                                        meta = meta,
                                        baseCode = state.baseCurrency,
                                        rate = latestByCode[meta.code],
                                        flipped = meta.code in flipped,
                                        onClick = {
                                            if (latestByCode[meta.code] == null) {
                                                manualInitial = meta.code
                                            } else {
                                                toggleDirection(meta.code)
                                            }
                                        }
                                    )
                                    if (index < filteredCurrencies.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                val uriHandler = LocalUriHandler.current
                Text(
                    text = stringResource(R.string.currency_rate_attribution),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { uriHandler.openUri(RATE_ATTRIBUTION_URL) }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                )
            }
        }
    }

    manualInitial?.let { initialCode ->
        ManualRateDialog(
            baseCode = state.baseCurrency,
            currencies = currencies,
            ratesByCode = latestByCode,
            initialCode = initialCode.ifBlank { null },
            onDismiss = { manualInitial = null },
            onSave = { code, raw ->
                viewModel.saveRate(code, raw)
                manualInitial = null
            }
        )
    }

    if (showBasePicker) {
        BaseCurrencyPickerDialog(
            current = state.baseCurrency,
            onDismiss = { showBasePicker = false },
            onPick = { code ->
                viewModel.changeBaseCurrency(code)
                showBasePicker = false
            }
        )
    }
}

private fun CurrencyMeta.matchesQuery(query: String): Boolean {
    if (query.isBlank()) return true
    return code.contains(query, ignoreCase = true) ||
        nameZh.contains(query, ignoreCase = true) ||
        nameEn.contains(query, ignoreCase = true)
}

@Composable
private fun CurrencyOverviewCard(
    baseCode: String,
    state: CurrencySettingsState,
    onBaseChange: () -> Unit,
    onAutoChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onUpdateNow: () -> Unit,
    onImport: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            BaseCurrencyHeader(baseCode = baseCode, onChange = onBaseChange)
            Spacer(Modifier.height(16.dp))
            SyncPanel(
                state = state,
                onAutoChange = onAutoChange,
                onIntervalChange = onIntervalChange
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onUpdateNow,
                    enabled = !state.updating,
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (state.updating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (state.updating) R.string.currency_updating else R.string.currency_update_now
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = TypeScale.heroUnit),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onImport,
                    enabled = !state.updating,
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        Icons.Outlined.FileDownload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.currency_import),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = TypeScale.heroUnit),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun BaseCurrencyHeader(baseCode: String, onChange: () -> Unit) {
    val meta = CurrencyMeta.ofOrNull(baseCode) ?: CurrencyMeta.CNY
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CurrencyBadge(meta = meta, size = 48.dp, accent = primary)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = meta.code,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = meta.nameZh,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(primary.copy(alpha = 0.12f))
                        .border(1.dp, primary.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.currency_base_badge),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.labelS),
                        fontWeight = FontWeight.SemiBold,
                        color = primary
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.currency_base_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clickable(onClick = onChange),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = stringResource(R.string.currency_base_title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SyncPanel(
    state: CurrencySettingsState,
    onAutoChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val outline = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
            .border(1.dp, outline.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(primary)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.currency_auto_update),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = TypeScale.heroUnit),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IntervalSelector(
                intervalDays = state.intervalDays,
                onIntervalChange = onIntervalChange
            )
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = state.autoUpdate,
                onCheckedChange = onAutoChange,
                modifier = Modifier.scale(0.85f),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = primary
                )
            )
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = outline.copy(alpha = 0.7f))
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = lastSyncedLabel(state.lastUpdatedAt),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                color = secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.currency_synced_count, state.rates.size),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                fontWeight = FontWeight.Medium,
                color = primary
            )
        }
        state.notice?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                color = primary
            )
        }
        state.error?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun lastSyncedLabel(lastUpdatedAt: Long): String {
    if (lastUpdatedAt <= 0L) return stringResource(R.string.currency_never_updated)
    val formatted = remember(lastUpdatedAt) {
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(lastUpdatedAt))
    }
    return stringResource(R.string.currency_last_synced_at, formatted)
}

@Composable
private fun IntervalSelector(intervalDays: Int, onIntervalChange: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    val labelRes = when (intervalDays) {
        1 -> R.string.update_interval_daily
        7 -> R.string.update_interval_weekly
        30 -> R.string.update_interval_monthly
        else -> R.string.update_interval_daily
    }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(primary.copy(alpha = 0.10f))
                .border(1.dp, primary.copy(alpha = 0.22f), RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.labelM),
                fontWeight = FontWeight.SemiBold,
                color = primary
            )
            Spacer(Modifier.width(2.dp))
            Icon(
                Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(14.dp)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf(
                1 to R.string.update_interval_daily,
                7 to R.string.update_interval_weekly,
                30 to R.string.update_interval_monthly
            ).forEach { (days, label) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(label),
                            fontWeight = if (days == intervalDays) FontWeight.Bold else FontWeight.Normal,
                            color = if (days == intervalDays) primary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        onIntervalChange(days)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun CurrencySearchBox(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier.height(44.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                tint = secondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.currency_search_hint),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.labelM),
                        color = secondary,
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontSize = TypeScale.labelM,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = secondary,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(16.dp)
                        .clickable { onQueryChange("") }
                )
            }
        }
    }
}

@Composable
private fun CurrencyFilterButton(
    filter: CurrencyRateFilter,
    count: Int,
    countFor: (CurrencyRateFilter) -> Int,
    onSelect: (CurrencyRateFilter) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    Box {
        Surface(
            modifier = Modifier
                .height(44.dp)
                .clickable { expanded = true },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        R.string.currency_filter_label,
                        stringResource(filter.labelRes),
                        count
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.labelM),
                    fontWeight = FontWeight.SemiBold,
                    color = primary,
                    maxLines = 1
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            CurrencyRateFilter.entries.forEach { option ->
                val selected = option == filter
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(
                                R.string.currency_filter_label,
                                stringResource(option.labelRes),
                                countFor(option)
                            ),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) primary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun CurrencyRateRow(
    meta: CurrencyMeta,
    baseCode: String,
    rate: ExchangeRate?,
    flipped: Boolean,
    onClick: () -> Unit
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val parsed = remember(rate?.rateToAnchor) {
        rate?.rateToAnchor?.let { CurrencyConverter.parseRate(it) }
    }
    val inverse = remember(parsed) {
        parsed?.let { runCatching { BigDecimal.ONE.divide(it, 12, RoundingMode.HALF_UP) }.getOrNull() }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CurrencyBadge(meta = meta, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = meta.code,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = TypeScale.metricValue),
                    fontWeight = FontWeight.Bold,
                    color = onSurface
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = meta.nameZh,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceBadge(source = rate?.source)
                if (rate != null && rate.effectiveOn > 0L) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = formatEffectiveDate(rate.effectiveOn),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                        color = secondary
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (parsed != null && inverse != null) {
                val topValue = if (flipped) inverse else parsed
                val topUnit = if (flipped) meta.code else baseCode
                val bottomText = if (flipped) {
                    stringResource(
                        R.string.currency_rate_reverse,
                        meta.code,
                        "${formatDisplayRate(parsed)} $baseCode"
                    )
                } else {
                    stringResource(
                        R.string.currency_rate_reverse,
                        baseCode,
                        "${formatDisplayRate(inverse)} ${meta.code}"
                    )
                }
                Row(horizontalArrangement = Arrangement.End) {
                    Text(
                        text = formatDisplayRate(topValue),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = TypeScale.titleM),
                        fontWeight = FontWeight.Bold,
                        color = onSurface,
                        modifier = Modifier.alignByBaseline()
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = topUnit,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                        fontWeight = FontWeight.Medium,
                        color = secondary,
                        modifier = Modifier.alignByBaseline()
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = bottomText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                    color = secondary,
                    maxLines = 1
                )
            } else {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = TypeScale.titleM),
                    fontWeight = FontWeight.Bold,
                    color = secondary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.currency_tap_to_set),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = TypeScale.note),
                    color = primary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SourceBadge(source: String?) {
    val label = when (source) {
        ExchangeRate.SOURCE_AUTO -> "AUTO"
        ExchangeRate.SOURCE_MANUAL -> "MANUAL"
        ExchangeRate.SOURCE_IMPORT -> "IMPORT"
        ExchangeRate.SOURCE_LEGACY -> "LEGACY"
        else -> stringResource(R.string.currency_source_missing)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.labelS),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CurrencyBadge(meta: CurrencyMeta, size: Dp, accent: Color? = null) {
    val isDark = LocalIsDarkTheme.current
    val resolvedAccent = accent ?: currencyAccent(meta.code)
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(resolvedAccent.copy(alpha = if (isDark) 0.20f else 0.10f))
            .border(1.dp, resolvedAccent.copy(alpha = if (isDark) 0.35f else 0.20f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = meta.symbol,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = if (size >= 44.dp) TypeScale.titleM else TypeScale.titleS
            ),
            fontWeight = FontWeight.Bold,
            color = if (isDark) lerp(resolvedAccent, Color.White, 0.28f) else resolvedAccent,
            maxLines = 1,
            softWrap = false
        )
    }
}

private val CurrencyAccentOverrides = mapOf(
    "CNY" to Color(0xFFDC2626),
    "USD" to Color(0xFF0891B2),
    "EUR" to Color(0xFF2563EB),
    "JPY" to Color(0xFFE11D48),
    "HKD" to Color(0xFFD97706),
    "GBP" to Color(0xFF7C3AED),
    "KRW" to Color(0xFF4F46E5),
    "TWD" to Color(0xFFEA580C)
)

private val CurrencyAccentPalette = listOf(
    Color(0xFFDC2626),
    Color(0xFF2563EB),
    Color(0xFFE11D48),
    Color(0xFFD97706),
    Color(0xFF7C3AED),
    Color(0xFF0891B2),
    Color(0xFFEA580C),
    Color(0xFF4F46E5),
    Color(0xFFDB2777),
    Color(0xFF0369A1)
)

private fun currencyAccent(code: String): Color {
    CurrencyAccentOverrides[code]?.let { return it }
    val index = CurrencyMeta.supported.indexOfFirst { it.code == code }.coerceAtLeast(0)
    return CurrencyAccentPalette[index % CurrencyAccentPalette.size]
}

private fun formatEffectiveDate(epochDay: Long): String =
    runCatching { LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("MM-dd")) }
        .getOrDefault("--")

private fun formatDisplayRate(value: BigDecimal): String {
    val abs = value.abs()
    val scale = when {
        abs >= BigDecimal(100) -> 2
        abs >= BigDecimal("0.01") -> 4
        else -> 6
    }
    return value.setScale(scale, RoundingMode.HALF_UP).toPlainString()
}

@Composable
private fun ManualRateDialog(
    baseCode: String,
    currencies: List<CurrencyMeta>,
    ratesByCode: Map<String, ExchangeRate?>,
    initialCode: String?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val defaultCode = remember(initialCode, currencies) {
        initialCode?.takeIf { code -> currencies.any { it.code == code } }
            ?: currencies.firstOrNull { ratesByCode[it.code] == null }?.code
            ?: currencies.firstOrNull()?.code.orEmpty()
    }
    var selectedCode by rememberSaveable { mutableStateOf(defaultCode) }
    var value by rememberSaveable(selectedCode) {
        mutableStateOf(ratesByCode[selectedCode]?.rateToAnchor.orEmpty())
    }
    var expanded by remember { mutableStateOf(false) }
    val selectedMeta = CurrencyMeta.ofOrNull(selectedCode)

    AppDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.currency_manual_rate_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Box {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            selectedMeta?.let {
                                CurrencyBadge(meta = it, size = 32.dp)
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                text = selectedMeta?.let { "${it.symbol} ${it.code} · ${it.nameZh}" }
                                    ?: stringResource(R.string.currency_select_base_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.heightIn(max = 320.dp)
                    ) {
                        currencies.forEach { meta ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${meta.symbol} ${meta.code} · ${meta.nameZh}",
                                        fontWeight = if (meta.code == selectedCode) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        },
                                        color = if (meta.code == selectedCode) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                },
                                onClick = {
                                    selectedCode = meta.code
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = { raw ->
                        if (raw.length <= 16 && raw.all { it.isDigit() || it == '.' }) value = raw
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = {
                        Text(stringResource(R.string.currency_rate_hint, selectedCode, baseCode))
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(selectedCode, value) },
                enabled = selectedCode.isNotBlank() && CurrencyConverter.parseRate(value) != null
            ) {
                Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun BaseCurrencyPickerDialog(
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    AppDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.currency_select_base_title), fontWeight = FontWeight.Bold)
        },
        text = {
            Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                CurrencyMeta.supported.forEach { meta ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = meta.code != current) { onPick(meta.code) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${meta.symbol} ${meta.code} · ${meta.nameZh}",
                                fontWeight = if (meta.code == current) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                text = meta.nameEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (meta.code == current) {
                            Text(
                                text = "✓",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
            }
        }
    )
}

/** 汇率自动更新宿主：挂在主界面，进入前台时按间隔门控触发一次联网拉取（默认关闭）。 */
@Composable
fun CurrencySyncHost(viewModel: ExchangeRateViewModel = hiltViewModel()) {
    LaunchedEffect(Unit) {
        viewModel.syncAutoIfDue()
    }
}
