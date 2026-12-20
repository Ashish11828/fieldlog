package com.fieldlog.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SignalCellular4Bar
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SignalCellularOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fieldlog.R
import com.fieldlog.data.model.SignalMode
import com.fieldlog.data.model.SyncStatus
import com.fieldlog.data.model.VisitOutcome
import com.fieldlog.ui.theme.FieldLogThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@StringRes
fun VisitOutcome.labelRes(): Int = when (this) {
    VisitOutcome.ORDER_PLACED -> R.string.outcome_order_placed
    VisitOutcome.RESTOCK_NEEDED -> R.string.outcome_restock_needed
    VisitOutcome.FOLLOW_UP -> R.string.outcome_follow_up
    VisitOutcome.OWNER_ABSENT -> R.string.outcome_owner_absent
    VisitOutcome.SHOP_CLOSED -> R.string.outcome_shop_closed
}

fun VisitOutcome.icon(): ImageVector = when (this) {
    VisitOutcome.ORDER_PLACED -> Icons.Rounded.ShoppingBag
    VisitOutcome.RESTOCK_NEEDED -> Icons.Rounded.Inventory2
    VisitOutcome.FOLLOW_UP -> Icons.Rounded.EventRepeat
    VisitOutcome.OWNER_ABSENT -> Icons.Rounded.PersonOff
    VisitOutcome.SHOP_CLOSED -> Icons.Rounded.Lock
}

fun formatVisitTime(timestampMillis: Long): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    return formatter.format(Date(timestampMillis))
}

fun formatTodayHeaderDate(timestampMillis: Long = System.currentTimeMillis()): String {
    val formatter = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    return formatter.format(Date(timestampMillis)).uppercase(Locale.getDefault())
}

@Composable
fun syncStatusAccentColor(status: SyncStatus): Color {
    val semantic = FieldLogThemeTokens.semantic
    return when (status) {
        SyncStatus.SYNCED -> semantic.synced
        SyncStatus.PENDING, SyncStatus.SYNCING -> semantic.pending
        SyncStatus.FAILED -> semantic.failed
    }
}

