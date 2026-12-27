package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.ConnectException
import java.net.UnknownHostException

enum class ModelAttemptStatus {
    IN_PROGRESS,
    FAILED,
    SUCCEEDED
}

data class ModelAttemptEntry(
    val modelId: String,
    val displayName: String,
    val status: ModelAttemptStatus,
    val detail: String? = null,
    val durationSeconds: Int? = null
)

data class ParsedStatementResult(
    val startBalance: Double? = null,
    val endBalance: Double? = null,
    val transactions: List<BankTransaction>,
    val documentRawContent: String = "",
    val fileName: String = "Relevé bancaire",
    val usedModel: String? = null,
    val cascadeStep: Int? = null,
    val totalModelsTried: Int = 0,
    val extractionSource: String = "gemini",
    val errorMessage: String? = null,
    val errorDetails: String? = null,
    val detectedStatementMonth: String? = null,
    val attemptLog: List<ModelAttemptEntry> = emptyList()
)

data class StatementVerification(
    val startBalance: Double?,
    val endBalance: Double?,
    val totalCredits: Double,
    val totalDebits: Double,
    val expectedEndBalance: Double?,
    val discrepancy: Double,
    val hasMismatch: Boolean
)

fun ParsedStatementResult.verify(): StatementVerification {
    val credits = transactions.filter { !it.isDebit }.sumOf { it.amount }
    val debits = transactions.filter { it.isDebit }.sumOf { it.amount }
    val expected = if (startBalance != null) startBalance + credits - debits else null
    val discrepancy = if (startBalance != null && endBalance != null) kotlin.math.abs(expected!! - endBalance) else 0.0
    val hasMismatch = startBalance != null && endBalance != null && discrepancy > 0.05
    return StatementVerification(
        startBalance = startBalance,
        endBalance = endBalance,
        totalCredits = credits,
        totalDebits = debits,
        expectedEndBalance = expected,
        discrepancy = discrepancy,
        hasMismatch = hasMismatch
    )
}

fun extractMonthKeyFromDate(dateStr: String, fallbackYear: Int? = null): String? {
    if (dateStr.isBlank()) return null
    val clean = dateStr.trim().removeSurrounding("\"")

    // Match YYYY-MM-DD or YYYY-MM or YYYY/MM/DD
    val yyyyMmRegex = Regex("""^(\d{4})[-/.](\d{1,2})(?:[-/.]\d{1,2})?""")
    val matchYyyy = yyyyMmRegex.find(clean)
    if (matchYyyy != null) {
        val y = matchYyyy.groupValues[1].toIntOrNull() ?: return null
        val m = matchYyyy.groupValues[2].toIntOrNull() ?: return null
        if (m in 1..12) return "%04d-%02d".format(y, m)
    }

    // Match DD/MM/YYYY or DD-MM-YYYY or DD.MM.YYYY
    val ddMmYyyyRegex = Regex("""^(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})""")
    val matchDd4 = ddMmYyyyRegex.find(clean)
    if (matchDd4 != null) {
        val m = matchDd4.groupValues[2].toIntOrNull() ?: return null
        val y = matchDd4.groupValues[3].toIntOrNull() ?: return null
        if (m in 1..12) return "%04d-%02d".format(y, m)
    }

    // Match DD/MM/YY or DD-MM-YY or DD.MM.YY (2-digit year, e.g. 15/06/26 -> 2026-06)
    val ddMmYyRegex = Regex("""^(\d{1,2})[-/.](\d{1,2})[-/.](\d{2})$""")
    val matchDd2 = ddMmYyRegex.find(clean)
    if (matchDd2 != null) {
        val m = matchDd2.groupValues[2].toIntOrNull() ?: return null
        val rawY = matchDd2.groupValues[3].toIntOrNull() ?: return null
        val y = if (rawY < 100) 2000 + rawY else rawY
        if (m in 1..12) return "%04d-%02d".format(y, m)
    }

    // Match DD/MM or DD-MM with fallbackYear (e.g. 15/06 with fallbackYear 2026 -> 2026-06)
    if (fallbackYear != null) {
        val ddMmRegex = Regex("""^(\d{1,2})[-/.](\d{1,2})$""")
        val matchDdMm = ddMmRegex.find(clean)
        if (matchDdMm != null) {
            val m = matchDdMm.groupValues[2].toIntOrNull() ?: return null
            if (m in 1..12) return "%04d-%02d".format(fallbackYear, m)
        }
    }

    return null
}

