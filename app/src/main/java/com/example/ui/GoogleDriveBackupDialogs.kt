package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DriveBackupEntry
import com.example.data.DriveBackupKind
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun formatDriveBackupDate(isoString: String): String {
    if (isoString.isBlank()) return "Date inconnue"
    val parsed = runCatching {
        val pattern = if (isoString.contains(".")) "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'" else "yyyy-MM-dd'T'HH:mm:ss'Z'"
        SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(isoString)
    }.getOrNull() ?: return isoString.take(10)
    return formatFriendlyTimestamp(parsed.time)
}

internal fun formatFriendlyTimestamp(timestampMs: Long): String {
    val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val timeStr = SimpleDateFormat("HH'h'mm", Locale.FRANCE).format(Date(timestampMs))

    val sameDay = target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
        target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
    val isYesterday = target.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
        target.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR)

    return when {
        sameDay -> "Aujourd'hui à $timeStr"
        isYesterday -> "Hier à $timeStr"
        else -> {
            val dayStr = SimpleDateFormat("d MMM", Locale.FRANCE).format(Date(timestampMs))
            "$dayStr à $timeStr"
        }
    }
}

internal fun formatDriveSize(sizeBytes: Long): String {
    if (sizeBytes <= 0L) return ""
    val kb = sizeBytes / 1024.0
    return if (kb < 1024.0) {
        "${kb.toInt().coerceAtLeast(1)} Ko"
    } else {
        String.format(Locale.FRANCE, "%.1f Mo", kb / 1024.0)
    }
}

internal fun formatDriveMonthLabel(monthKey: String?): String? {
    if (monthKey.isNullOrBlank()) return null
    val parsed = runCatching {
        SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey)
    }.getOrNull() ?: return null
    val formatted = SimpleDateFormat("MMMM yyyy", Locale.FRANCE).format(parsed)
    return formatted.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.FRANCE) else it.toString() }
}

/**
 * Bloc Google Drive épuré affiché dans Paramètres -> Sauvegarde & Restauration.
 */
