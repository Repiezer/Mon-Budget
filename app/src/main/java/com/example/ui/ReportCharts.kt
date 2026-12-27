package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShowChart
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.formatAmount
import kotlin.math.max
import kotlin.math.min

private val IncomeBarColor = Color(0xFF2E7D32)
private val ExpenseBarColor = Color(0xFFE53935)
private val NetLineColor = Color(0xFF1565C0)

@Composable
fun MonthlyFlowMinimalChart(
    points: List<ReportMonthlyFlowPoint>,
    selectedMonthKey: String?,
    onSelectMonth: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Flux mensuels",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendDot(color = IncomeBarColor, label = "Rev.")
                    ChartLegendDot(color = ExpenseBarColor, label = "Dép.")
                    ChartLegendDot(color = NetLineColor, label = "Solde")
                }
            }

            if (points.size < 2) {
                MinimalChartEmptyState("Importez au moins 2 mois pour visualiser les flux")
                return@Column
            }

            val selectedPoint = points.firstOrNull { it.monthKey == selectedMonthKey }
            if (selectedPoint != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatMonthLabel(selectedPoint.monthKey),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "+${formatAmount(selectedPoint.income, decimals = false)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = IncomeBarColor,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "-${formatAmount(selectedPoint.expense, decimals = false)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ExpenseBarColor,
                                maxLines = 1,
                                softWrap = false
                            )
                            val netPrefix = if (selectedPoint.net > 0) "+" else ""
                            Text(
                                text = "$netPrefix${formatAmount(selectedPoint.net, decimals = false)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedPoint.net >= 0) NetLineColor else ExpenseBarColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            val maxBar = max(100.0, points.maxOf { max(it.income, it.expense) })
            val minNet = min(0.0, points.minOf { it.net })
            val scaleMax = maxBar * 1.1
            val scaleMin = if (minNet < 0.0) minNet * 1.15 else 0.0
            val totalSpan = max(1.0, scaleMax - scaleMin)

            val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            val surfaceColor = MaterialTheme.colorScheme.surface
            val highlightBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val slotW = size.width.toFloat() / points.size.coerceAtLeast(1)
                            val idx = (offset.x / slotW).toInt().coerceIn(0, points.lastIndex)
                            val tappedKey = points[idx].monthKey
                            onSelectMonth(if (tappedKey == selectedMonthKey) null else tappedKey)
                        }
                    }
            ) {
                val topPad = 8.dp.toPx()
                val bottomPad = 6.dp.toPx()
                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                fun yFor(value: Double): Float {
                    val ratio = ((value - scaleMin) / totalSpan).toFloat().coerceIn(0f, 1f)
                    return topPad + chartH * (1f - ratio)
                }

                val zeroY = yFor(0.0)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

                // Lignes repères très discrètes (haut et milieu)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, topPad),
                    end = Offset(size.width, topPad),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, (topPad + zeroY) / 2f),
                    end = Offset(size.width, (topPad + zeroY) / 2f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
                // Ligne zéro
                drawLine(
                    color = gridColor.copy(alpha = 0.9f),
                    start = Offset(0f, zeroY),
                    end = Offset(size.width, zeroY),
                    strokeWidth = 1.2.dp.toPx()
                )

                val slotW = size.width / points.size
                val barW = (slotW * 0.24f).coerceIn(4.dp.toPx(), 14.dp.toPx())
                val gap = (barW * 0.28f).coerceAtLeast(2.dp.toPx())
                val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

                val netOffsets = mutableListOf<Offset>()

                points.forEachIndexed { idx, pt ->
                    val centerX = slotW * idx + slotW / 2f

                    if (pt.monthKey == selectedMonthKey) {
                        drawRoundRect(
                            color = highlightBg,
                            topLeft = Offset(slotW * idx + 2.dp.toPx(), 0f),
                            size = Size((slotW - 4.dp.toPx()).coerceAtLeast(1f), size.height),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }

                    // Barre Revenus
                    val incTop = yFor(pt.income)
                    val incH = (zeroY - incTop).coerceAtLeast(2.dp.toPx())
                    drawRoundRect(
                        color = IncomeBarColor.copy(alpha = 0.85f),
                        topLeft = Offset(centerX - barW - gap / 2f, incTop),
                        size = Size(barW, incH),
                        cornerRadius = radius
                    )

                    // Barre Dépenses
                    val expTop = yFor(pt.expense)
                    val expH = (zeroY - expTop).coerceAtLeast(2.dp.toPx())
                    drawRoundRect(
                        color = ExpenseBarColor.copy(alpha = 0.82f),
                        topLeft = Offset(centerX + gap / 2f, expTop),
                        size = Size(barW, expH),
                        cornerRadius = radius
                    )

                    netOffsets.add(Offset(centerX, yFor(pt.net)))
                }

                // Courbe du solde net mensuel
                if (netOffsets.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(netOffsets.first().x, netOffsets.first().y)
                        for (i in 1 until netOffsets.size) {
                            val prev = netOffsets[i - 1]
                            val curr = netOffsets[i]
                            val midX = (prev.x + curr.x) / 2f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = NetLineColor,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    netOffsets.forEachIndexed { idx, ptOffset ->
                        val isSel = points[idx].monthKey == selectedMonthKey
                        drawCircle(
                            color = surfaceColor,
                            radius = if (isSel) 5.dp.toPx() else 3.5.dp.toPx(),
                            center = ptOffset
                        )
                        drawCircle(
                            color = if (points[idx].net >= 0) NetLineColor else ExpenseBarColor,
                            radius = if (isSel) 3.5.dp.toPx() else 2.3.dp.toPx(),
                            center = ptOffset
                        )
                    }
                }
            }

            // Étiquettes des mois (allégées automatiquement si > 7 mois)
            MonthAxisLabels(
                labels = points.map { it.shortLabel },
                selectedIndex = points.indexOfFirst { it.monthKey == selectedMonthKey }
            )
        }
    }
}

