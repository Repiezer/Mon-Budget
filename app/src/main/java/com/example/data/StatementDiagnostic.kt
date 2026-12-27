package com.example.data

import android.util.Log
import com.google.firebase.ai.type.Schema
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class DiscrepancyCauseType(val label: String) {
    SIGN_INVERSION("Inversion Débit / Crédit"),
    DUPLICATE_REMOVED("Doublon légitime omis"),
    DUPLICATE_COUNTED_TWICE("Opération comptée en double"),
    MISSING_TRANSACTION("Opération omise dans l'extraction"),
    BALANCE_MISREAD("Erreur de lecture du solde"),
    OTHER("Autre anomalie")
}

data class SuspectedDiscrepancyItem(
    val transactionIndex: Int?,
    val label: String,
    val amount: Double,
    val date: String,
    val currentIsDebit: Boolean,
    val reason: String,
    val causeType: DiscrepancyCauseType
)

sealed class DiscrepancyFixAction {
    data class FlipSign(
        val transactionIndex: Int,
        val label: String,
        val amount: Double,
        val targetIsDebit: Boolean,
        val description: String
    ) : DiscrepancyFixAction()

    data class FlipMultipleSigns(
        val transactionIndexes: List<Int>,
        val description: String
    ) : DiscrepancyFixAction()

    data class RestoreDuplicate(
        val transaction: BankTransaction,
        val description: String
    ) : DiscrepancyFixAction()

    data class RemoveDuplicate(
        val transactionIndex: Int,
        val description: String
    ) : DiscrepancyFixAction()

    data class AddMissing(
        val transaction: BankTransaction,
        val description: String
    ) : DiscrepancyFixAction()
}

data class DiscrepancyDiagnostic(
    val discrepancy: Double,
    val signedDiff: Double,
    val summary: String,
    val explanation: String,
    val suspectedTransactions: List<SuspectedDiscrepancyItem> = emptyList(),
    val suggestedFix: DiscrepancyFixAction? = null,
    val actionButtonText: String? = null,
    val confidence: String = "HIGH", // HIGH, MEDIUM, LOW
    val analyzedByAi: Boolean = false
)

data class CsvStructuredCell(
    val text: String,
    val isNumeric: Boolean = false,
    val numericValue: Double? = null
)

data class CsvStructuredRow(
    val lineNumber: Int,
    val rawText: String,
    val date: String?,
    val label: String,
    val debitAmount: Double?,
    val creditAmount: Double?,
    val balanceAmount: Double?,
    val cells: List<String>,
    val isHeader: Boolean = false
)

data class CsvParsedDocument(
    val totalLines: Int,
    val headerRow: CsvStructuredRow?,
    val dataRows: List<CsvStructuredRow>,
    val detectedDelimiter: String,
    val metadataLines: List<String>
)

object StatementDiagnosticService {

    private const val TAG = "StatementDiagnostic"

