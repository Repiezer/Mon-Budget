package com.example.data

data class ParsedLabelInfo(
    val rawLabel: String,
    val cleanLabel: String,
    val paymentType: String?, // "Carte", "Virement", "Virement instantané", "Prélèvement", "Chèque", "PayPal"
    val purchaseDate: String?, // "12/07/2026"
    val cardDigits: String?    // "7465"
)

object TransactionLabelParser {
    fun parse(rawLabel: String): ParsedLabelInfo {
        var text = rawLabel.trim()
        var paymentType: String? = null
        var purchaseDate: String? = null
        var cardDigits: String? = null

        // 1. Detect Card Digits (e.g. CB*7465, CB 7465, CARTE 7465, LIDL *7462, *7462, #7462)
        val cardRegex = Regex("""(?:CB\*?|CARTE\*?|CARD\*?|\bCB\b|\bCARTE\b|\*+|#)\s*(\d{3,4})\b""", RegexOption.IGNORE_CASE)
        val cardMatch = cardRegex.find(text)
        if (cardMatch != null) {
            cardDigits = cardMatch.groupValues[1]
            text = text.replace(cardMatch.value, " ")
            paymentType = "Carte"
        } else {
            val standaloneCbRegex = Regex("""\bCB\*(\d{3,4})\b""", RegexOption.IGNORE_CASE)
            val standaloneMatch = standaloneCbRegex.find(text)
            if (standaloneMatch != null) {
                cardDigits = standaloneMatch.groupValues[1]
                text = text.replace(standaloneMatch.value, " ")
                paymentType = "Carte"
            }
        }

        // 2. Detect Payment Type keywords if not card
        val upper = rawLabel.uppercase()
        if (upper.contains("VIR INST") || upper.contains("VIR.INST") || upper.contains("VIR SEPA INST") ||
            upper.contains("VIR RECU INST") || upper.contains("INSTANTAN") || upper.contains("VIR INSTANT") ||
            upper.contains("VIREMENT INST") || upper.contains("SEPA INST")
        ) {
            paymentType = "Virement instantané"
        } else if (upper.contains("PRLV") || upper.contains("PRELEVEMENT") || upper.contains("PRLEVT") || upper.contains("PRELEV ")) {
            paymentType = "Prélèvement"
        } else if (upper.contains("VIREMENT") || upper.contains("VIR ") || upper.startsWith("VIR") || upper.contains("SEPA ")) {
            paymentType = "Virement"
        } else if (paymentType == null) {
            when {
                upper.contains("CARTE") || upper.contains("CB ") || upper.startsWith("CB") -> paymentType = "Carte"
                upper.contains("CHEQUE") || upper.contains("CHQ") -> paymentType = "Chèque"
                upper.contains("PAYPAL") -> paymentType = "PayPal"
            }
        }

        // 3. Detect Embedded Date (e.g., 12/07/2026 or 12/07/26 or 12/07)
        val dateRegex = Regex("""\b(\d{2}[/.-]\d{2}(?:[/.-]\d{2,4})?)\b""")
        val dateMatch = dateRegex.find(text)
        if (dateMatch != null) {
            purchaseDate = dateMatch.groupValues[1]
            text = text.replace(dateMatch.value, " ")
        }

        // 4. Remove payment type & noise prefixes/words from text
        val noiseWordsRegex = Regex("""\b(CARTE|CB|VIR SEPA INST|VIR INST|VIR.INST|VIR|VIREMENT|SEPA|PRLV|PRELEVEMENT|PRLEVT|PRELEV|CHEQUE|CHQ|PAYPAL|PAIEMENT|FACTURE|RECU DE|RECU|DE|PAR|INSTANTANE|INSTANTANÉ)\b""", RegexOption.IGNORE_CASE)
        text = text.replace(noiseWordsRegex, " ")

        // Clean extra spaces, special symbols, dashes, asterisks
        text = text.replace(Regex("""[*_#|]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', '/', '.', ':')

        val cleanLabel = if (text.isNotBlank()) text.uppercase() else rawLabel.uppercase()

        return ParsedLabelInfo(
            rawLabel = rawLabel,
            cleanLabel = cleanLabel,
            paymentType = paymentType,
            purchaseDate = purchaseDate,
            cardDigits = cardDigits
        )
    }
}

