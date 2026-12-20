package com.fieldlog.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.fieldlog.R
import com.fieldlog.data.model.SignalMode
import com.fieldlog.data.model.SyncStatus
import com.fieldlog.data.model.Visit
import com.fieldlog.ui.FieldLogUiState
import com.fieldlog.ui.VisitFilter
import com.fieldlog.ui.components.SignalControlPanel
import com.fieldlog.ui.components.SyncStatusBadge
import com.fieldlog.ui.components.formatTodayHeaderDate
import com.fieldlog.ui.components.formatVisitTime
import com.fieldlog.ui.components.icon
import com.fieldlog.ui.components.labelRes
import com.fieldlog.ui.components.syncStatusAccentColor
import com.fieldlog.ui.theme.FieldLogThemeTokens
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayVisitsScreen(
    uiState: FieldLogUiState,
    onLogVisitClick: () -> Unit,
    onSelectFilter: (VisitFilter) -> Unit,
    onSelectSignalMode: (SignalMode) -> Unit,
    onSyncNow: () -> Unit,
    onRetryVisit: (String) -> Unit,
    onVisitClick: (String) -> Unit,
    onDismissDetail: () -> Unit,
    onDeleteVisit: (Visit) -> Unit,
    onSnackbarShown: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage = uiState.snackbarMessageResId?.let { stringResource(it) }

    LaunchedEffect(uiState.snackbarMessageResId) {
        if (snackbarMessage != null) {
            snackbarHostState.showSnackbar(snackbarMessage)
            onSnackbarShown()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onLogVisitClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.action_log_visit),
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                modifier = Modifier.testTag("log_visit_fab"),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .testTag("today_visits_list"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 104.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "header") {
                    TodayHeader(
                        totalCount = uiState.totalCount,
                        syncedCount = uiState.syncedCount,
                    )
                }

                item(key = "signal_panel") {
                    SignalControlPanel(
                        signalMode = uiState.signalMode,
                        isDeviceOnline = uiState.isDeviceOnline,
                        isSyncing = uiState.isSyncing,
                        totalCount = uiState.totalCount,
                        syncedCount = uiState.syncedCount,
                        unsyncedCount = uiState.unsyncedCount,
                        failedCount = uiState.failedCount,
                        onSelectSignalMode = onSelectSignalMode,
                        onSyncNow = onSyncNow,
                    )
                }

                if (uiState.allTodaysVisits.isNotEmpty()) {
                    item(key = "filter_strip") {
                        VisitFilterStrip(
                            selectedFilter = uiState.selectedFilter,
                            totalCount = uiState.totalCount,
                            queuedCount = uiState.queuedCount,
                            syncedCount = uiState.syncedCount,
                            failedCount = uiState.failedCount,
                            onSelectFilter = onSelectFilter,
                        )
                    }
                }

                if (uiState.allTodaysVisits.isEmpty()) {
                    item(key = "empty_day") {
                        EmptyVisitsCard(onLogFirstVisit = onLogVisitClick)
                    }
                } else if (uiState.filteredVisits.isEmpty()) {
                    item(key = "empty_filter") {
                        EmptyFilterState()
                    }
                } else {
                    items(
                        items = uiState.filteredVisits,
                        key = { it.id },
                    ) { visit ->
                        VisitCard(
                            visit = visit,
                            onClick = { onVisitClick(visit.id) },
                            onRetryClick = { onRetryVisit(visit.id) },
                        )
                    }
                }
            }
        }
    }

    val detailVisit = uiState.selectedVisitForDetail
    if (detailVisit != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissDetail,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            VisitDetailSheetContent(
                visit = detailVisit,
                onRetry = { onRetryVisit(detailVisit.id) },
                onDelete = { onDeleteVisit(detailVisit) },
                onClose = onDismissDetail,
            )
        }
    }
}

@Composable
private fun TodayHeader(
    totalCount: Int,
    syncedCount: Int,
) {
    val todayLabel = remember { formatTodayHeaderDate() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = todayLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(
                text = "$syncedCount/$totalCount ${stringResource(R.string.sync_status_synced).lowercase()}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("synced_counter_badge"),
            )
        }
    }
}