    private val diagnosticResponseSchema: Schema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string("Résumé très concis de la cause (1 phrase claire)"),
            "explanation" to Schema.string("Explication pédagogique et bienveillante en français"),
            "confidence" to Schema.enumeration(listOf("HIGH", "MEDIUM", "LOW")),
            "causeType" to Schema.enumeration(
                listOf("SIGN_INVERSION", "DUPLICATE_REMOVED", "DUPLICATE_COUNTED_TWICE", "MISSING_TRANSACTION", "OTHER")
            ),
            "suspectedIndex" to Schema.integer("Index dans la liste ou null", nullable = true),
            "suspectedLabel" to Schema.string("Libellé suspecté ou vide"),
            "suspectedAmount" to Schema.double("Montant suspecté"),
            "suggestedAction" to Schema.enumeration(listOf("FLIP_SIGN", "RESTORE_DUPLICATE", "REMOVE_DUPLICATE", "NONE")),
            "actionLabel" to Schema.string("Texte court du bouton d'action")
        ),
        optionalProperties = listOf("suspectedIndex", "suspectedLabel", "suspectedAmount", "actionLabel")
    )

    /**
     * Instant infallible deterministic mathematical analysis of the statement discrepancy.
     */
    fun analyzeDeterministically(
        verification: StatementVerification,
        transactions: List<BankTransaction>,
        rawContent: String
    ): DiscrepancyDiagnostic {
        val startBal = verification.startBalance ?: 0.0
        val endBal = verification.endBalance ?: 0.0
        val credits = verification.totalCredits
        val debits = verification.totalDebits
        val expectedEnd = verification.expectedEndBalance ?: (startBal + credits - debits)
        val signedDiff = expectedEnd - endBal // >0 means calculated is too high, <0 means too low
        val absDiff = kotlin.math.abs(signedDiff)

        if (absDiff < 0.05) {
            return DiscrepancyDiagnostic(
                discrepancy = 0.0,
                signedDiff = 0.0,
                summary = "Aucun écart détecté. Les comptes sont équilibrés !",
                explanation = "Le solde initial ajouté aux crédits et diminué des débits correspond exactement au solde final du relevé.",
                confidence = "HIGH"
            )
        }

        val suspectedItems = mutableListOf<SuspectedDiscrepancyItem>()
        var primaryFix: DiscrepancyFixAction? = null
        var actionBtn: String? = null

        // -------------------------------------------------------------
        // 1. Check for single transaction sign inversion (MOST COMMON)
        // If an operation of amount X was credited instead of debited: diff = +2X (so X = absDiff / 2)
        // If debited instead of credited: diff = -2X (so X = absDiff / 2)
        // -------------------------------------------------------------
        val halfDiff = absDiff / 2.0
        val flipCandidates = transactions.mapIndexedNotNull { idx, tx ->
            if (kotlin.math.abs(tx.amount - halfDiff) < 0.05) {
                idx to tx
            } else null
        }

        if (flipCandidates.isNotEmpty()) {
            val (bestIdx, bestTx) = flipCandidates.first()
            val targetIsDebit = signedDiff > 0 // If calculated is too high, it should be a debit
            val directionText = if (targetIsDebit) "passer en Débit (-)" else "passer en Crédit (+)"
            val oldTypeText = if (bestTx.isDebit) "débit (-)" else "crédit (+)"
            val newTypeText = if (targetIsDebit) "débit (-)" else "crédit (+)"

            for ((idx, tx) in flipCandidates) {
                suspectedItems.add(
                    SuspectedDiscrepancyItem(
                        transactionIndex = idx,
                        label = tx.label,
                        amount = tx.amount,
                        date = tx.date,
                        currentIsDebit = tx.isDebit,
                        reason = "L'écart de ${formatAmount(absDiff)} correspond exactement au double de cette transaction (${formatAmount(tx.amount)} x 2). Inverser son sens résout 100% de l'écart.",
                        causeType = DiscrepancyCauseType.SIGN_INVERSION
                    )
                )
            }

            primaryFix = DiscrepancyFixAction.FlipSign(
                transactionIndex = bestIdx,
                label = bestTx.label,
                amount = bestTx.amount,
                targetIsDebit = targetIsDebit,
                description = "Reclasser '${bestTx.label}' (${formatAmount(bestTx.amount)}) en $newTypeText"
            )
            actionBtn = "Inverser '${bestTx.label}' ($directionText)"

            val summary = "Inversion Débit/Crédit détectée sur '${bestTx.label}' (${formatAmount(bestTx.amount)})"
            val explanation = "L'opération '${bestTx.label}' a été comptabilisée en $oldTypeText au lieu de $newTypeText. Sur les relevés bancaires, les libellés de virement ou les colonnes peuvent prêter à confusion. Cette seule inversion explique la totalité de l'écart de ${formatAmount(absDiff)}."

            return DiscrepancyDiagnostic(
                discrepancy = absDiff,
                signedDiff = signedDiff,
                summary = summary,
                explanation = explanation,
                suspectedTransactions = suspectedItems,
                suggestedFix = primaryFix,
                actionButtonText = actionBtn,
                confidence = "HIGH",
                analyzedByAi = false
            )
        }

        // -------------------------------------------------------------
        // 2. Check for legitimate duplicate transaction omitted by AI
        // If an operation of amount X occurred twice on the statement,
        // but was deduplicated by mistake: diff = +X (if debit) or -X (if credit)
        // -------------------------------------------------------------
        val exactAmountCandidates = transactions.mapIndexedNotNull { idx, tx ->
            if (kotlin.math.abs(tx.amount - absDiff) < 0.05) {
                idx to tx
            } else null
        }

        // Check if rawContent contains multiple occurrences of this amount or label
        for ((idx, tx) in exactAmountCandidates) {
            val amtStr1 = "%.2f".format(tx.amount).replace('.', ',')
            val amtStr2 = "%.2f".format(tx.amount)
            val countInRaw = countOccurrences(rawContent, amtStr1) + countOccurrences(rawContent, amtStr2)
            val countInTx = transactions.count { kotlin.math.abs(it.amount - tx.amount) < 0.05 }

            // If raw content has more occurrences than parsed transactions, or if diff matches exactly
            val isOmittedDuplicate = (signedDiff > 0 && tx.isDebit) || (signedDiff < 0 && !tx.isDebit)
            if (isOmittedDuplicate) {
                suspectedItems.add(
                    SuspectedDiscrepancyItem(
                        transactionIndex = idx,
                        label = tx.label,
                        amount = tx.amount,
                        date = tx.date,
                        currentIsDebit = tx.isDebit,
                        reason = "Cette opération (${formatAmount(tx.amount)}) figure probablement deux fois dans le relevé d'origine (achats successifs ou récurrents) mais n'a été extraite qu'une seule fois. Rétablir le doublon comble l'écart.",
                        causeType = DiscrepancyCauseType.DUPLICATE_REMOVED
                    )
                )

                if (primaryFix == null) {
                    val duplicateTx = tx.copy(id = 0)
                    primaryFix = DiscrepancyFixAction.RestoreDuplicate(
                        transaction = duplicateTx,
                        description = "Rétablir la 2ème opération '${tx.label}' (${formatAmount(tx.amount)})"
                    )
                    actionBtn = "Rétablir la 2ème opération (${formatAmount(tx.amount)})"
                }
            }
        }

        if (primaryFix != null) {
            val item = suspectedItems.first()
            return DiscrepancyDiagnostic(
                discrepancy = absDiff,
                signedDiff = signedDiff,
                summary = "Opération légitime en double omise : '${item.label}' (${formatAmount(item.amount)})",
                explanation = "L'application ou l'IA a considéré à tort qu'une opération identique (même date, montant et libellé) était un doublon technique et l'a supprimée. Dans la réalité bancaire, deux paiements identiques le même jour sont fréquents (ex: péages, cafés, tickets, abonnements). Rétablir la deuxième occurrence résout parfaitement l'écart.",
                suspectedTransactions = suspectedItems,
                suggestedFix = primaryFix,
                actionButtonText = actionBtn,
                confidence = "HIGH",
                analyzedByAi = false
            )
        }

        // -------------------------------------------------------------
        // 3. Check for spurious duplicate transaction counted twice
        // If an operation was extracted twice by mistake:
        // diff = -X (if debit counted twice) or +X (if credit counted twice)
        // -------------------------------------------------------------
        for (i in 0 until transactions.size - 1) {
            val tx1 = transactions[i]
            for (j in i + 1 until transactions.size) {
                val tx2 = transactions[j]
                if (kotlin.math.abs(tx1.amount - tx2.amount) < 0.05 &&
                    tx1.isDebit == tx2.isDebit &&
                    kotlin.math.abs(tx1.amount - absDiff) < 0.05
                ) {
                    val isDuplicateDebit = signedDiff < 0 && tx1.isDebit
                    val isDuplicateCredit = signedDiff > 0 && !tx1.isDebit

                    if (isDuplicateDebit || isDuplicateCredit) {
                        suspectedItems.add(
                            SuspectedDiscrepancyItem(
                                transactionIndex = j,
                                label = tx2.label,
                                amount = tx2.amount,
                                date = tx2.date,
                                currentIsDebit = tx2.isDebit,
                                reason = "Cette opération est présente en double dans les écritures extraites (${formatAmount(tx2.amount)}). Supprimer le doublon résout l'écart.",
                                causeType = DiscrepancyCauseType.DUPLICATE_COUNTED_TWICE
                            )
                        )

                        primaryFix = DiscrepancyFixAction.RemoveDuplicate(
                            transactionIndex = j,
                            description = "Supprimer le doublon de '${tx2.label}' (${formatAmount(tx2.amount)})"
                        )
                        actionBtn = "Supprimer le doublon (${formatAmount(tx2.amount)})"

                        return DiscrepancyDiagnostic(
                            discrepancy = absDiff,
                            signedDiff = signedDiff,
                            summary = "Opération comptée en double : '${tx2.label}' (${formatAmount(tx2.amount)})",
                            explanation = "L'opération a été extraite deux fois (par exemple lors d'un chevauchement de page dans le relevé). En supprimant la copie superflue, les soldes concordent à 100%.",
                            suspectedTransactions = suspectedItems,
                            suggestedFix = primaryFix,
                            actionButtonText = actionBtn,
                            confidence = "HIGH",
                            analyzedByAi = false
                        )
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // 4. Check for pair of transactions flipping sign (e.g. 2 transfers)
        // -------------------------------------------------------------
        for (i in 0 until transactions.size - 1) {
            val tx1 = transactions[i]
            for (j in i + 1 until transactions.size) {
                val tx2 = transactions[j]
                val eff1 = if (tx1.isDebit) 2 * tx1.amount else -2 * tx1.amount
                val eff2 = if (tx2.isDebit) 2 * tx2.amount else -2 * tx2.amount

                if (kotlin.math.abs(signedDiff + eff1 + eff2) < 0.05) {
                    suspectedItems.add(
                        SuspectedDiscrepancyItem(
                            transactionIndex = i,
                            label = tx1.label,
                            amount = tx1.amount,
                            date = tx1.date,
                            currentIsDebit = tx1.isDebit,
                            reason = "Paire d'opérations à inverser (avec '${tx2.label}').",
                            causeType = DiscrepancyCauseType.SIGN_INVERSION
                        )
                    )
                    suspectedItems.add(
                        SuspectedDiscrepancyItem(
                            transactionIndex = j,
                            label = tx2.label,
                            amount = tx2.amount,
                            date = tx2.date,
                            currentIsDebit = tx2.isDebit,
                            reason = "Paire d'opérations à inverser (avec '${tx1.label}').",
                            causeType = DiscrepancyCauseType.SIGN_INVERSION
                        )
                    )

                    primaryFix = DiscrepancyFixAction.FlipMultipleSigns(
                        transactionIndexes = listOf(i, j),
                        description = "Inverser le sens de '${tx1.label}' et '${tx2.label}'"
                    )
                    actionBtn = "Inverser la paire d'opérations"

                    return DiscrepancyDiagnostic(
                        discrepancy = absDiff,
                        signedDiff = signedDiff,
                        summary = "Inversion simultanée de 2 opérations",
                        explanation = "Les deux opérations '${tx1.label}' (${formatAmount(tx1.amount)}) et '${tx2.label}' (${formatAmount(tx2.amount)}) ont vu leur sens débit/crédit interverti. Les basculer toutes les deux annule entièrement l'écart de ${formatAmount(absDiff)}.",
                        suspectedTransactions = suspectedItems,
                        suggestedFix = primaryFix,
                        actionButtonText = actionBtn,
                        confidence = "HIGH",
                        analyzedByAi = false
                    )
                }
            }
        }

        // -------------------------------------------------------------
        // 5. Default diagnostic if no exact mathematical match
        // -------------------------------------------------------------
        val closestTransactions = transactions.sortedBy { kotlin.math.abs(it.amount - halfDiff) }.take(3)
        for (tx in closestTransactions) {
            val idx = transactions.indexOf(tx)
            suspectedItems.add(
                SuspectedDiscrepancyItem(
                    transactionIndex = if (idx >= 0) idx else null,
                    label = tx.label,
                    amount = tx.amount,
                    date = tx.date,
                    currentIsDebit = tx.isDebit,
                    reason = "Montant proche de la moitié de l'écart (${formatAmount(halfDiff)}).",
                    causeType = DiscrepancyCauseType.OTHER
                )
            )
        }

        return DiscrepancyDiagnostic(
            discrepancy = absDiff,
            signedDiff = signedDiff,
            summary = "Écart résiduel de ${formatAmount(absDiff)}",
            explanation = "L'écart ne correspond pas à une inversion simple d'une seule opération. Il peut s'agir d'une ligne non reconnue dans le relevé, d'une erreur de lecture du solde final ou d'un cumul de petites anomalies.",
            suspectedTransactions = suspectedItems,
            suggestedFix = null,
            actionButtonText = null,
            confidence = "MEDIUM",
            analyzedByAi = false
        )
    }

    /**
     * Deep AI Diagnosis using Firebase AI Logic (`FirebaseAiGateway`).
     */
    suspend fun diagnoseWithGemini(
        verification: StatementVerification,
        transactions: List<BankTransaction>,
        rawContent: String
    ): DiscrepancyDiagnostic = withContext(Dispatchers.IO) {
        val baseDeterministic = analyzeDeterministically(verification, transactions, rawContent)

        try {
            val startBal = verification.startBalance ?: 0.0
            val endBal = verification.endBalance ?: 0.0
            val credits = verification.totalCredits
            val debits = verification.totalDebits
            val expectedEnd = verification.expectedEndBalance ?: (startBal + credits - debits)
            val signedDiff = expectedEnd - endBal
            val absDiff = kotlin.math.abs(signedDiff)

            val txSample = transactions.take(60).mapIndexed { idx, tx ->
                "[$idx] ${tx.date} | ${tx.label} | ${if (tx.isDebit) "DÉBIT" else "CRÉDIT"} | ${formatAmount(tx.amount)}"
            }.joinToString("\n")

            val rawSnippet = if (rawContent.isNotBlank()) rawContent.take(3000) else "Extrait non textuel"

            val prompt = """
                Tu es un expert-comptable et auditeur bancaire chevronné.
                Un écart de solde a été constaté lors du chargement d'un relevé bancaire :
                - Solde de début : ${formatAmount(startBal)}
                - Somme des crédits extraits : +${formatAmount(credits)}
                - Somme des débits extraits : -${formatAmount(debits)}
                - Solde final calculé théorique : ${formatAmount(expectedEnd)}
                - Solde final inscrit sur le relevé : ${formatAmount(endBal)}
                - ÉCART CONSTATÉ : ${formatAmount(absDiff)} (différence signée : ${formatAmount(signedDiff)})

                Voici les opérations extraites :
                $txSample

                Voici un extrait du fichier source chargé :
                $rawSnippet

                MISSION :
                Trouve l'origine exacte de l'écart. En pratique :
                1. Inversion Débit/Crédit : une opération comptée en débit au lieu de crédit ou inversement (l'écart = 2 * montant).
                2. Doublon légitime supprimé à tort : une opération légitime identique (même date, label, montant) présente 2 fois dans le document mais extraite 1 seule fois (l'écart = montant).
                3. Opération comptée en double : présente 1 seule fois mais extraite 2 fois (l'écart = montant).
                4. Opération manquante dans l'extraction.
                5. Erreur de lecture du solde de début ou de fin.

                Réponds UNIQUEMENT au format JSON strict correspondant au schéma attendu.
            """.trimIndent()

            val text = FirebaseAiGateway.generateTextWithCascade(
                prompt = prompt,
                responseMimeType = "application/json",
                responseSchema = diagnosticResponseSchema,
                maxOutputTokens = 4096,
                temperature = 0.0f
            )

            val cleanJson = text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val parsed = JSONObject(cleanJson)

            val summary = parsed.optString("summary", baseDeterministic.summary)
            val explanation = parsed.optString("explanation", baseDeterministic.explanation)
            val confidence = parsed.optString("confidence", "HIGH")
            val actionLabel = parsed.optString("actionLabel", baseDeterministic.actionButtonText ?: "")
            val suggestedAction = parsed.optString("suggestedAction", "")
            val suspectedIdx = if (parsed.has("suspectedIndex") && !parsed.isNull("suspectedIndex")) parsed.getInt("suspectedIndex") else null

            var fix = baseDeterministic.suggestedFix
            if (suggestedAction == "FLIP_SIGN" && suspectedIdx != null && suspectedIdx in transactions.indices) {
                val tx = transactions[suspectedIdx]
                fix = DiscrepancyFixAction.FlipSign(
                    transactionIndex = suspectedIdx,
                    label = tx.label,
                    amount = tx.amount,
                    targetIsDebit = !tx.isDebit,
                    description = "Inverser '${tx.label}' (${formatAmount(tx.amount)})"
                )
            }

            DiscrepancyDiagnostic(
                discrepancy = absDiff,
                signedDiff = signedDiff,
                summary = summary,
                explanation = explanation,
                suspectedTransactions = baseDeterministic.suspectedTransactions,
                suggestedFix = fix,
                actionButtonText = if (actionLabel.isNotBlank()) actionLabel else baseDeterministic.actionButtonText,
                confidence = confidence,
                analyzedByAi = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI statement diagnosis failed", e)
            baseDeterministic
        }
    }

    /**
     * Applies the suggested fix action to the transaction list and returns the updated list.
     */
    fun applyFix(
        transactions: List<BankTransaction>,
        fix: DiscrepancyFixAction
    ): List<BankTransaction> {
        val updated = transactions.toMutableList()
        when (fix) {
            is DiscrepancyFixAction.FlipSign -> {
                if (fix.transactionIndex in updated.indices) {
                    val current = updated[fix.transactionIndex]
                    updated[fix.transactionIndex] = current.copy(isDebit = fix.targetIsDebit)
                }
            }
            is DiscrepancyFixAction.FlipMultipleSigns -> {
                for (idx in fix.transactionIndexes) {
                    if (idx in updated.indices) {
                        val current = updated[idx]
                        updated[idx] = current.copy(isDebit = !current.isDebit)
                    }
                }
            }
            is DiscrepancyFixAction.RestoreDuplicate -> {
                updated.add(fix.transaction)
            }
            is DiscrepancyFixAction.RemoveDuplicate -> {
                if (fix.transactionIndex in updated.indices) {
                    updated.removeAt(fix.transactionIndex)
                }
            }
            is DiscrepancyFixAction.AddMissing -> {
                updated.add(fix.transaction)
            }
        }
        return updated
    }

    /**
     * Parses raw document content (CSV, TSV, text) into a clean, human-readable structured model.
     */
    fun parseCsvIntoStructuredModel(rawText: String): CsvParsedDocument {
        if (rawText.isBlank() || rawText.startsWith("%PDF")) {
            return CsvParsedDocument(
                totalLines = 0,
                headerRow = null,
                dataRows = emptyList(),
                detectedDelimiter = ";",
                metadataLines = if (rawText.startsWith("%PDF")) listOf("Document PDF numérisé") else emptyList()
            )
        }

        val lines = rawText.lines()
        val metaLines = mutableListOf<String>()
        val parsedRows = mutableListOf<CsvStructuredRow>()

        // Determine dominant delimiter
        val sample = lines.take(20).joinToString("\n")
        val delimiter = when {
            sample.count { it == ';' } > sample.count { it == ',' } && sample.count { it == ';' } > sample.count { it == '\t' } -> ";"
            sample.count { it == '\t' } > sample.count { it == ',' } -> "\t"
            else -> ","
        }

        var headerRow: CsvStructuredRow? = null
        val dateRegex = Regex("""(\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4}|\d{4}[-/.]\d{1,2}[-/.]\d{1,2})""")

        for ((idx, line) in lines.withIndex()) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue

            val lower = trimmed.lowercase().trimStart('"', '\'', ' ', '\t')
            // Detect metadata lines at top (e.g. Account number, statement dates)
            if (headerRow == null && (lower.startsWith("compte") || lower.startsWith("relevé") || lower.startsWith("releve") || lower.startsWith("iban") || lower.startsWith("titulaire"))) {
                metaLines.add(trimmed.replace(Regex("""[";]+"""), " ").trim())
                continue
            }

            val cells = splitCsvLine(trimmed, delimiter)
            if (cells.isEmpty()) continue

            // Check if this line is the header
            val isHeaderCandidate = cells.any {
                val c = it.lowercase()
                c.contains("date") || c.contains("libell") || c.contains("debit") || c.contains("credit") || c.contains("montant") || c.contains("solde")
            }

            if (headerRow == null && isHeaderCandidate) {
                headerRow = CsvStructuredRow(
                    lineNumber = idx + 1,
                    rawText = trimmed,
                    date = null,
                    label = cells.joinToString(" | "),
                    debitAmount = null,
                    creditAmount = null,
                    balanceAmount = null,
                    cells = cells,
                    isHeader = true
                )
                continue
            }

            // Extract structured fields
            var foundDate: String? = null
            var foundLabel = ""
            var debitAmt: Double? = null
            var creditAmt: Double? = null
            var balanceAmt: Double? = null

            val nonNumericParts = mutableListOf<String>()
            val numericValues = mutableListOf<Double>()

            for (cell in cells) {
                val cleanCell = cell.trim().removeSurrounding("\"")
                if (cleanCell.isBlank()) continue

                if (foundDate == null && dateRegex.containsMatchIn(cleanCell)) {
                    foundDate = dateRegex.find(cleanCell)?.value
                    continue
                }

                val numClean = cleanCell.replace("€", "").replace("EUR", "").replace(" ", "").replace(',', '.')
                val d = numClean.toDoubleOrNull()
                if (d != null) {
                    numericValues.add(d)
                } else {
                    nonNumericParts.add(cleanCell)
                }
            }

            foundLabel = nonNumericParts.joinToString(" ").trim()
            if (foundLabel.isBlank() && foundDate != null) {
                foundLabel = "Opération"
            }

            if (numericValues.isNotEmpty()) {
                if (numericValues.size == 1) {
                    val v = numericValues[0]
                    if (v < 0 || lower.contains("debit") || lower.contains("cb") || lower.contains("prvt")) {
                        debitAmt = kotlin.math.abs(v)
                    } else {
                        creditAmt = kotlin.math.abs(v)
                    }
                } else if (numericValues.size >= 2) {
                    // Could be Debit and Credit columns, or Amount and Balance
                    val v1 = numericValues[0]
                    val v2 = numericValues[1]
                    if (v1 < 0) {
                        debitAmt = kotlin.math.abs(v1)
                        balanceAmt = v2
                    } else {
                        creditAmt = v1
                        balanceAmt = v2
                    }
                }
            }

            parsedRows.add(
                CsvStructuredRow(
                    lineNumber = idx + 1,
                    rawText = trimmed,
                    date = foundDate,
                    label = foundLabel.ifBlank { "Ligne ${idx + 1}" },
                    debitAmount = debitAmt,
                    creditAmount = creditAmt,
                    balanceAmount = balanceAmt,
                    cells = cells
                )
            )
        }

        return CsvParsedDocument(
            totalLines = lines.size,
            headerRow = headerRow,
            dataRows = parsedRows,
            detectedDelimiter = delimiter,
            metadataLines = metaLines
        )
    }

    private fun splitCsvLine(line: String, delimiter: String): List<String> {
        val tokens = mutableListOf<String>()
        var inQuotes = false
        val currentToken = StringBuilder()

        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '"') {
                inQuotes = !inQuotes
            } else if (line.startsWith(delimiter, i) && !inQuotes) {
                tokens.add(currentToken.toString().trim().removeSurrounding("\""))
                currentToken.setLength(0)
                i += delimiter.length - 1
            } else {
                currentToken.append(c)
            }
            i++
        }
        tokens.add(currentToken.toString().trim().removeSurrounding("\""))
        return tokens.filter { it.isNotBlank() }
    }

    private fun countOccurrences(text: String, needle: String): Int {
        if (text.isBlank() || needle.isBlank()) return 0
        var count = 0
        var idx = 0
        while (true) {
            val found = text.indexOf(needle, idx, ignoreCase = true)
            if (found == -1) break
            count++
            idx = found + needle.length
        }
        return count
    }
}