fun detectStatementMonthFromRawText(text: String): String? {
    if (text.isBlank() || text.startsWith("%PDF")) return null
    val lower = text.lowercase()

    val frenchMonths = listOf(
        "janvier" to 1, "février" to 2, "fevrier" to 2, "mars" to 3, "avril" to 4,
        "mai" to 5, "juin" to 6, "juillet" to 7, "août" to 8, "aout" to 8,
        "septembre" to 9, "octobre" to 10, "novembre" to 11, "décembre" to 12, "decembre" to 12
    )

    // Pattern: [du ... au] DD/MM/YYYY or DD.MM.YYYY or DD-MM-YYYY
    val periodRegex = Regex("""(?:du\s+\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4}\s+)?au\s+(\d{1,2})[-/.](\d{1,2})[-/.](\d{2,4})""")
    val periodMatch = periodRegex.find(lower)
    if (periodMatch != null) {
        val m = periodMatch.groupValues[2].toIntOrNull()
        val yRaw = periodMatch.groupValues[3].toIntOrNull()
        if (m != null && m in 1..12 && yRaw != null) {
            val y = if (yRaw < 100) 2000 + yRaw else yRaw
            return "%04d-%02d".format(y, m)
        }
    }

    // Pattern: French month word + 4-digit year (e.g. "juin 2026", "30 juin 2026")
    for ((monthName, monthNum) in frenchMonths) {
        val wordRegex = Regex("""\b(?:relevé|période|periode|arrêté|arrete|solde|compte)?[\s\S]{0,35}?\b\d{0,2}\s*${monthName}\s+(\d{4})\b""")
        val m = wordRegex.find(lower)
        if (m != null) {
            val y = m.groupValues[1].toIntOrNull()
            if (y != null && y in 1990..2100) {
                return "%04d-%02d".format(y, monthNum)
            }
        }
    }

    // General pattern: "MM/YYYY" or "MM-YYYY" after period/date keyword
    val mmYyyyRegex = Regex("""(?:relevé|période|periode|arrêté|arrete|mois)[\s\S]{0,25}?(\d{1,2})[-/.](\d{4})""")
    val mmMatch = mmYyyyRegex.find(lower)
    if (mmMatch != null) {
        val m = mmMatch.groupValues[1].toIntOrNull()
        val y = mmMatch.groupValues[2].toIntOrNull()
        if (m != null && m in 1..12 && y != null && y in 1990..2100) {
            return "%04d-%02d".format(y, m)
        }
    }

    return null
}

fun inferStatementMonth(
    geminiDetected: String?,
    rawText: String,
    transactions: List<BankTransaction>,
    fallbackMonth: String
): String {
    if (!geminiDetected.isNullOrBlank()) {
        val cleaned = geminiDetected.trim()
        if (cleaned.matches(Regex("""^\d{4}-\d{2}$"""))) {
            return cleaned
        }
    }

    val fromText = detectStatementMonthFromRawText(rawText)
    if (fromText != null) {
        return fromText
    }

    val txMonths = transactions.mapNotNull { extractMonthKeyFromDate(it.date) }
    if (txMonths.isNotEmpty()) {
        val dominantMonth = txMonths.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        if (dominantMonth != null) {
            return dominantMonth
        }
    }

    return if (fallbackMonth.isNotBlank()) fallbackMonth else {
        val cal = java.util.Calendar.getInstance()
        "%04d-%02d".format(cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1)
    }
}

fun alignTransactionsToMonth(
    transactions: List<BankTransaction>,
    targetMonth: String
): List<BankTransaction> {
    if (targetMonth.isBlank()) return transactions
    return transactions.map { tx ->
        val parts = tx.date.split("-")
        val alignedDate = if (parts.size == 3 && parts[0].length == 4) {
            val day = parts[2].padStart(2, '0')
            "$targetMonth-$day"
        } else {
            val partsSlash = tx.date.split("/", ".")
            if (partsSlash.size >= 2) {
                val day = partsSlash[0].trim().padStart(2, '0')
                "$targetMonth-$day"
            } else {
                "$targetMonth-01"
            }
        }
        tx.copy(date = alignedDate, importedAtMonth = targetMonth)
    }
}

fun extractDistinctMonthsFromTransactions(transactions: List<BankTransaction>): List<String> {
    return transactions.mapNotNull { extractMonthKeyFromDate(it.date) }.distinct().sorted()
}

data class GeminiExtractionOutcome(
    val result: ParsedStatementResult? = null,
    val errorSummary: String? = null,
    val errorDetails: String? = null,
    val attemptLog: List<ModelAttemptEntry> = emptyList()
)

object GeminiDocumentParser {

    private const val TAG = "GeminiDocumentParser"
    val MAX_MODEL_TIMEOUT_SECONDS = (FirebaseAiGateway.STATEMENT_ATTEMPT_TIMEOUT_MS / 1000L).toInt()
    const val MAX_MODELS_TO_TRY = AiCascadeResolver.MAX_CASCADE_MODELS

