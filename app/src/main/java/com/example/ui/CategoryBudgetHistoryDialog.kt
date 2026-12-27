package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BankTransaction
import com.example.data.Category
import com.example.data.TransactionLabelParser
import com.example.data.formatAmount
import com.example.data.formatAmountValue
import com.example.data.isCreditCategory
import com.example.data.isDebitCategory
import com.example.data.isSavingsCategory
import java.text.Normalizer
import java.util.Locale

private fun normalizeCategoryName(s: String): String {
    val n = Normalizer.normalize(s, Normalizer.Form.NFD)
    return n.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase(Locale.FRENCH)
        .replace("œ", "oe")
        .replace("æ", "ae")
        .replace("ç", "c")
        .replace(Regex("[^a-z0-9]"), "")
        .trim()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryBudgetHistoryDialog(
    category: Category,
    initialPeriodMonths: Int,
    transactions: List<BankTransaction>,
    validatedMonths: List<String>,
    allCategories: List<Category> = emptyList(),
    onSaveBudget: (Category, Double) -> Unit,
    onDismiss: () -> Unit
) {
    // Current period filter inside the dialog (defaulting to the dashboard's active period)
    var selectedPeriodMonths by remember { mutableIntStateOf(initialPeriodMonths) }

    // Search query to filter transactions by label or amount
    var searchQuery by remember { mutableStateOf("") }

    // Editable budget state
    var budgetInputStr by remember(category.id, category.estimatedBudget) {
        mutableStateOf(formatAmountValue(category.estimatedBudget, decimals = false).replace(" ", ""))
    }

    val isArchived = category.name.contains("(Archivée)", ignoreCase = true) ||
            category.name.contains("[Archivé]", ignoreCase = true) ||
            category.name.contains("Ancienne catégorie", ignoreCase = true)
    val isCredit = category.isCreditCategory()
    val isSavings = category.isSavingsCategory()

    // Months corresponding to selected period
    val targetMonths = remember(validatedMonths, selectedPeriodMonths) {
        validatedMonths.take(selectedPeriodMonths)
    }
    val actualPeriodCount = targetMonths.size.coerceAtLeast(1)

    // Current parsed budget value
    val currentMonthlyBudget = remember(budgetInputStr) {
        budgetInputStr.replace(',', '.').toDoubleOrNull() ?: category.estimatedBudget
    }
    val periodBudget = currentMonthlyBudget * actualPeriodCount

    // Normalize category name to link renamed categories or duplicates across months
    val targetNorm = remember(category.name) { normalizeCategoryName(category.name) }
    val matchingCategoryIds = remember(category, allCategories, targetNorm) {
        val ids = mutableSetOf(category.id)
        allCategories.forEach { c ->
            if (normalizeCategoryName(c.name) == targetNorm) {
                ids.add(c.id)
            }
        }
        ids
    }

    // All transactions belonging to this category (matched by ID or historical renamed variations)
    val allCategoryTransactions = remember(transactions, matchingCategoryIds, targetNorm, allCategories) {
        transactions.filter { tx ->
            if (tx.categoryId != null && tx.categoryId in matchingCategoryIds) return@filter true
            if (tx.categoryId != null) {
                val otherCat = allCategories.firstOrNull { it.id == tx.categoryId }
                if (otherCat != null && normalizeCategoryName(otherCat.name) == targetNorm) {
                    return@filter true
                }
            }
            false
        }.sortedWith(
            compareByDescending<BankTransaction> { it.date }
                .thenByDescending { it.id }
        )
    }

    // Earliest month where this category had an operation
    val earliestActiveMonth = remember(allCategoryTransactions) {
        allCategoryTransactions.map { it.importedAtMonth }.filter { it.isNotBlank() }.minOrNull()
    }

    // Transactions within the selected period
    val periodTransactions = remember(allCategoryTransactions, targetMonths) {
        allCategoryTransactions.filter { it.importedAtMonth in targetMonths }
    }

    // Filtered by search query if any
    val displayedTransactions = remember(periodTransactions, searchQuery) {
        if (searchQuery.isBlank()) {
            periodTransactions
        } else {
            val q = searchQuery.trim().lowercase()
            periodTransactions.filter {
                it.label.lowercase().contains(q) ||
                it.date.contains(q) ||
                it.amount.toString().contains(q) ||
                formatAmountValue(it.amount).contains(q)
            }
        }
    }

    // Group transactions by month (newest to oldest)
    val transactionsByMonth = remember(displayedTransactions, targetMonths) {
        val grouped = displayedTransactions.groupBy { it.importedAtMonth }
        targetMonths.map { monthKey ->
            monthKey to (grouped[monthKey] ?: emptyList())
        }
    }

    // Net realized for the period
    val totalRealized = remember(periodTransactions, isCredit) {
        if (isCredit) {
            periodTransactions.sumOf { if (!it.isDebit) it.amount else -it.amount }
        } else {
            periodTransactions.sumOf { if (it.isDebit) it.amount else -it.amount }
        }
    }

    // Count of active months with operations
    val activeMonthsWithOps = remember(periodTransactions) {
        periodTransactions.map { it.importedAtMonth }.distinct().size
    }

    val isBudgetModified = remember(currentMonthlyBudget, category.estimatedBudget) {
        kotlin.math.abs(currentMonthlyBudget - category.estimatedBudget) > 0.01
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .systemBarsPadding()
                .imePadding()
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .padding(vertical = 12.dp)
                .testTag("category_budget_history_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top Bar: Category Title, Badges, Close Button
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
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    when {
                                        isCredit -> MaterialTheme.colorScheme.primaryContainer
                                        isSavings -> Color(0xFFE3F2FD)
                                        isArchived -> MaterialTheme.colorScheme.tertiaryContainer
                                        else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                                    },
                                    RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    isCredit -> Icons.AutoMirrored.Filled.TrendingUp
                                    isSavings -> Icons.Default.Savings
                                    isArchived -> Icons.Default.Archive
                                    else -> Icons.Default.Receipt
                                },
                                contentDescription = null,
                                tint = when {
                                    isCredit -> MaterialTheme.colorScheme.primary
                                    isSavings -> Color(0xFF1565C0)
                                    isArchived -> MaterialTheme.colorScheme.onTertiaryContainer
                                    else -> MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column {
                            Text(
                                text = category.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SuggestionChip(
                                    onClick = {},
                                    label = {
                                        Text(
                                            when {
                                                isCredit -> "Revenu"
                                                isSavings -> "Épargne"
                                                else -> "Dépense"
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = when {
                                            isCredit -> Color(0xFFE8F5E9)
                                            isSavings -> Color(0xFFE3F2FD)
                                            else -> Color(0xFFFFEBEE)
                                        },
                                        labelColor = when {
                                            isCredit -> Color(0xFF2E7D32)
                                            isSavings -> Color(0xFF1565C0)
                                            else -> Color(0xFFC62828)
                                        }
                                    ),
                                    border = null,
                                    modifier = Modifier.height(24.dp)
                                )

                                if (isArchived) {
                                    SuggestionChip(
                                        onClick = {},
                                        label = {
                                            Text(
                                                "Archivée",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        colors = SuggestionChipDefaults.suggestionChipColors(
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            labelColor = MaterialTheme.colorScheme.onTertiaryContainer
                                        ),
                                        border = null,
                                        modifier = Modifier.height(24.dp)
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("close_category_history_dialog_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Fermer")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Editable Budget Header Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Editable budget row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = budgetInputStr,
                                onValueChange = { input ->
                                    budgetInputStr = input.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }
                                },
                                label = { Text("Budget mensuel prévisionnel", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                trailingIcon = {
                                    Text("€ / mois", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(end = 10.dp))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("budget_input_field"),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                            )

                            Button(
                                onClick = {
                                    val newB = budgetInputStr.replace(',', '.').toDoubleOrNull()
                                    if (newB != null) {
                                        onSaveBudget(category, newB)
                                    }
                                },
                                enabled = isBudgetModified,
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("save_budget_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Valider", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Summary: Realized vs Budget for selected period
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Réalisé ($actualPeriodCount mois)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatAmount(totalRealized, decimals = false),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isCredit || isSavings) {
                                        if (totalRealized < 0.0) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                                    } else if (periodBudget > 0 && totalRealized > periodBudget) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Budget prévu ($actualPeriodCount mois)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatAmount(periodBudget, decimals = false),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // Progress Gauge Bar
                        BudgetGaugeBar(
                            realized = totalRealized,
                            budget = periodBudget,
                            isCredit = isCredit || isSavings
                        )

                        // Budget compliance / variance text
                        val diff = totalRealized - periodBudget
                        val (varianceText, varianceColor) = when {
                            periodBudget <= 0.0 -> {
                                when {
                                    kotlin.math.abs(totalRealized) < 0.01 ->
                                        "Budget mensuel non défini" to MaterialTheme.colorScheme.onSurfaceVariant
                                    isCredit ->
                                        "Revenus enregistrés sans budget défini" to MaterialTheme.colorScheme.primary
                                    isSavings ->
                                        "Épargne enregistrée sans budget défini" to Color(0xFF1565C0)
                                    else ->
                                        "Dépenses enregistrées sans budget défini" to MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            }
                            isCredit -> {
                                when {
                                    diff > 0.5 ->
                                        "Objectif dépassé (+${formatAmount(diff, decimals = false)})" to Color(0xFF2E7D32)
                                    diff >= -0.5 ->
                                        "Objectif de revenus atteint" to Color(0xFF2E7D32)
                                    else ->
                                        "Manque ${formatAmount(-diff, decimals = false)} pour atteindre l'objectif" to Color(0xFFE65100)
                                }
                            }
                            isSavings -> {
                                when {
                                    diff > 0.5 ->
                                        "Objectif d'épargne dépassé (+${formatAmount(diff, decimals = false)})" to Color(0xFF2E7D32)
                                    diff >= -0.5 ->
                                        "Objectif d'épargne atteint" to Color(0xFF2E7D32)
                                    else ->
                                        "Reste ${formatAmount(-diff, decimals = false)} pour atteindre l'objectif" to Color(0xFFE65100)
                                }
                            }
                            else -> {
                                when {
                                    diff > 0.5 ->
                                        "Dépassement de ${formatAmount(diff, decimals = false)} sur la période" to MaterialTheme.colorScheme.error
                                    diff >= -0.5 ->
                                        "Budget exactement respecté" to Color(0xFF2E7D32)
                                    else ->
                                        "Budget respecté (${formatAmount(-diff, decimals = false)} d'économie)" to Color(0xFF2E7D32)
                                }
                            }
                        }

                        Text(
                            text = varianceText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = varianceColor
                        )
                    }
                }

                // Period Filter Chips (Synchronized with loaded months)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        1 to "1 mois",
                        3 to "3 mois",
                        6 to "6 mois",
                        12 to "1 an"
                    ).forEach { (periodCount, label) ->
                        val isSelected = selectedPeriodMonths == periodCount
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedPeriodMonths = periodCount },
                            label = {
                                Text(
                                    label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("period_chip_$periodCount")
                        )
                    }
                }

                // Category lifecycle status message (Creation, months with operations, or archived)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)

                        val statusMsg = if (isArchived) {
                            "Catégorie archivée : l'historique complet des opérations passées reste consultable."
                        } else if (earliestActiveMonth != null && targetMonths.isNotEmpty() && earliestActiveMonth > targetMonths.last()) {
                            "Catégorie active depuis ${formatMonthLabel(earliestActiveMonth)} ($activeMonthsWithOps mois avec opérations sur les $actualPeriodCount mois chargés)."
                        } else {
                            "$activeMonthsWithOps mois avec opérations sur les $actualPeriodCount mois chargés (Moyenne : ${formatAmount(if (actualPeriodCount > 0) totalRealized / actualPeriodCount else 0.0, decimals = false)} / mois)."
                        }

                        Text(
                            text = statusMsg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }

                // Operations Search Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Rechercher dans les opérations...", fontSize = 12.sp) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Effacer", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("operations_search_field"),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    shape = RoundedCornerShape(12.dp)
                )

                // List of Operations grouped by month
                if (periodTransactions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                            Text(
                                "Aucune opération enregistrée",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Cette catégorie n'a enregistré aucune transaction sur les $actualPeriodCount derniers mois chargés.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else if (displayedTransactions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Aucune opération ne correspond à la recherche.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("category_operations_lazy_column"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        transactionsByMonth.forEach { (monthKey, txsInMonth) ->
                            item(key = "header_$monthKey") {
                                val monthTotal = if (isCredit) {
                                    txsInMonth.sumOf { if (!it.isDebit) it.amount else -it.amount }
                                } else {
                                    txsInMonth.sumOf { if (it.isDebit) it.amount else -it.amount }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.CalendarMonth,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = formatMonthLabel(monthKey),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        Text(
                                            text = if (txsInMonth.isEmpty()) "0 opération" else "${txsInMonth.size} op. (${formatAmount(monthTotal, decimals = false)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (txsInMonth.isEmpty()) {
                                item(key = "empty_$monthKey") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Aucune opération en ${formatMonthLabel(monthKey)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            } else {
                                items(txsInMonth, key = { it.id }) { tx ->
                                    OperationItemCard(
                                        transaction = tx,
                                        isCreditCategory = isCredit
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Bottom Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${displayedTransactions.size} opération(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("dialog_close_button")
                        ) {
                            Text("Fermer")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OperationItemCard(
    transaction: BankTransaction,
    isCreditCategory: Boolean
) {
    val parsed = remember(transaction.label) { TransactionLabelParser.parse(transaction.label) }
    val displayDate = parsed.purchaseDate ?: transaction.date

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("transaction_item_${transaction.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = parsed.cleanLabel.ifBlank { transaction.label },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formatFrenchDate(displayDate, transaction.date),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (parsed.cardDigits != null) {
                        Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text("💳 *${parsed.cardDigits}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                        }
                    }
                    if (transaction.isValidated) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Validée",
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            val txColor = if (transaction.isDebit) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
            Text(
                text = "${if (transaction.isDebit) "-" else "+"}${formatAmountValue(transaction.amount, decimals = true)} €",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.ExtraBold,
                color = txColor
            )
        }
    }
}
