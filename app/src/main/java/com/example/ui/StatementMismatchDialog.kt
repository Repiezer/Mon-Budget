package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BankTransaction
import com.example.data.DiscrepancyDiagnostic
import com.example.data.DiscrepancyFixAction
import com.example.data.ParsedStatementResult
import com.example.data.StatementDiagnosticService
import com.example.data.StatementVerification
import com.example.data.formatAmount
import com.example.data.verify
import kotlinx.coroutines.launch

@Composable
fun StatementMismatchDialog(
    verification: StatementVerification,
    parsedResult: ParsedStatementResult? = null,
    onApplyCorrection: ((ParsedStatementResult) -> Unit)? = null,
    onSuccessContinue: ((ParsedStatementResult) -> Unit)? = null,
    onViewDocument: () -> Unit,
    onPickNewDocument: () -> Unit,
    onBypassAndForceContinue: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var currentParsedResult by remember(parsedResult) { mutableStateOf(parsedResult) }
    var currentVerification by remember(verification, currentParsedResult) {
        mutableStateOf(currentParsedResult?.verify() ?: verification)
    }

    var isAiAnalyzing by remember { mutableStateOf(false) }
    var diagnostic by remember(currentVerification, currentParsedResult) {
        mutableStateOf(
            if (currentParsedResult != null) {
                StatementDiagnosticService.analyzeDeterministically(
                    currentVerification,
                    currentParsedResult!!.transactions,
                    currentParsedResult!!.documentRawContent
                )
            } else null
        )
    }

    var showManualTransactionList by remember { mutableStateOf(false) }
    val isResolved = currentVerification.discrepancy < 0.05

    AlertDialog(
        onDismissRequest = {},
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isResolved) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (isResolved) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = if (isResolved) "Écart entièrement résolu !" else "Écart de solde détecté dans le relevé",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isResolved) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (isResolved) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFE8F5E9),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF81C784)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "🎉 Bravo ! Les soldes sont désormais parfaitement équilibrés.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1B5E20)
                            )
                            Text(
                                "Le solde final calculé (${formatAmount(currentVerification.expectedEndBalance ?: 0.0)}) concorde au centime près avec le solde du relevé (${formatAmount(currentVerification.endBalance ?: 0.0)}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF2E7D32)
                            )
                        }
                    }
                } else {
                    Text(
                        "L'analyse du relevé indique une différence entre le solde de fin théorique et le solde figurant sur votre document :",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Balance summary card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isResolved) Color(0xFFF1F8E9) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Solde de début (initial) :", style = MaterialTheme.typography.bodySmall)
                            Text(formatAmount(currentVerification.startBalance ?: 0.0), fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Somme des crédits (revenus) :", style = MaterialTheme.typography.bodySmall, color = Color(0xFF2E7D32))
                            Text("+${formatAmount(currentVerification.totalCredits)}", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Somme des débits (dépenses) :", style = MaterialTheme.typography.bodySmall, color = Color(0xFFC62828))
                            Text("-${formatAmount(currentVerification.totalDebits)}", fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                        }
                        HorizontalDivider()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Solde de fin calculé :", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(formatAmount(currentVerification.expectedEndBalance ?: 0.0), fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Solde de fin du document :", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(formatAmount(currentVerification.endBalance ?: 0.0), fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = if (isResolved) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("ÉCART CONSTATÉ :", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(formatAmount(currentVerification.discrepancy), style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // AI DIAGNOSTIC & AUTO-REPAIR SECTION
                if (!isResolved && diagnostic != null) {
                    val diag = diagnostic!!
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        "Diagnostic de l'IA",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (diag.confidence == "HIGH") Color(0xFFE8F5E9) else Color(0xFFFFF3E0)
                                ) {
                                    Text(
                                        text = if (diag.confidence == "HIGH") "Cause identifiée" else "Piste possible",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (diag.confidence == "HIGH") Color(0xFF2E7D32) else Color(0xFFE65100),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Text(
                                text = diag.summary,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = diag.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // ONE-CLICK AI CORRECTION BUTTON
                            if (diag.suggestedFix != null && currentParsedResult != null) {
                                Button(
                                    onClick = {
                                        val updatedTx = StatementDiagnosticService.applyFix(
                                            currentParsedResult!!.transactions,
                                            diag.suggestedFix
                                        )
                                        val updatedResult = currentParsedResult!!.copy(transactions = updatedTx)
                                        currentParsedResult = updatedResult
                                        currentVerification = updatedResult.verify()
                                        onApplyCorrection?.invoke(updatedResult)

                                        if (currentVerification.discrepancy >= 0.05) {
                                            diagnostic = StatementDiagnosticService.analyzeDeterministically(
                                                currentVerification,
                                                updatedTx,
                                                updatedResult.documentRawContent
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        diag.actionButtonText ?: "Appliquer la correction de l'IA",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Optional Deep Gemini Analysis Trigger
                            if (!diag.analyzedByAi && !isAiAnalyzing && currentParsedResult != null) {
                                OutlinedButton(
                                    onClick = {
                                        isAiAnalyzing = true
                                        scope.launch {
                                            val deep = StatementDiagnosticService.diagnoseWithGemini(
                                                currentVerification,
                                                currentParsedResult!!.transactions,
                                                currentParsedResult!!.documentRawContent
                                            )
                                            diagnostic = deep
                                            isAiAnalyzing = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Demander une analyse approfondie à Gemini", fontSize = 11.sp)
                                }
                            }

                            if (isAiAnalyzing) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(
                                        "L'IA analyse le relevé bancaire...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // If resolved, provide immediate Continue button
                if (isResolved) {
                    Button(
                        onClick = {
                            if (currentParsedResult != null) {
                                onSuccessContinue?.invoke(currentParsedResult!!) ?: onBypassAndForceContinue()
                            } else {
                                onBypassAndForceContinue()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Continuer et valider l'import", fontWeight = FontWeight.Bold)
                    }
                }

                // Manual transaction list toggle
                if (!isResolved && currentParsedResult != null && currentParsedResult!!.transactions.isNotEmpty()) {
                    TextButton(
                        onClick = { showManualTransactionList = !showManualTransactionList },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (showManualTransactionList) "Masquer la liste des opérations" else "Modifier manuellement le sens d'une opération (↺)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (showManualTransactionList) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "Cliquez sur 'Inverser' pour basculer une ligne entre Débit et Crédit :",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                currentParsedResult!!.transactions.take(15).forEachIndexed { idx, tx ->
                                    val isSuspect = kotlin.math.abs(tx.amount - currentVerification.discrepancy / 2.0) < 0.05 ||
                                            kotlin.math.abs(tx.amount - currentVerification.discrepancy) < 0.05

                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isSuspect) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = tx.label,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = if (isSuspect) FontWeight.Bold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(tx.date, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text(
                                                        text = if (tx.isDebit) "Débit (-)" else "Crédit (+)",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (tx.isDebit) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                                                    )
                                                    if (isSuspect) {
                                                        Text("⚠️ Suspecte", fontSize = 10.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = formatAmount(tx.amount),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold
                                            )

                                            Spacer(modifier = Modifier.width(6.dp))
                                            OutlinedButton(
                                                onClick = {
                                                    val updatedList = currentParsedResult!!.transactions.toMutableList()
                                                    val current = updatedList[idx]
                                                    updatedList[idx] = current.copy(isDebit = !current.isDebit)
                                                    val updatedResult = currentParsedResult!!.copy(transactions = updatedList)
                                                    currentParsedResult = updatedResult
                                                    currentVerification = updatedResult.verify()
                                                    onApplyCorrection?.invoke(updatedResult)
                                                    diagnostic = StatementDiagnosticService.analyzeDeterministically(
                                                        currentVerification,
                                                        updatedList,
                                                        updatedResult.documentRawContent
                                                    )
                                                },
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.height(28.dp)
                                            ) {
                                                Text("Inverser", fontSize = 10.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!isResolved) {
                    Text(
                        "Autres actions :",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedButton(
                        onClick = onViewDocument,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("1. Consulter le document chargé (Aperçu clair)")
                    }

                    OutlinedButton(
                        onClick = onPickNewDocument,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("2. Charger un autre fichier")
                    }

                    Button(
                        onClick = onBypassAndForceContinue,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("3. Ignorer l'alerte & Catégoriser de force")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {}
    )
}

@Composable
fun StatementMonthMismatchDialog(
    detectedMonths: List<String>,
    expectedMonth: String,
    onViewDocument: () -> Unit,
    onForceImport: () -> Unit,
    onAbandon: () -> Unit
) {
    val isMultiMonth = detectedMonths.size > 1
    val detectedLabels = detectedMonths.joinToString(", ") { formatMonthLabel(it) }

    AlertDialog(
        onDismissRequest = onAbandon,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    if (isMultiMonth) "Opérations sur plusieurs mois" else "Avertissement de date de relevé",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isMultiMonth) {
                            Text(
                                "Le fichier chargé comporte des débits / crédits sur 2 mois ou plus : $detectedLabels.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                "Le mois cible sélectionné dans l'application est ${formatMonthLabel(expectedMonth)}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                "Mois du fichier : ${if (detectedMonths.isNotEmpty()) formatMonthLabel(detectedMonths.first()) else "Non détecté"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                "Mois attendu pour la routine : ${formatMonthLabel(expectedMonth)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Les dates du fichier ne correspondent pas au mois attendu.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    "Que souhaitez-vous faire ?",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onViewDocument,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Vérifier le fichier (l'ouvrir)")
                    }

                    Button(
                        onClick = onForceImport,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Forcer le chargement")
                    }

                    OutlinedButton(
                        onClick = onAbandon,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Abandonner le chargement")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {}
    )
}

/**
 * High-clarity, beautifully structured file viewer for loaded bank files.
 * Eliminates unreadable CSV dumps and displays clean, organized tables with search,
 * filters, line-by-line breakdown, and live debit/credit toggles.
 */
@Composable
fun DocumentContentViewerDialog(
    content: String,
    parsedResult: ParsedStatementResult? = null,
    onUpdateTransactions: ((List<BankTransaction>) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var transactions by remember(parsedResult) {
        mutableStateOf(parsedResult?.transactions ?: emptyList())
    }

    val structuredCsv = remember(content) {
        StatementDiagnosticService.parseCsvIntoStructuredModel(content)
    }

    val hasTransactions = transactions.isNotEmpty()
    val hasStructuredCsv = structuredCsv.dataRows.isNotEmpty()

    var selectedTab by remember {
        mutableStateOf(
            when {
                hasTransactions -> 0
                hasStructuredCsv -> 1
                else -> 2
            }
        )
    }

    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf("ALL") } // ALL, DEBIT, CREDIT

    val totalDebits = transactions.filter { it.isDebit }.sumOf { it.amount }
    val totalCredits = transactions.filter { !it.isDebit }.sumOf { it.amount }
    val startBal = parsedResult?.startBalance
    val endBal = parsedResult?.endBalance
    val verification = parsedResult?.verify()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "Aperçu clair du document chargé",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${transactions.size} opération(s) extraite(s) • ${structuredCsv.dataRows.size} ligne(s) CSV",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Top Financial Summary Bar
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Débits :", style = MaterialTheme.typography.labelSmall)
                            Text("-${formatAmount(totalDebits)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Crédits :", style = MaterialTheme.typography.labelSmall)
                            Text("+${formatAmount(totalCredits)}", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32), style = MaterialTheme.typography.labelSmall)
                        }
                        if (startBal != null || endBal != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Solde relevé :", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    "Début : ${formatAmount(startBal ?: 0.0)} | Fin : ${formatAmount(endBal ?: 0.0)}",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        if (verification?.hasMismatch == true) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("⚠️ Écart actif :", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
                                Text(formatAmount(verification.discrepancy), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Tabs: Opérations, CSV structuré, Texte brut
                TabRow(
                    selectedTabIndex = selectedTab,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Opérations (${transactions.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Tableau CSV (${structuredCsv.dataRows.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Fichier brut", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                }

                // Search field for tabs 0 & 1
                if (selectedTab in 0..1) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Rechercher un libellé ou un montant...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    )
                }

                // Filter pills for tab 0
                if (selectedTab == 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = filterType == "ALL",
                            onClick = { filterType = "ALL" },
                            label = { Text("Toutes (${transactions.size})", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = filterType == "DEBIT",
                            onClick = { filterType = "DEBIT" },
                            label = { Text("Débits (-)", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = filterType == "CREDIT",
                            onClick = { filterType = "CREDIT" },
                            label = { Text("Crédits (+)", fontSize = 10.sp) }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                ) {
                    Box(modifier = Modifier.padding(6.dp)) {
                        when (selectedTab) {
                            0 -> {
                                // TAB 0: Structured Extracted Transactions
                                val filteredTxs = transactions.filter { tx ->
                                    val matchesQuery = searchQuery.isBlank() ||
                                            tx.label.contains(searchQuery, ignoreCase = true) ||
                                            tx.date.contains(searchQuery, ignoreCase = true) ||
                                            "%.2f".format(tx.amount).contains(searchQuery)

                                    val matchesFilter = when (filterType) {
                                        "DEBIT" -> tx.isDebit
                                        "CREDIT" -> !tx.isDebit
                                        else -> true
                                    }
                                    matchesQuery && matchesFilter
                                }

                                if (filteredTxs.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("Aucune opération trouvée.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        itemsIndexed(filteredTxs) { idx, tx ->
                                            val realIdx = transactions.indexOf(tx)
                                            val isSuspect = verification != null && verification.hasMismatch && (
                                                    kotlin.math.abs(tx.amount - verification.discrepancy / 2.0) < 0.05 ||
                                                            kotlin.math.abs(tx.amount - verification.discrepancy) < 0.05
                                                    )

                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isSuspect) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                                                tonalElevation = 1.dp,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = tx.label,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            Text(
                                                                text = tx.date,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = if (tx.isDebit) MaterialTheme.colorScheme.errorContainer else Color(0xFFE8F5E9)
                                                            ) {
                                                                Text(
                                                                    text = if (tx.isDebit) "Débit" else "Crédit",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = if (tx.isDebit) MaterialTheme.colorScheme.error else Color(0xFF2E7D32),
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                                )
                                                            }
                                                            if (isSuspect) {
                                                                Surface(
                                                                    shape = CircleShape,
                                                                    color = MaterialTheme.colorScheme.error
                                                                ) {
                                                                    Text(
                                                                        text = "⚠️ Suspecte",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = Color.White,
                                                                        fontWeight = FontWeight.Bold,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.width(8.dp))

                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text(
                                                            text = "${if (tx.isDebit) "-" else "+"}${formatAmount(tx.amount)}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (tx.isDebit) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                                                        )

                                                        if (onUpdateTransactions != null && realIdx >= 0) {
                                                            TextButton(
                                                                onClick = {
                                                                    val mutable = transactions.toMutableList()
                                                                    mutable[realIdx] = tx.copy(isDebit = !tx.isDebit)
                                                                    transactions = mutable
                                                                    onUpdateTransactions(mutable)
                                                                },
                                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                                                                modifier = Modifier.height(24.dp)
                                                            ) {
                                                                Text(
                                                                    text = if (tx.isDebit) "↺ Passer en Crédit" else "↺ Passer en Débit",
                                                                    fontSize = 9.sp
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            1 -> {
                                // TAB 1: Structured CSV Table
                                val filteredRows = structuredCsv.dataRows.filter { row ->
                                    searchQuery.isBlank() ||
                                            row.label.contains(searchQuery, ignoreCase = true) ||
                                            (row.date?.contains(searchQuery, ignoreCase = true) == true) ||
                                            row.rawText.contains(searchQuery, ignoreCase = true)
                                }

                                if (filteredRows.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (structuredCsv.dataRows.isEmpty()) "Aucune donnée CSV structurée trouvée." else "Aucune ligne ne correspond à la recherche.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        if (structuredCsv.metadataLines.isNotEmpty()) {
                                            item {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(6.dp)) {
                                                        Text("En-têtes du relevé :", fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                                        structuredCsv.metadataLines.forEach { meta ->
                                                            Text(meta, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        items(filteredRows) { row ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                tonalElevation = 1.dp,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                                                            ) {
                                                                Text(
                                                                    "L${row.lineNumber}",
                                                                    fontSize = 9.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                )
                                                            }
                                                            if (row.date != null) {
                                                                Text(row.date, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                            }
                                                        }

                                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            if (row.debitAmount != null) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(4.dp),
                                                                    color = MaterialTheme.colorScheme.errorContainer
                                                                ) {
                                                                    Text(
                                                                        "-${formatAmount(row.debitAmount)}",
                                                                        fontSize = 10.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = MaterialTheme.colorScheme.error,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                    )
                                                                }
                                                            }
                                                            if (row.creditAmount != null) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(4.dp),
                                                                    color = Color(0xFFE8F5E9)
                                                                ) {
                                                                    Text(
                                                                        "+${formatAmount(row.creditAmount)}",
                                                                        fontSize = 10.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = Color(0xFF2E7D32),
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }

                                                    Text(
                                                        text = row.label,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium
                                                    )

                                                    // Clean columns breakdown
                                                    if (row.cells.size > 2) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .horizontalScroll(rememberScrollState()),
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            row.cells.forEachIndexed { cIdx, cell ->
                                                                Surface(
                                                                    shape = RoundedCornerShape(4.dp),
                                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                                                ) {
                                                                    Text(
                                                                        text = cell,
                                                                        fontSize = 9.sp,
                                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            2 -> {
                                // TAB 2: Numbered Source Lines (Horizontally and vertically scrollable)
                                val lines = content.lines()
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    itemsIndexed(lines) { lIdx, lineText ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "%02d  ".format(lIdx + 1),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = lineText.ifBlank { " " },
                                                style = MaterialTheme.typography.bodySmall,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}

@Composable
private fun HorizontalDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
    )
}

@Composable
fun StatementContinuityMismatchDialog(
    previousMonthKey: String,
    previousEndBalance: Double,
    currentStartBalance: Double,
    discrepancy: Double,
    onForceContinue: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    "Écart avec le mois précédent",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Le solde de début du relevé ne correspond pas au solde de fin enregistré pour le mois précédent (${formatMonthLabel(previousMonthKey)}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Solde fin ${formatMonthLabel(previousMonthKey)} :", style = MaterialTheme.typography.bodySmall)
                            Text(String.format(java.util.Locale.FRANCE, "%.2f €", previousEndBalance), fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Solde début nouveau relevé :", style = MaterialTheme.typography.bodySmall)
                            Text(String.format(java.util.Locale.FRANCE, "%.2f €", currentStartBalance), fontWeight = FontWeight.Bold)
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("ÉCART CONSTATÉ :", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(String.format(java.util.Locale.FRANCE, "%.2f €", discrepancy), style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Text("Que souhaitez-vous faire ?", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onForceContinue,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Forcer le chargement malgré l'écart")
                    }

                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Annuler le chargement")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {}
    )
}

@Composable
fun EndBalancePromptDialog(
    monthKey: String,
    onConfirm: (Double) -> Unit,
    onCancel: () -> Unit
) {
    var amountStr by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onCancel,
        title = {
            Text("Solde du compte courant à la fin du mois", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Le solde de fin de mois pour ${formatMonthLabel(monthKey)} n'a pas été automatiquement extrait du document. Veuillez saisir le solde du compte courant à la fin du mois :",
                    style = MaterialTheme.typography.bodySmall
                )
                androidx.compose.material3.OutlinedTextField(
                    value = amountStr,
                    onValueChange = {
                        amountStr = it
                        isError = false
                    },
                    label = { Text("Solde fin de mois (€)") },
                    singleLine = true,
                    isError = isError,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isError) {
                    Text("Veuillez saisir un montant valide (ex: 2450.50)", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val valParsed = amountStr.replace(',', '.').toDoubleOrNull()
                if (valParsed != null) {
                    onConfirm(valParsed)
                } else {
                    isError = true
                }
            }) {
                Text("Valider")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onCancel) {
                Text("Annuler")
            }
        }
    )
}
