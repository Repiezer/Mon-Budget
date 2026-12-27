package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.data.Account
import com.example.data.ProjectGoal
import com.example.data.formatAmount
import com.example.data.isDebitCategory
import java.util.Calendar

val monthNames = listOf(
    "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
    "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"
)

fun formatTargetDate(targetDate: String?): String {
    if (targetDate.isNullOrBlank()) return "Non définie"
    val parts = targetDate.split("-")
    if (parts.size >= 2) {
        val year = parts[0]
        val monthIdx = parts[1].toIntOrNull()
        if (monthIdx != null && monthIdx in 1..12) {
            val monthName = monthNames[monthIdx - 1]
            return "$monthName $year"
        }
    }
    return targetDate
}

@Composable
fun GoalsScreen(viewModel: DashboardViewModel) {
    val accounts by viewModel.accounts.collectAsState()
    val goals by viewModel.goals.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val monthlyLivingExpenses = remember(categories) {
        categories.filter { it.isDebitCategory() }.sumOf { it.estimatedBudget }
    }

    var showAccountsDialog by remember { mutableStateOf(false) }
    var selectedGoalForEdit by remember { mutableStateOf<ProjectGoal?>(null) }
    var isAddingNewGoal by remember { mutableStateOf(false) }

    val margin = 0.20
    val fundingResults = remember(accounts, goals) {
        calculateGoalFundings(accounts, goals, margin)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Objectifs et Épargne", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        // Savings Accounts Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Comptes d'Épargne", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    val totalEpargne = accounts.sumOf { it.balance }
                    Text("Total : ${formatAmount(totalEpargne, decimals = false)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                
                if (accounts.isEmpty()) {
                    Text("Aucun compte d'épargne enregistré.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                } else {
                    accounts.forEachIndexed { index, account ->
                        SavingsAccountItem(
                            name = account.name,
                            balance = formatAmount(account.balance, decimals = false),
                            availabilityDate = account.availabilityDate
                        )
                        if (index < accounts.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { showAccountsDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onPrimaryContainer, contentColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gérer / Mettre à jour les comptes", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Margin configuration
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.outline))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Marge projets globale", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Marge de +20 % appliquée à vos projets & provisions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("20 %", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }

        // Projects List
        Text("Projets & provisions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        
        if (goals.isEmpty()) {
            Text("Aucun projet n'a été ajouté.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            fundingResults.forEach { result ->
                ProjectItemCard(
                    fundingResult = result,
                    margin = margin,
                    iconBg = if (isSecurityCushionGoal(result.goal)) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                    onEditClicked = { selectedGoalForEdit = result.goal },
                    onDeleteClicked = { viewModel.deleteProjectGoal(result.goal.id) }
                )
            }
        }
        
        OutlinedButton(
            onClick = { isAddingNewGoal = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Ajouter un projet ou une provision", fontWeight = FontWeight.Bold)
        }
    }

    if (showAccountsDialog) {
        AccountsManagementDialog(
            accounts = accounts,
            onAddAccount = { name, balance, date -> viewModel.upsertAccount(Account(name = name, balance = balance, availabilityDate = date)) },
            onDeleteAccount = { viewModel.deleteAccount(it) },
            onDismiss = { showAccountsDialog = false }
        )
    }

    if (isAddingNewGoal) {
        ProjectGoalDialog(
            goalToEdit = null,
            monthlyLivingExpenses = monthlyLivingExpenses,
            onSaveGoal = { goal ->
                viewModel.upsertProjectGoal(goal)
                isAddingNewGoal = false
            },
            onDeleteGoal = null,
            onDismiss = { isAddingNewGoal = false }
        )
    }

    selectedGoalForEdit?.let { goal ->
        ProjectGoalDialog(
            goalToEdit = goal,
            monthlyLivingExpenses = monthlyLivingExpenses,
            onSaveGoal = { updatedGoal ->
                viewModel.upsertProjectGoal(updatedGoal)
                selectedGoalForEdit = null
            },
            onDeleteGoal = { id ->
                viewModel.deleteProjectGoal(id)
                selectedGoalForEdit = null
            },
            onDismiss = { selectedGoalForEdit = null }
        )
    }
}

@Composable
fun SavingsAccountItem(name: String, balance: String, availabilityDate: String?) {
    val dispoLabel = formatAvailabilityDate(availabilityDate)
    val isImmediate = dispoLabel.contains("Immédiate", ignoreCase = true)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isImmediate) "🟢 Dispo immédiate" else "🔒 Dispo : $dispoLabel",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (isImmediate) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else Color(0xFFD81B60)
                )
            }
        }
        Text(balance, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
fun ProjectItemCard(
    fundingResult: GoalFundingResult,
    margin: Double,
    iconBg: Color,
    onEditClicked: () -> Unit,
    onDeleteClicked: () -> Unit
) {
    val goal = fundingResult.goal
    val totalTarget = fundingResult.totalTargetWithMargin
    val savedAmount = fundingResult.fundedAmount
    val progress = if (totalTarget > 0) (savedAmount / totalTarget).toFloat().coerceIn(0f, 1f) else 0f
    
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditClicked() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(
            if (fundingResult.isBlockedByDate) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            else if (fundingResult.isFullyFunded) Color(0xFF4CAF50)
            else MaterialTheme.colorScheme.outline
        ))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(iconBg, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(goal.emoji.ifBlank { "📌" }, fontSize = 20.sp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(goal.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val recObj = com.example.data.GoalRecurrence.fromCode(goal.recurrence)
                    val recLabel = if (recObj != com.example.data.GoalRecurrence.NONE) recObj.label else null
                    Text("Échéance : ${formatTargetDate(goal.targetDate)}${if (recLabel != null) " • $recLabel" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatAmount(totalTarget, decimals = false), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (margin > 0) {
                            Text("dont ${formatAmount(goal.targetAmount * margin, decimals = false)} de marge", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = onEditClicked) {
                        Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (fundingResult.isBlockedByDate) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.LockClock, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Text(
                                "Non disponible à la date prévue (${formatTargetDate(goal.targetDate)})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Text(
                            "Votre argent sur ${fundingResult.lockedAccountsInfo} est bloqué au-delà de l'échéance du projet. Cet argent ne peut pas être alloué ici et reste réservé pour vos projets plus tard.",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            } else if (fundingResult.isFullyFunded) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFE8F5E9),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("✓ Projet financé à 100%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Financé : ${formatAmount(savedAmount, decimals = false)} (${String.format("%.0f", progress * 100)} %)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                val remainingToFund = maxOf(0.0, totalTarget - savedAmount)
                Text("Reste à financer : ${formatAmount(remainingToFund, decimals = false)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = if (fundingResult.isBlockedByDate) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthYearPicker(
    selectedMonth: Int,
    selectedYear: Int,
    onMonthSelected: (Int) -> Unit,
    onYearSelected: (Int) -> Unit
) {
    var monthExpanded by remember { mutableStateOf(false) }
    var yearExpanded by remember { mutableStateOf(false) }

    val currentCalYear = Calendar.getInstance().get(Calendar.YEAR)
    val minYear = minOf(currentCalYear - 5, selectedYear)
    val maxYear = maxOf(currentCalYear + 120, selectedYear + 10)
    val years = remember(minYear, maxYear) { (minYear..maxYear).toList() }

    var yearInputText by remember(selectedYear) { mutableStateOf(selectedYear.toString()) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Month Dropdown Box
        ExposedDropdownMenuBox(
            expanded = monthExpanded,
            onExpandedChange = { monthExpanded = !monthExpanded },
            modifier = Modifier.weight(1f)
        ) {
            OutlinedTextField(
                value = monthNames.getOrElse(selectedMonth - 1) { "Janvier" },
                onValueChange = {},
                readOnly = true,
                label = { Text("Mois") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                singleLine = true
            )
            ExposedDropdownMenu(
                expanded = monthExpanded,
                onDismissRequest = { monthExpanded = false }
            ) {
                monthNames.forEachIndexed { index, monthName ->
                    DropdownMenuItem(
                        text = { Text(monthName) },
                        onClick = {
                            onMonthSelected(index + 1)
                            monthExpanded = false
                        }
                    )
                }
            }
        }

        // Year Dropdown Box + Direct Text Entry
        ExposedDropdownMenuBox(
            expanded = yearExpanded,
            onExpandedChange = { yearExpanded = !yearExpanded },
            modifier = Modifier.weight(1f)
        ) {
            OutlinedTextField(
                value = yearInputText,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() }.take(4)
                    yearInputText = filtered
                    val parsed = filtered.toIntOrNull()
                    if (parsed != null && parsed in 1900..2999) {
                        onYearSelected(parsed)
                    }
                },
                readOnly = false,
                label = { Text("Année") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = yearExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                singleLine = true
            )
            ExposedDropdownMenu(
                expanded = yearExpanded,
                onDismissRequest = {
                    yearExpanded = false
                    yearInputText = selectedYear.toString()
                }
            ) {
                years.forEach { year ->
                    DropdownMenuItem(
                        text = { Text(year.toString()) },
                        onClick = {
                            onYearSelected(year)
                            yearInputText = year.toString()
                            yearExpanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ProjectGoalDialog(
    goalToEdit: ProjectGoal?,
    monthlyLivingExpenses: Double = 0.0,
    onSaveGoal: (ProjectGoal) -> Unit,
    onDeleteGoal: ((Int) -> Unit)?,
    onDismiss: () -> Unit
) {
    val isCushion = goalToEdit?.let { isSecurityCushionGoal(it) } ?: false
    var name by remember { mutableStateOf(if (isCushion) "Épargne de précaution" else (goalToEdit?.name ?: "")) }
    var targetAmountStr by remember { mutableStateOf(goalToEdit?.targetAmount?.let { if (it > 0) String.format("%.0f", it) else "" } ?: "") }
    var emoji by remember { mutableStateOf(if (isCushion) "🛡️" else (goalToEdit?.emoji?.ifBlank { "📌" } ?: "📌")) }

    val cal = Calendar.getInstance()
    var selectedMonth by remember {
        val initialMonth = goalToEdit?.targetDate?.split("-")?.getOrNull(1)?.toIntOrNull()
        mutableStateOf(initialMonth ?: (cal.get(Calendar.MONTH) + 1))
    }
    var selectedYear by remember {
        val initialYear = goalToEdit?.targetDate?.split("-")?.getOrNull(0)?.toIntOrNull()
        mutableStateOf(initialYear ?: cal.get(Calendar.YEAR))
    }

    val emojis = listOf(
        "🛡️", "🏝️", "🚗", "🏠", "🎓", "💍", "✈️", "👶",
        "🚴", "💻", "🏥", "⛵", "⛺", "🎨", "🎸", "💰",
        "🎁", "🚀", "💎", "🌴", "🏗️", "📌", "🎉", "🎮"
    )

    var recurrenceCode by remember { mutableStateOf(goalToEdit?.recurrence ?: "NONE") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = if (isCushion) DialogProperties(usePlatformDefaultWidth = false) else DialogProperties(),
        modifier = if (isCushion) Modifier.fillMaxWidth(0.92f).widthIn(max = 500.dp) else Modifier,
        title = {
            Text(if (isCushion) "Épargne de précaution" else if (goalToEdit != null) "Modifier le projet / dépense" else "Nouveau projet / dépense")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (!isCushion) {
                    Text("Icône du projet / dépense", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)

                    // Emoji picker grid
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        emojis.chunked(6).forEach { rowEmojis ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowEmojis.forEach { em ->
                                    FilterChip(
                                        selected = (emoji == em),
                                        onClick = { emoji = em },
                                        label = { Text(em, fontSize = 14.sp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    Column {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nom du projet / dépense *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Exemples : Chauffage, Révision auto, Vacances, Cadeaux Noël...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Text("Récurrence (pour dépenses renouvelables) :", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.data.GoalRecurrence.values().forEach { rec ->
                            FilterChip(
                                selected = (recurrenceCode == rec.code),
                                onClick = { recurrenceCode = rec.code },
                                label = { Text(rec.label, fontSize = 12.sp) }
                            )
                        }
                    }
                } else {
                    CushionTierQuickPicker(
                        monthlyLivingExpenses = monthlyLivingExpenses,
                        currentAmount = targetAmountStr.replace(',', '.').toDoubleOrNull(),
                        onSelectAmount = { targetAmountStr = it.toLong().toString() }
                    )
                }

                OutlinedTextField(
                    value = targetAmountStr,
                    onValueChange = { targetAmountStr = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Montant cible (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    suffix = { Text("€", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                if (!isCushion) {
                    Text(
                        "Échéance prévue",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )

                    MonthYearPicker(
                        selectedMonth = selectedMonth,
                        selectedYear = selectedYear,
                        onMonthSelected = { selectedMonth = it },
                        onYearSelected = { selectedYear = it }
                    )
                } else {
                    Text(
                        text = "🛡️ Prioritaire et sans échéance.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            val parsedAmount = targetAmountStr.replace(',', '.').toDoubleOrNull()
            val isValidName = isCushion || name.trim().isNotEmpty()
            val isValidAmount = if (isCushion) (parsedAmount != null && parsedAmount >= 0.0) else (parsedAmount != null && parsedAmount > 0.0)
            Button(
                onClick = {
                    if (isValidName && isValidAmount && parsedAmount != null) {
                        val formattedDate = if (isCushion) null else "%04d-%02d".format(selectedYear, selectedMonth)
                        val goalToSave = ProjectGoal(
                            id = goalToEdit?.id ?: 0,
                            name = if (isCushion) "Épargne de précaution" else name.trim(),
                            currentAmount = goalToEdit?.currentAmount ?: 0.0,
                            targetAmount = parsedAmount,
                            emoji = if (isCushion) "🛡️" else emoji,
                            targetDate = formattedDate,
                            recurrence = if (isCushion) null else recurrenceCode
                        )
                        onSaveGoal(goalToSave)
                    }
                },
                enabled = isValidName && isValidAmount
            ) {
                Text(if (goalToEdit != null) "Enregistrer" else "Créer le projet")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (goalToEdit != null && onDeleteGoal != null && !isCushion) {
                    TextButton(
                        onClick = { onDeleteGoal(goalToEdit.id) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Supprimer")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Annuler")
                }
            }
        }
    )
}

@Composable
fun AccountsManagementDialog(
    accounts: List<Account>,
    onAddAccount: (String, Double, String?) -> Unit,
    onDeleteAccount: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var accountName by remember { mutableStateOf("") }
    var accountBalance by remember { mutableStateOf("") }
    var isImmediate by remember { mutableStateOf(true) }

    val cal = Calendar.getInstance()
    var selectedMonth by remember { mutableStateOf(cal.get(Calendar.MONTH) + 1) }
    var selectedYear by remember { mutableStateOf(cal.get(Calendar.YEAR)) }

    fun populateForEdit(acc: Account) {
        editingAccount = acc
        accountName = acc.name
        accountBalance = acc.balance.toString()
        val formattedDate = acc.availabilityDate
        if (formattedDate.isNullOrBlank() || formattedDate.equals("Immédiate", ignoreCase = true)) {
            isImmediate = true
        } else {
            isImmediate = false
            val parts = formattedDate.split("-")
            if (parts.size >= 2) {
                selectedYear = parts[0].toIntOrNull() ?: cal.get(Calendar.YEAR)
                selectedMonth = parts[1].toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)
            }
        }
    }

    fun resetForm() {
        editingAccount = null
        accountName = ""
        accountBalance = ""
        isImmediate = true
        selectedMonth = cal.get(Calendar.MONTH) + 1
        selectedYear = cal.get(Calendar.YEAR)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Comptes d'Épargne & Disponibilités")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                // List of existing accounts
                if (accounts.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Vos comptes actuels (cliquez pour modifier) :", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        
                        accounts.forEach { account ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (editingAccount?.id == account.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { populateForEdit(account) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(account.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(formatAmount(account.balance, decimals = false), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                            val dispoLabel = formatAvailabilityDate(account.availabilityDate)
                                            val imm = dispoLabel.contains("Immédiate", ignoreCase = true)
                                            Text(if (imm) "• Dispo immédiate" else "• 🔒 Dispo : $dispoLabel", style = MaterialTheme.typography.labelSmall, color = if (imm) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFD81B60))
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { populateForEdit(account) }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Modifier", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { onDeleteAccount(account.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Supprimer", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }

                // Form to Add or Edit Account
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (editingAccount != null) "Modifier '${editingAccount?.name}'" else "Ajouter un nouveau compte d'épargne",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = accountName,
                        onValueChange = { accountName = it },
                        label = { Text("Nom du compte (ex: Livret A, PEL, LDD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = accountBalance,
                        onValueChange = { input ->
                            accountBalance = input.filter { it.isDigit() || it == '.' || it == ',' }
                        },
                        label = { Text("Solde disponible (€)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Date de disponibilité des fonds", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                    // Availability Toggle Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = isImmediate,
                            onClick = { isImmediate = true },
                            label = { Text("🟢 Immédiate", fontWeight = FontWeight.SemiBold) }
                        )
                        FilterChip(
                            selected = !isImmediate,
                            onClick = { isImmediate = false },
                            label = { Text("🔒 Date future", fontWeight = FontWeight.SemiBold) }
                        )
                    }

                    if (!isImmediate) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Text("Sélectionnez le mois/année de déblocage :", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            
                            MonthYearPicker(
                                selectedMonth = selectedMonth,
                                selectedYear = selectedYear,
                                onMonthSelected = { selectedMonth = it },
                                onYearSelected = { selectedYear = it }
                            )

                            // Quick relative date shortcut chips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SuggestionChip(
                                    onClick = {
                                        val now = Calendar.getInstance()
                                        now.add(Calendar.MONTH, 6)
                                        selectedMonth = now.get(Calendar.MONTH) + 1
                                        selectedYear = now.get(Calendar.YEAR)
                                    },
                                    label = { Text("+6 mois", fontSize = 11.sp) }
                                )
                                SuggestionChip(
                                    onClick = {
                                        val now = Calendar.getInstance()
                                        now.add(Calendar.YEAR, 1)
                                        selectedMonth = now.get(Calendar.MONTH) + 1
                                        selectedYear = now.get(Calendar.YEAR)
                                    },
                                    label = { Text("+1 an", fontSize = 11.sp) }
                                )
                                SuggestionChip(
                                    onClick = {
                                        val now = Calendar.getInstance()
                                        now.add(Calendar.YEAR, 2)
                                        selectedMonth = now.get(Calendar.MONTH) + 1
                                        selectedYear = now.get(Calendar.YEAR)
                                    },
                                    label = { Text("+2 ans", fontSize = 11.sp) }
                                )
                                SuggestionChip(
                                    onClick = {
                                        val now = Calendar.getInstance()
                                        now.add(Calendar.YEAR, 5)
                                        selectedMonth = now.get(Calendar.MONTH) + 1
                                        selectedYear = now.get(Calendar.YEAR)
                                    },
                                    label = { Text("+5 ans", fontSize = 11.sp) }
                                )
                            }
                        }
                    } else {
                        Text(
                            "💡 Les fonds sans date sont disponibles immédiatement pour n'importe quel projet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (editingAccount != null) {
                            OutlinedButton(
                                onClick = { resetForm() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Annuler")
                            }
                        }

                        val parsedBal = accountBalance.replace(',', '.').toDoubleOrNull()
                        val isBalValid = parsedBal != null && parsedBal >= 0.0
                        Button(
                            onClick = {
                                if (accountName.isNotBlank() && isBalValid && parsedBal != null) {
                                    val dateToSave = if (isImmediate) null else "%04d-%02d".format(selectedYear, selectedMonth)
                                    onAddAccount(accountName.trim(), parsedBal, dateToSave)
                                    resetForm()
                                }
                            },
                            enabled = accountName.isNotBlank() && isBalValid,
                            modifier = Modifier.weight(1.5f)
                        ) {
                            Text(if (editingAccount != null) "Mettre à jour" else "Enregistrer le compte")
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
