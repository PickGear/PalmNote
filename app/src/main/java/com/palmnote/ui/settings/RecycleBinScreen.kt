package com.palmnote.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.R
import com.palmnote.domain.model.BillType
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.components.AppDialog
import com.palmnote.ui.components.CompactTopAppBar
import com.palmnote.ui.components.EmptyState
import com.palmnote.ui.components.SlidingSegmentedOption
import com.palmnote.ui.components.SlidingSegmentedToggle
import com.palmnote.ui.components.getCategoryName
import com.palmnote.ui.theme.DopamineAmber
import com.palmnote.ui.theme.DopamineSky
import com.palmnote.ui.theme.ErrorLight
import com.palmnote.ui.theme.ExpenseRed
import com.palmnote.ui.theme.InfoBlue
import com.palmnote.ui.theme.StatusActive

/** 回收站里的统一行模型：三类来源合成同一种视觉。 */
private data class RecycleRowUi(
    val key: String,
    val title: String,
    val subtitle: String,
    val meta: String,
    val icon: ImageVector,
    val accent: Color,
    val onRestore: () -> Unit,
    val onDelete: () -> Unit
)

@Composable
fun RecycleBinScreen(
    onNavigateBack: () -> Unit = {},
    viewModel: RecycleBinViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showClearDialog by remember { mutableStateOf(false) }

    val tabs = listOf(
        stringResource(R.string.recycle_tab_assets),
        stringResource(R.string.recycle_tab_bills),
        stringResource(R.string.recycle_tab_life)
    )
    val counts = listOf(
        state.deletedAssets.size,
        state.deletedBills.size,
        state.deletedLifeItems.size
    )
    val rows: List<RecycleRowUi> = when (selectedTab) {
        0 -> state.deletedAssets.map { asset ->
            RecycleRowUi(
                key = "asset_${asset.id}",
                title = asset.name,
                subtitle = listOf(
                    getCategoryName(asset.category, context),
                    asset.brand
                ).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "物品" },
                meta = stringResource(
                    R.string.recycle_bin_deleted_at,
                    DateUtils.formatDisplayDateTime(asset.deletedAt)
                ),
                icon = Icons.Outlined.Inventory2,
                accent = DopamineSky,
                onRestore = { viewModel.restoreAsset(asset.id) },
                onDelete = { viewModel.hardDeleteAsset(asset.id) }
            )
        }
        1 -> state.deletedBills.map { bill ->
            val accent = when (bill.type) {
                BillType.INCOME -> StatusActive
                BillType.TRANSFER -> InfoBlue
                else -> ExpenseRed
            }
            val icon = when (bill.type) {
                BillType.TRANSFER -> Icons.Outlined.SwapHoriz
                else -> Icons.Outlined.Payments
            }
            val amount = CurrencyUtils.formatCurrency(context, bill.amount, bill.currency)
            RecycleRowUi(
                key = "bill_${bill.id}",
                title = getCategoryName(bill.category, context).ifBlank {
                    stringResource(R.string.bill_transfer)
                },
                subtitle = listOf(bill.note, amount).filter { it.isNotBlank() }.joinToString(" · "),
                meta = stringResource(
                    R.string.recycle_bin_deleted_at,
                    DateUtils.formatDisplayDateTime(bill.deletedAt)
                ),
                icon = icon,
                accent = accent,
                onRestore = { viewModel.restoreBill(bill.id) },
                onDelete = { viewModel.hardDeleteBill(bill.id) }
            )
        }
        else -> state.deletedLifeItems.map { item ->
            RecycleRowUi(
                key = "life_${item.id}",
                title = item.title.ifBlank { item.templateName },
                subtitle = item.templateName,
                meta = stringResource(
                    R.string.recycle_bin_deleted_at,
                    DateUtils.formatDisplayDateTime(item.deletedAt)
                ),
                icon = Icons.Outlined.TaskAlt,
                accent = DopamineAmber,
                onRestore = { viewModel.restoreLifeItem(item.id) },
                onDelete = { viewModel.hardDeleteLifeItem(item.id) }
            )
        }
    }

    if (showClearDialog) {
        AppDialog(
            onDismissRequest = { showClearDialog = false },
            title = {
                Text(
                    stringResource(R.string.recycle_bin_clear_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = { Text(stringResource(R.string.recycle_bin_clear_confirm)) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearAll(); showClearDialog = false }) {
                    Text(stringResource(R.string.recycle_bin_clear), color = ErrorLight, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    Scaffold(
        topBar = {
            CompactTopAppBar(
                title = stringResource(R.string.recycle_bin_title),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (counts.sum() > 0) {
                        TextButton(onClick = { showClearDialog = true }) {
                            Text(
                                stringResource(R.string.recycle_bin_clear),
                                color = ErrorLight,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            SlidingSegmentedToggle(
                options = tabs.mapIndexed { index, label ->
                    SlidingSegmentedOption(label = if (counts[index] > 0) "$label ${counts[index]}" else label)
                },
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
            if (counts[selectedTab] > 0) {
                Text(
                    text = stringResource(R.string.recycle_bin_summary, counts[selectedTab]),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp)
                )
            }
            if (rows.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(bottom = 64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        icon = Icons.Outlined.DeleteOutline,
                        title = stringResource(R.string.recycle_bin_empty),
                        subtitle = stringResource(R.string.recycle_bin_empty_hint)
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rows.size, key = { rows[it].key }) { index ->
                        RecycleRow(rows[index])
                    }
                }
            }
        }
    }
}

@Composable
private fun RecycleRow(row: RecycleRowUi) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(row.accent.copy(alpha = 0.14f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(row.icon, contentDescription = null, tint = row.accent, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (row.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = row.subtitle,
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = row.meta,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = row.onRestore,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier.height(32.dp).padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        Icons.Outlined.Restore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.recycle_bin_restore),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
            IconButton(onClick = row.onDelete, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.delete),
                    tint = ErrorLight.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