@Composable
fun SavingsEvolutionMinimalChart(
    points: List<ReportSavingsPoint>,
    selectedMonthKey: String?,
    onSelectMonth: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Patrimoine d'épargne",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val displayedPoint = points.firstOrNull { it.monthKey == selectedMonthKey } ?: points.lastOrNull()
                if (displayedPoint != null) {
                    Text(
                        text = if (selectedMonthKey != null) {
                            "${displayedPoint.shortLabel} · ${formatAmount(displayedPoint.totalSavings, decimals = false)}"
                        } else {
                            formatAmount(displayedPoint.totalSavings, decimals = false)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = lineColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (points.size < 2) {
                MinimalChartEmptyState("Historique disponible dès 2 mois d'épargne suivis")
                return@Column
            }

            val minVal = points.minOf { it.totalSavings }
            val maxVal = points.maxOf { it.totalSavings }
            val padding = max(50.0, (maxVal - minVal) * 0.18)
            val scaleMin = max(0.0, minVal - padding)
            val scaleMax = max(scaleMin + 100.0, maxVal + padding * 0.6)
            val span = max(1.0, scaleMax - scaleMin)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(135.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val stepX = size.width.toFloat() / (points.size - 1).coerceAtLeast(1)
                            val idx = ((offset.x + stepX / 2f) / stepX).toInt().coerceIn(0, points.lastIndex)
                            val tappedKey = points[idx].monthKey
                            onSelectMonth(if (tappedKey == selectedMonthKey) null else tappedKey)
                        }
                    }
            ) {
                val hPad = 10.dp.toPx()
                val topPad = 10.dp.toPx()
                val bottomPad = 8.dp.toPx()
                val usableW = (size.width - hPad * 2f).coerceAtLeast(1f)
                val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

                // Repères horizontaux légers
                drawLine(
                    color = gridColor,
                    start = Offset(0f, topPad),
                    end = Offset(size.width, topPad),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, topPad + usableH / 2f),
                    end = Offset(size.width, topPad + usableH / 2f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
                drawLine(
                    color = gridColor.copy(alpha = 0.85f),
                    start = Offset(0f, topPad + usableH),
                    end = Offset(size.width, topPad + usableH),
                    strokeWidth = 1.dp.toPx()
                )

                val stepX = usableW / (points.size - 1).coerceAtLeast(1)
                val coords = points.mapIndexed { idx, pt ->
                    val ratio = ((pt.totalSavings - scaleMin) / span).toFloat().coerceIn(0f, 1f)
                    Offset(
                        x = hPad + idx * stepX,
                        y = topPad + usableH * (1f - ratio)
                    )
                }

                val curvePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(curvePath)
                    lineTo(coords.last().x, topPad + usableH)
                    lineTo(coords.first().x, topPad + usableH)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.22f), Color.Transparent),
                        startY = topPad,
                        endY = topPad + usableH
                    )
                )

                drawPath(
                    path = curvePath,
                    color = lineColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                coords.forEachIndexed { idx, ptOffset ->
                    val isSel = points[idx].monthKey == selectedMonthKey
                    val isLast = idx == coords.lastIndex
                    if (isSel) {
                        drawLine(
                            color = lineColor.copy(alpha = 0.35f),
                            start = Offset(ptOffset.x, topPad),
                            end = Offset(ptOffset.x, topPad + usableH),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }
                    if (isSel || isLast || points.size <= 8) {
                        drawCircle(
                            color = surfaceColor,
                            radius = if (isSel) 5.5.dp.toPx() else 3.8.dp.toPx(),
                            center = ptOffset
                        )
                        drawCircle(
                            color = lineColor,
                            radius = if (isSel) 3.8.dp.toPx() else 2.5.dp.toPx(),
                            center = ptOffset
                        )
                    }
                }
            }

            MonthAxisLabels(
                labels = points.map { it.shortLabel },
                selectedIndex = points.indexOfFirst { it.monthKey == selectedMonthKey }
            )
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MonthAxisLabels(
    labels: List<String>,
    selectedIndex: Int
) {
    val step = when {
        labels.size <= 6 -> 1
        labels.size <= 12 -> 2
        else -> max(2, labels.size / 5)
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        labels.forEachIndexed { idx, label ->
            val showLabel = idx == 0 || idx == labels.lastIndex || idx == selectedIndex || idx % step == 0
            Text(
                text = if (showLabel) label else "",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                color = if (idx == selectedIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MinimalChartEmptyState(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.ShowChart,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
