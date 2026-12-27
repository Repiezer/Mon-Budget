package com.example.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.formatAmount
import com.example.data.formatAmountValue
import kotlinx.coroutines.launch

@Composable
fun ReportScreen(
    dashboardViewModel: DashboardViewModel,
    profileViewModel: ProfileViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activeProfile by profileViewModel.activeProfile.collectAsState()
    val categories by dashboardViewModel.categories.collectAsState()
    val transactions by dashboardViewModel.transactions.collectAsState()
    val checkingBalances by dashboardViewModel.checkingBalances.collectAsState()
    val accounts by dashboardViewModel.accounts.collectAsState()
    val accountHistory by dashboardViewModel.accountHistory.collectAsState()
    val goals by dashboardViewModel.goals.collectAsState()

    var selectedRange by remember { mutableStateOf(ReportHistoryRange.LAST_6M) }
    var expandedSections by remember { mutableStateOf(emptySet<ReportSection>()) }
    var selectedFlowMonth by remember { mutableStateOf<String?>(null) }
    var selectedSavingsMonth by remember { mutableStateOf<String?>(null) }
    var isExportingPdf by remember { mutableStateOf(false) }

    val snapshot = remember(
        activeProfile,
        categories,
        transactions,
        checkingBalances,
        accounts,
        accountHistory,
        goals,
        selectedRange
    ) {
        buildMonthlyReportSnapshot(
            profileName = activeProfile?.name.orEmpty(),
            safetyMargin = activeProfile?.safetyMargin ?: 0.10,
            categories = categories,
            transactions = transactions,
            checkingBalances = checkingBalances,
            accounts = accounts,
            accountHistory = accountHistory,
            goals = goals,
            historyRange = selectedRange,
            enableSavings = activeProfile?.enableSavings ?: true,
            enableGoals = activeProfile?.isGoalsEnabled ?: true
        )
    }

    fun toggleSection(section: ReportSection) {
        expandedSections = if (section in expandedSections) {
            expandedSections - section
        } else {
            expandedSections + section
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // En-tête + bouton d'export PDF
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rapport",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "À date · ${snapshot.generatedDateLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalButton(
                    onClick = {
                        if (!isExportingPdf) {
                            isExportingPdf = true
                            scope.launch {
                                val result = generateReportPdfUri(context, snapshot)
                                isExportingPdf = false
                                result.onSuccess { uri ->
                                    shareReportPdf(context, uri, snapshot.activeMonthLabel)
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        "Impossible de générer le PDF.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    },
                    enabled = !isExportingPdf,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("export_pdf_button")
                ) {
                    if (isExportingPdf) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "Exporter en PDF",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Exporter PDF",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Bandeau 3 KPI clés (sans redondance)
            ReportHeroKpiStrip(snapshot = snapshot)

            // 1. Section Budget du mois
            val netDisplay = if (snapshot.hasRealizedData) snapshot.realizedNet else snapshot.plannedNet
            val budgetHeadline = "${if (netDisplay > 0) "+" else ""}${formatAmount(netDisplay, false)}"
            val budgetSub = if (snapshot.hasRealizedData) {
                "${snapshot.activeMonthLabel} · Réalisé"
            } else {
                "${snapshot.activeMonthLabel} · Prévu"
            }
            CollapsibleReportCard(
                title = "Budget",
                subtitle = budgetSub,
                metricText = budgetHeadline,
                metricColor = if (netDisplay >= 0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                icon = Icons.Default.AccountBalanceWallet,
                expanded = ReportSection.BUDGET in expandedSections,
                onToggle = { toggleSection(ReportSection.BUDGET) },
                testTag = "report_section_budget"
            ) {
                ReportBudgetExpandedContent(snapshot = snapshot)
            }

            // 2. Section Épargne (& Projets si actif)
            if (snapshot.enableSavings) {
                val savingsSub = if (snapshot.lockedSavings > 0.01) {
                    "Dont ${formatAmount(snapshot.lockedSavings, false)} bloqué"
                } else {
                    "100 % disponible"
                }
                val sectionTitle = if (snapshot.enableGoals) "Épargne & Projets" else "Épargne"
                val sectionMetric = if (snapshot.enableGoals) {
                    if (snapshot.totalMonthlyEffort > 0.01) {
                        "${formatAmountValue(snapshot.totalMonthlyEffort, false)} €/m"
                    } else {
                        "Financé"
                    }
                } else {
                    formatAmount(snapshot.totalSavings, false)
                }
                CollapsibleReportCard(
                    title = sectionTitle,
                    subtitle = savingsSub,
                    metricText = sectionMetric,
                    metricColor = if (snapshot.enableGoals && snapshot.overdueGoalsCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    icon = Icons.Default.Savings,
                    expanded = ReportSection.SAVINGS in expandedSections,
                    onToggle = { toggleSection(ReportSection.SAVINGS) },
                    testTag = "report_section_savings"
                ) {
                    ReportSavingsExpandedContent(snapshot = snapshot)
                }
            }

            // 3. Section Conseils & Alertes
            val adviceHeadline = if (snapshot.alertCount == 0) {
                "Équilibré"
            } else {
                "${snapshot.alertCount} alerte${if (snapshot.alertCount > 1) "s" else ""}"
            }
            val adviceSub = snapshot.advices.firstOrNull()?.title ?: "Aucun conseil actif"
            CollapsibleReportCard(
                title = "Conseils",
                subtitle = adviceSub,
                metricText = adviceHeadline,
                metricColor = if (snapshot.alertCount == 0) Color(0xFF2E7D32) else Color(0xFFD84315),
                icon = Icons.Default.Lightbulb,
                expanded = ReportSection.ADVICE in expandedSections,
                onToggle = { toggleSection(ReportSection.ADVICE) },
                testTag = "report_section_advice"
            ) {
                ReportAdviceExpandedContent(snapshot = snapshot)
            }

            // 4. Section Routine du mois
            val routineSub = "${snapshot.activeMonthLabel} · ${snapshot.routineSteps.count { it.done }}/${snapshot.routineSteps.size} étapes"
            val routineColor = when (snapshot.routineStatus) {
                RoutineStatus.VALIDATED -> Color(0xFF2E7D32)
                RoutineStatus.IN_PROGRESS -> Color(0xFFE65100)
                RoutineStatus.TODO -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            CollapsibleReportCard(
                title = "Routine du mois",
                subtitle = routineSub,
                metricText = snapshot.routineStatus.label,
                metricColor = routineColor,
                icon = Icons.Default.Checklist,
                expanded = ReportSection.ROUTINE in expandedSections,
                onToggle = { toggleSection(ReportSection.ROUTINE) },
                testTag = "report_section_routine"
            ) {
                ReportRoutineExpandedContent(snapshot = snapshot)
            }

            // ==================== PARTIE HISTORIQUE (GRAPHIQUES MINIMALISTES) ====================
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Évolution",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // Sélecteur rapide 3M · 6M · 12M · Tout
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ReportHistoryRange.values().forEach { range ->
                            val isSelected = selectedRange == range
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        selectedRange = range
                                        selectedFlowMonth = null
                                        selectedSavingsMonth = null
                                    }
                                    .testTag("history_range_${range.name}")
                            ) {
                                Text(
                                    text = range.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            MonthlyFlowMinimalChart(
                points = snapshot.flowHistory,
                selectedMonthKey = selectedFlowMonth,
                onSelectMonth = { selectedFlowMonth = it }
            )

            if (snapshot.enableSavings) {
                SavingsEvolutionMinimalChart(
                    points = snapshot.savingsHistory,
                    selectedMonthKey = selectedSavingsMonth,
                    onSelectMonth = { selectedSavingsMonth = it }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ReportHeroKpiStrip(snapshot: MonthlyReportSnapshot) {
    val netAfterMargin = snapshot.previsionnelFinDeMois - (snapshot.incomeBudgeted * 0.20)
    val dispoText = when {
        !snapshot.hasCheckingBalance -> "—"
        snapshot.checkingBalance < 0.0 -> "Découvert"
        netAfterMargin < 0.0 -> "Sous marge"
        snapshot.disponibleLibre < 0.0 -> "0 €"
        else -> formatAmount(snapshot.disponibleLibre, decimals = false)
    }
    val dispoColor = when {
        !snapshot.hasCheckingBalance -> MaterialTheme.colorScheme.onSurfaceVariant
        snapshot.checkingBalance < 0.0 -> MaterialTheme.colorScheme.error
        snapshot.disponibleLibre < 0.0 -> Color(0xFFE65100)
        else -> Color(0xFF2E7D32)
    }
    val routineColor = when (snapshot.routineStatus) {
        RoutineStatus.VALIDATED -> Color(0xFF2E7D32)
        RoutineStatus.IN_PROGRESS -> Color(0xFFE65100)
        RoutineStatus.TODO -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeroKpiCell(
                label = "Surplus disponible",
                value = dispoText,
                valueColor = dispoColor,
                modifier = Modifier.weight(1f)
            )
            if (snapshot.enableSavings) {
                VerticalDivider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
                HeroKpiCell(
                    label = "Épargne",
                    value = formatAmount(snapshot.totalSavings, decimals = false),
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
            VerticalDivider(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
            HeroKpiCell(
                label = "Routine",
                value = snapshot.routineStatus.label,
                valueColor = routineColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HeroKpiCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CollapsibleReportCard(
    title: String,
    subtitle: String,
    metricText: String,
    metricColor: Color,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "chevron_rotation"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = metricText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = metricColor,
                    maxLines = 1,
                    softWrap = false
                )

                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Réduire $title" else "Déplier $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    content()
                }
            }
        }
    }
}

@Composable
private fun ReportBudgetExpandedContent(snapshot: MonthlyReportSnapshot) {
    ReportDetailRow(
        label = "Revenus",
        value = if (snapshot.hasRealizedData) {
            "${formatAmount(snapshot.incomeRealized, false)} / ${formatAmount(snapshot.incomeBudgeted, false)}"
        } else {
            "${formatAmount(snapshot.incomeBudgeted, false)} prévu"
        },
        valueColor = Color(0xFF2E7D32)
    )
    ReportDetailRow(
        label = "Dépenses",
        value = if (snapshot.hasRealizedData) {
            "${formatAmount(snapshot.expenseRealized, false)} / ${formatAmount(snapshot.expenseBudgeted, false)}"
        } else {
            "${formatAmount(snapshot.expenseBudgeted, false)} prévu"
        },
        valueColor = MaterialTheme.colorScheme.error
    )
    if (snapshot.hasCheckingBalance) {
        ReportDetailRow(
            label = snapshot.forecastEndLabel,
            value = formatAmount(snapshot.previsionnelFinDeMois, false),
            valueColor = if (snapshot.previsionnelFinDeMois >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
        )
    }

    if (snapshot.hasRealizedData && snapshot.categoryRows.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        snapshot.categoryRows.take(5).forEach { cat ->
            val isUnfavorable = cat.variance < -1.0
            ReportDetailRow(
                label = cat.name,
                value = "${formatAmount(cat.realized, false)} / ${formatAmount(cat.budgeted, false)}",
                valueColor = if (isUnfavorable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReportSavingsExpandedContent(snapshot: MonthlyReportSnapshot) {
    ReportDetailRow(
        label = "Disponible immédiatement",
        value = formatAmount(snapshot.immediateSavings, false),
        valueColor = Color(0xFF2E7D32)
    )
    if (snapshot.lockedSavings > 0.01) {
        ReportDetailRow(
            label = "Épargne bloquée",
            value = formatAmount(snapshot.lockedSavings, false),
            valueColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (snapshot.accountRows.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        snapshot.accountRows.forEach { acc ->
            ReportDetailRow(
                label = acc.name,
                value = formatAmount(acc.totalBalance, false),
                valueColor = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    if (snapshot.enableGoals && snapshot.goalEfforts.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        snapshot.goalEfforts.forEach { effort ->
            val g = effort.goalFunding.goal
            val pct = if (effort.goalFunding.totalTargetWithMargin > 0) {
                ((effort.goalFunding.fundedAmount / effort.goalFunding.totalTargetWithMargin) * 100).toInt().coerceIn(0, 100)
            } else 0
            val valueText = when {
                effort.remainingToFund <= 0.01 -> "100 %"
                effort.isOverdue -> "$pct % · Dépassé"
                effort.isCushionSmoothed -> "$pct % · ${formatAmountValue(effort.monthlyAmount, false)} €/m (12m)"
                else -> "$pct % · ${formatAmountValue(effort.monthlyAmount, false)} €/m"
            }
            ReportDetailRow(
                label = "${g.emoji.ifBlank { "📌" }} ${g.name}",
                value = valueText,
                valueColor = if (effort.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReportAdviceExpandedContent(snapshot: MonthlyReportSnapshot) {
    if (snapshot.advices.isEmpty()) {
        Text(
            text = "Aucun point d'attention particulier.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    snapshot.advices.forEach { advice ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(advice.badgeColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = advice.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (advice.shortSummary.isNotBlank()) {
                    Text(
                        text = advice.shortSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = advice.highlightAmountText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (advice.isPositiveHighlight) advice.badgeColor else MaterialTheme.colorScheme.error,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ReportRoutineExpandedContent(snapshot: MonthlyReportSnapshot) {
    snapshot.routineSteps.forEach { step ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (step.done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (step.done) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = step.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = step.detail,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (step.done) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ReportDetailRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
