package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Account
import com.example.data.formatAmount
import com.example.data.formatAmountValue
import com.example.data.getTranches
import kotlin.math.abs

/**
 * Dialogue de virement depuis un compte d'épargne disponible vers le compte courant
 * pour combler un découvert et reconstituer la marge de sécurité (zéro fictif).
 */
@Composable
fun TransferSavingsToCheckingDialog(
    checkingBalance: Double,
    previsionnelFinDeMois: Double,
    margeDeSecurite: Double,
    recommendedAmount: Double,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onConfirmTransfer: (sourceAccount: Account, amount: Double) -> Unit
) {
    val currentMonthKey = remember { getCurrentYearMonth() }
    val availableAccounts = remember(accounts, currentMonthKey) {
        accounts.mapNotNull { acc ->
            val imm = acc.getTranches().filter { tr ->
                val key = normalizeDateToYearMonth(tr.availabilityDate)
                key == null || key <= currentMonthKey
            }.sumOf { it.amount }
            if (imm >= 1.0) acc to imm else null
        }.sortedByDescending { it.second }
    }

    var selectedAccountPair by remember(availableAccounts) {
        mutableStateOf(availableAccounts.firstOrNull())
    }
    val selectedAccount = selectedAccountPair?.first
    val selectedImmediate = selectedAccountPair?.second ?: 0.0

    val initialAmount = remember(recommendedAmount, selectedImmediate) {
        minOf(recommendedAmount, selectedImmediate).coerceAtLeast(0.0)
    }
    var transferAmountStr by remember(initialAmount) {
        mutableStateOf(formatAmountValue(initialAmount, decimals = false).replace(" ", ""))
    }
    val transferAmount = transferAmountStr.replace(',', '.').toDoubleOrNull() ?: 0.0
    val exceedsSource = transferAmount > selectedImmediate + 0.01

    val newCheckingBalance = checkingBalance + transferAmount
    val newForecast = previsionnelFinDeMois + transferAmount
    val newSourceBalance = maxOf(0.0, selectedImmediate - transferAmount)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Savings,
                    contentDescription = null,
                    tint = Color(0xFF1565C0)
                )
                Text(
                    text = "Renflouer le compte courant",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Virez depuis votre épargne immédiatement disponible pour sortir du découvert et retrouver votre marge de sécurité conseillée.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "1. Compte épargne source :",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                if (availableAccounts.isEmpty()) {
                    Text(
                        text = "Aucun compte d'épargne immédiatement disponible.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableAccounts.forEach { pair ->
                            val (acc, immBal) = pair
                            val isSelected = selectedAccount?.id == acc.id
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedAccountPair = pair
                                        val capped = minOf(recommendedAmount, immBal).coerceAtLeast(0.0)
                                        transferAmountStr = formatAmountValue(capped, decimals = false).replace(" ", "")
                                    }
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) Color(0xFF1565C0) else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .testTag("source_savings_account_${acc.id}"),
                                color = if (isSelected) Color(0xFFE3F2FD) else MaterialTheme.colorScheme.surface
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = {
                                            selectedAccountPair = pair
                                            val capped = minOf(recommendedAmount, immBal).coerceAtLeast(0.0)
                                            transferAmountStr = formatAmountValue(capped, decimals = false).replace(" ", "")
                                        },
                                        colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF1565C0))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = acc.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Disponible : ${formatAmount(immBal, decimals = false)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "2. Montant à transférer :",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = transferAmountStr,
                    onValueChange = { input ->
                        transferAmountStr = input.filter { it.isDigit() || it == '.' || it == ',' }
                    },
                    label = { Text("Montant (€)") },
                    singleLine = true,
                    isError = exceedsSource,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = if (exceedsSource) {
                        { Text("Supérieur au disponible (${formatAmount(selectedImmediate, decimals = false)}).") }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfer_from_savings_amount_input"),
                    shape = RoundedCornerShape(10.dp)
                )

                if (selectedAccount != null && transferAmount > 0.0 && !exceedsSource) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Aperçu après virement",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Compte courant", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = formatAmount(newCheckingBalance, decimals = false),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (newCheckingBalance >= 0.0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
                                )
                            }
                            if (margeDeSecurite > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Prévisionnel fin de mois", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = formatAmount(newForecast, decimals = false),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            newForecast >= margeDeSecurite - 1.0 -> Color(0xFF2E7D32)
                                            newForecast >= 0.0 -> Color(0xFFE65100)
                                            else -> MaterialTheme.colorScheme.error
                                        }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Reste sur ${selectedAccount.name}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = formatAmount(newSourceBalance, decimals = false),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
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
                    if (selectedAccount != null && transferAmount > 0.0 && !exceedsSource) {
                        onConfirmTransfer(selectedAccount, transferAmount)
                        onDismiss()
                    }
                },
                enabled = selectedAccount != null && transferAmount > 0.0 && !exceedsSource,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                modifier = Modifier.testTag("confirm_transfer_from_savings_button")
            ) {
                Text("Confirmer le virement")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

/**
 * Dialogue pour modifier manuellement le solde du compte courant,
 * avec rappel et restauration en un clic du solde issu du dernier relevé bancaire.
 */
@Composable
fun EditCheckingBalanceDialog(
    currentBalance: Double?,
    importedBalance: Double?,
    balanceDateLabel: String,
    onDismiss: () -> Unit,
    onSaveBalance: (Double) -> Unit,
    onRestoreImportedBalance: () -> Unit
) {
    var amountStr by remember(currentBalance) {
        mutableStateOf(
            currentBalance?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else String.format(java.util.Locale.US, "%.2f", it)
            } ?: ""
        )
    }
    val parsedAmount = amountStr.trim().replace(',', '.').toDoubleOrNull()
    val hasModifiedFromStatement = importedBalance != null &&
        currentBalance != null &&
        abs(currentBalance - importedBalance) > 0.01

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Solde du compte courant",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { input ->
                        val cleaned = buildString {
                            input.forEachIndexed { idx, ch ->
                                if (ch.isDigit() || ch == '.' || ch == ',' || (ch == '-' && idx == 0)) {
                                    append(ch)
                                }
                            }
                        }
                        amountStr = cleaned
                    },
                    label = { Text("Solde actuel (€)") },
                    placeholder = { Text("Ex : 1250 ou -200") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_checking_balance_input"),
                    shape = RoundedCornerShape(10.dp)
                )

                if (importedBalance != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (balanceDateLabel.isNotBlank()) "Dernier relevé ($balanceDateLabel)" else "Dernier relevé bancaire",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatAmount(importedBalance, decimals = false),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (hasModifiedFromStatement) {
                                TextButton(
                                    onClick = {
                                        onRestoreImportedBalance()
                                        onDismiss()
                                    },
                                    modifier = Modifier.testTag("dialog_restore_statement_balance_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Restore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Rétablir", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedAmount != null) {
                        onSaveBalance(parsedAmount)
                        onDismiss()
                    }
                },
                enabled = parsedAmount != null,
                modifier = Modifier.testTag("save_checking_balance_button")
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
