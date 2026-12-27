package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.formatAmount

@Composable
fun HealthyBalanceVisual(
    metric: HealthyBalanceMetric,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val maxFlow = maxOf(
        metric.incomeMonthly,
        metric.expensesMonthly,
        if (metric.showSavingsRow) metric.savingsMonthly else 0.0,
        if (metric.showSavingsRow && metric.showRequiredComparison) metric.requiredSavingsMonthly else 0.0,
        1.0
    )
    val incomeFraction = (metric.incomeMonthly / maxFlow).toFloat().coerceIn(0f, 1f)
    val expensesFraction = (metric.expensesMonthly / maxFlow).toFloat().coerceIn(0f, 1f)
    val savingsFraction = (metric.savingsMonthly / maxFlow).toFloat().coerceIn(0f, 1f)
    val requiredFraction = (metric.requiredSavingsMonthly / maxFlow).toFloat().coerceIn(0f, 1f)

    val expensesColor = Color(0xFF607D8B)
    val savingsColor = Color(0xFF1565C0)
    val coversRequired = !metric.showRequiredComparison ||
        metric.savingsMonthly >= metric.requiredSavingsMonthly - 0.5
    val requiredStatusColor = if (coversRequired) accentColor else Color(0xFFE65100)
    val remainingColor = if (metric.remainingMonthly >= -0.5) accentColor else Color(0xFFE65100)
    val markerColor = MaterialTheme.colorScheme.onSurface
    val remainingPrefix = if (metric.remainingMonthly >= 0.0) "+" else ""

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("healthy_balance_visual"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Revenus / Dépenses / Épargne proportional horizontal bars
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                BudgetComparisonBarRow(
                    label = "Revenus",
                    amountText = formatAmount(metric.incomeMonthly, decimals = false),
                    fraction = incomeFraction,
                    barColor = accentColor,
                    valueColor = MaterialTheme.colorScheme.onSurface
                )
                BudgetComparisonBarRow(
                    label = "Dépenses",
                    amountText = formatAmount(metric.expensesMonthly, decimals = false),
                    fraction = expensesFraction,
                    barColor = expensesColor,
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (metric.showSavingsRow) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Épargne",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(64.dp)
                            )
                            Canvas(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .testTag("healthy_savings_vs_required_bar")
                            ) {
                                val barHeight = size.height * 0.80f
                                val barTop = (size.height - barHeight) / 2f
                                val corner = CornerRadius(barHeight / 2f, barHeight / 2f)

                                drawRoundRect(
                                    color = savingsColor.copy(alpha = 0.13f),
                                    topLeft = Offset(0f, barTop),
                                    size = Size(size.width, barHeight),
                                    cornerRadius = corner
                                )

                                if (savingsFraction > 0f) {
                                    val fillWidth = (size.width * savingsFraction)
                                        .coerceAtLeast(barHeight)
                                        .coerceAtMost(size.width)
                                    drawRoundRect(
                                        color = savingsColor,
                                        topLeft = Offset(0f, barTop),
                                        size = Size(fillWidth, barHeight),
                                        cornerRadius = corner
                                    )
                                }

                                if (metric.showRequiredComparison) {
                                    val markerX = (size.width * requiredFraction)
                                        .coerceIn(2.dp.toPx(), size.width - 2.dp.toPx())
                                    drawLine(
                                        color = markerColor,
                                        start = Offset(markerX, 0f),
                                        end = Offset(markerX, size.height),
                                        strokeWidth = 2.dp.toPx()
                                    )
                                }
                            }
                            Text(
                                text = formatAmount(metric.savingsMonthly, decimals = false),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = savingsColor,
                                maxLines = 1,
                                softWrap = false,
                                textAlign = TextAlign.End,
                                modifier = Modifier.widthIn(min = 58.dp)
                            )
                        }

                        if (metric.showRequiredComparison) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 72.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (coversRequired) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = requiredStatusColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                val comparator = if (coversRequired) "≥" else "<"
                                Text(
                                    text = "$comparator ${formatAmount(metric.requiredSavingsMonthly, decimals = false)}/m requis",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = requiredStatusColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            // Reste mensuel (Revenus - Dépenses - Épargne)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Reste mensuel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "$remainingPrefix${formatAmount(metric.remainingMonthly, decimals = false)}/m",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = remainingColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun BudgetComparisonBarRow(
    label: String,
    amountText: String,
    fraction: Float,
    barColor: Color,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(64.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(CircleShape)
                .background(barColor.copy(alpha = 0.13f))
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction.coerceAtLeast(0.03f))
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }
        Text(
            text = amountText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 58.dp)
        )
    }
}

@Composable
fun SavingsEffortGapVisual(
    metric: SavingsEffortGapMetric,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val maxScale = maxOf(metric.recommendedMonthly, metric.capacityMonthly, 1.0)
    val recommendedFraction = (metric.recommendedMonthly / maxScale).toFloat().coerceIn(0f, 1f)
    val capacityFraction = (metric.capacityMonthly / maxScale).toFloat().coerceIn(0f, 1f)
    val capacityColor = Color(0xFF2E7D32)
    val deficitTint = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("savings_effort_gap_visual"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BudgetComparisonBarRow(
                label = "Requis",
                amountText = "${formatAmount(metric.recommendedMonthly, decimals = false)}/m",
                fraction = recommendedFraction,
                barColor = accentColor,
                valueColor = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Capacité",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.width(64.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(deficitTint)
                ) {
                    if (capacityFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(capacityFraction.coerceAtLeast(0.03f))
                                .clip(CircleShape)
                                .background(capacityColor)
                        )
                    }
                }
                Text(
                    text = "${formatAmount(metric.capacityMonthly, decimals = false)}/m",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = capacityColor,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 58.dp)
                )
            }
        }
    }
}

