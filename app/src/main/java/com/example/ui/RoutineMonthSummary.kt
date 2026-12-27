package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BankTransaction
import com.example.data.Category
import com.example.data.formatAmount
import com.example.data.isCreditCategory
import com.example.data.isSavingsCategory
import kotlin.math.abs

enum class RoutineSectionKind {
    INCOME,
    SAVINGS,
    EXPENSE
}

data class RoutineSectionPalette(
    val accent: Color,
    val track: Color,
    val chipBackground: Color,
    val icon: ImageVector
)

@Composable
fun routineSectionPalette(kind: RoutineSectionKind): RoutineSectionPalette {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return when (kind) {
        RoutineSectionKind.INCOME -> {
            val accent = if (isDark) Color(0xFF6EE7B7) else Color(0xFF15803D)
            RoutineSectionPalette(
                accent = accent,
                track = accent.copy(alpha = if (isDark) 0.20f else 0.16f),
                chipBackground = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
                icon = Icons.Default.TrendingUp
            )
        }
        RoutineSectionKind.SAVINGS -> {
            val accent = if (isDark) Color(0xFF93C5FD) else Color(0xFF2563EB)
            RoutineSectionPalette(
                accent = accent,
                track = accent.copy(alpha = if (isDark) 0.22f else 0.16f),
                chipBackground = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
                icon = Icons.Default.Savings
            )
        }
        RoutineSectionKind.EXPENSE -> {
            val accent = MaterialTheme.colorScheme.error
            RoutineSectionPalette(
                accent = accent,
                track = MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDark) 0.45f else 0.55f),
                chipBackground = MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDark) 0.35f else 0.40f),
                icon = Icons.Default.TrendingDown
            )
        }
    }
}

data class UnifiedCategoryItem(
    val category: Category?,
    val categoryName: String,
    val section: RoutineSectionKind,
    val debitsSum: Double,
    val creditsSum: Double,
    val netAmount: Double,
    val isDebitDominated: Boolean,
    val txCount: Int
) {
    fun toCategorySummaryItem(): CategorySummaryItem = CategorySummaryItem(
        category = category,
        categoryName = categoryName,
        debitsSum = debitsSum,
        creditsSum = creditsSum,
        netAmount = netAmount,
        isDebitDominated = isDebitDominated
    )
}

data class RoutineMonthSection(
    val kind: RoutineSectionKind,
    val title: String,
    val totalAmount: Double,
    val items: List<UnifiedCategoryItem>
)

/**
 * Construit les 3 sections ordonnées d'un mois à jour :
 * 1. Revenus (tri décroissant)
 * 2. Épargne (tri décroissant)
 * 3. Dépenses (tri décroissant)
 */