@Composable
private fun VisitFilterStrip(
    selectedFilter: VisitFilter,
    totalCount: Int,
    queuedCount: Int,
    syncedCount: Int,
    failedCount: Int,
    onSelectFilter: (VisitFilter) -> Unit,
) {
    val entries = listOf(
        Triple(VisitFilter.ALL, stringResource(R.string.filter_all), totalCount),
        Triple(VisitFilter.QUEUED, stringResource(R.string.filter_pending), queuedCount),
        Triple(VisitFilter.SYNCED, stringResource(R.string.filter_synced), syncedCount),
        Triple(VisitFilter.FAILED, stringResource(R.string.filter_failed), failedCount),
    )

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(entries, key = { it.first.name }) { (filter, label, count) ->
            FilterChip(
                selected = selectedFilter == filter,
                onClick = { onSelectFilter(filter) },
                label = {
                    Text(
                        text = "$label ($count)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("filter_chip_${filter.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun VisitCard(
    visit: Visit,
    onClick: () -> Unit,
    onRetryClick: () -> Unit,
) {
    val accentColor = syncStatusAccentColor(visit.syncStatus)
    val semantic = FieldLogThemeTokens.semantic

    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("visit_card_${visit.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accentColor),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = visit.shopName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = visit.outcome.icon(),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(visit.outcome.labelRes()),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                            Text(
                                text = formatVisitTime(visit.visitedAtMillis),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (!visit.photoPath.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(10.dp))
                        AsyncImage(
                            model = File(visit.photoPath),
                            contentDescription = stringResource(
                                R.string.cd_shop_front_photo,
                                visit.shopName,
                            ),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    }
                }

                if (visit.note.isNotBlank()) {
                    Text(
                        text = visit.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SyncStatusBadge(
                        status = visit.syncStatus,
                        syncAttempts = visit.syncAttempts,
                        syncedAtMillis = visit.syncedAtMillis,
                        modifier = Modifier.weight(1f, fill = false),
                    )

                    if (visit.syncStatus == SyncStatus.FAILED) {
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onRetryClick,
                            border = BorderStroke(1.dp, semantic.failed),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = semantic.failed,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("retry_visit_${visit.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_retry),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

                if (visit.syncStatus == SyncStatus.FAILED && !visit.lastError.isNullOrBlank()) {
                    Text(
                        text = visit.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.failed,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyVisitsCard(
    onLogFirstVisit: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag("empty_visits_state"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_field_route),
                contentDescription = stringResource(R.string.cd_empty_route_illustration),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )

            Text(
                text = stringResource(R.string.empty_visits_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Text(
                text = stringResource(R.string.empty_visits_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Button(
                onClick = onLogFirstVisit,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("empty_log_first_visit_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.empty_visits_cta),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun EmptyFilterState() {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.empty_filter_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.empty_filter_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun VisitDetailSheetContent(
    visit: Visit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = visit.shopName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = visit.outcome.icon(),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(visit.outcome.labelRes()),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SyncStatusBadge(
                status = visit.syncStatus,
                syncAttempts = visit.syncAttempts,
                syncedAtMillis = visit.syncedAtMillis,
            )
        }

        if (!visit.photoPath.isNullOrBlank()) {
            AsyncImage(
                model = File(visit.photoPath),
                contentDescription = stringResource(R.string.cd_shop_front_photo, visit.shopName),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = visit.note.ifBlank { stringResource(R.string.detail_no_note) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(14.dp),
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DetailMetaRow(
                label = stringResource(R.string.detail_visit_time),
                value = formatVisitTime(visit.visitedAtMillis),
            )
            DetailMetaRow(
                label = stringResource(R.string.detail_sync_attempts),
                value = visit.syncAttempts.toString(),
            )
            if (!visit.lastError.isNullOrBlank()) {
                DetailMetaRow(
                    label = stringResource(R.string.detail_last_error),
                    value = visit.lastError,
                )
            }
            DetailMetaRow(
                label = stringResource(R.string.detail_visit_id),
                value = visit.id.take(8).uppercase(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onDelete,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("detail_delete_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = stringResource(R.string.action_delete_visit))
            }

            Spacer(modifier = Modifier.weight(1f))

            if (visit.syncStatus != SyncStatus.SYNCED) {
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("detail_retry_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.action_retry))
                }
            } else {
                OutlinedButton(
                    onClick = onClose,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(text = stringResource(R.string.action_close))
                }
            }
        }
    }
}

@Composable
private fun DetailMetaRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}
