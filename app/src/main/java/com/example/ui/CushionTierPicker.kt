package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.formatAmount
import kotlin.math.abs
import kotlin.math.round

internal fun cushionTierColor(months: Int): Color = when (months.coerceIn(1, 3)) {
    1 -> Color(0xFF7CB342)
    2 -> Color(0xFF2E7D32)
    else -> Color(0xFF00796B)
}

/**
 * Indicateur visuel minimaliste à 3 boucliers progressifs (1 = bien, 2 = mieux, 3 = très sécure).
 */
@Composable
fun CushionShieldMeter(
    level: Int,
    modifier: Modifier = Modifier,
    iconSize: Dp = 14.dp
) {
    val clampedLevel = level.coerceIn(1, 3)
    val activeColor = cushionTierColor(clampedLevel)
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (idx in 1..3) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = if (idx <= clampedLevel) activeColor else inactiveColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Sélecteur rapide 1 / 2 / 3 mois de dépenses budgétées avec indicateur visuel par boucliers.
 * Masqué automatiquement si les dépenses budgétées ne sont pas encore renseignées.
 */
@Composable
fun CushionTierQuickPicker(
    monthlyLivingExpenses: Double,
    currentAmount: Double?,
    onSelectAmount: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    if (monthlyLivingExpenses <= 0.0) return

    val tiers = remember(monthlyLivingExpenses) {
        listOf(1, 2, 3).map { months ->
            months to round(monthlyLivingExpenses * months)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cushion_tier_quick_picker"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Repères · dépenses ${formatAmount(monthlyLivingExpenses, decimals = false)}/m",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tiers.forEach { (months, amount) ->
                val accent = cushionTierColor(months)
                val isSelected = currentAmount != null && abs(currentAmount - amount) < 1.0

                Surface(
                    onClick = { onSelectAmount(amount) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) {
                        accent.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 74.dp)
                        .testTag("cushion_option_${months}_months")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "$months mois",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = formatAmount(amount, decimals = false),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        CushionShieldMeter(level = months, iconSize = 13.dp)
                    }
                }
            }
        }
    }
}

/**
 * Dialogue rapide pour ajuster l'épargne de précaution (1, 2 ou 3 mois en un clic, ou montant libre).
 */
@Composable
fun CushionQuickAdjustDialog(
    currentTarget: Double?,
    monthlyLivingExpenses: Double,
    onDismiss: () -> Unit,
    onApplyTarget: (Double) -> Unit
) {
    val defaultAmount = remember(currentTarget, monthlyLivingExpenses) {
        when {
            currentTarget != null && currentTarget > 0.0 -> round(currentTarget)
            monthlyLivingExpenses > 0.0 -> round(monthlyLivingExpenses * 2.0)
            else -> 0.0
        }
    }
    var amountStr by remember(defaultAmount) {
        mutableStateOf(if (defaultAmount > 0.0) defaultAmount.toLong().toString() else "")
    }
    val parsedAmount = amountStr.replace(',', '.').toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .systemBarsPadding()
            .imePadding()
            .padding(vertical = 20.dp)
            .fillMaxWidth(0.92f)
            .widthIn(max = 500.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = Color(0xFF2E7D32)
                )
                Text(
                    text = "Épargne de précaution",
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
                CushionTierQuickPicker(
                    monthlyLivingExpenses = monthlyLivingExpenses,
                    currentAmount = parsedAmount,
                    onSelectAmount = { amountStr = it.toLong().toString() }
                )

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { input ->
                        amountStr = input.filter { it.isDigit() || it == '.' || it == ',' }
                    },
                    label = { Text("Montant cible (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    suffix = { Text("€", fontWeight = FontWeight.Bold) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cushion_custom_amount_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedAmount != null && parsedAmount >= 0.0) {
                        onApplyTarget(parsedAmount)
                    }
                },
                enabled = parsedAmount != null && parsedAmount >= 0.0,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("cushion_apply_button")
            ) {
                val label = if (parsedAmount != null && parsedAmount > 0.0) {
                    "Appliquer ${formatAmount(parsedAmount, decimals = false)}"
                } else {
                    "Enregistrer"
                }
                Text(label)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Annuler")
            }
        }
    )
}