@Composable
fun GoogleDriveBackupSection(
    state: DriveBackupUiState,
    onConnect: () -> Unit,
    onBackupNow: () -> Unit,
    onOpenRestore: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onDisconnect: () -> Unit
) {
    val isBusy = state.isSyncing || state.isLoadingList || state.isRestoring

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (state.isConnected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when {
                            state.isSyncing -> Icons.Default.CloudSync
                            state.isConnected -> Icons.Default.CloudDone
                            else -> Icons.Default.CloudOff
                        },
                        contentDescription = null,
                        tint = if (state.isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Google Drive",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                state.isSyncing -> "Synchronisation…"
                                state.isRestoring -> "Restauration…"
                                state.isLoadingList && !state.isConnected -> "Connexion…"
                                state.isConnected -> state.accountEmail ?: "Activée"
                                else -> "Désactivée"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Switch(
                        checked = state.isConnected,
                        onCheckedChange = { enabled ->
                            if (enabled) onConnect() else onDisconnect()
                        },
                        modifier = Modifier.testTag(
                            if (state.isConnected) "drive_disconnect_button" else "drive_connect_button"
                        )
                    )
                }
            }

            if (state.isConnected) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                state.lastBackupTimestampMs?.let { ts ->
                    Text(
                        text = "Dernière sauvegarde : ${formatFriendlyTimestamp(ts)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sauvegarde automatique",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = state.autoBackupEnabled,
                        onCheckedChange = onToggleAutoBackup,
                        modifier = Modifier.testTag("drive_auto_backup_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onBackupNow,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("drive_backup_now_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sauvegarder", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onOpenRestore,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("drive_open_restore_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restaurer", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }

            state.statusMessage?.let { msg ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            state.errorMessage?.let { err ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/**
 * Modale listant jusqu'aux 3 derniers jours distincts sauvegardés sur Google Drive.
 */
@Composable
fun DriveRestoreDialog(
    state: DriveBackupUiState,
    requireOverwriteConfirmation: Boolean,
    onRefresh: () -> Unit,
    onRestoreEntry: (DriveBackupEntry) -> Unit,
    onDismiss: () -> Unit
) {
    var pendingEntryForConfirm by remember { mutableStateOf<DriveBackupEntry?>(null) }

    if (pendingEntryForConfirm != null) {
        val entry = pendingEntryForConfirm!!
        AlertDialog(
            onDismissRequest = { pendingEntryForConfirm = null },
            icon = { Icon(Icons.Default.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Restaurer cette version ?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Vos données actuelles seront remplacées par la sauvegarde du ${formatDriveBackupDate(entry.modifiedTimeIso)}. Une copie de sécurité sera enregistrée automatiquement avant la restauration.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingEntryForConfirm = null
                        onRestoreEntry(entry)
                    },
                    modifier = Modifier.testTag("drive_confirm_restore_button")
                ) {
                    Text("Restaurer")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingEntryForConfirm = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    Dialog(
        onDismissRequest = { if (!state.isRestoring) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .systemBarsPadding()
                .imePadding()
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sauvegardes Google Drive",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        state.accountEmail?.let { email ->
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = !state.isLoadingList && !state.isRestoring,
                        modifier = Modifier.testTag("drive_refresh_versions_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualiser")
                    }
                }

                when {
                    state.isLoadingList || state.isRestoring -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = if (state.isRestoring) "Restauration en cours…" else "Recherche des sauvegardes…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    state.backups.isEmpty() -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Aucune sauvegarde enregistrée sur ce compte Google Drive.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(state.backups, key = { _, item -> item.id }) { index, entry ->
                                val sizeLabel = formatDriveSize(entry.sizeBytes)
                                val badgeLabel = when (entry.kind) {
                                    DriveBackupKind.MANUAL -> "Manuelle"
                                    DriveBackupKind.PRE_RESTORE -> "Avant restauration"
                                    DriveBackupKind.MONTHLY -> "Mensuelle"
                                    DriveBackupKind.RECENT -> "Récente"
                                }
                                val badgeContainerColor = when (entry.kind) {
                                    DriveBackupKind.MANUAL -> MaterialTheme.colorScheme.primary
                                    DriveBackupKind.PRE_RESTORE -> MaterialTheme.colorScheme.tertiaryContainer
                                    DriveBackupKind.MONTHLY -> MaterialTheme.colorScheme.secondaryContainer
                                    DriveBackupKind.RECENT -> MaterialTheme.colorScheme.primaryContainer
                                }
                                val badgeTextColor = when (entry.kind) {
                                    DriveBackupKind.MANUAL -> MaterialTheme.colorScheme.onPrimary
                                    DriveBackupKind.PRE_RESTORE -> MaterialTheme.colorScheme.onTertiaryContainer
                                    DriveBackupKind.MONTHLY -> MaterialTheme.colorScheme.onSecondaryContainer
                                    DriveBackupKind.RECENT -> MaterialTheme.colorScheme.onPrimaryContainer
                                }
                                val subtitleParts = when (entry.kind) {
                                    DriveBackupKind.MONTHLY -> listOfNotNull(
                                        formatDriveMonthLabel(entry.monthKey),
                                        sizeLabel.takeIf { it.isNotBlank() }
                                    )
                                    else -> listOfNotNull(
                                        "Tous les profils",
                                        sizeLabel.takeIf { it.isNotBlank() }
                                    )
                                }

                                Surface(
                                    onClick = {
                                        if (requireOverwriteConfirmation) {
                                            pendingEntryForConfirm = entry
                                        } else {
                                            onRestoreEntry(entry)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (index == 0) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (index == 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("drive_backup_version_$index")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = formatDriveBackupDate(entry.modifiedTimeIso),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = badgeContainerColor
                                                ) {
                                                    Text(
                                                        text = badgeLabel,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = badgeTextColor,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (subtitleParts.isNotEmpty()) {
                                                Text(
                                                    text = subtitleParts.joinToString(" • "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Default.Restore,
                                            contentDescription = "Restaurer",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                state.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !state.isRestoring,
                        modifier = Modifier.testTag("drive_restore_close_button")
                    ) {
                        Text("Fermer")
                    }
                }
            }
        }
    }
}
