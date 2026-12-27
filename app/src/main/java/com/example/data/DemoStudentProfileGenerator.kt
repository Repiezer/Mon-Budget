package com.example.data

import android.content.Context
import com.example.data.DemoProfileUtils.round2

object DemoStudentProfileGenerator {

    suspend fun create(context: Context, dao: BudgetDao): UserProfile {
        // 1. Create UserProfile
        val profile = UserProfile(
            name = "Thomas - Étudiant 🎓",
            photoUri = null,
            safetyMargin = 0.05,
            isSetupComplete = true
        )
        val pid = dao.upsertProfile(profile).toInt()
        val createdProfile = profile.copy(id = pid)

        // 2. Bank Cards
        CardManager.setCardName(context, pid, "3124", "Visa Classic Jeune (3124)")

        // 3. Create Categories
        val categories = listOf(
            Category(profileId = pid, name = "Bourse & Aides", estimatedBudget = 550.0, categoryType = "CREDIT", isDebitBudget = false),
            Category(profileId = pid, name = "Aide Familiale", estimatedBudget = 250.0, categoryType = "CREDIT", isDebitBudget = false),
            Category(profileId = pid, name = "Job Étudiant & Cours", estimatedBudget = 200.0, categoryType = "CREDIT", isDebitBudget = false),
            Category(profileId = pid, name = "Loyer Résidence CROUS", estimatedBudget = 380.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Alimentation & CROUS", estimatedBudget = 220.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Sorties, Bars & Fast-Food", estimatedBudget = 140.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Transports & Mobilité", estimatedBudget = 45.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Abonnements & Forfaits", estimatedBudget = 30.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Scolarité, Livres & Loisirs", estimatedBudget = 60.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Épargne & Projets", estimatedBudget = 50.0, categoryType = "SAVINGS", isDebitBudget = true)
        )

        val catMap = mutableMapOf<String, Int>()
        for (cat in categories) {
            val cid = dao.insertCategory(cat).toInt()
            catMap[cat.name] = cid
        }

        // 4. Empirical Rules
        val rulesToCreate = listOf(
            "CROUS" to "Loyer Résidence CROUS",
            "RESTO U" to "Alimentation & CROUS",
            "LIDL" to "Alimentation & CROUS",
            "ALDI" to "Alimentation & CROUS",
            "TOOGOODTOGO" to "Alimentation & CROUS",
            "CARREFOUR" to "Alimentation & CROUS",
            "BOULANGERIE" to "Alimentation & CROUS",
            "MCDONALDS" to "Sorties, Bars & Fast-Food",
            "BURGER KING" to "Sorties, Bars & Fast-Food",
            "KEBAB" to "Sorties, Bars & Fast-Food",
            "DOMINOS" to "Sorties, Bars & Fast-Food",
            "BAR" to "Sorties, Bars & Fast-Food",
            "BDE" to "Sorties, Bars & Fast-Food",
            "SPOTIFY" to "Abonnements & Forfaits",
            "SOSH" to "Abonnements & Forfaits",
            "FREE" to "Abonnements & Forfaits",
            "CHATGPT" to "Abonnements & Forfaits",
            "PRIME" to "Abonnements & Forfaits",
            "IMAGINE R" to "Transports & Mobilité",
            "NAVIGO" to "Transports & Mobilité",
            "VELIB" to "Transports & Mobilité",
            "SNCF" to "Transports & Mobilité",
            "BOURSE" to "Bourse & Aides",
            "CAF" to "Bourse & Aides",
            "VIREMENT PAPA" to "Aide Familiale",
            "VIREMENT MAMAN" to "Aide Familiale",
            "BABYSITTING" to "Job Étudiant & Cours",
            "COURS PARTICULIERS" to "Job Étudiant & Cours",
            "FNAC" to "Scolarité, Livres & Loisirs",
            "GIBERT" to "Scolarité, Livres & Loisirs",
            "CINEMA" to "Scolarité, Livres & Loisirs",
            "VIR LIVRET JEUNE" to "Épargne & Projets",
            "VIR EPARGNE" to "Épargne & Projets",
            "VIREMENT EPARGNE" to "Épargne & Projets",
            "VIR VERS LEP" to "Épargne & Projets"
        )

        for ((kw, catName) in rulesToCreate) {
            val catId = catMap[catName] ?: continue
            dao.upsertRule(EmpiricalRule(profileId = pid, keyword = kw, categoryId = catId))
        }

        // 5. Savings Accounts (Livret Jeune capped at 1600€, LEP)
        val tranchesLivretJeune = listOf(
            AccountTranche(label = "Disponible immédiatement (Plafond légal)", amount = 1600.0, availabilityDate = null)
        )
        val accLivretJeune = Account(
            profileId = pid,
            name = "Livret Jeune (Plafond 1 600€)",
            balance = 1600.0
        ).withTranches(tranchesLivretJeune)
        dao.upsertAccount(accLivretJeune)

        val tranchesLEP = listOf(
            AccountTranche(label = "Disponible immédiatement", amount = 1250.0, availabilityDate = null)
        )
        val accLEP = Account(
            profileId = pid,
            name = "Livret d'Épargne Populaire (LEP)",
            balance = 1250.0
        ).withTranches(tranchesLEP)
        dao.upsertAccount(accLEP)

        val savedAccounts = dao.getAllAccountsList().filter { it.profileId == pid }
        val savedLivretJeune = savedAccounts.firstOrNull { it.name.contains("Livret Jeune") } ?: accLivretJeune
        val savedLEP = savedAccounts.firstOrNull { it.name.contains("LEP") } ?: accLEP

        // 6. Project Goals
        val goals = listOf(
            ProjectGoal(
                profileId = pid,
                name = "Épargne de précaution",
                targetAmount = 0.0,
                currentAmount = 0.0,
                emoji = "🛡️",
                targetDate = null
            ),
            ProjectGoal(
                profileId = pid,
                name = "Roadtrip Europe / Interrail",
                targetAmount = 900.0,
                currentAmount = 450.0,
                emoji = "🎒",
                targetDate = "2026-11"
            ),
            ProjectGoal(
                profileId = pid,
                name = "Nouveau PC Portable",
                targetAmount = 1100.0,
                currentAmount = 600.0,
                emoji = "💻",
                targetDate = "2026-12"
            ),
            ProjectGoal(
                profileId = pid,
                name = "Caution Futur Appart",
                targetAmount = 800.0,
                currentAmount = 350.0,
                emoji = "🔑",
                targetDate = "2027-06"
            )
        )
        for (g in goals) {
            dao.upsertProjectGoal(g)
        }

        // 7. Generate 2-Year History (2024-08 to 2026-07)
        val monthsList = DemoProfileUtils.generateMonthsRange("2024-08", "2026-07")
        var runningCheckingBalance = 180.0

        for ((idx, mKey) in monthsList.withIndex()) {
            val year = mKey.substring(0, 4).toInt()
            val month = mKey.substring(5, 7).toInt()

            // Savings history
            val ljBal = if (idx >= 12) 1600.0 else (1100.0 + idx * 40.0)
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedLivretJeune.id,
                    accountName = savedLivretJeune.name,
                    balance = round2(ljBal),
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(AccountTranche(label = "Disponible immédiatement", amount = round2(ljBal), availabilityDate = null))
                    )
                )
            )

            val lepBal = 850.0 + idx * 17.0 + (if (idx >= 4) 25.0 else 0.0) + (if (idx >= 16) 35.0 else 0.0)
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedLEP.id,
                    accountName = savedLEP.name,
                    balance = round2(lepBal),
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(AccountTranche(label = "Disponible immédiatement", amount = round2(lepBal), availabilityDate = null))
                    )
                )
            )

            val isValidated = true
            val txList = generateMonthTransactions(pid, mKey, idx, year, month, catMap, isValidated)
            dao.insertTransactions(txList)

            val monthIncome = txList.filter { !it.isDebit }.sumOf { it.amount }
            val monthExpense = txList.filter { it.isDebit }.sumOf { it.amount }
            val startBal = runningCheckingBalance
            val endBal = startBal + monthIncome - monthExpense

            val cb = CheckingBalance(
                profileId = pid,
                monthKey = mKey,
                startBalance = round2(startBal),
                endBalance = round2(endBal),
                balanceDate = "$mKey-28",
                isValidatedMonth = isValidated
            )
            dao.upsertCheckingBalance(cb)
            runningCheckingBalance = endBal
        }

        return createdProfile
    }

    private fun generateMonthTransactions(
        pid: Int,
        mKey: String,
        monthIndex: Int,
        year: Int,
        month: Int,
        catMap: Map<String, Int>,
        isValidated: Boolean
    ): List<BankTransaction> {
        val txs = mutableListOf<BankTransaction>()

        fun addTx(day: String, label: String, amount: Double, isDebit: Boolean, catName: String?, validated: Boolean = isValidated) {
            val cid = catName?.let { catMap[it] }
            txs.add(
                BankTransaction(
                    profileId = pid,
                    date = "$mKey-$day",
                    label = label,
                    amount = round2(amount),
                    isDebit = isDebit,
                    categoryId = cid,
                    isValidated = validated,
                    importedAtMonth = mKey
                )
            )
        }

        // 1. Incomes
        // Help from parents
        addTx("01", "VIREMENT PAPA & MAMAN AIDE", 250.00, false, "Aide Familiale")

        // CROUS bursary (months Sept-June), summer job in July/August
        val isSummer = (month == 7 || month == 8)
        if (!isSummer) {
            addTx("05", "BOURSE CROUS ECHELON 4", 520.00, false, "Bourse & Aides")
            addTx("07", "CAF APL ALLOCATION LOGEMENT", 115.00, false, "Bourse & Aides")
            // Babysitting or tutoring
            addTx("16", "COURS PARTICULIERS MATHS", 120.00 + (monthIndex % 4) * 20.0, false, "Job Étudiant & Cours")
        } else {
            addTx("03", "JOB ETE MONOPRIX CAISSIER", 1380.00, false, "Job Étudiant & Cours")
        }

        // 2. Fixed Expenses
        addTx("05", "PRLV CROUS RESIDENCE ETUDIANTE", 380.00, true, "Loyer Résidence CROUS")
        addTx("07", "SOSH FORFAIT MOBILE CB*3124", 9.99, true, "Abonnements & Forfaits")
        addTx("08", "SPOTIFY ETUDIANT CB*3124", 5.99, true, "Abonnements & Forfaits")
        addTx("09", "CHATGPT PLUS CB*3124", 22.00, true, "Abonnements & Forfaits")
        addTx("10", "FORFAIT IMAGINE R ILE DE FRANCE", 42.00, true, "Transports & Mobilité")

        // Monthly Savings
        if (!isSummer) {
            addTx("06", "VIR EPARGNE VERS LIVRET JEUNE", 50.00, true, "Épargne & Projets")
        } else {
            addTx("06", "VIR EPARGNE VERS LIVRET JEUNE", 150.00, true, "Épargne & Projets")
            addTx("07", "VIR VERS LEP EPARGNE", 100.00, true, "Épargne & Projets")
        }

        // 3. Groceries & CROUS canteen
        addTx("02", "BOULANGERIE DU CAMPUS CB*3124", 5.40 + (monthIndex % 3) * 1.5, true, "Alimentation & CROUS")
        addTx("06", "RESTO U CROUS REPAS CB*3124", 16.50, true, "Alimentation & CROUS") // 5 meals
        addTx("11", "LIDL CAMPUS SUD CB*3124", 42.50 + (monthIndex % 5) * 4.2, true, "Alimentation & CROUS")
        addTx("17", "RESTO U CROUS REPAS CB*3124", 16.50, true, "Alimentation & CROUS")
        addTx("20", "ALDI SUPERMARCHE CB*3124", 36.80 + (monthIndex % 4) * 3.5, true, "Alimentation & CROUS")
        addTx("25", "TOOGOODTOGO PANIER CB*3124", 7.98, true, "Alimentation & CROUS")
        addTx("27", "CARREFOUR EXPRESS CB*3124", 18.40 + (monthIndex % 3) * 2.1, true, "Alimentation & CROUS")

        // 4. Student life & outings
        addTx("08", "MCDONALDS CAMPUS CB*3124", 12.80 + (monthIndex % 3) * 2.5, true, "Sorties, Bars & Fast-Food")
        addTx("13", "KEBAB ISTANBUL GRILL CB*3124", 9.50, true, "Sorties, Bars & Fast-Food")
        addTx("19", "BAR ETUDIANT LE REFLET CB*3124", 24.50 + (monthIndex % 4) * 4.0, true, "Sorties, Bars & Fast-Food")
        addTx("23", "SOIRÉE BDE ENTREE CB*3124", 15.00, true, "Sorties, Bars & Fast-Food")
        if (monthIndex % 2 == 0) {
            addTx("28", "DOMINOS PIZZA DUO CB*3124", 16.90, true, "Sorties, Bars & Fast-Food")
        }

        // 5. School, transport, books
        if (month in listOf(9, 10)) {
            addTx("15", "GIBERT JOSEPH MANUELS CB*3124", 58.00, true, "Scolarité, Livres & Loisirs")
        } else if (monthIndex % 3 == 0) {
            addTx("14", "CINEMA UGC ETUDIANT CB*3124", 8.90, true, "Scolarité, Livres & Loisirs")
        } else {
            addTx("21", "FNAC LIVRES & FOURNITURES CB*3124", 24.00, true, "Scolarité, Livres & Loisirs")
        }

        if (month in listOf(12, 4, 7)) {
            addTx("18", "SNCF MAX JEUNE TRAIN TGV CB*3124", 39.00 + (monthIndex % 3) * 8.0, true, "Transports & Mobilité")
        }

        // 6. Validated transactions for July 2026
        if (month == 7 && year == 2026) {
            addTx("12", "LYDIA REMBOURSEMENT PIZZA COLOC", 14.50, false, "Aide Familiale", validated = true)
            addTx("18", "ACHAT OCCASION LIVRE GIBERT CB*3124", 18.00, true, "Scolarité, Livres & Loisirs", validated = true)
            addTx("22", "RETRAIT DAB LA BANQUE POSTALE", 20.00, true, "Sorties, Bars & Fast-Food", validated = true)
            addTx("26", "KEBAB DE FIN DE SOIRÉE CB*3124", 9.50, true, "Sorties, Bars & Fast-Food", validated = true)
        }

        return txs
    }
}
