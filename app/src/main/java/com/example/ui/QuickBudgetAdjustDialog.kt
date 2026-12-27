package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Category
import com.example.data.CategoryType
import com.example.data.formatAmount
import com.example.data.isCreditCategory
import com.example.data.isDebitCategory
import com.example.data.isSavingsCategory
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Dialogue rapide pour ajuster revenus, dépenses et budgets d'épargne avec remplissage automatique du besoin projets.
 */
@Composable
fun QuickBudgetAdjustDialog(
    categories: List<Category>,
    initialTab: QuickBudgetTab = QuickBudgetTab.EXPENSES,
    recommendedMonthlySavings: Double? = null,
    onDismiss: () -> Unit,
    onSaveCategoryBudget: (Category, Double) -> Unit,
    onCreateCategory: ((name: String, categoryType: CategoryType, budget: Double) -> Unit)? = null
) {
    val creditCategories = remember(categories) {
        categories.filter { it.isCreditCategory() }
            .sortedWith(compareBy<Category> { it.estimatedBudget >= 0.0 }.thenByDescending { it.estimatedBudget })
    }
    val debitCategories = remember(categories) {
        categories.filter { it.isDebitCategory() }
            .sortedWith(compareBy<Category> { it.estimatedBudget >= 0.0 }.thenByDescending { it.estimatedBudget })
    }
    val savingsCategories = remember(categories) {
        categories.filter { it.isSavingsCategory() }
            .sortedWith(compareBy<Category> { it.estimatedBudget >= 0.0 }.thenByDescending { it.estimatedBudget })
    }

    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }

    var inputValues by remember(categories) {
        mutableStateOf(
            categories.associate { cat ->
                val raw = if (cat.estimatedBudget == 0.0) "" else {
                    if (cat.estimatedBudget % 1.0 == 0.0) cat.estimatedBudget.toLong().toString()
                    else cat.estimatedBudget.toString()
                }
                cat.id to raw
            }
        )
    }

    var showNewCatForm by remember { mutableStateOf(false) }
    var newCatName by remember { mutableStateOf("") }
    var newCatAmountStr by remember(initialTab, recommendedMonthlySavings, savingsCategories.size) {
        val defaultAmount = if (
            initialTab == QuickBudgetTab.SAVINGS &&
            savingsCategories.isEmpty() &&
            recommendedMonthlySavings != null &&
            recommendedMonthlySavings >= 1.0
        ) {
            recommendedMonthlySavings.roundToLong().toString()
        } else {
            ""
        }
        mutableStateOf(defaultAmount)
    }

    fun parsedBudgetFor(cat: Category): Double {
        val raw = inputValues[cat.id] ?: ""
        if (raw.isBlank()) return 0.0
        return raw.replace(',', '.').toDoubleOrNull() ?: cat.estimatedBudget
    }

    val liveIncome = creditCategories.sumOf { parsedBudgetFor(it) }
    val liveExpenses = debitCategories.sumOf { parsedBudgetFor(it) }
    val liveSavings = savingsCategories.sumOf { parsedBudgetFor(it) }
    val liveNet = liveIncome - liveExpenses
    val liveCheckingBalance = liveIncome - liveExpenses - liveSavings
    val hasAnyNegative = categories.any { parsedBudgetFor(it) < 0.0 }

    val statusColor = when {
        hasAnyNegative -> Color(0xFFC62828)
        liveIncome <= 0.0 && liveExpenses > 0.0 -> Color(0xFFE65100)
        liveIncome > 0.0 && liveExpenses <= 0.0 -> Color(0xFFE65100)
        liveNet < 0.0 || liveCheckingBalance < -1.0 -> Color(0xFFD84315)
        liveIncome == 0.0 && liveExpenses == 0.0 -> Color(0xFF1976D2)
        else -> Color(0xFF2E7D32)
    }
    val statusBg = when {
        hasAnyNegative -> Color(0xFFFFEBEE)
        liveIncome <= 0.0 || liveExpenses <= 0.0 || liveNet < 0.0 || liveCheckingBalance < -1.0 -> Color(0xFFFFF3E0)
        else -> Color(0xFFE8F5E9)
    }
    val statusLabel = when {
        hasAnyNegative -> "Montant négatif à corriger"
        liveIncome == 0.0 && liveExpenses == 0.0 -> "Aucun budget défini"
        liveIncome <= 0.0 -> "Revenus manquants"
        liveExpenses <= 0.0 -> "Dépenses non estimées"
        liveNet < 0.0 -> "Déficit : -${formatAmount(abs(liveNet), decimals = false)}/m"
        liveCheckingBalance < -1.0 -> "Sorties > revenus : -${formatAmount(abs(liveCheckingBalance), decimals = false)}/m"
        liveSavings > 0.0 -> "Capacité : +${formatAmount(liveNet, decimals = false)}/m"
        else -> "Marge : +${formatAmount(liveNet, decimals = false)}/m"
    }

    val displayedCategories = when (selectedTab) {
        QuickBudgetTab.REVENUES -> creditCategories
        QuickBudgetTab.EXPENSES -> debitCategories
        QuickBudgetTab.SAVINGS -> savingsCategories
    }

    fun applyRecommendedSavingsTarget(targetDouble: Double) {
        if (savingsCategories.isEmpty()) return
        val targetRounded = targetDouble.roundToLong().coerceAtLeast(0L)
        val updated = inputValues.toMutableMap()
        if (savingsCategories.size == 1) {
            updated[savingsCategories.first().id] = targetRounded.toString()
        } else {
            val currentTotal = savingsCategories.sumOf { maxOf(0.0, parsedBudgetFor(it)) }
            val allocated = LongArray(savingsCategories.size)
            var sumAllocated = 0L
            savingsCategories.forEachIndexed { idx, cat ->
                val share = if (currentTotal > 0.0) {
                    (maxOf(0.0, parsedBudgetFor(cat)) / currentTotal) * targetRounded
                } else {
                    targetRounded.toDouble() / savingsCategories.size
                }
                val rounded = share.roundToLong().coerceAtLeast(0L)
                allocated[idx] = rounded
                sumAllocated += rounded
            }
            val remainder = targetRounded - sumAllocated
            if (remainder != 0L) {
                allocated[0] = (allocated[0] + remainder).coerceAtLeast(0L)
            }
            savingsCategories.forEachIndexed { idx, cat ->
                updated[cat.id] = allocated[idx].toString()
            }
        }
        inputValues = updated
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Pinned Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = statusColor
                    )
                    Text(
                        text = "Ajuster mes budgets",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                // Pinned Live Balance Summary
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = statusBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.22f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SummaryMetricItem(
                                label = "Revenus",
                                value = formatAmount(liveIncome, decimals = false),
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryMetricItem(
                                label = "Dépenses",
                                value = formatAmount(liveExpenses, decimals = false),
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (liveSavings > 0.0) {
                            HorizontalDivider(color = statusColor.copy(alpha = 0.14f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SummaryMetricItem(
                                    label = "Épargne",
                                    value = "${formatAmount(liveSavings, decimals = false)}/m",
                                    valueColor = Color(0xFF1565C0),
                                    modifier = Modifier.weight(1f)
                                )
                                SummaryMetricItem(
                                    label = "Reste compte",
                                    value = "${if (liveCheckingBalance >= 0) "+" else ""}${formatAmount(liveCheckingBalance, decimals = false)}",
                                    valueColor = if (liveCheckingBalance >= -1.0) Color(0xFF2E7D32) else Color(0xFFD84315),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Pinned Segmented Tabs (Revenus / Dépenses / Épargne)
                QuickBudgetSegmentedTabs(
                    selectedTab = selectedTab,
                    revenuesCount = creditCategories.size,
                    expensesCount = debitCategories.size,
                    savingsCount = savingsCategories.size,
                    onSelectTab = { tab ->
                        selectedTab = tab
                        showNewCatForm = false
                    }
                )

                // Scrollable middle section: only the budget list scrolls so header & footer stay accessible
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                // Live comparison: Épargne budgétée vs Nécessaire pour les projets + bouton auto-remplissage
                if (selectedTab == QuickBudgetTab.SAVINGS && recommendedMonthlySavings != null) {
                    val targetRounded = recommendedMonthlySavings.roundToLong().coerceAtLeast(0L)
                    val isUnder = recommendedMonthlySavings >= 10.0 && liveSavings < recommendedMonthlySavings * 0.95
                    val isOver = liveCheckingBalance < -1.0 && liveSavings > recommendedMonthlySavings + 10.0
                    val hasDelta = abs(liveSavings - recommendedMonthlySavings) >= 1.0
                    val compColor = when {
                        isUnder -> Color(0xFF1565C0)
                        isOver -> Color(0xFFE65100)
                        else -> Color(0xFF2E7D32)
                    }
                    val compBg = when {
                        isUnder -> Color(0xFFE3F2FD)
                        isOver -> Color(0xFFFFF3E0)
                        else -> Color(0xFFE8F5E9)
                    }
                    val compDeltaLabel = when {
                        isUnder -> "Manque +${formatAmount(recommendedMonthlySavings - liveSavings, decimals = false)}/m pour vos projets"
                        isOver -> "Excédent de +${formatAmount(liveSavings - recommendedMonthlySavings, decimals = false)}/m par rapport aux projets"
                        else -> "Épargne alignée avec vos projets ✓"
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = compBg,
                        border = BorderStroke(1.dp, compColor.copy(alpha = 0.24f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_budget_savings_vs_recommended")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Épargne budgétée",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${formatAmount(liveSavings, decimals = false)}/m",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                VerticalDivider(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .padding(horizontal = 10.dp, vertical = 2.dp),
                                    thickness = 1.dp,
                                    color = compColor.copy(alpha = 0.22f)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Nécessaire projets",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${formatAmount(recommendedMonthlySavings, decimals = false)}/m",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = compColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Text(
                                text = compDeltaLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = compColor
                            )

                            if (savingsCategories.isNotEmpty() && hasDelta) {
                                val actionText = if (savingsCategories.size == 1) {
                                    "Appliquer ${formatAmount(targetRounded.toDouble(), decimals = false)}/m"
                                } else {
                                    "Répartir ${formatAmount(targetRounded.toDouble(), decimals = false)}/m"
                                }
                                FilledTonalButton(
                                    onClick = { applyRecommendedSavingsTarget(recommendedMonthlySavings) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("quick_budget_apply_recommended_savings"),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = compColor,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = actionText,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                // Well-delimited Category Rows
                if (displayedCategories.isEmpty()) {
                    Text(
                        text = when (selectedTab) {
                            QuickBudgetTab.REVENUES -> "Aucune catégorie de revenu enregistrée."
                            QuickBudgetTab.EXPENSES -> "Aucune catégorie de dépense enregistrée."
                            QuickBudgetTab.SAVINGS -> "Aucune épargne mensuelle enregistrée."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        displayedCategories.forEach { cat ->
                            val strVal = inputValues[cat.id] ?: ""
                            val parsedVal = parsedBudgetFor(cat)
                            val isNeg = parsedVal < 0.0
                            val showRowQuickFill = selectedTab == QuickBudgetTab.SAVINGS &&
                                savingsCategories.size > 1 &&
                                recommendedMonthlySavings != null &&
                                abs(liveSavings - recommendedMonthlySavings) >= 1.0
                            val suggestedForRow = if (showRowQuickFill && recommendedMonthlySavings != null) {
                                (parsedVal + (recommendedMonthlySavings - liveSavings)).roundToLong()
                            } else {
                                null
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isNeg) {
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (isNeg) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isNeg) {
                                            Text(
                                                text = "Valeur négative",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        } else if (
                                            suggestedForRow != null &&
                                            suggestedForRow >= 0L &&
                                            suggestedForRow != parsedVal.roundToLong()
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    inputValues = inputValues.toMutableMap().apply {
                                                        put(cat.id, suggestedForRow.toString())
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("quick_budget_row_apply_${cat.id}")
                                            ) {
                                                Text(
                                                    text = "Mettre à ${formatAmount(suggestedForRow.toDouble(), decimals = false)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFF1565C0)
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = strVal,
                                        onValueChange = { input ->
                                            val filtered = input.filter { it.isDigit() || it == '.' || it == ',' }
                                            inputValues = inputValues.toMutableMap().apply { put(cat.id, filtered) }
                                        },
                                        placeholder = { Text("0", fontSize = 14.sp) },
                                        suffix = {
                                            Text(
                                                text = "€",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        singleLine = true,
                                        isError = isNeg,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.End
                                        ),
                                        modifier = Modifier
                                            .width(114.dp)
                                            .testTag("quick_budget_input_${cat.id}"),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Inline quick category creation
                if (onCreateCategory != null) {
                    if (showNewCatForm || displayedCategories.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = when (selectedTab) {
                                        QuickBudgetTab.REVENUES -> "Nouveau revenu"
                                        QuickBudgetTab.EXPENSES -> "Nouvelle dépense"
                                        QuickBudgetTab.SAVINGS -> "Nouvelle épargne"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedTextField(
                                    value = newCatName,
                                    onValueChange = { newCatName = it },
                                    label = {
                                        Text(
                                            when (selectedTab) {
                                                QuickBudgetTab.REVENUES -> "Ex : Salaire"
                                                QuickBudgetTab.EXPENSES -> "Ex : Loyer"
                                                QuickBudgetTab.SAVINGS -> "Ex : Livret A"
                                            }
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = newCatAmountStr,
                                        onValueChange = { input ->
                                            newCatAmountStr = input.filter { it.isDigit() || it == '.' || it == ',' }
                                        },
                                        label = { Text("€/mois") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    val newAmt = newCatAmountStr.replace(',', '.').toDoubleOrNull()
                                    Button(
                                        onClick = {
                                            if (newCatName.isNotBlank() && newAmt != null && newAmt > 0.0) {
                                                val targetType = when (selectedTab) {
                                                    QuickBudgetTab.REVENUES -> CategoryType.CREDIT
                                                    QuickBudgetTab.EXPENSES -> CategoryType.DEBIT
                                                    QuickBudgetTab.SAVINGS -> CategoryType.SAVINGS
                                                }
                                                onCreateCategory(
                                                    newCatName.trim(),
                                                    targetType,
                                                    newAmt
                                                )
                                                newCatName = ""
                                                newCatAmountStr = ""
                                                showNewCatForm = false
                                            }
                                        },
                                        enabled = newCatName.isNotBlank() && newAmt != null && newAmt > 0.0,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Ajouter")
                                    }
                                }
                            }
                        }
                    } else {
                        TextButton(
                            onClick = {
                                if (
                                    selectedTab == QuickBudgetTab.SAVINGS &&
                                    recommendedMonthlySavings != null &&
                                    recommendedMonthlySavings > liveSavings + 1.0
                                ) {
                                    newCatAmountStr = (recommendedMonthlySavings - liveSavings).roundToLong().toString()
                                }
                                showNewCatForm = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("quick_budget_add_category_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                when (selectedTab) {
                                    QuickBudgetTab.REVENUES -> "Ajouter un revenu"
                                    QuickBudgetTab.EXPENSES -> "Ajouter une dépense"
                                    QuickBudgetTab.SAVINGS -> "Ajouter une épargne"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Pinned Bottom Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Fermer")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            categories.forEach { cat ->
                                val updated = maxOf(0.0, parsedBudgetFor(cat))
                                if (abs(updated - cat.estimatedBudget) > 0.005) {
                                    onSaveCategoryBudget(cat, updated)
                                }
                            }
                            onDismiss()
                        },
                        enabled = !hasAnyNegative,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_budget_save_button")
                    ) {
                        Text("Enregistrer")
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricItem(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun QuickBudgetSegmentedTabs(
    selectedTab: QuickBudgetTab,
    revenuesCount: Int,
    expensesCount: Int,
    savingsCount: Int,
    onSelectTab: (QuickBudgetTab) -> Unit
) {
    val tabs = listOf(
        Triple(QuickBudgetTab.REVENUES, "Revenus", revenuesCount),
        Triple(QuickBudgetTab.EXPENSES, "Dépenses", expensesCount),
        Triple(QuickBudgetTab.SAVINGS, "Épargne", savingsCount)
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            tabs.forEach { (tab, label, count) ->
                val isSelected = selectedTab == tab
                val tag = when (tab) {
                    QuickBudgetTab.REVENUES -> "quick_budget_tab_revenues"
                    QuickBudgetTab.EXPENSES -> "quick_budget_tab_expenses"
                    QuickBudgetTab.SAVINGS -> "quick_budget_tab_savings"
                }
                Surface(
                    onClick = { onSelectTab(tab) },
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(tag)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