fun buildUnifiedMonthSections(
    monthTransactions: List<BankTransaction>,
    categories: List<Category>
): List<RoutineMonthSection> {
    if (monthTransactions.isEmpty()) return emptyList()

    val categoriesById = categories.associateBy { it.id }
    val grouped = monthTransactions.groupBy { tx ->
        tx.categoryId?.takeIf { categoriesById.containsKey(it) }
    }

    val items = grouped.mapNotNull { (resolvedCatId, txList) ->
        val cat = if (resolvedCatId != null) categoriesById[resolvedCatId] else null
        val catName = cat?.name ?: "Non catégorisé"
        val debits = txList.filter { it.isDebit }.sumOf { it.amount }
        val credits = txList.filter { !it.isDebit }.sumOf { it.amount }
        if (debits == 0.0 && credits == 0.0) return@mapNotNull null

        val (section, netAmount, isDebitDom) = when {
            cat != null && cat.isSavingsCategory() -> {
                val net = abs(debits - credits)
                Triple(RoutineSectionKind.SAVINGS, net, debits >= credits)
            }
            cat != null && cat.isCreditCategory() -> {
                if (credits >= debits) {
                    Triple(RoutineSectionKind.INCOME, credits - debits, false)
                } else {
                    Triple(RoutineSectionKind.EXPENSE, debits - credits, true)
                }
            }
            cat != null -> {
                if (debits >= credits) {
                    Triple(RoutineSectionKind.EXPENSE, debits - credits, true)
                } else {
                    Triple(RoutineSectionKind.INCOME, credits - debits, false)
                }
            }
            else -> {
                if (credits > debits) {
                    Triple(RoutineSectionKind.INCOME, credits - debits, false)
                } else {
                    Triple(RoutineSectionKind.EXPENSE, debits - credits, true)
                }
            }
        }

        if (netAmount <= 0.001) return@mapNotNull null

        UnifiedCategoryItem(
            category = cat,
            categoryName = catName,
            section = section,
            debitsSum = debits,
            creditsSum = credits,
            netAmount = netAmount,
            isDebitDominated = isDebitDom,
            txCount = txList.size
        )
    }

    val incomeItems = items
        .filter { it.section == RoutineSectionKind.INCOME }
        .sortedByDescending { it.netAmount }
    val savingsItems = items
        .filter { it.section == RoutineSectionKind.SAVINGS }
        .sortedByDescending { it.netAmount }
    val expenseItems = items
        .filter { it.section == RoutineSectionKind.EXPENSE }
        .sortedByDescending { it.netAmount }

    return buildList {
        if (incomeItems.isNotEmpty()) {
            add(
                RoutineMonthSection(
                    kind = RoutineSectionKind.INCOME,
                    title = "Revenus",
                    totalAmount = incomeItems.sumOf { it.netAmount },
                    items = incomeItems
                )
            )
        }
        if (savingsItems.isNotEmpty()) {
            add(
                RoutineMonthSection(
                    kind = RoutineSectionKind.SAVINGS,
                    title = "Épargne",
                    totalAmount = savingsItems.sumOf { it.netAmount },
                    items = savingsItems
                )
            )
        }
        if (expenseItems.isNotEmpty()) {
            add(
                RoutineMonthSection(
                    kind = RoutineSectionKind.EXPENSE,
                    title = "Dépenses",
                    totalAmount = expenseItems.sumOf { it.netAmount },
                    items = expenseItems
                )
            )
        }
    }
}

/**
 * Calcule l'ensemble des mois devant allumer la pastille rouge sur les flèches ← / → :
 * - Mois ayant au moins une opération en attente
 * - Mois vides intercalés entre le premier et le dernier mois importé
 * - Dernier mois révolu s'il ne possède encore aucune opération
 */
fun computeAttentionMonths(
    allTransactions: List<BankTransaction>,
    currentCalendarMonth: String
): Set<String> {
    val result = mutableSetOf<String>()
    // Uniquement les mois révolus : une opération décalée dans le mois en cours/futur ne déclenche pas d'alerte
    val byMonth = allTransactions
        .filter { it.importedAtMonth.length >= 7 && it.importedAtMonth < currentCalendarMonth }
        .groupBy { it.importedAtMonth }

    // 1. Mois avec opérations en attente
    byMonth.forEach { (monthKey, txs) ->
        if (txs.any { !it.isValidated }) {
            result.add(monthKey)
        }
    }

    // 2. Mois vides intercalés entre deux mois renseignés
    val importedMonths = byMonth.keys.sorted()
    if (importedMonths.size >= 2) {
        var cursor = getNextMonthKey(importedMonths.first())
        val endMonth = importedMonths.last()
        var guard = 0
        while (cursor < endMonth && guard < 360) {
            if (!byMonth.containsKey(cursor)) {
                result.add(cursor)
            }
            val next = getNextMonthKey(cursor)
            if (next == cursor) break
            cursor = next
            guard++
        }
    }

    // 3. Dernier mois révolu s'il est encore vide
    val latestElapsedMonth = getPreviousMonthKey(currentCalendarMonth)
    if (latestElapsedMonth.length >= 7 && !byMonth.containsKey(latestElapsedMonth)) {
        result.add(latestElapsedMonth)
    }

    return result
}

