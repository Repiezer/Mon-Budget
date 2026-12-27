package com.example.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BackupInspectionResult
import com.example.data.ImportProfilePreview
import com.example.data.ProfileImportAction
import com.example.data.UserProfile

/**
 * Dialogue d'export sélectif permettant de choisir un ou plusieurs profils
 * et le niveau de contenu (complet ou paramètres uniquement).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectiveExportBackupDialog(
    profiles: List<UserProfile>,
    activeProfileId: Int?,
    onExport: (selectedProfileIds: Set<Int>, isParametersOnly: Boolean, onResult: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val exportableProfiles = remember(profiles) {
        profiles.filter { it.isSetupComplete }.ifEmpty { profiles }
    }
    var selectedIds by remember(exportableProfiles) {
        mutableStateOf(exportableProfiles.map { it.id }.toSet())
    }
    var isParamOnly by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var pendingJsonToSave by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val selectedProfiles = remember(exportableProfiles, selectedIds) {
        exportableProfiles.filter { it.id in selectedIds }
    }

    fun targetFileName(): String {
        val label = when {
            selectedProfiles.size == 1 -> selectedProfiles.first().name
            selectedProfiles.size > 1 -> "${selectedProfiles.size}_profils"
            else -> "Profil"
        }
        return buildBackupFileName(
            profileName = label,
            isParametersOnly = isParamOnly,
            includeExtension = true
        )
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)
    ) { uri ->
        val content = pendingJsonToSave
        pendingJsonToSave = null
        if (uri != null && !content.isNullOrBlank()) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                }
                isError = false
                statusMessage = "Fichier enregistré."
            } catch (e: Exception) {
                isError = true
                statusMessage = "Échec d'enregistrement : ${e.localizedMessage ?: "erreur"}"
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Text(
                    text = "Exporter une sauvegarde",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Content mode selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isParamOnly,
                        onClick = {
                            isParamOnly = false
                            statusMessage = null
                        },
                        label = { Text("Complète", maxLines = 1) },
                        leadingIcon = if (!isParamOnly) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_mode_full_chip")
                    )
                    FilterChip(
                        selected = isParamOnly,
                        onClick = {
                            isParamOnly = true
                            statusMessage = null
                        },
                        label = { Text("Paramètres seuls", maxLines = 1) },
                        leadingIcon = if (isParamOnly) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_mode_params_chip")
                    )
                }

                // Profile selection header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Profils (${selectedIds.size}/${exportableProfiles.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (exportableProfiles.size > 1) {
                        val allSelected = selectedIds.size == exportableProfiles.size
                        TextButton(
                            onClick = {
                                selectedIds = if (allSelected) emptySet() else exportableProfiles.map { it.id }.toSet()
                                statusMessage = null
                            },
                            modifier = Modifier.testTag("export_toggle_all_button")
                        ) {
                            Text(if (allSelected) "Aucun" else "Tout sélectionner", fontSize = 12.sp)
                        }
                    }
                }

                // Scrollable profile list
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(exportableProfiles, key = { it.id }) { profile ->
                        val isChecked = profile.id in selectedIds
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isChecked) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isChecked) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedIds = if (isChecked) {
                                        selectedIds - profile.id
                                    } else {
                                        selectedIds + profile.id
                                    }
                                    statusMessage = null
                                }
                                .testTag("export_profile_row_${profile.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) {
                                            selectedIds + profile.id
                                        } else {
                                            selectedIds - profile.id
                                        }
                                        statusMessage = null
                                    }
                                )
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (profile.id == activeProfileId) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "Actif",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Actions
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (selectedIds.isEmpty() || isWorking) return@Button
                            isWorking = true
                            statusMessage = null
                            onExport(selectedIds, isParamOnly) { json ->
                                isWorking = false
                                pendingJsonToSave = json
                                createDocumentLauncher.launch(targetFileName())
                            }
                        },
                        enabled = selectedIds.isNotEmpty() && !isWorking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("export_save_file_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isWorking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Enregistrer le fichier", fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (selectedIds.isEmpty() || isWorking) return@OutlinedButton
                                isWorking = true
                                statusMessage = null
                                onExport(selectedIds, isParamOnly) { json ->
                                    isWorking = false
                                    val fileName = targetFileName()
                                    val uri = createShareableBackupUri(context, fileName, json)
                                    if (uri != null) {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = BACKUP_MIME_TYPE
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, fileName)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Partager la sauvegarde"))
                                    } else {
                                        isError = true
                                        statusMessage = "Impossible de préparer le partage."
                                    }
                                }
                            },
                            enabled = selectedIds.isNotEmpty() && !isWorking,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("export_share_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Partager", fontSize = 13.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                if (selectedIds.isEmpty() || isWorking) return@OutlinedButton
                                isWorking = true
                                statusMessage = null
                                onExport(selectedIds, isParamOnly) { json ->
                                    isWorking = false
                                    clipboardManager.setText(AnnotatedString(json))
                                    isError = false
                                    statusMessage = "Copié dans le presse-papier."
                                }
                            },
                            enabled = selectedIds.isNotEmpty() && !isWorking,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("export_copy_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copier", fontSize = 13.sp)
                        }
                    }
                }

                // Footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isWorking,
                        modifier = Modifier.testTag("export_close_button")
                    ) {
                        Text("Fermer")
                    }
                }
            }
        }
    }
}

/**
 * Dialogue d'import intelligent avec aperçu par profil et reconnaissance par UUID unique (`profileUid`).
 * N'écrase jamais les autres profils existants sur l'appareil.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartImportBackupDialog(
    onInspect: (jsonString: String, onResult: (BackupInspectionResult) -> Unit) -> Unit,
    onConfirmImport: (
        jsonString: String,
        actionsBySourceProfileId: Map<Int, ProfileImportAction>,
        onResult: (Boolean, String, Int?) -> Unit
    ) -> Unit,
    onImportSuccess: (firstProfileId: Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    var rawJson by remember { mutableStateOf("") }
    var pasteInput by remember { mutableStateOf("") }
    var showPasteField by remember { mutableStateOf(false) }
    var inspection by remember { mutableStateOf<BackupInspectionResult?>(null) }
    var actions by remember { mutableStateOf<Map<Int, ProfileImportAction>>(emptyMap()) }
    var isInspecting by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun analyzeJson(content: String) {
        if (content.isBlank()) {
            errorMessage = "Contenu vide."
            return
        }
        isInspecting = true
        errorMessage = null
        onInspect(content) { result ->
            isInspecting = false
            if (result.isValid) {
                rawJson = content
                inspection = result
                actions = result.profiles.associate { it.sourceProfileId to it.defaultAction }
            } else {
                inspection = null
                errorMessage = result.errorMessage ?: "Fichier de sauvegarde invalide."
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                val content = context.contentResolver.openInputStream(it)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                } ?: ""
                analyzeJson(content)
            } catch (e: Exception) {
                errorMessage = "Erreur de lecture : ${e.localizedMessage ?: "fichier illisible"}"
            }
        }
    }

    val validInspection = inspection?.takeIf { it.isValid }
    val activeImportCount = remember(validInspection, actions) {
        validInspection?.profiles?.count { preview ->
            (actions[preview.sourceProfileId] ?: preview.defaultAction) != ProfileImportAction.SKIP
        } ?: 0
    }

    Dialog(
        onDismissRequest = { if (!isImporting && !isInspecting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (validInspection == null) "Importer une sauvegarde" else "Profils à importer",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (validInspection != null) {
                        TextButton(
                            onClick = {
                                inspection = null
                                rawJson = ""
                                actions = emptyMap()
                                errorMessage = null
                            },
                            enabled = !isImporting,
                            modifier = Modifier.testTag("import_change_file_button")
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Autre", fontSize = 12.sp)
                        }
                    }
                }

                if (validInspection == null) {
                    // Step 1: Select file or paste JSON
                    Text(
                        text = "Les profils déjà présents sur cet appareil restent intacts sauf si vous choisissez de remplacer un profil reconnu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { filePickerLauncher.launch("*/*") },
                        enabled = !isInspecting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("import_pick_file_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isInspecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Choisir un fichier", fontWeight = FontWeight.Bold)
                    }

                    TextButton(
                        onClick = { showPasteField = !showPasteField },
                        modifier = Modifier
                            .align(Alignment.Start)
                            .testTag("import_toggle_paste_button")
                    ) {
                        Text(
                            if (showPasteField) "Masquer le collage manuel" else "Coller un contenu JSON",
                            fontSize = 13.sp
                        )
                    }

                    AnimatedVisibility(visible = showPasteField) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = pasteInput,
                                onValueChange = {
                                    pasteInput = it
                                    errorMessage = null
                                },
                                placeholder = { Text("Collez le contenu de la sauvegarde…") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .testTag("import_paste_input"),
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedButton(
                                onClick = { analyzeJson(pasteInput) },
                                enabled = pasteInput.isNotBlank() && !isInspecting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("import_analyze_paste_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Analyser", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    // Step 2: Smart per-profile preview
                    val subtitle = buildString {
                        append(
                            if (validInspection.profiles.size == 1) "1 profil détecté"
                            else "${validInspection.profiles.size} profils détectés"
                        )
                        if (validInspection.isParametersOnly) append(" • Paramètres seuls")
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(validInspection.profiles, key = { it.sourceProfileId }) { preview ->
                            val selectedAction = actions[preview.sourceProfileId] ?: preview.defaultAction
                            ImportProfilePreviewCard(
                                preview = preview,
                                isParametersOnly = validInspection.isParametersOnly,
                                selectedAction = selectedAction,
                                enabled = !isImporting,
                                onSelectAction = { newAction ->
                                    actions = actions + (preview.sourceProfileId to newAction)
                                }
                            )
                        }
                    }
                }

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isImporting && !isInspecting,
                        modifier = Modifier.testTag("import_cancel_button")
                    ) {
                        Text("Annuler")
                    }

                    if (validInspection != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (activeImportCount == 0 || isImporting) return@Button
                                isImporting = true
                                errorMessage = null
                                onConfirmImport(rawJson, actions) { success, message, firstProfileId ->
                                    isImporting = false
                                    if (success) {
                                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                        onImportSuccess(firstProfileId)
                                        onDismiss()
                                    } else {
                                        errorMessage = message
                                    }
                                }
                            },
                            enabled = activeImportCount > 0 && !isImporting,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("import_confirm_button")
                        ) {
                            if (isImporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Importer ($activeImportCount)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportProfilePreviewCard(
    preview: ImportProfilePreview,
    isParametersOnly: Boolean,
    selectedAction: ProfileImportAction,
    enabled: Boolean,
    onSelectAction: (ProfileImportAction) -> Unit
) {
    val isExistingMatch = preview.matchedLocalProfileId != null
    val isSkipped = selectedAction == ProfileImportAction.SKIP

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSkipped) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            1.dp,
            if (isSkipped) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            } else if (isExistingMatch) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("import_preview_card_${preview.sourceProfileId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = preview.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = if (isParametersOnly) {
                        "Catégories et paramètres"
                    } else {
                        buildList {
                            if (preview.txCount > 0) add("${preview.txCount} op.")
                            if (preview.accountsCount > 0) add("${preview.accountsCount} cpt")
                            if (preview.goalsCount > 0) add("${preview.goalsCount} proj.")
                        }.ifEmpty { listOf("Profil vide") }.joinToString(" • ")
                    }
                    val matchDetail = if (
                        isExistingMatch &&
                        !preview.matchedLocalProfileName.isNullOrBlank() &&
                        !preview.matchedLocalProfileName.equals(preview.name, ignoreCase = true)
                    ) {
                        "$meta • Local : ${preview.matchedLocalProfileName}"
                    } else {
                        meta
                    }
                    Text(
                        text = matchDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isExistingMatch) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = if (isExistingMatch) "Déjà présent" else "Nouveau",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isExistingMatch) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isExistingMatch) {
                    FilterChip(
                        selected = selectedAction == ProfileImportAction.REPLACE_EXISTING,
                        onClick = { onSelectAction(ProfileImportAction.REPLACE_EXISTING) },
                        enabled = enabled,
                        label = { Text("Remplacer", fontSize = 12.sp, maxLines = 1) },
                        modifier = Modifier.testTag("import_action_replace_${preview.sourceProfileId}")
                    )
                    FilterChip(
                        selected = selectedAction == ProfileImportAction.ADD_AS_NEW,
                        onClick = { onSelectAction(ProfileImportAction.ADD_AS_NEW) },
                        enabled = enabled,
                        label = { Text("Copie", fontSize = 12.sp, maxLines = 1) },
                        modifier = Modifier.testTag("import_action_copy_${preview.sourceProfileId}")
                    )
                } else {
                    FilterChip(
                        selected = selectedAction == ProfileImportAction.ADD_AS_NEW,
                        onClick = { onSelectAction(ProfileImportAction.ADD_AS_NEW) },
                        enabled = enabled,
                        label = { Text("Ajouter", fontSize = 12.sp, maxLines = 1) },
                        modifier = Modifier.testTag("import_action_add_${preview.sourceProfileId}")
                    )
                }

                FilterChip(
                    selected = selectedAction == ProfileImportAction.SKIP,
                    onClick = { onSelectAction(ProfileImportAction.SKIP) },
                    enabled = enabled,
                    label = { Text("Ignorer", fontSize = 12.sp, maxLines = 1) },
                    modifier = Modifier.testTag("import_action_skip_${preview.sourceProfileId}")
                )
            }
        }
    }
}