    private val statementResponseSchema: Schema = Schema.obj(
        properties = mapOf(
            "statementMonth" to Schema.string("Mois du relevé au format YYYY-MM", nullable = true),
            "startBalance" to Schema.double("Solde initial du relevé", nullable = true),
            "endBalance" to Schema.double("Solde final du relevé", nullable = true),
            "transactions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "date" to Schema.string("Date au format YYYY-MM-DD"),
                        "label" to Schema.string("Libellé complet de l'opération"),
                        "amount" to Schema.double("Montant positif de l'opération"),
                        "isDebit" to Schema.boolean("true si Débit, false si Crédit")
                    )
                ),
                description = "Liste complète des opérations individuelles"
            )
        ),
        optionalProperties = listOf("statementMonth", "startBalance", "endBalance")
    )

    fun formatModelDisplayName(modelName: String): String =
        AiCascadeResolver.formatModelDisplayName(modelName)

    suspend fun parseDocument(
        context: Context,
        uri: Uri,
        targetMonth: String,
        profileId: Int,
        onStatusUpdate: (String) -> Unit = {},
        onAttemptsUpdate: (List<ModelAttemptEntry>) -> Unit = {}
    ): ParsedStatementResult = withContext(Dispatchers.IO) {
        withContext(Dispatchers.Main) {
            onStatusUpdate("Préparation de l'analyse IA...")
            onAttemptsUpdate(emptyList())
        }
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: ""
        var rawText = ""
        var fileBytes: ByteArray? = null

        try {
            resolver.openInputStream(uri)?.use { stream ->
                fileBytes = stream.readBytes()
                rawText = String(fileBytes!!, Charsets.UTF_8)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read document URI", e)
        }

        val bytes = fileBytes
        if (bytes == null || bytes.isEmpty()) {
            return@withContext ParsedStatementResult(
                transactions = emptyList(),
                documentRawContent = "",
                extractionSource = "none",
                errorMessage = "Fichier vide ou illisible",
                errorDetails = "Impossible de lire le contenu du document sélectionné. Vérifiez les autorisations de fichier ou sélectionnez un autre relevé."
            )
        }

        if (bytes.size > FirebaseAiGateway.MAX_INLINE_MEDIA_BYTES) {
            return@withContext ParsedStatementResult(
                transactions = emptyList(),
                documentRawContent = "",
                extractionSource = "none",
                errorMessage = "Fichier trop volumineux",
                errorDetails = "La taille maximale autorisée pour une analyse est de 20 Mo."
            )
        }

        val isPdf = mimeType.contains("pdf", ignoreCase = true) ||
            (bytes.size > 4 && bytes[0] == 0x25.toByte() && bytes[1] == 0x50.toByte())
        val isImage = mimeType.startsWith("image/", ignoreCase = true)

        // Plafond mensuel IA (100 imports / mois, réinitialisé le 1er)
        if (!AiMonthlyQuotaManager.hasQuotaRemaining(context)) {
            val resetLabel = AiMonthlyQuotaManager.nextResetDateLabel()
            return@withContext ParsedStatementResult(
                transactions = emptyList(),
                documentRawContent = "",
                usedModel = null,
                cascadeStep = null,
                totalModelsTried = 0,
                extractionSource = "none",
                errorMessage = "Plafond mensuel atteint (${AiMonthlyQuotaManager.MAX_MONTHLY_AI_IMPORTS}/${AiMonthlyQuotaManager.MAX_MONTHLY_AI_IMPORTS})",
                errorDetails = "Vous avez utilisé vos ${AiMonthlyQuotaManager.MAX_MONTHLY_AI_IMPORTS} analyses IA ce mois-ci. Le compteur repartira à zéro le $resetLabel."
            )
        }

        val aiOutcome = callGeminiForStatement(
            bytes = bytes,
            mimeType = mimeType,
            isPdf = isPdf,
            isImage = isImage,
            rawText = rawText,
            targetMonth = targetMonth,
            profileId = profileId,
            onStatusUpdate = onStatusUpdate,
            onAttemptsUpdate = onAttemptsUpdate
        )
        if (aiOutcome.result != null && aiOutcome.result.transactions.isNotEmpty()) {
            AiMonthlyQuotaManager.recordSuccessfulImport(context)
            val txSummary = aiOutcome.result.transactions.joinToString("\n") { tx ->
                val sign = if (tx.isDebit) "-" else "+"
                "${tx.date} | ${tx.label} | $sign${tx.amount} €"
            }
            val rawContentToStore = if (rawText.isNotBlank() && !rawText.startsWith("%PDF")) {
                rawText.take(50000)
            } else {
                "--- OPÉRATIONS EXTRAITES DU RELEVÉ (${aiOutcome.result.transactions.size}) ---\n\n$txSummary"
            }
            return@withContext aiOutcome.result.copy(
                documentRawContent = rawContentToStore,
                attemptLog = aiOutcome.attemptLog
            )
        }

        val fallbackDetectedMonth = detectStatementMonthFromRawText(rawText) ?: (if (targetMonth.isNotBlank()) targetMonth else "2026-06")
        val fallbackRawContent = if (rawText.isNotBlank() && !rawText.startsWith("%PDF")) {
            rawText.take(50000)
        } else {
            "Aperçu indisponible pour ce type de fichier."
        }
        ParsedStatementResult(
            startBalance = null,
            endBalance = null,
            transactions = emptyList(),
            documentRawContent = fallbackRawContent,
            usedModel = null,
            cascadeStep = null,
            totalModelsTried = aiOutcome.attemptLog.size,
            extractionSource = "none",
            errorMessage = aiOutcome.errorSummary ?: "Échec de l'analyse IA",
            errorDetails = aiOutcome.errorDetails ?: "Les modèles IA n'ont pas pu extraire de transactions.",
            detectedStatementMonth = fallbackDetectedMonth,
            attemptLog = aiOutcome.attemptLog
        )
    }

    private suspend fun callGeminiForStatement(
        bytes: ByteArray,
        mimeType: String,
        isPdf: Boolean,
        isImage: Boolean,
        rawText: String,
        targetMonth: String,
        profileId: Int,
        onStatusUpdate: (String) -> Unit = {},
        onAttemptsUpdate: (List<ModelAttemptEntry>) -> Unit = {}
    ): GeminiExtractionOutcome {

        val prompt = """
            Tu es un système expert d'extraction de données financières pour relevés bancaires français et internationaux.
            Extrais précisément TOUTES les opérations bancaires présentes dans le document joint.

            Format de sortie attendu (JSON uniquement) :
            {
              "statementMonth": "2026-06",
              "startBalance": 1500.00,
              "endBalance": 1200.50,
              "transactions": [
                {
                  "date": "2026-06-02",
                  "label": "ORANGE PRVT",
                  "amount": 45.90,
                  "isDebit": true
                },
                {
                  "date": "2026-06-05",
                  "label": "VIREMENT RENT",
                  "amount": 800.00,
                  "isDebit": false
                }
              ]
            }

            RÈGLES CRUCIALES POUR L'EXTRACTION :
            1. "statementMonth" - DÉTECTION PRIORITAIRE DU MOIS ET DE L'ANNÉE DU RELEVÉ (CRUCIAL) :
               - Recherche impérativement dans l'en-tête du document la période ou la date d'arrêté du relevé bancaire (ex: "Relevé du 01/06/2026 au 30/06/2026", "Période : Juin 2026", "Extrait de compte au 30/06/2026", "Solde au 30/06/2026").
               - Indique cette période dans "statementMonth" au format strict "YYYY-MM" (ex: "2026-06").
               - ATTENTION ABSOLUE : NE PRENDS JAMAIS L'ANNÉE DU SYSTÈME PAR DÉFAUT ! Si le document concerne Juin 2026, statementMonth DOIT ÊTRE "2026-06". Si c'est 2024, c'est "2024-...".
               - Pour chaque transaction ("date") : Sur beaucoup de relevés français (BoursoBank, BNP, Crédit Agricole, LCL, etc.), les lignes n'indiquent que le jour et le mois (ex: "15/06" ou "15/06/26").
                 TU DOIS IMPÉRATIVEMENT UTILISER L'ANNÉE DU RELEVÉ DÉTECTÉE DANS L'EN-TÊTE pour composer la date ISO complète "YYYY-MM-DD" (ex: "2026-06-15").

            2. "label" : LE LIBELLÉ COMPLET DU MARCHAND / ORGANISME / INTITULÉ DE L'OPÉRATION (ex: Orange, EDF, VIR SEPA, Virement depuis Compte Commun).
               ATTENTION TRÈS IMPORTANT : Le champ "label" NE DOIT JAMAIS ÊTRE UNE DATE (ne mets jamais "15/07/2024" ni "2024-07-15" dans label) !
            3. "amount" : MONTANT EXCLUSIF ET POSITIF DE LA TRANSACTION (ex: 743.50).
               ATTENTION ERREUR CRITIQUE À ÉVITER : Ne confonds JAMAIS le montant de la transaction avec le solde du compte ou solde progressif !
               Le champ "amount" DOIT ÊTRE le montant de la ligne (ex: 743.50) et JAMAIS le solde restant.

            4. "isDebit" - RÈGLE ABSOLUE SUR LES COLONNES DÉBIT / CRÉDIT (CRUCIAL) :
               Sur les relevés bancaires (notamment BoursoBank / Boursorama, Crédit Agricole, BNP, SG, LCL, etc.), les montants figurent dans DEUX COLONNES SÉPARÉES : "Débit" (à gauche = sorties) et "Crédit" (à droite = entrées).
               - Si le montant se trouve dans la colonne "Débit" (ou sous l'en-tête Débit), "isDebit" DOIT ÊTRE OBLIGATOIREMENT true.
               - Si le montant se trouve dans la colonne "Crédit" (ou sous l'en-tête Crédit), "isDebit" DOIT ÊTRE OBLIGATOIREMENT false.
               - DANGER / ERREUR À NE JAMAIS COMMETTRE : NE TE FIE JAMAIS AU TEXTE DU LIBELLÉ POUR DÉCIDER SI C'EST UN DÉBIT OU UN CRÉDIT !
                 Des libellés contenant "VIR", "Virement", "Virement depuis", "Virement de", "VIR INST", "VIR SEPA", "Remboursement" ou "Avoir" PEUVENT PARFAITEMENT ÊTRE DES DÉBITS (sorties d'argent envoyées vers un autre compte).
                 Par exemple, si "VIR Virement depuis Compte Commun" ou "VIR INST BARBARA DESMAS Virement de Pierre DESMAS" apparaît dans la colonne DÉBIT, c'est UN DÉBIT (isDebit: true). SEULE LA POSITION DANS LA COLONNE DÉBIT/CRÉDIT FAIT FOI.

            5. VÉRIFICATION MATHÉMATIQUE OBLIGATOIRE DU SOLDE :
               Sur un relevé : Solde Initial + Somme(Crédits) - Somme(Débits) = Solde Final.
               Vérifie que la somme de tes transactions ajoutée au solde initial égale le solde final.
               Si le calcul ne correspond pas, c'est que tu as inversé isDebit pour une ou plusieurs transactions (notamment des virements dans la colonne Débit). Corrige-les !

            6. "startBalance" : solde de début de période (ex: SOLDE AU 31/12/2025: 7454.00). Null si non indiqué.
            7. "endBalance" : solde de fin de période (ex: Nouveau solde en EUR: 9730.28). Null si non indiqué.

            NE REGROUPE PAS LES LIGNES. Extrais chaque transaction individuelle sans en omettre une seule.
            Renvoie UNIQUEMENT l'objet JSON.
        """.trimIndent()

        val modelsToTry = AiCascadeResolver.resolveCascade()

        val promptContent = content {
            text(prompt)
            if (isPdf || isImage) {
                inlineData(bytes, if (isPdf) "application/pdf" else mimeType)
                if (rawText.length > 50 && !rawText.startsWith("%PDF")) {
                    text("Extrait textuel du relevé :\n$rawText")
                }
            } else {
                text("Contenu du fichier relevé :\n$rawText")
            }
        }

        var lastException: Exception? = null
        val modelErrors = mutableListOf<String>()
        val attemptEntries = mutableListOf<ModelAttemptEntry>()

        suspend fun emitStatus(msg: String) {
            withContext(Dispatchers.Main) { onStatusUpdate(msg) }
        }

        suspend fun emitAttempts() {
            val snapshot = attemptEntries.toList()
            withContext(Dispatchers.Main) { onAttemptsUpdate(snapshot) }
        }

        for ((index, spec) in modelsToTry.withIndex()) {
            currentCoroutineContext().ensureActive()

            val modelName = spec.modelId
            val displayName = spec.displayName
            val attemptStartMs = System.currentTimeMillis()
            attemptEntries.add(
                ModelAttemptEntry(
                    modelId = modelName,
                    displayName = displayName,
                    status = ModelAttemptStatus.IN_PROGRESS
                )
            )
            val entryIdx = attemptEntries.lastIndex
            emitStatus("Analyse par $displayName...")
            emitAttempts()

            fun markCurrentFailed(shortReason: String) {
                val elapsedSec = maxOf(1, ((System.currentTimeMillis() - attemptStartMs) / 1000L).toInt())
                attemptEntries[entryIdx] = attemptEntries[entryIdx].copy(
                    status = ModelAttemptStatus.FAILED,
                    detail = shortReason,
                    durationSeconds = elapsedSec
                )
            }

            fun markCurrentSucceeded() {
                val elapsedSec = maxOf(1, ((System.currentTimeMillis() - attemptStartMs) / 1000L).toInt())
                attemptEntries[entryIdx] = attemptEntries[entryIdx].copy(
                    status = ModelAttemptStatus.SUCCEEDED,
                    detail = "Réussi",
                    durationSeconds = elapsedSec
                )
            }

            try {
                val model = FirebaseAiGateway.buildModel(
                    spec = spec,
                    responseMimeType = "application/json",
                    responseSchema = statementResponseSchema,
                    maxOutputTokens = 8192,
                    temperature = 0.0f
                )

                val textResp = FirebaseAiGateway.streamContent(
                    model = model,
                    promptContent = promptContent,
                    timeoutMs = FirebaseAiGateway.STATEMENT_ATTEMPT_TIMEOUT_MS
                )

                if (textResp.isBlank()) {
                    markCurrentFailed("Réponse vide")
                    emitAttempts()
                    modelErrors.add("$displayName : aucun contenu retourné")
                    continue
                }

                emitStatus("Contrôle des opérations extraites...")
                val cleanJson = textResp.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                val parsedObj = JSONObject(cleanJson)

                val aiStatementMonth = parsedObj.optString("statementMonth", "").trim().ifBlank { null }
                val initialEffectiveMonth = inferStatementMonth(
                    aiStatementMonth,
                    rawText,
                    emptyList(),
                    if (targetMonth.isNotBlank()) targetMonth else "2026-06"
                )
                val fallbackYear = initialEffectiveMonth.take(4).toIntOrNull()

                val startBal = if (parsedObj.has("startBalance") && !parsedObj.isNull("startBalance")) parsedObj.getDouble("startBalance") else null
                val endBal = if (parsedObj.has("endBalance") && !parsedObj.isNull("endBalance")) parsedObj.getDouble("endBalance") else null

                val txArray = parsedObj.optJSONArray("transactions") ?: JSONArray()
                val txList = mutableListOf<BankTransaction>()

                for (i in 0 until txArray.length()) {
                    val item = txArray.getJSONObject(i)
                    val rawDate = item.optString("date", "")
                    var label = item.optString("label", "Opération").trim()
                    val amt = kotlin.math.abs(item.optDouble("amount", 0.0))
                    val isDebit = item.optBoolean("isDebit", true)

                    // Clean label: remove leading or full date string if Gemini included date in label
                    label = label.replace(Regex("""^\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4}\s*"""), "")
                        .replace(Regex("""^\d{4}[-/.]\d{1,2}[-/.]\d{1,2}\s*"""), "")
                        .trim()

                    if (label.isBlank() || label.matches(Regex("""^\d{1,4}[-/.]\d{1,2}[-/.]\d{1,4}$""")) || label.lowercase() == rawDate.lowercase()) {
                        label = "Opération"
                    }

                    val itemMonth = extractMonthKeyFromDate(rawDate, fallbackYear) ?: initialEffectiveMonth

                    val formattedDate = if (rawDate.matches(Regex("""^\d{4}-\d{2}-\d{2}$"""))) {
                        rawDate
                    } else if (rawDate.contains("-") || rawDate.contains("/")) {
                        val dParts = rawDate.split("-", "/", ".")
                        if (dParts.size == 3) {
                            if (dParts[0].length == 4) {
                                "%04d-%02d-%02d".format(dParts[0].toIntOrNull() ?: (fallbackYear ?: 2026), dParts[1].toIntOrNull() ?: 1, dParts[2].toIntOrNull() ?: 1)
                            } else {
                                val year = dParts[2].toIntOrNull()?.let { if (it < 100) 2000 + it else it } ?: (fallbackYear ?: 2026)
                                "%04d-%02d-%02d".format(year, dParts[1].toIntOrNull() ?: 1, dParts[0].toIntOrNull() ?: 1)
                            }
                        } else if (dParts.size == 2) {
                            val day = dParts[0].toIntOrNull() ?: 1
                            val month = dParts[1].toIntOrNull() ?: 1
                            "%04d-%02d-%02d".format(fallbackYear ?: 2026, month, day)
                        } else "$itemMonth-01"
                    } else "$itemMonth-01"

                    if (amt > 0) {
                        txList.add(
                            BankTransaction(
                                profileId = profileId,
                                date = formattedDate,
                                label = label,
                                amount = amt,
                                isDebit = isDebit,
                                importedAtMonth = itemMonth
                            )
                        )
                    }
                }

                if (txList.isNotEmpty()) {
                    val resolvedMonth = inferStatementMonth(
                        aiStatementMonth,
                        rawText,
                        txList,
                        initialEffectiveMonth
                    )

                    // Reconcile transactions signs and ensure all transactions align with the detected statement month
                    val alignedTxList = alignTransactionsToMonth(txList, resolvedMonth)
                    val reconciledTxList = reconcileTransactionSigns(startBal, endBal, alignedTxList)
                    val distinctList = alignedTxList.distinctBy { "${it.date}_${it.label}_${it.amount}_${it.isDebit}" }
                    val distinctReconciled = reconcileTransactionSigns(startBal, endBal, distinctList)

                    val allDiscrepancy = if (startBal != null && endBal != null) {
                        val cr = reconciledTxList.filter { !it.isDebit }.sumOf { it.amount }
                        val db = reconciledTxList.filter { it.isDebit }.sumOf { it.amount }
                        kotlin.math.abs((startBal + cr - db) - endBal)
                    } else 0.0

                    val distinctDiscrepancy = if (startBal != null && endBal != null) {
                        val cr = distinctReconciled.filter { !it.isDebit }.sumOf { it.amount }
                        val db = distinctReconciled.filter { it.isDebit }.sumOf { it.amount }
                        kotlin.math.abs((startBal + cr - db) - endBal)
                    } else 0.0

                    // Keep all transactions by default; only deduplicate if deduplication actually fixes a clear OCR repeat
                    val finalTxList = if (distinctList.size != alignedTxList.size && distinctDiscrepancy < 0.05 && allDiscrepancy > 0.05) {
                        distinctReconciled
                    } else {
                        reconciledTxList
                    }

                    markCurrentSucceeded()
                    emitAttempts()

                    return GeminiExtractionOutcome(
                        result = ParsedStatementResult(
                            startBalance = startBal,
                            endBalance = endBal,
                            transactions = finalTxList,
                            usedModel = modelName,
                            cascadeStep = index + 1,
                            totalModelsTried = attemptEntries.size,
                            extractionSource = "gemini",
                            detectedStatementMonth = resolvedMonth,
                            attemptLog = attemptEntries.toList()
                        ),
                        attemptLog = attemptEntries.toList()
                    )
                } else {
                    markCurrentFailed("Aucune opération trouvée")
                    emitAttempts()
                    modelErrors.add("$displayName : aucune transaction extraite")
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                val timeoutLabel = if (MAX_MODEL_TIMEOUT_SECONDS >= 60 && MAX_MODEL_TIMEOUT_SECONDS % 60 == 0) {
                    "${MAX_MODEL_TIMEOUT_SECONDS / 60} min"
                } else {
                    "${MAX_MODEL_TIMEOUT_SECONDS}s"
                }
                val reason = "Délai dépassé ($timeoutLabel)"
                markCurrentFailed(reason)
                emitAttempts()
                lastException = e
                modelErrors.add("$displayName ($reason)")
                Log.w(TAG, "Timeout on model $modelName after ${MAX_MODEL_TIMEOUT_SECONDS}s", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: org.json.JSONException) {
                val reason = "Réponse JSON invalide"
                markCurrentFailed(reason)
                emitAttempts()
                lastException = e
                modelErrors.add("$displayName ($reason): ${e.message}")
                Log.e(TAG, "Invalid JSON from model $modelName", e)
            } catch (e: Exception) {
                val reason = FirebaseAiGateway.shortFailureLabel(e)
                markCurrentFailed(reason)
                emitAttempts()
                lastException = e
                modelErrors.add("$displayName ($reason): ${e.message}")
                Log.e(TAG, "Firebase AI failure on model $modelName", e)
                if (e is UnknownHostException || e is ConnectException || !FirebaseAiGateway.isTransientOrRetiredModelFailure(e)) {
                    break
                }
            }
        }

        val triedCount = attemptEntries.size
        val allTimedOut = triedCount > 0 && attemptEntries.all { it.detail?.contains("Délai dépassé", ignoreCase = true) == true }
        val lastErr = lastException
        val lastErrMsg = lastErr?.message.orEmpty()

        val summary = when {
            lastErr != null && FirebaseAiGateway.isAppCheckOrAuthFailure(lastErr) ->
                "Vérification App Check / accès IA refusé"
            lastErr is UnknownHostException || lastErr is ConnectException ||
                lastErrMsg.contains("unable to resolve host", ignoreCase = true) ->
                "Connexion Internet indisponible"
            allTimedOut -> "Aucune réponse après $triedCount modèles (abandon)"
            lastErr != null && FirebaseAiGateway.shortFailureLabel(lastErr).contains("429") ->
                "Quota IA temporairement saturé (429)"
            lastErr != null && FirebaseAiGateway.shortFailureLabel(lastErr).contains("503") ->
                "Serveurs IA temporairement saturés"
            triedCount >= modelsToTry.size && triedCount > 0 ->
                "Échec après $triedCount modèles testés"
            lastErr != null -> FirebaseAiGateway.shortFailureLabel(lastErr)
            else -> "Aucune opération extraite du document"
        }

        val attemptsSummary = if (attemptEntries.isNotEmpty()) {
            "\n\nHistorique des tentatives ($triedCount/${modelsToTry.size}) :\n" + attemptEntries.joinToString("\n") { entry ->
                val dur = entry.durationSeconds?.let { sec ->
                    if (sec >= 60) " (${sec / 60}m ${"%02d".format(sec % 60)}s)" else " (${sec}s)"
                } ?: ""
                "• ${entry.displayName} : ${entry.detail ?: "Échec"}$dur"
            }
        } else ""

        val details = when {
            lastErr != null && FirebaseAiGateway.isAppCheckOrAuthFailure(lastErr) ->
                "Firebase App Check a rejeté la requête IA. Vérifiez la connexion ou réessayez après redémarrage.${if (lastErrMsg.isNotBlank()) " Détail : $lastErrMsg" else ""}$attemptsSummary"
            allTimedOut -> {
                val timeoutLabel = if (MAX_MODEL_TIMEOUT_SECONDS >= 60 && MAX_MODEL_TIMEOUT_SECONDS % 60 == 0) {
                    "${MAX_MODEL_TIMEOUT_SECONDS / 60} min"
                } else {
                    "${MAX_MODEL_TIMEOUT_SECONDS}s"
                }
                "Aucun des $triedCount modèles testés n'a répondu dans le délai imparti ($timeoutLabel chacun).$attemptsSummary"
            }
            lastErr != null && FirebaseAiGateway.shortFailureLabel(lastErr).contains("429") ->
                "La limite temporaire de requêtes du service IA est atteinte. Patientez quelques instants avant de relancer l'import.$attemptsSummary"
            lastErr != null ->
                "Erreur du service Firebase AI : ${lastErrMsg.ifBlank { lastErr.javaClass.simpleName }}.$attemptsSummary"
            modelErrors.isNotEmpty() -> "Détail des tentatives :\n" + modelErrors.joinToString("\n")
            else -> "Le fichier a été transmis à l'IA mais aucune ligne de transaction n'a été identifiée.$attemptsSummary"
        }

        return GeminiExtractionOutcome(
            errorSummary = summary,
            errorDetails = details,
            attemptLog = attemptEntries.toList()
        )
    }

    suspend fun getAIBudgetAdvice(
        categories: List<Category>,
        sumIncome: Double,
        sumExpense: Double
    ): String = withContext(Dispatchers.IO) {
        val deficit = sumExpense - sumIncome

        val catSummary = categories.filter { it.isDebitCategory() }
            .joinToString("\n") { "• ${it.name} : ${String.format(java.util.Locale.FRANCE, "%.2f €", it.estimatedBudget)}" }

        val defaultAdvice = "💡 **Conseils de rééquilibrage du budget** :\n\n" +
                "• **Déficit mensuel actuel** : ${String.format(java.util.Locale.FRANCE, "%.2f €", deficit)} (Vos dépenses dépassent vos revenus).\n\n" +
                "• **Postes prioritaires à ajuster** :\n" +
                catSummary.ifBlank { "• Aucune catégorie de dépense paramétrée." } + "\n\n" +
                "• **Action recommandée** : Réduisez les plafonds budgétaires de vos dépenses de ${String.format(java.util.Locale.FRANCE, "%.2f €", deficit)} au total dans les **Paramètres** pour rétablir un solde positif."

        try {
            val prompt = """
                Tu es un conseiller financier personnel expert, bienveillant et très pragmatique.
                L'utilisateur a un budget mensuel non viable :
                - Total revenus budgétisés : ${String.format(java.util.Locale.FRANCE, "%.2f €", sumIncome)}
                - Total dépenses budgétisées : ${String.format(java.util.Locale.FRANCE, "%.2f €", sumExpense)}
                - Déficit mensuel : ${String.format(java.util.Locale.FRANCE, "%.2f €", deficit)}

                Voici le détail de ses budgets de dépenses actuels :
                $catSummary

                Analyse cette répartition et donne 3 à 4 conseils très concrets et personnalisés pour réduire certains postes de dépense afin d'épargner au moins ${String.format(java.util.Locale.FRANCE, "%.2f €", deficit)} et rétablir un budget mensuel équilibré et viable.
                Rédige en français, avec un style structuré, clair et encourageant.
            """.trimIndent()

            val text = FirebaseAiGateway.generateTextWithCascade(
                prompt = prompt,
                maxOutputTokens = 2048
            )
            if (text.isNotBlank()) text else defaultAdvice
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI budget advice failed", e)
            defaultAdvice
        }
    }

    private fun reconcileTransactionSigns(
        startBalance: Double?,
        endBalance: Double?,
        transactions: List<BankTransaction>
    ): List<BankTransaction> {
        if (startBalance == null || endBalance == null || transactions.isEmpty()) return transactions

        val credits = transactions.filter { !it.isDebit }.sumOf { it.amount }
        val debits = transactions.filter { it.isDebit }.sumOf { it.amount }
        val expectedEnd = startBalance + credits - debits
        val diff = expectedEnd - endBalance

        if (kotlin.math.abs(diff) < 0.05) {
            return transactions // Perfectly balanced
        }

        val updated = transactions.toMutableList()

        // Single transaction flip check
        for (i in updated.indices) {
            val tx = updated[i]
            val effect = if (!tx.isDebit) -2.0 * tx.amount else 2.0 * tx.amount
            if (kotlin.math.abs(diff + effect) < 0.05) {
                updated[i] = tx.copy(isDebit = !tx.isDebit)
                android.util.Log.d("GeminiDocumentParser", "Auto-reconciled sign for transaction '${tx.label}' (${tx.amount} €)")
                return updated
            }
        }

        // Pair flip check (e.g. two 743.50 transactions)
        for (i in 0 until updated.size - 1) {
            for (j in i + 1 until updated.size) {
                val tx1 = updated[i]
                val tx2 = updated[j]
                val effect1 = if (!tx1.isDebit) -2.0 * tx1.amount else 2.0 * tx1.amount
                val effect2 = if (!tx2.isDebit) -2.0 * tx2.amount else 2.0 * tx2.amount
                if (kotlin.math.abs(diff + effect1 + effect2) < 0.05) {
                    updated[i] = tx1.copy(isDebit = !tx1.isDebit)
                    updated[j] = tx2.copy(isDebit = !tx2.isDebit)
                    android.util.Log.d("GeminiDocumentParser", "Auto-reconciled sign for transaction pair '${tx1.label}' and '${tx2.label}'")
                    return updated
                }
            }
        }

        return transactions
    }
}