@Composable
fun UnifiedMonthSummaryView(
    sections: List<RoutineMonthSection>,
    isLatestImportedMonth: Boolean,
    isMonthlyReviewDone: Boolean,
    isMonthUnelapsed: Boolean = false,
    canUploadFile: Boolean,
    isLoadingDocument: Boolean,
    onCategoryClick: (UnifiedCategoryItem) -> Unit,
    onOpenMonthlyReview: () -> Unit,
    onReloadStatement: () -> Unit,
    onImportDemo: () -> Unit,
    onDeleteMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    val incomePalette = routineSectionPalette(RoutineSectionKind.INCOME)

    Column(modifier = modifier.fillMaxSize()) {
        // Barre d'actions discrète en haut de la synthèse
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLatestImportedMonth && !isMonthUnelapsed) {
                Surface(
                    onClick = onOpenMonthlyReview,
                    shape = CircleShape,
                    color = if (isMonthlyReviewDone) incomePalette.chipBackground else MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isMonthlyReviewDone) incomePalette.accent.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("routine_monthly_review_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isMonthlyReviewDone) Icons.Default.CheckCircle else Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (isMonthlyReviewDone) incomePalette.accent else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (isMonthlyReviewDone) "Bilan fait" else "Bilan du mois",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isMonthlyReviewDone) incomePalette.accent else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            } else if (isMonthUnelapsed) {
                Text(
                    text = "Mois en cours",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = incomePalette.accent
                    )
                    Text(
                        text = "À jour",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = incomePalette.accent
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { overflowExpanded = true },
                    modifier = Modifier.testTag("routine_month_overflow_menu")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options du mois",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DropdownMenu(
                    expanded = overflowExpanded,
                    onDismissRequest = { overflowExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Recharger un relevé") },
                        leadingIcon = {
                            Icon(Icons.Default.FileUpload, contentDescription = null)
                        },
                        enabled = !isLoadingDocument && canUploadFile,
                        onClick = {
                            overflowExpanded = false
                            onReloadStatement()
                        },
                        modifier = Modifier.testTag("routine_menu_reload_statement")
                    )
                    DropdownMenuItem(
                        text = { Text("Charger un relevé démo") },
                        leadingIcon = {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        },
                        enabled = !isLoadingDocument && canUploadFile,
                        onClick = {
                            overflowExpanded = false
                            onImportDemo()
                        },
                        modifier = Modifier.testTag("routine_menu_import_demo")
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem(
                        text = {
                            Text(
                                "Supprimer ce mois",
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            overflowExpanded = false
                            onDeleteMonth()
                        },
                        modifier = Modifier.testTag("routine_menu_delete_month")
                    )
                }
            }
        }

        if (sections.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Aucune opération sur ce mois.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("routine_unified_summary_list")
            ) {
                sections.forEachIndexed { sectionIndex, section ->
                    val sectionMax = section.items.firstOrNull()?.netAmount ?: 1.0

                    item(key = "section_header_${section.kind.name}") {
                        RoutineSectionHeader(
                            section = section,
                            modifier = Modifier.padding(top = if (sectionIndex == 0) 2.dp else 14.dp, bottom = 2.dp)
                        )
                    }

                    itemsIndexed(
                        items = section.items,
                        key = { index, item -> "${section.kind.name}_${item.category?.id ?: "uncat"}_$index" }
                    ) { _, item ->
                        RoutineCategoryGaugeCard(
                            item = item,
                            sectionMaxAmount = sectionMax,
                            onClick = { onCategoryClick(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutineSectionHeader(
    section: RoutineMonthSection,
    modifier: Modifier = Modifier
) {
    val palette = routineSectionPalette(section.kind)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(palette.chipBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = palette.icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = palette.accent
                )
            }
            Text(
                text = section.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = formatAmount(section.totalAmount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = palette.accent
        )
    }
}

@Composable
private fun RoutineCategoryGaugeCard(
    item: UnifiedCategoryItem,
    sectionMaxAmount: Double,
    onClick: () -> Unit
) {
    val palette = routineSectionPalette(item.section)
    val progress = if (sectionMaxAmount > 0.0) {
        (item.netAmount / sectionMaxAmount).toFloat().coerceIn(0.03f, 1f)
    } else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("routine_category_card_${item.category?.id ?: item.categoryName}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.categoryName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
                Text(
                    text = formatAmount(item.netAmount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.accent
                )
            }

            if (item.debitsSum > 0.001 && item.creditsSum > 0.001) {
                Text(
                    text = "Débits ${formatAmount(item.debitsSum)}  •  Crédits ${formatAmount(item.creditsSum)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(palette.track)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction = progress)
                        .clip(CircleShape)
                        .background(palette.accent)
                )
            }
        }
    }
}
