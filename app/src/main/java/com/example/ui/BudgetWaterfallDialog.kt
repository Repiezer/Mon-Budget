package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.data.formatAmount
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Boîte de dialogue minimaliste expliquant le détail du montant disponible sans risque
 * et la projection de fin de mois (solde -> dépenses -> revenus -> marge de sécurité).
 */
@Composable
fun BudgetWaterfallDialog(
    checkingBalance: Double,
    incomeBudgetsSum: Double,
    expenseBudgetsSum: Double,
    margeDeSecurite: Double,
    rawDisponible: Double,
    disponibleLibre: Double,
    isBudgetViable: Boolean = true,
    previsionnelSurplus: Double = 0.0,
    forecastMonthKey: String = getCurrentYearMonth(),
    onDismiss: () -> Unit
) {
    val hasIncompleteBudgets = incomeBudgetsSum <= 0.0 || expenseBudgetsSum <= 0.0
    val projectedEndOfMonth = checkingBalance - expenseBudgetsSum + incomeBudgetsSum
    val netAfterMargin = projectedEndOfMonth - margeDeSecurite
    val forecastEndLabel = formatForecastEndLabel(forecastMonthKey)
    val isOverdrawn = checkingBalance < 0.0
    val hasOverdraftRisk = !isOverdrawn && projectedEndOfMonth < 0.0

    // Les 4 étapes de la cascade :
    // 1. Solde compte courant : de 0 à checkingBalance
    val step1Start = 0.0
    val step1End = checkingBalance

    // 2. Retrait des dépenses budgétées
    val step2Start = step1End
    val step2End = step2Start - expenseBudgetsSum

    // 3. Ajout des revenus budgétés
    val step3Start = step2End
    val step3End = step3Start + incomeBudgetsSum

    // 4. Retrait de la marge de sécurité (20 % des revenus)
    val step4Start = step3End
    val step4End = step4Start - margeDeSecurite

    val finalAvailable = disponibleLibre

    val allValues = listOf(0.0, step1End, step2End, step3End, step4End, finalAvailable)
    val minScale = min(0.0, allValues.minOrNull() ?: 0.0)
    val maxScale = max(100.0, allValues.maxOrNull() ?: 100.0)
    val totalSpan = max(1.0, maxScale - minScale)

    fun toFraction(value: Double): Float {
        return ((value - minScale) / totalSpan).toFloat().coerceIn(0f, 1f)
    }

    val zeroFraction = toFraction(0.0)
    val zeroGuideColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
    val zeroHaloColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
    val negativeZoneColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .systemBarsPadding()
            .imePadding()
            .padding(vertical = 20.dp)
            .fillMaxWidth(0.92f)
            .widthIn(max = 520.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Détail du montant sans risque",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Alerte si budgets incomplets ou négatifs
                if (hasIncompleteBudgets) {
                    val warningMsg = when {
                        incomeBudgetsSum < 0.0 || expenseBudgetsSum < 0.0 ->
                            "Montants budgétés négatifs détectés. Corrigez vos budgets."
                        incomeBudgetsSum <= 0.0 && expenseBudgetsSum <= 0.0 ->
                            "Définissez vos revenus et dépenses pour activer ce calcul."
                        incomeBudgetsSum <= 0.0 ->
                            "Revenus budgétés à 0 €. Ajoutez vos revenus mensuels."
                        else ->
                            "Dépenses budgétées à 0 €. Estimez vos charges mensuelles."
                    }
                    Surface(
                        color = Color(0xFFE65100).copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = Color(0xFFE65100),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = warningMsg,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE65100),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // ==================== CASCADE VISUELLE (4 ÉTAPES) ====================
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        ZeroAxisMarker(
                            zeroFraction = zeroFraction,
                            tickAtTop = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("waterfall_zero_axis_label")
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    val zeroX = zeroAxisX(zeroFraction, size.width, 1.dp.toPx())
                                    drawLine(
                                        color = zeroGuideColor,
                                        start = Offset(zeroX, 0f),
                                        end = Offset(zeroX, size.height),
                                        strokeWidth = 1.25.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                    )
                                },
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Étape 1 : Solde compte courant
                            WaterfallStepBar(
                                title = "Solde compte courant",
                                icon = "💳",
                                deltaText = formatAmount(checkingBalance, decimals = false),
                                deltaColor = Color(0xFF1976D2),
                                levelText = null,
                                startFraction = toFraction(step1Start),
                                endFraction = toFraction(step1End),
                                zeroFraction = zeroFraction,
                                barColor = Color(0xFF1E88E5)
                            )

                            WaterfallConnector(fraction = toFraction(step1End))

                            // Étape 2 : Dépenses budgétées
                            WaterfallStepBar(
                                title = "Dépenses budgétées",
                                icon = "📤",
                                deltaText = "-${formatAmount(expenseBudgetsSum, decimals = false)}",
                                deltaColor = MaterialTheme.colorScheme.error,
                                levelText = "Reste avant revenus : ${formatAmount(step2End, decimals = false)}",
                                startFraction = toFraction(step2Start),
                                endFraction = toFraction(step2End),
                                zeroFraction = zeroFraction,
                                barColor = Color(0xFFE53935),
                                directionArrow = "←"
                            )

                            WaterfallConnector(fraction = toFraction(step2End))

                            // Étape 3 : Revenus budgétés
                            WaterfallStepBar(
                                title = "Revenus budgétés",
                                icon = "📥",
                                deltaText = "+${formatAmount(incomeBudgetsSum, decimals = false)}",
                                deltaColor = Color(0xFF2E7D32),
                                levelText = "$forecastEndLabel : ${formatAmount(step3End, decimals = false)}",
                                startFraction = toFraction(step3Start),
                                endFraction = toFraction(step3End),
                                zeroFraction = zeroFraction,
                                barColor = Color(0xFF43A047),
                                directionArrow = "→"
                            )

                            WaterfallConnector(fraction = toFraction(step3End))

                            // Étape 4 : Marge de sécurité (20 % revenus)
                            WaterfallStepBar(
                                title = "Marge de sécurité conseillée (20 % revenus)",
                                icon = "🛡️",
                                deltaText = "-${formatAmount(margeDeSecurite, decimals = false)}",
                                deltaColor = Color(0xFFE65100),
                                levelText = "Net après marge : ${formatAmount(step4End, decimals = false)}",
                                startFraction = toFraction(step4Start),
                                endFraction = toFraction(step4End),
                                zeroFraction = zeroFraction,
                                barColor = Color(0xFFFB8C00),
                                directionArrow = "←"
                            )
                        }
                    }
                }

                // ==================== RÉSULTAT FINAL ====================
                val isPositiveResult = finalAvailable >= 0.0 && !isOverdrawn
                val isHardRisk = isOverdrawn || hasOverdraftRisk
                val isBelowSafetyMargin = !isHardRisk && netAfterMargin < 0.0
                val resultAccent = when {
                    isPositiveResult -> Color(0xFF2E7D32)
                    isHardRisk -> MaterialTheme.colorScheme.error
                    else -> Color(0xFFE65100)
                }
                val resultTitle = when {
                    isOverdrawn -> "Compte à découvert"
                    hasOverdraftRisk -> "Risque de découvert"
                    isBelowSafetyMargin -> "Sous la marge de sécurité conseillée"
                    else -> "Disponible sans risque"
                }
                val resultValueText = when {
                    isPositiveResult -> formatAmount(finalAvailable, decimals = false)
                    isHardRisk || isBelowSafetyMargin -> "0 € dispo"
                    else -> "0 €"
                }
                val resultSubtitle = when {
                    isOverdrawn -> "Solde : ${formatAmount(checkingBalance, decimals = false)} · $forecastEndLabel : ${formatAmount(projectedEndOfMonth, decimals = false)}"
                    hasOverdraftRisk -> "$forecastEndLabel : ${formatAmount(projectedEndOfMonth, decimals = false)}"
                    else -> "$forecastEndLabel : ${formatAmount(projectedEndOfMonth, decimals = false)} · Net après marge : ${formatAmount(netAfterMargin, decimals = false)}"
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = resultAccent.copy(alpha = 0.12f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = resultTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = resultAccent,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = resultValueText,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = resultAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Text(
                            text = resultSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = resultAccent.copy(alpha = 0.9f)
                        )

                        // Jauge finale de 0 au montant disponible sans risque
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                            ) {
                                val cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                                drawRoundRect(
                                    color = trackColor,
                                    size = size,
                                    cornerRadius = cornerRadius
                                )
                                drawNegativeZone(zeroFraction, cornerRadius, negativeZoneColor)

                                val fEnd = toFraction(finalAvailable)
                                val left = min(zeroFraction, fEnd) * size.width
                                val right = max(zeroFraction, fEnd) * size.width
                                val barW = max(4.dp.toPx(), right - left)

                                drawRoundRect(
                                    color = when {
                                        isPositiveResult -> Color(0xFF00897B)
                                        isHardRisk -> Color(0xFFD32F2F)
                                        else -> Color(0xFFFB8C00)
                                    },
                                    topLeft = Offset(left, 0f),
                                    size = Size(barW, size.height),
                                    cornerRadius = cornerRadius
                                )

                                drawZeroMarkerLine(zeroFraction, zeroHaloColor, zeroLineColor)
                            }

                            ZeroAxisMarker(
                                zeroFraction = zeroFraction,
                                tickAtTop = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("waterfall_final_zero_axis_label")
                            )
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

@Composable
private fun WaterfallStepBar(
    title: String,
    icon: String,
    deltaText: String,
    deltaColor: Color,
    levelText: String?,
    startFraction: Float,
    endFraction: Float,
    zeroFraction: Float,
    barColor: Color,
    directionArrow: String? = null
) {
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val negativeZoneColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
    val zeroHaloColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(icon, fontSize = 13.sp)
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = deltaText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = deltaColor,
                maxLines = 1,
                softWrap = false
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            val fLeft = min(startFraction, endFraction)
            val fRight = max(startFraction, endFraction)
            val cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = cornerRadius
            )
            drawNegativeZone(zeroFraction, cornerRadius, negativeZoneColor)

            val leftX = fLeft * size.width
            val segW = max(6.dp.toPx(), (fRight - fLeft) * size.width)

            drawRoundRect(
                color = barColor,
                topLeft = Offset(leftX, 0f),
                size = Size(segW, size.height),
                cornerRadius = cornerRadius
            )

            if (abs(startFraction - zeroFraction) > 0.005f) {
                drawLine(
                    color = Color.Black.copy(alpha = 0.22f),
                    start = Offset(startFraction * size.width, 1.dp.toPx()),
                    end = Offset(startFraction * size.width, size.height - 1.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            if (abs(endFraction - zeroFraction) > 0.005f) {
                drawLine(
                    color = Color.Black.copy(alpha = 0.40f),
                    start = Offset(endFraction * size.width, 1.dp.toPx()),
                    end = Offset(endFraction * size.width, size.height - 1.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawZeroMarkerLine(zeroFraction, zeroHaloColor, zeroLineColor)

            // Flèche vectorielle épaisse et parfaitement centrée dans la jauge colorée
            val dir = when (directionArrow) {
                "→" -> 1
                "←" -> -1
                else -> 0
            }
            if (dir != 0 && segW >= 14.dp.toPx()) {
                val cx = leftX + segW / 2f
                val cy = size.height / 2f
                val strokeW = 2.dp.toPx()
                val headSize = 3.8.dp.toPx()

                if (segW >= 24.dp.toPx()) {
                    // Flèche complète (tige + pointe) centrée horizontalement et verticalement
                    val halfShaft = min(7.dp.toPx(), segW * 0.24f)
                    val tipX = cx + dir * halfShaft
                    val tailX = cx - dir * halfShaft
                    drawLine(
                        color = Color.White,
                        start = Offset(tailX, cy),
                        end = Offset(tipX, cy),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(tipX, cy),
                        end = Offset(tipX - dir * headSize, cy - headSize),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(tipX, cy),
                        end = Offset(tipX - dir * headSize, cy + headSize),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                } else {
                    // Chevron centré sur les segments étroits
                    val chevronHalf = 2.dp.toPx()
                    val tipX = cx + dir * chevronHalf
                    val backX = cx - dir * chevronHalf
                    drawLine(
                        color = Color.White,
                        start = Offset(backX, cy - 3.4.dp.toPx()),
                        end = Offset(tipX, cy),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(backX, cy + 3.4.dp.toPx()),
                        end = Offset(tipX, cy),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        if (!levelText.isNullOrBlank()) {
            Text(
                text = levelText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}

@Composable
private fun WaterfallConnector(fraction: Float) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val x = fraction * size.width
        val pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
        drawLine(
            color = Color.Gray.copy(alpha = 0.45f),
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = pathEffect
        )
    }
}

private fun zeroAxisX(zeroFraction: Float, width: Float, edgeInsetPx: Float): Float {
    val maxX = (width - edgeInsetPx).coerceAtLeast(edgeInsetPx)
    return (zeroFraction * width).coerceIn(edgeInsetPx, maxX)
}

private fun DrawScope.drawNegativeZone(
    zeroFraction: Float,
    cornerRadius: CornerRadius,
    negativeZoneColor: Color
) {
    if (zeroFraction <= 0.01f) return
    val zeroX = zeroAxisX(zeroFraction, size.width, 1.dp.toPx())
    val trackPath = Path().apply {
        addRoundRect(RoundRect(Rect(Offset.Zero, size), cornerRadius))
    }
    clipPath(trackPath) {
        drawRect(
            color = negativeZoneColor,
            topLeft = Offset.Zero,
            size = Size(zeroX, size.height)
        )
    }
}

private fun DrawScope.drawZeroMarkerLine(
    zeroFraction: Float,
    haloColor: Color,
    lineColor: Color
) {
    val zeroX = zeroAxisX(zeroFraction, size.width, 1.dp.toPx())
    drawLine(
        color = haloColor,
        start = Offset(zeroX, 0f),
        end = Offset(zeroX, size.height),
        strokeWidth = 3.5.dp.toPx(),
        cap = StrokeCap.Butt
    )
    drawLine(
        color = lineColor,
        start = Offset(zeroX, 0f),
        end = Offset(zeroX, size.height),
        strokeWidth = 1.8.dp.toPx(),
        cap = StrokeCap.Butt
    )
}

@Composable
private fun ZeroAxisMarker(
    zeroFraction: Float,
    tickAtTop: Boolean,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
    val badgeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val badgeText = MaterialTheme.colorScheme.onSurface

    Column(modifier = modifier.fillMaxWidth()) {
        if (tickAtTop) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            ) {
                val zeroX = zeroAxisX(zeroFraction, size.width, 1.dp.toPx())
                drawLine(
                    color = lineColor,
                    start = Offset(zeroX, 0f),
                    end = Offset(zeroX, size.height),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "0 €",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeText,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        ) { measurables, constraints ->
            val placeable = measurables.first().measure(constraints.copy(minWidth = 0))
            val totalW = constraints.maxWidth
            val targetX = (zeroFraction * totalW - placeable.width / 2f).toInt()
            val clampedX = targetX.coerceIn(0, (totalW - placeable.width).coerceAtLeast(0))
            layout(totalW, placeable.height) {
                placeable.placeRelative(clampedX, 0)
            }
        }

        if (!tickAtTop) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            ) {
                val zeroX = zeroAxisX(zeroFraction, size.width, 1.dp.toPx())
                drawLine(
                    color = lineColor,
                    start = Offset(zeroX, 0f),
                    end = Offset(zeroX, size.height),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