@Composable
fun SyncStatusBadge(
    status: SyncStatus,
    syncAttempts: Int,
    syncedAtMillis: Long?,
    modifier: Modifier = Modifier,
) {
    val semantic = FieldLogThemeTokens.semantic
    val containerColor: Color
    val contentColor: Color
    val label: String

    when (status) {
        SyncStatus.SYNCED -> {
            containerColor = semantic.syncedContainer
            contentColor = semantic.onSyncedContainer
            label = if (syncedAtMillis != null) {
                stringResource(R.string.sync_synced_at, formatVisitTime(syncedAtMillis))
            } else {
                stringResource(R.string.sync_status_synced)
            }
        }
        SyncStatus.SYNCING -> {
            containerColor = semantic.pendingContainer
            contentColor = semantic.onPendingContainer
            label = stringResource(R.string.sync_status_syncing)
        }
        SyncStatus.PENDING -> {
            containerColor = semantic.pendingContainer
            contentColor = semantic.onPendingContainer
            label = stringResource(R.string.sync_status_pending)
        }
        SyncStatus.FAILED -> {
            containerColor = semantic.failedContainer
            contentColor = semantic.onFailedContainer
            label = if (syncAttempts > 0) {
                "${stringResource(R.string.sync_status_failed)} · ${stringResource(R.string.sync_attempt_count, syncAttempts)}"
            } else {
                stringResource(R.string.sync_status_failed)
            }
        }
    }

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            when (status) {
                SyncStatus.SYNCED -> Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                SyncStatus.SYNCING -> CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = contentColor,
                    modifier = Modifier.size(13.dp),
                )
                SyncStatus.PENDING -> Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                SyncStatus.FAILED -> Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SignalControlPanel(
    signalMode: SignalMode,
    isDeviceOnline: Boolean,
    isSyncing: Boolean,
    totalCount: Int,
    syncedCount: Int,
    unsyncedCount: Int,
    failedCount: Int,
    onSelectSignalMode: (SignalMode) -> Unit,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = FieldLogThemeTokens.semantic
    val isOffline = !isDeviceOnline || signalMode == SignalMode.OFFLINE

    val bannerBg by animateColorAsState(
        targetValue = if (isOffline) {
            semantic.offlineBannerSurface
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "signalBannerBg",
    )
    val primaryTextColor = if (isOffline) {
        semantic.offlineBannerContent
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryTextColor = if (isOffline) {
        semantic.offlineBannerContent.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = bannerBg,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            width = 1.dp,
            color = if (isOffline) {
                semantic.offlineBannerAccent.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        tonalElevation = if (isOffline) 0.dp else 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    val statusIcon = when {
                        isOffline -> Icons.Rounded.CloudOff
                        signalMode == SignalMode.FLAKY -> Icons.Rounded.SignalCellularAlt
                        unsyncedCount == 0 && totalCount > 0 -> Icons.Rounded.CheckCircle
                        else -> Icons.Rounded.SignalCellular4Bar
                    }
                    val statusTint = when {
                        isOffline -> semantic.offlineBannerAccent
                        signalMode == SignalMode.FLAKY -> semantic.pending
                        else -> semantic.synced
                    }
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusTint,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val headline = when {
                            !isDeviceOnline -> stringResource(R.string.signal_device_offline)
                            unsyncedCount > 0 -> stringResource(
                                R.string.signal_pending_summary,
                                totalCount,
                                unsyncedCount,
                            )
                            totalCount > 0 -> stringResource(R.string.signal_online_all_synced)
                            else -> stringResource(R.string.signal_mode_label)
                        }
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.titleSmall,
                            color = primaryTextColor,
                        )
                        val subtitle = when {
                            isOffline -> stringResource(R.string.signal_saved_locally_banner)
                            signalMode == SignalMode.FLAKY -> stringResource(R.string.signal_flaky_banner)
                            else -> stringResource(R.string.signal_synced_summary, syncedCount, totalCount)
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryTextColor,
                        )
                    }
                }

                if (unsyncedCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOffline) {
                                semantic.offlineBannerAccent
                            } else if (failedCount > 0) {
                                semantic.failed
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            contentColor = if (isOffline) {
                                semantic.offlineBannerSurface
                            } else {
                                Color.White
                            },
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sync_now_button"),
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isSyncing -> stringResource(R.string.action_syncing)
                                failedCount > 0 -> stringResource(R.string.action_retry_failed)
                                else -> stringResource(R.string.action_sync_now)
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            // Field Signal Simulator Switcher (Online / Flaky 50% / No Signal)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SignalModeChip(
                    label = stringResource(R.string.signal_online),
                    icon = Icons.Rounded.SignalCellular4Bar,
                    selected = signalMode == SignalMode.ONLINE,
                    isDarkSurface = isOffline,
                    onClick = { onSelectSignalMode(SignalMode.ONLINE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("signal_mode_online"),
                )
                SignalModeChip(
                    label = stringResource(R.string.signal_flaky),
                    icon = Icons.Rounded.SignalCellularAlt,
                    selected = signalMode == SignalMode.FLAKY,
                    isDarkSurface = isOffline,
                    onClick = { onSelectSignalMode(SignalMode.FLAKY) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("signal_mode_flaky"),
                )
                SignalModeChip(
                    label = stringResource(R.string.signal_offline),
                    icon = Icons.Rounded.SignalCellularOff,
                    selected = signalMode == SignalMode.OFFLINE,
                    isDarkSurface = isOffline,
                    onClick = { onSelectSignalMode(SignalMode.OFFLINE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("signal_mode_offline"),
                )
            }
        }
    }
}

@Composable
private fun SignalModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    isDarkSurface: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = FieldLogThemeTokens.semantic
    val containerColor = when {
        selected && isDarkSurface -> semantic.offlineBannerAccent
        selected -> MaterialTheme.colorScheme.primaryContainer
        isDarkSurface -> semantic.offlineBannerContent.copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }
    val contentColor = when {
        selected && isDarkSurface -> semantic.offlineBannerSurface
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        isDarkSurface -> semantic.offlineBannerContent.copy(alpha = 0.85f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(10.dp),
        border = if (selected && !isDarkSurface) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        } else {
            null
        },
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
