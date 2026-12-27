package com.example.ui

import android.net.Uri
import com.example.data.isDebitCategory
import com.example.data.isCreditCategory
import com.example.data.isSavingsCategory
import com.example.data.isLikelySavingsCategoryName
import com.example.data.toDbTypeString
import com.example.data.isOutflow
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.CardManager
import com.example.data.Account
import com.example.data.Category
import com.example.data.CategoryType
import com.example.data.EmpiricalRule
import com.example.data.ProjectGoal
import com.example.data.UserProfile
import com.example.data.formatAmount
import com.example.data.getCategoryType
import com.example.ui.theme.ThemePreferences
import java.util.Calendar

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    driveBackupViewModel: GoogleDriveBackupViewModel? = null,
    onStartNewProfile: () -> Unit = {}
) {
    val context = LocalContext.current
    val selectedTheme by ThemePreferences.selectedTheme.collectAsState()
    val profiles by viewModel.profiles.collectAsState()
    val activeProfile by viewModel.activeProfile.collectAsState()
    val activeProfileId by viewModel.activeProfileId.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val rules by viewModel.rules.collectAsState()
    val driveState by driveBackupViewModel?.uiState?.collectAsState() ?: remember { mutableStateOf(DriveBackupUiState()) }
    var showDriveRestoreDialog by remember { mutableStateOf(false) }

    var showCategoryDialog by remember { mutableStateOf(false) }
    var selectedCategoryForEdit by remember { mutableStateOf<Category?>(null) }
    var showRuleListDialog by remember { mutableStateOf(false) }
    var showRuleDialog by remember { mutableStateOf(false) }
    var selectedRuleForEdit by remember { mutableStateOf<EmpiricalRule?>(null) }
    var showProfilesDialog by remember { mutableStateOf(false) }
    var showCardManagementDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Paramètres & Configuration", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        // 0. Profils Utilisateurs
        OutlinedCard(
            onClick = { showProfilesDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (!activeProfile?.photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = activeProfile?.photoUri,
                            contentDescription = "Photo de profil",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Column {
                        Text("Gestion des Profils", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${profiles.size} profil(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = { showProfilesDialog = true },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gérer", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 0a. Thème de couleur
        OutlinedCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_theme_card"),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Thème",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                ThemeColorPickerRow(
                    selectedTheme = selectedTheme,
                    onSelectTheme = { ThemePreferences.setTheme(context, it) }
                )
            }
        }

        // 0b. Modules du profil actif (Épargne & Projets)
        activeProfile?.let { prof ->
            val savingsOn = prof.enableSavings
            val goalsOn = prof.isGoalsEnabled
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Modules du profil",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                "Comptes épargne",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Livrets, soldes et historique",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = savingsOn,
                            onCheckedChange = { checked ->
                                viewModel.updateProfile(
                                    prof.copy(
                                        enableSavings = checked,
                                        enableGoals = if (checked) prof.enableGoals else false
                                    )
                                )
                            },
                            modifier = Modifier.testTag("profile_toggle_savings")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                "Projets & précaution",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (savingsOn) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                            Text(
                                if (savingsOn) "Objectifs et épargne mensuelle" else "Nécessite les comptes épargne",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (savingsOn) 1f else 0.6f)
                            )
                        }
                        Switch(
                            checked = goalsOn,
                            enabled = savingsOn,
                            onCheckedChange = { checked ->
                                viewModel.updateProfile(prof.copy(enableGoals = checked))
                                if (checked) {
                                    viewModel.ensureSafetyCushionGoal(prof.id)
                                }
                            },
                            modifier = Modifier.testTag("profile_toggle_goals")
                        )
                    }
                }
            }
        }

        // 1. Catégories & Budgets
        OutlinedCard(
            onClick = { showCategoryDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Catégories & Budgets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${categories.size} catégorie(s) configurée(s) • Revenus & Dépenses",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showCategoryDialog = true },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gérer les catégories", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 2. Règles de catégorisation par défaut
        OutlinedCard(
            onClick = { showRuleListDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Règles de Catégorisation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${rules.size} règle(s) enregistrée(s) • Association automatique mots-clés/expressions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showRuleListDialog = true },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gérer les règles", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Cartes bancaires (noms personnalisés par profil)
        OutlinedCard(
            onClick = { showCardManagementDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Cartes Bancaires", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Personnaliser les noms de cartes pour le profil actif",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showCardManagementDialog = true },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gérer les cartes", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 6. Sauvegarde & Restauration
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Sauvegarde & Restauration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                if (driveBackupViewModel != null) {
                    GoogleDriveBackupSection(
                        state = driveState,
                        onConnect = { driveBackupViewModel.connectForBackup() },
                        onBackupNow = { driveBackupViewModel.backupNow(activeProfileId ?: 0) },
                        onOpenRestore = {
                            driveBackupViewModel.refreshBackups()
                            showDriveRestoreDialog = true
                        },
                        onToggleAutoBackup = { enabled -> driveBackupViewModel.setAutoBackupEnabled(enabled) },
                        onDisconnect = { driveBackupViewModel.disconnect() }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }

                Text(
                    "Sauvegarde locale",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showExportDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("local_export_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Exporter", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("local_restore_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Importer", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (showDriveRestoreDialog && driveBackupViewModel != null) {
        DriveRestoreDialog(
            state = driveState,
            requireOverwriteConfirmation = true,
            onRefresh = { driveBackupViewModel.refreshBackups() },
            onRestoreEntry = { entry ->
                driveBackupViewModel.restoreBackup(entry) { success, msg, firstPid ->
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                    if (success) {
                        if (firstPid != null && firstPid > 0) {
                            viewModel.setActiveProfileId(firstPid)
                        }
                        showDriveRestoreDialog = false
                    }
                }
            },
            onDismiss = { showDriveRestoreDialog = false }
        )
    }

    // Dialogs
    if (showProfilesDialog) {
        ProfileManagementDialog(
            profiles = profiles,
            activeProfileId = activeProfileId,
            onSelectProfile = { id -> viewModel.setActiveProfileId(id) },
            onUpdateProfile = { updated -> viewModel.updateProfile(updated) },
            onStartNewProfile = {
                showProfilesDialog = false
                onStartNewProfile()
            },
            onCreateDemoProfile = { type ->
                viewModel.createDemoProfile(type, context)
            },
            onDeleteProfile = { id -> viewModel.deleteProfile(id) },
            onDismiss = { showProfilesDialog = false }
        )
    }

    if (showExportDialog) {
        SelectiveExportBackupDialog(
            profiles = profiles,
            activeProfileId = activeProfileId,
            onExport = { selectedIds, isParamOnly, onResult ->
                if (isParamOnly) {
                    viewModel.exportParametersJson(selectedProfileIds = selectedIds, onResult = onResult)
                } else {
                    viewModel.exportBackupJson(selectedProfileIds = selectedIds, onResult = onResult)
                }
            },
            onDismiss = { showExportDialog = false }
        )
    }

    if (showImportDialog) {
        SmartImportBackupDialog(
            onInspect = { jsonStr, onResult -> viewModel.inspectBackupJson(jsonStr, onResult) },
            onConfirmImport = { jsonStr, actionsMap, onResult ->
                viewModel.importBackupSmart(jsonStr, actionsMap, onResult)
            },
            onImportSuccess = { firstProfileId ->
                if (firstProfileId != null && firstProfileId > 0) {
                    viewModel.setActiveProfileId(firstProfileId)
                }
            },
            onDismiss = { showImportDialog = false }
        )
    }

    if (showCardManagementDialog) {
        CardManagementDialog(
            profileId = activeProfileId ?: 0,
            onDismiss = { showCardManagementDialog = false }
        )
    }

    if (showCategoryDialog) {
        CategoryManagementDialog(
            categoryToEdit = selectedCategoryForEdit,
            categories = categories,
            onSaveCategory = { cat ->
                viewModel.upsertCategory(cat)
                selectedCategoryForEdit = null
            },
            onDeleteCategory = { viewModel.deleteCategory(it) },
            onDismiss = {
                showCategoryDialog = false
                selectedCategoryForEdit = null
            }
        )
    }

    if (showRuleListDialog) {
        RuleManagementDialog(
            rules = rules,
            categories = categories,
            onAddRule = {
                selectedRuleForEdit = null
                showRuleDialog = true
            },
            onEditRule = { rule ->
                selectedRuleForEdit = rule
                showRuleDialog = true
            },
            onDeleteRule = { viewModel.deleteRule(it) },
            onDismiss = { showRuleListDialog = false }
        )
    }

    if (showRuleDialog) {
        AddRuleDialog(
            ruleToEdit = selectedRuleForEdit,
            categories = categories,
            onSaveRule = { keyword, catId, ruleId ->
                viewModel.upsertRule(keyword, catId, ruleId)
                showRuleDialog = false
                selectedRuleForEdit = null
            },
            onDismiss = {
                showRuleDialog = false
                selectedRuleForEdit = null
            }
        )
    }
}

@Composable
fun CardManagementDialog(
    profileId: Int,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var cardMap by remember { mutableStateOf(CardManager.getAllCards(context, profileId)) }
    var cardDigits by remember { mutableStateOf("") }
    var cardAlias by remember { mutableStateOf("") }
    var editingDigits by remember { mutableStateOf<String?>(null) }

    val cleanDigits = cardDigits.trim()
    val cleanAlias = cardAlias.trim()
    val isValidInput = cleanDigits.length >= 4 && cleanAlias.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CreditCard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Gestion des cartes bancaires", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Associez un nom personnalisé à vos cartes bancaires (4 derniers chiffres) pour ce profil :",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = cardDigits,
                    onValueChange = { cardDigits = it.take(6) },
                    label = { Text("4 derniers chiffres (ex: 3245)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = cardAlias,
                    onValueChange = { cardAlias = it },
                    label = { Text("Nom personnalisé (ex: Carte Marie)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        if (isValidInput) {
                            CardManager.setCardName(context, profileId, cleanDigits, cleanAlias)
                            cardMap = CardManager.getAllCards(context, profileId)
                            cardDigits = ""
                            cardAlias = ""
                            editingDigits = null
                        }
                    },
                    enabled = isValidInput,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (editingDigits != null) "Mettre à jour" else "Enregistrer la carte")
                }

                HorizontalDivider()

                Text("Cartes enregistrées pour ce profil :", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)

                if (cardMap.isEmpty()) {
                    Text("Aucune carte enregistrée pour le moment.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    cardMap.forEach { (digits, alias) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text("CB *$digits", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("➔ $alias", style = MaterialTheme.typography.bodyMedium)
                            }
                            Row {
                                IconButton(onClick = {
                                    cardDigits = digits
                                    cardAlias = alias
                                    editingDigits = digits
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = {
                                    CardManager.deleteCardName(context, profileId, digits)
                                    cardMap = CardManager.getAllCards(context, profileId)
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}

@Composable
fun CategoryManagementDialog(
    categoryToEdit: Category? = null,
    categories: List<Category>,
    onSaveCategory: (Category) -> Unit,
    onDeleteCategory: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var editingCategory by remember { mutableStateOf(categoryToEdit) }
    var showForm by remember { mutableStateOf(categoryToEdit != null) }
    var newCategoryName by remember { mutableStateOf(categoryToEdit?.name ?: "") }
    var selectedType by remember { mutableStateOf(categoryToEdit?.getCategoryType() ?: CategoryType.DEBIT) }
    var hasUserPickedType by remember { mutableStateOf(categoryToEdit != null) }
    var estimatedBudgetStr by remember { mutableStateOf(categoryToEdit?.estimatedBudget?.let { if (it > 0) it.toString() else "" } ?: "") }
    var coeffStr by remember { mutableStateOf(categoryToEdit?.coefficient?.toString() ?: "1.0") }

    fun startEditing(cat: Category) {
        editingCategory = cat
        newCategoryName = cat.name
        selectedType = cat.getCategoryType()
        hasUserPickedType = true
        estimatedBudgetStr = if (cat.estimatedBudget > 0) cat.estimatedBudget.toString() else ""
        coeffStr = cat.coefficient.toString()
        showForm = true
    }

    fun startNewCategory() {
        editingCategory = null
        newCategoryName = ""
        selectedType = CategoryType.DEBIT
        hasUserPickedType = false
        estimatedBudgetStr = ""
        coeffStr = "1.0"
        showForm = true
    }

    fun resetForm() {
        editingCategory = null
        newCategoryName = ""
        selectedType = CategoryType.DEBIT
        hasUserPickedType = false
        estimatedBudgetStr = ""
        coeffStr = "1.0"
        showForm = false
    }

    val cleanName = newCategoryName.trim()
    val parsedBudget = estimatedBudgetStr.replace(',', '.').toDoubleOrNull()
    val isBudgetValid = parsedBudget != null && parsedBudget > 0.0
    val isDuplicateName = categories.any { it.id != editingCategory?.id && it.name.trim().equals(cleanName, ignoreCase = true) }
    val canSubmit = cleanName.isNotBlank() && isBudgetValid && !isDuplicateName

    val revenueCategories = remember(categories) {
        categories.filter { it.isCreditCategory() }.sortedByDescending { it.estimatedBudget }
    }
    val expenseCategories = remember(categories) {
        categories.filter { it.isDebitCategory() }.sortedByDescending { it.estimatedBudget }
    }
    val savingsCategories = remember(categories) {
        categories.filter { it.isSavingsCategory() }.sortedByDescending { it.estimatedBudget }
    }

    val totalRevenues = remember(categories) {
        categories.filter { it.isCreditCategory() }.sumOf { it.estimatedBudget }
    }
    val totalExpenses = remember(categories) {
        categories.filter { it.isDebitCategory() }.sumOf { it.estimatedBudget }
    }
    val totalSavings = remember(categories) {
        categories.filter { it.isSavingsCategory() }.sumOf { it.estimatedBudget }
    }
    val checkingNetBalance = totalRevenues - totalExpenses - totalSavings
    val savingsCapacity = totalRevenues - totalExpenses

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Catégories & Budgets", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                // Total Summary Card (Revenus, Dépenses, Épargne, Solde)
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Résumé des budgets mensuels",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("📈 Total Revenus :", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "+${formatAmount(totalRevenues)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2E7D32)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("📉 Total Dépenses :", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "-${formatAmount(totalExpenses)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (totalSavings > 0.0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("💰 Épargne programmée :", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    formatAmount(totalSavings),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1565C0)
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (totalSavings > 0.0) "💳 Reste compte courant :" else "⚖️ Solde prévisionnel :",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (checkingNetBalance >= 0) "+${formatAmount(checkingNetBalance)}" else formatAmount(checkingNetBalance),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (checkingNetBalance >= 0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
                            )
                        }
                        if (totalSavings > 0.0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "🎯 Capacité d'épargne :",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    if (savingsCapacity >= 0) "+${formatAmount(savingsCapacity)}" else formatAmount(savingsCapacity),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (savingsCapacity >= 0) Color(0xFF1565C0) else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                // Add Category Button
                if (!showForm) {
                    Button(
                        onClick = { startNewCategory() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ajouter une catégorie", fontWeight = FontWeight.Bold)
                    }
                }

                // Creation/Edition Form Card
                if (showForm) {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (editingCategory != null) "Modifier : ${editingCategory?.name}" else "Nouvelle catégorie",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Type de budget :", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedType == CategoryType.DEBIT,
                                        onClick = {
                                            selectedType = CategoryType.DEBIT
                                            hasUserPickedType = true
                                        },
                                        label = {
                                            Text(
                                                "Dépense",
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                fontWeight = if (selectedType == CategoryType.DEBIT) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("category_type_debit")
                                    )
                                    FilterChip(
                                        selected = selectedType == CategoryType.SAVINGS,
                                        onClick = {
                                            selectedType = CategoryType.SAVINGS
                                            hasUserPickedType = true
                                        },
                                        label = {
                                            Text(
                                                "Épargne",
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                fontWeight = if (selectedType == CategoryType.SAVINGS) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("category_type_savings")
                                    )
                                    FilterChip(
                                        selected = selectedType == CategoryType.CREDIT,
                                        onClick = {
                                            selectedType = CategoryType.CREDIT
                                            hasUserPickedType = true
                                        },
                                        label = {
                                            Text(
                                                "Revenu",
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                fontWeight = if (selectedType == CategoryType.CREDIT) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("category_type_credit")
                                    )
                                }
                                if (selectedType == CategoryType.SAVINGS) {
                                    Text(
                                        text = "Déduit du compte courant, compté dans votre capacité d'épargne.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF1565C0)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = newCategoryName,
                                onValueChange = { typed ->
                                    newCategoryName = typed
                                    if (!hasUserPickedType && isLikelySavingsCategoryName(typed)) {
                                        selectedType = CategoryType.SAVINGS
                                    }
                                },
                                label = { Text("Nom de la catégorie *") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                isError = isDuplicateName,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (isDuplicateName) {
                                Text(
                                    text = "Une catégorie portant ce nom existe déjà.",
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedTextField(
                                value = estimatedBudgetStr,
                                onValueChange = { estimatedBudgetStr = it },
                                label = { Text("Budget mensuel (€) *") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                isError = estimatedBudgetStr.isNotBlank() && !isBudgetValid,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (estimatedBudgetStr.isBlank() || !isBudgetValid) {
                                Text(
                                    text = "Saisissez un montant positif (ex: 1000 pour un loyer, 400 pour de l'épargne).",
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 11.sp
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { resetForm() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Annuler")
                                }

                                Button(
                                    onClick = {
                                        val budget = parsedBudget ?: 0.0
                                        val coeff = coeffStr.replace(',', '.').toDoubleOrNull() ?: 1.0
                                        if (canSubmit) {
                                            val catToSave = editingCategory?.copy(
                                                name = cleanName,
                                                isSuperficial = false,
                                                estimatedBudget = budget,
                                                coefficient = coeff,
                                                categoryType = selectedType.toDbTypeString(),
                                                isDebitBudget = selectedType.isOutflow()
                                            ) ?: Category(
                                                name = cleanName,
                                                isSuperficial = false,
                                                estimatedBudget = budget,
                                                coefficient = coeff,
                                                categoryType = selectedType.toDbTypeString(),
                                                isDebitBudget = selectedType.isOutflow()
                                            )
                                            onSaveCategory(catToSave)
                                            resetForm()
                                        }
                                    },
                                    enabled = canSubmit,
                                    modifier = Modifier.weight(1.5f)
                                ) {
                                    Text(if (editingCategory != null) "Mettre à jour" else "Enregistrer")
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // List of Categories
                Text(
                    text = "📈 REVENUS (${revenueCategories.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2E7D32)
                )

                if (revenueCategories.isEmpty()) {
                    Text("Aucune catégorie de revenu paramétrée.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    revenueCategories.forEach { category ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(category.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "+${formatAmount(category.estimatedBudget)} / mois",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF2E7D32)
                                )
                            }
                            Row {
                                IconButton(onClick = { startEditing(category) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteCategory(category.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "📉 DÉPENSES (${expenseCategories.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )

                if (expenseCategories.isEmpty()) {
                    Text("Aucune catégorie de dépense paramétrée.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    expenseCategories.forEach { category ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(category.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "-${formatAmount(category.estimatedBudget)} / mois",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Row {
                                IconButton(onClick = { startEditing(category) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteCategory(category.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "💰 ÉPARGNE (${savingsCategories.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1565C0)
                )

                if (savingsCategories.isEmpty()) {
                    Text("Aucune épargne programmée.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    savingsCategories.forEach { category ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(category.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${formatAmount(category.estimatedBudget)} / mois",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1565C0)
                                )
                            }
                            Row {
                                IconButton(onClick = { startEditing(category) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteCategory(category.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}

@Composable
fun RuleManagementDialog(
    rules: List<EmpiricalRule>,
    categories: List<Category>,
    onAddRule: () -> Unit,
    onEditRule: (EmpiricalRule) -> Unit,
    onDeleteRule: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val distinctRules = remember(rules) {
        rules.distinctBy { it.keyword.trim().uppercase() }.sortedBy { it.keyword.trim().uppercase() }
    }
    val filteredRules = remember(distinctRules, searchQuery) {
        if (searchQuery.isBlank()) distinctRules
        else distinctRules.filter { it.keyword.contains(searchQuery.trim(), ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Règles de catégorisation", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(
                    onClick = onAddRule,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Nouvelle règle", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Les règles associent automatiquement des mots-clés ou expressions (ex: CARREFOUR MARKET, UBER EATS) à une catégorie.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (rules.size > 5) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Rechercher une règle...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                if (filteredRules.isEmpty()) {
                    Text(
                        if (rules.isEmpty()) "Aucune règle enregistrée." else "Aucune règle ne correspond à votre recherche.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    filteredRules.forEach { rule ->
                        val matchedCatName = categories.firstOrNull { it.id == rule.categoryId }?.name ?: "Catégorie #${rule.categoryId}"
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        "\"${rule.keyword}\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "➔ $matchedCatName",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onEditRule(rule) }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onDeleteRule(rule.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}

@Composable
fun AddRuleDialog(
    ruleToEdit: EmpiricalRule? = null,
    categories: List<Category>,
    onSaveRule: (keyword: String, categoryId: Int, ruleId: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var keyword by remember { mutableStateOf(ruleToEdit?.keyword ?: "") }
    var selectedCategoryId by remember { mutableStateOf(ruleToEdit?.categoryId ?: categories.firstOrNull()?.id ?: 0) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (ruleToEdit != null) "Modifier la règle" else "Nouvelle règle de catégorisation") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text("Mots-clés ou expression (ex: CARREFOUR MARKET, UBER EATS)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Catégorie associée :", style = MaterialTheme.typography.labelLarge)

                Box {
                    val currentCatName = categories.firstOrNull { it.id == selectedCategoryId }?.name ?: "Sélectionner"
                    OutlinedButton(
                        onClick = { categoryDropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(currentCatName)
                    }

                    DropdownMenu(
                        expanded = categoryDropdownExpanded,
                        onDismissRequest = { categoryDropdownExpanded = false }
                    ) {
                        if (categories.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Aucune catégorie existante", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                onClick = { categoryDropdownExpanded = false }
                            )
                        } else {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = {
                                        selectedCategoryId = cat.id
                                        categoryDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (keyword.isNotBlank() && selectedCategoryId != 0) {
                        onSaveRule(keyword.trim().uppercase(), selectedCategoryId, ruleToEdit?.id ?: 0)
                    }
                }
            ) {
                Text(if (ruleToEdit != null) "Mettre à jour" else "Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@Composable
fun ProfileManagementDialog(
    profiles: List<UserProfile>,
    activeProfileId: Int?,
    onSelectProfile: (Int) -> Unit,
    onUpdateProfile: (UserProfile) -> Unit,
    onStartNewProfile: () -> Unit,
    onCreateDemoProfile: ((DemoProfileType) -> Unit)? = null,
    onDeleteProfile: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var profileToDelete by remember { mutableStateOf<UserProfile?>(null) }
    var profileToEdit by remember { mutableStateOf<UserProfile?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Gestion des profils",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Basculez d'un profil à un autre en cliquant dessus. Modifiez le nom et la photo avec l'icône crayon.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    profiles.forEach { profile ->
                        val isActive = (profile.id == activeProfileId)
                        Surface(
                            onClick = { onSelectProfile(profile.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = if (isActive) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (!profile.photoUri.isNullOrBlank()) {
                                        AsyncImage(
                                            model = profile.photoUri,
                                            contentDescription = "Photo de profil",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.Person,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp),
                                                tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            profile.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isActive) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    "Profil actif",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        } else {
                                            Text(
                                                "Toucher pour activer",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { profileToEdit = profile },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Modifier le profil",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { profileToDelete = profile },
                                        enabled = profiles.size > 1,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Supprimer",
                                            tint = if (profiles.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Button(
                    onClick = {
                        onDismiss()
                        onStartNewProfile()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Nouveau profil", fontWeight = FontWeight.Bold)
                }

                if (onCreateDemoProfile != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "Créer un profil de test / démo :",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        DemoProfileType.values().forEach { type ->
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onCreateDemoProfile(type)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(type.emoji, fontSize = 22.sp)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                type.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    type.tag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            type.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 14.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )

    profileToEdit?.let { p ->
        EditProfileDialog(
            profile = p,
            allProfiles = profiles,
            onDismiss = { profileToEdit = null },
            onSave = { updated ->
                onUpdateProfile(updated)
                profileToEdit = null
            }
        )
    }

    profileToDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { profileToDelete = null },
            title = { Text("Confirmer la suppression") },
            text = { Text("Êtes-vous sûr de vouloir supprimer le profil \"${p.name}\" ? Toutes les données associées (catégories, transactions, projets, comptes) seront définitivement supprimées.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProfile(p.id)
                        profileToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Supprimer tout")
                }
            },
            dismissButton = {
                TextButton(onClick = { profileToDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
fun EditProfileDialog(
    profile: UserProfile,
    allProfiles: List<UserProfile>,
    onDismiss: () -> Unit,
    onSave: (UserProfile) -> Unit
) {
    var name by remember(profile) { mutableStateOf(profile.name) }
    var photoUri by remember(profile) { mutableStateOf(profile.photoUri) }
    var enableSavings by remember(profile) { mutableStateOf(profile.enableSavings) }
    var enableGoals by remember(profile) { mutableStateOf(profile.isGoalsEnabled) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    if (pendingCropUri != null) {
        PhotoCropperDialog(
            imageUri = pendingCropUri!!,
            onDismiss = { pendingCropUri = null },
            onCropConfirmed = { croppedUriString ->
                photoUri = croppedUriString
                pendingCropUri = null
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Modifier le profil",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Interactive avatar picker
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (!photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUri,
                            contentDescription = "Photo de profil",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(52.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.AddAPhoto,
                            contentDescription = "Changer la photo",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (photoUri.isNullOrBlank()) "Ajouter une photo" else "Changer la photo", fontSize = 12.sp)
                    }

                    if (!photoUri.isNullOrBlank()) {
                        TextButton(
                            onClick = { photoUri = null },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Supprimer", fontSize = 12.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text("Nom du profil") },
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = {
                        if (errorMessage != null) {
                            Text(errorMessage!!, color = MaterialTheme.colorScheme.error)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Comptes épargne", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Switch(
                                checked = enableSavings,
                                onCheckedChange = { checked ->
                                    enableSavings = checked
                                    if (!checked) enableGoals = false
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Projets & précaution",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (enableSavings) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                            Switch(
                                checked = enableSavings && enableGoals,
                                enabled = enableSavings,
                                onCheckedChange = { checked -> enableGoals = checked }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        errorMessage = "Le nom ne peut pas être vide"
                        return@Button
                    }
                    val isDuplicate = allProfiles.any {
                        it.id != profile.id && it.name.trim().equals(trimmed, ignoreCase = true)
                    }
                    if (isDuplicate) {
                        errorMessage = "Un autre profil porte déjà ce nom"
                        return@Button
                    }
                    onSave(
                        profile.copy(
                            name = trimmed,
                            photoUri = photoUri,
                            enableSavings = enableSavings,
                            enableGoals = enableSavings && enableGoals
                        )
                    )
                }
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

