package com.example

import com.example.data.BankTransaction
import com.example.data.DiscrepancyCauseType
import com.example.data.DiscrepancyFixAction
import com.example.data.StatementDiagnosticService
import com.example.data.StatementVerification
import com.example.data.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatementDiagnosticTest {

    @Test
    fun testSignInversionDetection_SingleTransaction() {
        // Scenario: Start balance 1000 €, transaction 743.50 € counted as Credit instead of Debit.
        // True scenario: debit of 743.50 € -> True End balance = 256.50 €.
        // Extracted: Credit of 743.50 € -> Extracted End balance = 1743.50 €.
        // Statement end balance on document is 256.50 €.
        // Discrepancy = 1743.50 - 256.50 = 1487.00 € (= 2 * 743.50 €).
        val txList = listOf(
            BankTransaction(
                id = 1,
                date = "2024-07-15",
                label = "VIR INST COMPTE EPARGNE",
                amount = 743.50,
                isDebit = false, // Mistakenly extracted as Credit
                importedAtMonth = "2024-07"
            )
        )

        val verification = StatementVerification(
            startBalance = 1000.0,
            endBalance = 256.50,
            totalCredits = 743.50,
            totalDebits = 0.0,
            expectedEndBalance = 1743.50,
            discrepancy = 1487.00,
            hasMismatch = true
        )

        val diagnostic = StatementDiagnosticService.analyzeDeterministically(
            verification = verification,
            transactions = txList,
            rawContent = "15/07/2024;VIR INST COMPTE EPARGNE;-743,50;256,50"
        )

        assertNotNull(diagnostic.suggestedFix)
        assertTrue(diagnostic.suggestedFix is DiscrepancyFixAction.FlipSign)
        val flipFix = diagnostic.suggestedFix as DiscrepancyFixAction.FlipSign
        assertEquals(0, flipFix.transactionIndex)
        assertEquals(true, flipFix.targetIsDebit) // Should be flipped to Debit
        assertEquals(DiscrepancyCauseType.SIGN_INVERSION, diagnostic.suspectedTransactions.first().causeType)

        // Apply fix and verify resolution
        val fixedTxs = StatementDiagnosticService.applyFix(txList, flipFix)
        val newCredits = fixedTxs.filter { !it.isDebit }.sumOf { it.amount }
        val newDebits = fixedTxs.filter { it.isDebit }.sumOf { it.amount }
        val newExpected = 1000.0 + newCredits - newDebits
        assertEquals(256.50, newExpected, 0.01)
    }

    @Test
    fun testLegitimateDuplicateOmitted_Restoration() {
        // Scenario: Two legitimate debits of 15.00 € on the same day.
        // Start balance = 100.00 €, End balance = 70.00 €.
        // Extracted: only ONE debit of 15.00 €.
        // Expected end = 100 - 15 = 85.00 €.
        // Discrepancy = 85 - 70 = 15.00 €.
        val tx1 = BankTransaction(
            id = 1,
            date = "2024-07-10",
            label = "BOULANGERIE PAUL",
            amount = 15.00,
            isDebit = true,
            importedAtMonth = "2024-07"
        )
        val txList = listOf(tx1)

        val verification = StatementVerification(
            startBalance = 100.0,
            endBalance = 70.0,
            totalCredits = 0.0,
            totalDebits = 15.0,
            expectedEndBalance = 85.0,
            discrepancy = 15.0,
            hasMismatch = true
        )

        val diagnostic = StatementDiagnosticService.analyzeDeterministically(
            verification = verification,
            transactions = txList,
            rawContent = "10/07/2024;BOULANGERIE PAUL;-15,00\n10/07/2024;BOULANGERIE PAUL;-15,00"
        )

        assertNotNull(diagnostic.suggestedFix)
        assertTrue(diagnostic.suggestedFix is DiscrepancyFixAction.RestoreDuplicate)
        val restoreFix = diagnostic.suggestedFix as DiscrepancyFixAction.RestoreDuplicate

        val fixedTxs = StatementDiagnosticService.applyFix(txList, restoreFix)
        assertEquals(2, fixedTxs.size)
        val newDebits = fixedTxs.filter { it.isDebit }.sumOf { it.amount }
        assertEquals(30.0, newDebits, 0.01)
        val newExpected = 100.0 - newDebits
        assertEquals(70.0, newExpected, 0.01)
    }

    @Test
    fun testSpuriousDuplicateCountedTwice_Removal() {
        // Scenario: One payment of 25.00 € extracted twice.
        // Start balance = 100.00 €, End balance = 75.00 €.
        // Extracted: two debits of 25.00 € -> expected end = 50.00 €.
        // Discrepancy = |50.00 - 75.00| = 25.00 €.
        val tx1 = BankTransaction(id = 1, date = "2024-07-02", label = "RESTAURANT", amount = 25.0, isDebit = true, importedAtMonth = "2024-07")
        val tx2 = BankTransaction(id = 2, date = "2024-07-02", label = "RESTAURANT", amount = 25.0, isDebit = true, importedAtMonth = "2024-07")
        val txList = listOf(tx1, tx2)

        val verification = StatementVerification(
            startBalance = 100.0,
            endBalance = 75.0,
            totalCredits = 0.0,
            totalDebits = 50.0,
            expectedEndBalance = 50.0,
            discrepancy = 25.0,
            hasMismatch = true
        )

        val diagnostic = StatementDiagnosticService.analyzeDeterministically(
            verification = verification,
            transactions = txList,
            rawContent = "02/07/2024;RESTAURANT;-25,00"
        )

        assertNotNull(diagnostic.suggestedFix)
        assertTrue(diagnostic.suggestedFix is DiscrepancyFixAction.RemoveDuplicate)
        val removeFix = diagnostic.suggestedFix as DiscrepancyFixAction.RemoveDuplicate

        val fixedTxs = StatementDiagnosticService.applyFix(txList, removeFix)
        assertEquals(1, fixedTxs.size)
        val newDebits = fixedTxs.filter { it.isDebit }.sumOf { it.amount }
        assertEquals(25.0, newDebits, 0.01)
        val newExpected = 100.0 - newDebits
        assertEquals(75.0, newExpected, 0.01)
    }

    @Test
    fun testStructuredCsvModelParsing() {
        val rawCsv = """
            "Compte de dépôt N° 123456789";"Solde au 31/07/2024 : 1 500,00 €"
            "Date opération";"Libellé";"Montant";"Solde"
            "02/07/2024";"CARTE 01/07 SUPER U PARIS";-45,90;"1 454,10"
            "05/07/2024";"VIR SALAIRE SOCIETE ACME";2500,00;"3 954,10"
            "10/07/2024";"PRELEVEMENT EDF ELECTRICITE";-85,50;"3 868,60"
        """.trimIndent()

        val parsedDoc = StatementDiagnosticService.parseCsvIntoStructuredModel(rawCsv)

        assertEquals(1, parsedDoc.metadataLines.size)
        assertNotNull(parsedDoc.headerRow)
        assertEquals(3, parsedDoc.dataRows.size)

        val row0 = parsedDoc.dataRows[0]
        assertEquals("02/07/2024", row0.date)
        assertEquals(45.90, row0.debitAmount ?: 0.0, 0.01)

        val row1 = parsedDoc.dataRows[1]
        assertEquals("05/07/2024", row1.date)
        assertEquals(2500.00, row1.creditAmount ?: 0.0, 0.01)

        val row2 = parsedDoc.dataRows[2]
        assertEquals("10/07/2024", row2.date)
        assertEquals(85.50, row2.debitAmount ?: 0.0, 0.01)
    }

    @Test
    fun testMonthDetectionAndAlignment_June2026() {
        val sampleStatementText = """
            BANQUE NATIONALE DE PARIS
            RELEVE DE COMPTE N° 987654321
            Période du 01/06/2026 au 30/06/2026
            Solde précédent au 31/05/2026 : 2 450,00 EUR
            05/06/26 CARTE RESTAURANT PARIS -24,50 EUR
            12/06/26 VIREMENT SALAIRE JUIN +3 100,00 EUR
            25/06/26 PRELEVEMENT LOYER -800,00 EUR
            Solde nouveau au 30/06/2026 : 4 725,50 EUR
        """.trimIndent()

        val detectedMonth = com.example.data.detectStatementMonthFromRawText(sampleStatementText)
        assertEquals("2026-06", detectedMonth)

        // Raw 2-digit year dates extraction
        val extractedMonth1 = com.example.data.extractMonthKeyFromDate("05/06/26")
        assertEquals("2026-06", extractedMonth1)

        // Test inferStatementMonth with fallback
        val rawTxs = listOf(
            BankTransaction(id = 1, date = "05/06/26", label = "CARTE RESTAURANT", amount = 24.50, isDebit = true, importedAtMonth = "2026-06"),
            BankTransaction(id = 2, date = "12/06", label = "VIREMENT SALAIRE", amount = 3100.00, isDebit = false, importedAtMonth = "2026-06")
        )
        val inferred = com.example.data.inferStatementMonth(
            geminiDetected = null,
            rawText = sampleStatementText,
            transactions = rawTxs,
            fallbackMonth = "2026-10" // Current month was October, but statement is June
        )
        assertEquals("2026-06", inferred)

        // Test aligning transactions to target month 2026-06
        val aligned = com.example.data.alignTransactionsToMonth(rawTxs, "2026-06")
        assertEquals("2026-06-05", aligned[0].date)
        assertEquals("2026-06-12", aligned[1].date)
    }
}

