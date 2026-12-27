package com.example.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.data.Account
import com.example.data.AccountTranche
import com.example.data.getTranches
import com.example.data.withTranches
import com.example.data.formatAmount
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun formatDisplayDateTime(dateStr: String): String {
    if (dateStr.isBlank() || dateStr == "Non renseignée") return "Non renseignée"

    val monthNamesFr = listOf(
        "janvier", "février", "mars", "avril", "mai", "juin",
        "juillet", "août", "septembre", "octobre", "novembre", "décembre"
    )

    val regex = Regex("""^(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})(?:[\sT]+(\d{1,2}):(\d{2}))?""")
    val match = regex.find(dateStr.trim())
    if (match != null) {
        val y = match.groupValues[1].toInt()
        val m = match.groupValues[2].toInt()
        val d = match.groupValues[3].toInt()
        val monthName = monthNamesFr.getOrElse(m - 1) { "mois" }
        val hourStr = match.groupValues[4]
        val minStr = match.groupValues[5]

        return if (hourStr.isNotEmpty() && minStr.isNotEmpty()) {
            "$d $monthName $y - ${hourStr.toInt()}:$minStr"
        } else {
            "$d $monthName $y"
        }
    }

    return dateStr
}

fun parseDateOrDefault(dateStr: String?): Triple<Int, Int, Int> {
    val cal = Calendar.getInstance()
    val defaultY = cal.get(Calendar.YEAR) + 5
    val defaultM = cal.get(Calendar.MONTH) + 1
    val defaultD = cal.get(Calendar.DAY_OF_MONTH)

    if (dateStr.isNullOrBlank()) {
        return Triple(defaultD, defaultM, defaultY)
    }

    val parts = dateStr.trim().split("-")
    if (parts.size >= 3) {
        val y = parts[0].toIntOrNull() ?: defaultY
        val m = parts[1].toIntOrNull() ?: defaultM
        val d = parts[2].substringBefore(" ").substringBefore("T").toIntOrNull() ?: defaultD
        return Triple(d, m, y)
    } else if (parts.size == 2) {
        val y = parts[0].toIntOrNull() ?: defaultY
        val m = parts[1].toIntOrNull() ?: defaultM
        return Triple(1, m, y)
    }
    return Triple(defaultD, defaultM, defaultY)
}

fun toAvailabilityDateString(day: Int, month: Int, year: Int): String {
    return "%04d-%02d-%02d".format(year, month, day)
}

fun getMaxDaysForMonth(year: Int, month: Int): Int {
    val c = Calendar.getInstance()
    c.set(Calendar.YEAR, year)
    c.set(Calendar.MONTH, month - 1)
    c.set(Calendar.DAY_OF_MONTH, 1)
    return c.getActualMaximum(Calendar.DAY_OF_MONTH)
}

@Composable
fun AccountEditorDialog(
    accountToEdit: Account? = null,
    onDismiss: () -> Unit,
    onSave: (Account) -> Unit
) {
    AccountEditorDialog(
        accountToEdit = accountToEdit,
        showRecordDate = false,
        initialRecordDate = null,
        onDismiss = onDismiss,
        onSave = { acc, _ -> onSave(acc) },
        onDelete = null
    )
}

@Composable
fun AccountEditorDialog(
    accountToEdit: Account? = null,
    showRecordDate: Boolean = false,
    initialRecordDate: String? = null,
    onDismiss: () -> Unit,
    onSave: (Account, String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(accountToEdit?.name ?: "") }
    var simpleBalanceStr by remember(accountToEdit) {
        mutableStateOf(
            if (accountToEdit != null) {
                if (accountToEdit.balance % 1.0 == 0.0) String.format(Locale.US, "%.0f", accountToEdit.balance)
                else String.format(Locale.US, "%.2f", accountToEdit.balance)
            } else ""
        )
    }

    var recordDateStr by remember {
        mutableStateOf(
            initialRecordDate ?: SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        )
    }

    val context = LocalContext.current
    fun showDatePicker() {
        val calPicker = Calendar.getInstance()
        val dateOnly = recordDateStr.takeWhile { it != ' ' && it != 'T' }
        val parts = dateOnly.split("-", "/")
        if (parts.size >= 3) {
            val y = parts[0].take(4).toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].take(2).toIntOrNull()
            if (y != null && m != null && d != null) {
                calPicker.set(y, m - 1, d)
            }
        }
        val timePart = if (recordDateStr.contains(" ")) {
            recordDateStr.substringAfter(" ")
        } else if (recordDateStr.contains("T")) {
            recordDateStr.substringAfter("T")
        } else {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        }

        DatePickerDialog(
            context,
            { _, year, monthOfYear, dayOfMonth ->
                recordDateStr = "%04d-%02d-%02d %s".format(year, monthOfYear + 1, dayOfMonth, timePart)
            },
            calPicker.get(Calendar.YEAR),
            calPicker.get(Calendar.MONTH),
            calPicker.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    val initialTranches = remember(accountToEdit) {
        val list = accountToEdit?.getTranches()?.map { tr ->
            if (tr.label == "Solde principal" || tr.label.isBlank()) tr.copy(label = "Tranche 1") else tr
        }?.toMutableList() ?: mutableListOf()
        if (list.isEmpty()) {
            val initBal = accountToEdit?.balance ?: 0.0
            val initDate = accountToEdit?.availabilityDate
            mutableListOf(AccountTranche(label = "Tranche 1", amount = initBal, availabilityDate = initDate))
        } else list
    }
    val tranches = remember { mutableStateListOf<AccountTranche>().apply { addAll(initialTranches) } }

    var isAdvancedTrancheMode by remember(accountToEdit) {
        val existingTranches = accountToEdit?.getTranches() ?: emptyList()
        mutableStateOf(existingTranches.size > 1)
    }

    val cal = Calendar.getInstance()

    val initialAvailabilityDate = accountToEdit?.availabilityDate ?: initialTranches.firstOrNull()?.availabilityDate
    var isSimpleImmediate by remember(accountToEdit) {
        mutableStateOf(initialAvailabilityDate.isNullOrBlank())
    }
    var simpleAvailabilityDate by remember(accountToEdit) {
        mutableStateOf(initialAvailabilityDate)
    }

    val totalTrancheBalance = tranches.sumOf { it.amount }
    val immediateBalance = tranches.filter { it.availabilityDate.isNullOrBlank() }.sumOf { it.amount }
    val lockedBalance = totalTrancheBalance - immediateBalance

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .systemBarsPadding()
            .imePadding()
            .fillMaxWidth(0.92f)
            .fillMaxHeight(0.85f)
            .padding(vertical = 16.dp),
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column {
                    Text(
                        if (accountToEdit != null) "Modifier le compte" else "Nouveau compte d'épargne",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        if (isAdvancedTrancheMode) "Répartition par tranches de disponibilité" else "Solde du compte et disponibilité des fonds",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Name Field
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom du compte") },
                    placeholder = { Text("Ex: Livret A, PEE, PEL, Assurance-Vie") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                if (showRecordDate) {
                    OutlinedTextField(
                        value = formatDisplayDateTime(recordDateStr),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Date de mise à jour du solde") },
                        trailingIcon = {
                            IconButton(onClick = { showDatePicker() }) {
                                Icon(
                                    Icons.Default.CalendarMonth,
                                    contentDescription = "Ouvrir le calendrier",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDatePicker() },
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                if (!isAdvancedTrancheMode) {
                    val parsedSimpleBal = simpleBalanceStr.replace(',', '.').toDoubleOrNull()
                    val isSimpleBalNegative = parsedSimpleBal != null && parsedSimpleBal < 0.0
                    OutlinedTextField(
                        value = simpleBalanceStr,
                        onValueChange = { input ->
                            simpleBalanceStr = input.filter { it.isDigit() || it == '.' || it == ',' }
                        },
                        label = { Text("Solde du compte (€)") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        isError = isSimpleBalNegative,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    if (isSimpleBalNegative) {
                        Text(
                            text = "Un compte d'épargne doit avoir un solde positif ou nul.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Disponibilité des fonds :",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = isSimpleImmediate,
                                onClick = { isSimpleImmediate = true },
                                leadingIcon = { Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Immédiate", fontSize = 12.sp) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = !isSimpleImmediate,
                                onClick = {
                                    isSimpleImmediate = false
                                    if (simpleAvailabilityDate.isNullOrBlank()) {
                                        simpleAvailabilityDate = "%04d-%02d-%02d".format(
                                            cal.get(Calendar.YEAR) + 5,
                                            cal.get(Calendar.MONTH) + 1,
                                            cal.get(Calendar.DAY_OF_MONTH)
                                        )
                                    }
                                },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Date future", fontSize = 12.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (isSimpleImmediate) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Default.LockOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Disponibilité immédiate",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        "L'argent sur ce compte est disponible pour vos projets à tout moment.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        AvailabilityDatePicker(
                            dateStr = simpleAvailabilityDate,
                            onDateChanged = { simpleAvailabilityDate = it }
                        )
                    }

                    // Option to expand to multi-tranche mode
                    TextButton(
                        onClick = {
                            val currentAmt = simpleBalanceStr.replace(',', '.').toDoubleOrNull() ?: 0.0
                            val currentDate = if (isSimpleImmediate) null else simpleAvailabilityDate
                            if (tranches.isEmpty()) {
                                tranches.add(AccountTranche(label = "Tranche 1", amount = currentAmt, availabilityDate = currentDate))
                            } else {
                                tranches[0] = tranches[0].copy(
                                    label = if (tranches[0].label == "Solde principal" || tranches[0].label.isBlank()) "Tranche 1" else tranches[0].label,
                                    amount = currentAmt,
                                    availabilityDate = currentDate
                                )
                            }
                            isAdvancedTrancheMode = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Option avancée : Répartir le solde en plusieurs tranches de disponibilité",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    // --- ADVANCED MULTI-TRANCHE MODE ---
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Solde total calculé :",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    formatAmount(totalTrancheBalance, decimals = false),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (lockedBalance > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "• Immédiatement dispo : ${formatAmount(immediateBalance, decimals = false)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF2E7D32)
                                    )
                                    Text(
                                        "• Sommes bloquées : ${formatAmount(lockedBalance, decimals = false)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFC62828)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        "Tranches de disponibilité :",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )

                    tranches.forEachIndexed { index, tranche ->
                        TrancheCard(
                            tranche = tranche,
                            onUpdate = { updated -> tranches[index] = updated },
                            onDelete = {
                                if (tranches.size > 1) {
                                    tranches.removeAt(index)
                                }
                            },
                            canDelete = tranches.size > 1
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            tranches.add(
                                AccountTranche(
                                    label = "Tranche ${tranches.size + 1}",
                                    amount = 0.0,
                                    availabilityDate = "%04d-%02d-%02d".format(
                                        cal.get(Calendar.YEAR) + 5,
                                        cal.get(Calendar.MONTH) + 1,
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    )
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ajouter une tranche de déblocage")
                    }

                    TextButton(
                        onClick = {
                            simpleBalanceStr = String.format(Locale.US, "%.0f", totalTrancheBalance)
                            val firstLocked = tranches.firstOrNull { !it.availabilityDate.isNullOrBlank() }
                            if (firstLocked != null) {
                                isSimpleImmediate = false
                                simpleAvailabilityDate = firstLocked.availabilityDate
                            } else {
                                isSimpleImmediate = true
                                simpleAvailabilityDate = null
                            }
                            isAdvancedTrancheMode = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "← Revenir à un solde unique simple",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            val simpleAmount = simpleBalanceStr.replace(',', '.').toDoubleOrNull() ?: 0.0
            val isAmountsValid = if (!isAdvancedTrancheMode) {
                simpleAmount >= 0.0
            } else {
                tranches.isNotEmpty() && tranches.all { it.amount >= 0.0 }
            }
            Button(
                onClick = {
                    if (name.isNotBlank() && isAmountsValid) {
                        val finalRecordDate = recordDateStr.ifBlank {
                            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
                        }
                        if (!isAdvancedTrancheMode) {
                            val amount = maxOf(0.0, simpleAmount)
                            val targetDate = if (isSimpleImmediate) null else simpleAvailabilityDate
                            val singleTranche = AccountTranche(label = "", amount = amount, availabilityDate = targetDate)
                            val acc = (accountToEdit ?: Account(name = name.trim(), balance = amount))
                                .copy(name = name.trim(), balance = amount, availabilityDate = targetDate)
                                .withTranches(listOf(singleTranche))
                            onSave(acc, finalRecordDate)
                        } else {
                            val acc = (accountToEdit ?: Account(name = name.trim(), balance = 0.0))
                                .copy(name = name.trim())
                                .withTranches(tranches)
                            onSave(acc, finalRecordDate)
                        }
                    }
                },
                enabled = name.isNotBlank() && isAmountsValid,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(if (accountToEdit != null && accountToEdit.id != 0) "Mettre à jour" else "Enregistrer")
            }
        },
        dismissButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onDelete != null && accountToEdit != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Supprimer", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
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
fun TrancheCard(
    tranche: AccountTranche,
    onUpdate: (AccountTranche) -> Unit,
    onDelete: () -> Unit,
    canDelete: Boolean
) {
    val cal = Calendar.getInstance()
    var label by remember(tranche.id) { mutableStateOf(tranche.label) }
    var amountStr by remember(tranche.id) {
        mutableStateOf(
            if (tranche.amount % 1.0 == 0.0) String.format(Locale.US, "%.0f", tranche.amount)
            else String.format(Locale.US, "%.2f", tranche.amount)
        )
    }
    var isImmediate by remember(tranche.id) { mutableStateOf(tranche.availabilityDate.isNullOrBlank()) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = {
                        label = it
                        onUpdate(tranche.copy(label = it))
                    },
                    label = { Text("Nom de la tranche (ex: Versement initial)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                )
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Supprimer tranche", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            val parsedTrancheAmt = amountStr.replace(',', '.').toDoubleOrNull()
            val isTrancheNeg = parsedTrancheAmt != null && parsedTrancheAmt < 0.0
            OutlinedTextField(
                value = amountStr,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() || it == '.' || it == ',' }
                    amountStr = filtered
                    val amt = filtered.replace(',', '.').toDoubleOrNull() ?: 0.0
                    onUpdate(tranche.copy(amount = amt))
                },
                label = { Text("Montant de la tranche (€)") },
                isError = isTrancheNeg,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            )
            if (isTrancheNeg) {
                Text(
                    text = "Le montant d'une tranche doit être positif ou nul.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Disponibilité :",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = isImmediate,
                        onClick = {
                            isImmediate = true
                            onUpdate(tranche.copy(availabilityDate = null))
                        },
                        leadingIcon = { Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Immédiate", fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !isImmediate,
                        onClick = {
                            isImmediate = false
                            val defaultDate = tranche.availabilityDate ?: "%04d-%02d-%02d".format(
                                cal.get(Calendar.YEAR) + 5,
                                cal.get(Calendar.MONTH) + 1,
                                cal.get(Calendar.DAY_OF_MONTH)
                            )
                            onUpdate(tranche.copy(availabilityDate = defaultDate))
                        },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Date future", fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (!isImmediate) {
                AvailabilityDatePicker(
                    dateStr = tranche.availabilityDate,
                    onDateChanged = { newDate ->
                        onUpdate(tranche.copy(availabilityDate = newDate))
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvailabilityDatePicker(
    dateStr: String?,
    onDateChanged: (String) -> Unit
) {
    val context = LocalContext.current
    val cal = Calendar.getInstance()
    val parsed = remember(dateStr) { parseDateOrDefault(dateStr) }

    var selectedDay by remember(dateStr) { mutableStateOf(parsed.first) }
    var selectedMonth by remember(dateStr) { mutableStateOf(parsed.second) }
    var selectedYear by remember(dateStr) { mutableStateOf(parsed.third) }
    var yearInputText by remember(selectedYear) { mutableStateOf(selectedYear.toString()) }

    var dayExpanded by remember { mutableStateOf(false) }
    var monthExpanded by remember { mutableStateOf(false) }
    var yearExpanded by remember { mutableStateOf(false) }

    val maxDays = remember(selectedYear, selectedMonth) {
        getMaxDaysForMonth(selectedYear, selectedMonth)
    }

    LaunchedEffect(maxDays) {
        if (selectedDay > maxDays) {
            selectedDay = maxDays
            onDateChanged(toAvailabilityDateString(maxDays, selectedMonth, selectedYear))
        }
    }

    fun updateDate(d: Int, m: Int, y: Int) {
        val validMax = getMaxDaysForMonth(y, m)
        val validDay = d.coerceIn(1, validMax)
        selectedDay = validDay
        selectedMonth = m
        selectedYear = y
        yearInputText = y.toString()
        onDateChanged(toAvailabilityDateString(validDay, m, y))
    }

    fun openNativeDatePicker() {
        val pickerCal = Calendar.getInstance()
        val validMax = getMaxDaysForMonth(selectedYear, selectedMonth)
        val dayToUse = selectedDay.coerceIn(1, validMax)
        pickerCal.set(selectedYear, selectedMonth - 1, dayToUse)
        DatePickerDialog(
            context,
            { _, y, m, d ->
                updateDate(d, m + 1, y)
            },
            selectedYear,
            selectedMonth - 1,
            dayToUse
        ).show()
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { openNativeDatePicker() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Default.Event,
                        contentDescription = "Calendrier",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            "Date de déblocage :",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            formatAvailabilityDate(toAvailabilityDateString(selectedDay, selectedMonth, selectedYear)),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                TextButton(onClick = { openNativeDatePicker() }) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ouvrir calendrier", fontSize = 12.sp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Day selector
            ExposedDropdownMenuBox(
                expanded = dayExpanded,
                onExpandedChange = { dayExpanded = !dayExpanded },
                modifier = Modifier.weight(0.9f)
            ) {
                OutlinedTextField(
                    value = selectedDay.toString(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Jour") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dayExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                ExposedDropdownMenu(
                    expanded = dayExpanded,
                    onDismissRequest = { dayExpanded = false }
                ) {
                    (1..maxDays).forEach { day ->
                        DropdownMenuItem(
                            text = { Text(day.toString()) },
                            onClick = {
                                updateDate(day, selectedMonth, selectedYear)
                                dayExpanded = false
                            }
                        )
                    }
                }
            }

            // Month selector
            val monthNames = listOf(
                "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
                "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"
            )
            ExposedDropdownMenuBox(
                expanded = monthExpanded,
                onExpandedChange = { monthExpanded = !monthExpanded },
                modifier = Modifier.weight(1.5f)
            ) {
                OutlinedTextField(
                    value = monthNames.getOrElse(selectedMonth - 1) { "Mois" },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Mois") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                ExposedDropdownMenu(
                    expanded = monthExpanded,
                    onDismissRequest = { monthExpanded = false }
                ) {
                    monthNames.forEachIndexed { index, name ->
                        DropdownMenuItem(
                            text = { Text(name) },
                            onClick = {
                                updateDate(selectedDay, index + 1, selectedYear)
                                monthExpanded = false
                            }
                        )
                    }
                }
            }

            // Year selector
            val currentYear = cal.get(Calendar.YEAR)
            val years = remember { (currentYear..(currentYear + 120)).toList() }
            ExposedDropdownMenuBox(
                expanded = yearExpanded,
                onExpandedChange = { yearExpanded = !yearExpanded },
                modifier = Modifier.weight(1.2f)
            ) {
                OutlinedTextField(
                    value = yearInputText,
                    onValueChange = { input ->
                        val filtered = input.filter { it.isDigit() }.take(4)
                        yearInputText = filtered
                        val parsedY = filtered.toIntOrNull()
                        if (parsedY != null && parsedY in 1900..2999) {
                            updateDate(selectedDay, selectedMonth, parsedY)
                        }
                    },
                    readOnly = false,
                    label = { Text("Année") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = yearExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                ExposedDropdownMenu(
                    expanded = yearExpanded,
                    onDismissRequest = {
                        yearExpanded = false
                        yearInputText = selectedYear.toString()
                    }
                ) {
                    years.take(120).forEach { year ->
                        DropdownMenuItem(
                            text = { Text(year.toString()) },
                            onClick = {
                                updateDate(selectedDay, selectedMonth, year)
                                yearExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // Quick relative horizon shortcut chips (including long-term horizons)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val currentY = cal.get(Calendar.YEAR)
            listOf(
                1 to "+1 an",
                5 to "+5 ans",
                10 to "+10 ans",
                20 to "+20 ans",
                50 to "+50 ans",
                100 to "+100 ans"
            ).forEach { (offsetYears, chipLabel) ->
                SuggestionChip(
                    onClick = {
                        updateDate(selectedDay, selectedMonth, currentY + offsetYears)
                    },
                    label = { Text(chipLabel, fontSize = 11.sp) }
                )
            }
        }
    }
}

