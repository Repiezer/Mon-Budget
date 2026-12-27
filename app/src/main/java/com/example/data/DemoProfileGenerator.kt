package com.example.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object DemoProfileGenerator {

    private fun Double.round2(): Double = (this * 100.0).roundToInt() / 100.0

    suspend fun createDemoProfile(context: Context, dao: BudgetDao): UserProfile {
        // 1. Create UserProfile
        val profile = UserProfile(
            name = "Picsou Deluxe 💰",
            photoUri = null,
            safetyMargin = 0.10,
            isSetupComplete = true
        )
        val pidLong = dao.upsertProfile(profile)
        val pid = pidLong.toInt()
        val createdProfile = profile.copy(id = pid)

        // 2. Bank Cards
        CardManager.setCardName(context, pid, "7412", "Visa Premier (7412)")
        CardManager.setCardName(context, pid, "8830", "Mastercard Gold (8830)")

        // 3. Create Categories
        val categories = listOf(
            Category(profileId = pid, name = "Salaire & Revenus", estimatedBudget = 2800.0, categoryType = "CREDIT", isDebitBudget = false),
            Category(profileId = pid, name = "Primes & Ventes", estimatedBudget = 500.0, categoryType = "CREDIT", isDebitBudget = false),
            Category(profileId = pid, name = "Loyer & Logement", estimatedBudget = 950.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Courses & Alimentation", estimatedBudget = 450.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Transport & Véhicule", estimatedBudget = 160.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Énergie & Abonnements", estimatedBudget = 130.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Restaurants & Sorties", estimatedBudget = 250.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Shopping & Loisirs", estimatedBudget = 200.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Santé & Assurances", estimatedBudget = 90.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Épargne & Placements", estimatedBudget = 400.0, categoryType = "SAVINGS", isDebitBudget = true)
        )

        val catMap = mutableMapOf<String, Int>()
        for (cat in categories) {
            val cid = dao.insertCategory(cat).toInt()
            catMap[cat.name] = cid
        }

        // 4. Create Empirical Rules
        val rulesToCreate = listOf(
            "CARREFOUR" to "Courses & Alimentation",
            "LECLERC" to "Courses & Alimentation",
            "MONOPRIX" to "Courses & Alimentation",
            "AUCHAN" to "Courses & Alimentation",
            "LIDL" to "Courses & Alimentation",
            "BIOCOOP" to "Courses & Alimentation",
            "GRAND FRAIS" to "Courses & Alimentation",
            "BOULANGERIE" to "Courses & Alimentation",
            "TOTALENERGIES" to "Transport & Véhicule",
            "ESSO" to "Transport & Véhicule",
            "SNCF" to "Transport & Véhicule",
            "PEAGE" to "Transport & Véhicule",
            "PARKING" to "Transport & Véhicule",
            "EDF" to "Énergie & Abonnements",
            "FREE MOBILE" to "Énergie & Abonnements",
            "ORANGE" to "Énergie & Abonnements",
            "NETFLIX" to "Énergie & Abonnements",
            "SPOTIFY" to "Énergie & Abonnements",
            "UBER EATS" to "Restaurants & Sorties",
            "DELIVEROO" to "Restaurants & Sorties",
            "RESTAURANT" to "Restaurants & Sorties",
            "TRATTORIA" to "Restaurants & Sorties",
            "BRASSERIE" to "Restaurants & Sorties",
            "SUSHI" to "Restaurants & Sorties",
            "BAR LE BALTO" to "Restaurants & Sorties",
            "SALAIRE" to "Salaire & Revenus",
            "ZARA" to "Shopping & Loisirs",
            "DECATHLON" to "Shopping & Loisirs",
            "AMAZON" to "Shopping & Loisirs",
            "FNAC" to "Shopping & Loisirs",
            "LEROY MERLIN" to "Shopping & Loisirs",
            "CINEMA" to "Shopping & Loisirs",
            "NATURE ET DECOUVERTES" to "Shopping & Loisirs",
            "PHARMACIE" to "Santé & Assurances",
            "PACIFICA" to "Santé & Assurances",
            "MEDECIN" to "Santé & Assurances",
            "MUTUELLE" to "Santé & Assurances",
            "CPAM" to "Santé & Assurances",
            "VINTED" to "Primes & Ventes",
            "INTERESSEMENT" to "Primes & Ventes",
            "PRIME" to "Primes & Ventes",
            "LOYER" to "Loyer & Logement",
            "VIR SEPA EPARGNE" to "Épargne & Placements",
            "VIREMENT EPARGNE" to "Épargne & Placements",
            "VIR LIVRET" to "Épargne & Placements",
            "VIR PEE" to "Épargne & Placements"
        )

        for ((kw, catName) in rulesToCreate) {
            val catId = catMap[catName] ?: continue
            dao.upsertRule(EmpiricalRule(profileId = pid, keyword = kw, categoryId = catId))
        }

        // 5. Create Savings Accounts (NO checking account; blockages reflect inherent product terms, not life projects)
        val tranchesLivretA = listOf(
            AccountTranche(label = "Disponible immédiatement", amount = 7500.0, availabilityDate = null)
        )
        val accLivretA = Account(
            profileId = pid,
            name = "Livret A",
            balance = 7500.0
        ).withTranches(tranchesLivretA)
        dao.upsertAccount(accLivretA)

        val tranchesLDDS = listOf(
            AccountTranche(label = "Disponible immédiatement", amount = 3000.0, availabilityDate = null)
        )
        val accLDDS = Account(
            profileId = pid,
            name = "LDDS",
            balance = 3000.0
        ).withTranches(tranchesLDDS)
        dao.upsertAccount(accLDDS)

        val tranchesPEE = listOf(
            AccountTranche(label = "Avoirs débloqués (+5 ans)", amount = 2000.0, availabilityDate = null),
            AccountTranche(label = "Versement 2022 (Blocage légal 5 ans)", amount = 3000.0, availabilityDate = "2027-05"),
            AccountTranche(label = "Versement 2023 (Blocage légal 5 ans)", amount = 3000.0, availabilityDate = "2028-05")
        )
        val accPEE = Account(
            profileId = pid,
            name = "Plan d'Épargne Entreprise (PEE)",
            balance = 8000.0
        ).withTranches(tranchesPEE)
        dao.upsertAccount(accPEE)

        val tranchesCAT = listOf(
            AccountTranche(label = "Échéance contractuelle à terme", amount = 5000.0, availabilityDate = "2027-11")
        )
        val accCAT = Account(
            profileId = pid,
            name = "Compte à Terme 3 ans",
            balance = 5000.0
        ).withTranches(tranchesCAT)
        dao.upsertAccount(accCAT)

        // Retrieve saved accounts to obtain auto-generated IDs
        val savedAccounts = dao.getAllAccountsList().filter { it.profileId == pid }
        val savedLivretA = savedAccounts.firstOrNull { it.name == "Livret A" } ?: accLivretA
        val savedLDDS = savedAccounts.firstOrNull { it.name == "LDDS" } ?: accLDDS
        val savedPEE = savedAccounts.firstOrNull { it.name == "Plan d'Épargne Entreprise (PEE)" } ?: accPEE
        val savedCAT = savedAccounts.firstOrNull { it.name == "Compte à Terme 3 ans" } ?: accCAT

        // 6. Create Project Goals (Life projects belong here, not on savings accounts)
        val goals = listOf(
            ProjectGoal(
                profileId = pid,
                name = "Épargne de précaution",
                targetAmount = 6000.0,
                currentAmount = 4500.0,
                emoji = "🛡️",
                targetDate = "2026-12"
            ),
            ProjectGoal(
                profileId = pid,
                name = "Voyage au Japon",
                targetAmount = 3500.0,
                currentAmount = 1500.0,
                emoji = "⛩️",
                targetDate = "2027-04"
            ),
            ProjectGoal(
                profileId = pid,
                name = "Achat Vélo Électrique",
                targetAmount = 1800.0,
                currentAmount = 1000.0,
                emoji = "🚲",
                targetDate = "2026-10"
            ),
            ProjectGoal(
                profileId = pid,
                name = "Apport Résidence Principale",
                targetAmount = 25000.0,
                currentAmount = 12000.0,
                emoji = "🏡",
                targetDate = "2028-06"
            )
        )
        for (g in goals) {
            dao.upsertProjectGoal(g)
        }

        // 7. Generate 2-Year History (2024-08 to 2026-07)
        val monthsList = generateMonthsRange("2024-08", "2026-07")
        var runningCheckingBalance = 1850.0

        for ((idx, mKey) in monthsList.withIndex()) {
            val year = mKey.substring(0, 4).toInt()
            val month = mKey.substring(5, 7).toInt()

            // 7.1 Insert Savings Account History for this month
            // Livret A: steady growth + regular savings + year-end interest
            val livretABal = if (idx == monthsList.lastIndex) 7500.0 else {
                5340.0 + idx * 80.0 + (if (idx >= 4) 150.0 else 0.0) + (if (idx >= 16) 190.0 else 0.0)
            }
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedLivretA.id,
                    accountName = savedLivretA.name,
                    balance = livretABal.round2(),
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(AccountTranche(label = "Disponible immédiatement", amount = livretABal.round2(), availabilityDate = null))
                    )
                )
            )

            // LDDS: steady growth from 1850€ to 3000€
            val lddsBal = if (idx == monthsList.lastIndex) 3000.0 else {
                1850.0 + idx * 42.0 + (if (idx >= 4) 40.0 else 0.0) + (if (idx >= 16) 60.0 else 0.0)
            }
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedLDDS.id,
                    accountName = savedLDDS.name,
                    balance = lddsBal.round2(),
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(AccountTranche(label = "Disponible immédiatement", amount = lddsBal.round2(), availabilityDate = null))
                    )
                )
            )

            // PEE: 5000€ initially (2000€ débloqué + 3000€ bloqué 2027-05), then +3000€ (bloqué 2028-05) in May 2025
            val hasSecondPeeTranche = idx >= 9 // May 2025 onwards
            val peeBal = if (hasSecondPeeTranche) 8000.0 else 5000.0
            val peeHistoryTranches = if (hasSecondPeeTranche) {
                listOf(
                    AccountTranche(label = "Avoirs débloqués (+5 ans)", amount = 2000.0, availabilityDate = null),
                    AccountTranche(label = "Versement 2022 (Blocage légal 5 ans)", amount = 3000.0, availabilityDate = "2027-05"),
                    AccountTranche(label = "Versement 2023 (Blocage légal 5 ans)", amount = 3000.0, availabilityDate = "2028-05")
                )
            } else {
                listOf(
                    AccountTranche(label = "Avoirs débloqués (+5 ans)", amount = 2000.0, availabilityDate = null),
                    AccountTranche(label = "Versement 2022 (Blocage légal 5 ans)", amount = 3000.0, availabilityDate = "2027-05")
                )
            }
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedPEE.id,
                    accountName = savedPEE.name,
                    balance = peeBal,
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(peeHistoryTranches)
                )
            )

            // Compte à Terme 3 ans: opened in Nov 2024 (idx >= 3)
            if (idx >= 3) {
                dao.insertAccountHistory(
                    AccountHistory(
                        profileId = pid,
                        accountId = savedCAT.id,
                        accountName = savedCAT.name,
                        balance = 5000.0,
                        date = "$mKey-28",
                        availabilityDate = "2027-11",
                        tranchesJson = TrancheJsonParser.encode(
                            listOf(AccountTranche(label = "Échéance contractuelle à terme", amount = 5000.0, availabilityDate = "2027-11"))
                        )
                    )
                )
            }

            // 7.2 Generate realistic, varied monthly bank transactions
            val isValidated = true
            val txList = generateMonthTransactions(pid, mKey, idx, year, month, catMap, isValidated)
            dao.insertTransactions(txList)

            // 7.3 Compute checking balance mathematically from real transactions
            val monthIncome = txList.filter { !it.isDebit }.sumOf { it.amount }
            val monthExpense = txList.filter { it.isDebit }.sumOf { it.amount }
            val startBal = runningCheckingBalance
            val endBal = startBal + monthIncome - monthExpense

            val cb = CheckingBalance(
                profileId = pid,
                monthKey = mKey,
                startBalance = startBal.round2(),
                endBalance = endBal.round2(),
                balanceDate = "$mKey-28",
                isValidatedMonth = isValidated
            )
            dao.upsertCheckingBalance(cb)
            runningCheckingBalance = endBal
        }

        return createdProfile
    }

    suspend fun createStudentDemoProfile(context: Context, dao: BudgetDao): UserProfile =
        DemoStudentProfileGenerator.create(context, dao)

    suspend fun createCoupleDemoProfile(context: Context, dao: BudgetDao): UserProfile =
        DemoCoupleProfileGenerator.create(context, dao)

    suspend fun createExecutiveDemoProfile(context: Context, dao: BudgetDao): UserProfile =
        DemoExecutiveProfileGenerator.create(context, dao)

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
                    amount = amount.round2(),
                    isDebit = isDebit,
                    categoryId = cid,
                    isValidated = validated,
                    importedAtMonth = mKey
                )
            )
        }

        // --- 1. Fixed Monthly Incomes & Expenses ---
        // Salary
        addTx("01", "SALAIRE ACME CORP", 2800.00, false, "Salaire & Revenus")
        // Rent
        addTx("02", "PRLV SEPA LOYER 3716 4 CB*7412", 950.00, true, "Loyer & Logement")
        // Mobile plan
        addTx("04", "FREE MOBILE FORFAIT CB*7412", 19.99, true, "Énergie & Abonnements")
        // Fiber internet
        addTx("05", "ORANGE FIBRE INTERNET CB*7412", 29.99, true, "Énergie & Abonnements")
        // Streaming
        addTx("06", "NETFLIX.COM CB*7412", 17.99, true, "Énergie & Abonnements")
        addTx("07", "SPOTIFY FRANCE CB*7412", 10.99, true, "Énergie & Abonnements")
        // Home insurance
        addTx("10", "PRLV ASSURANCE HABITATION PACIFICA", 34.50, true, "Santé & Assurances")
        // Monthly Savings transfers
        addTx("05", "VIR SEPA EPARGNE VERS LIVRET A", 250.00, true, "Épargne & Placements")
        addTx("06", "VIR SEPA EPARGNE VERS LDDS", 150.00, true, "Épargne & Placements")

        // --- 2. Semi-fixed: Season-dependent Electricity (EDF) ---
        val edfAmount = when (month) {
            12, 1, 2 -> 116.40 + (monthIndex % 3) * 4.20 // Winter heating
            3, 4, 10, 11 -> 88.50 + (monthIndex % 4) * 3.10 // Spring / Autumn
            else -> 66.20 + (monthIndex % 3) * 2.50 // Summer
        }
        addTx("05", "PRLV EDF ELECTRICITE", edfAmount, true, "Énergie & Abonnements")

        // --- 3. Occasional Seasonal Incomes ---
        if (month == 12) {
            addTx("20", "PRIME ANNUELLE ACME CORP", 850.00, false, "Primes & Ventes")
        }
        if (month == 5) {
            addTx("15", "INTERESSEMENT PARTICIPATION ACME", 650.00, false, "Primes & Ventes")
        }
        if (monthIndex % 4 == 1) {
            addTx("18", "VENTE VINTED CB", 35.0 + (monthIndex % 5) * 6.0, false, "Primes & Ventes")
        }
        if (monthIndex % 4 == 2) {
            addTx("23", "REMBOURSEMENT CPAM VIREMENT", 32.50 + (monthIndex % 3) * 8.0, false, "Santé & Assurances")
        }

        // --- 4. Variable: Supermarkets & Food (Rotating stores, baskets, dates) ---
        val supermarkets = listOf(
            "CARREFOUR MARKETS CB*7412",
            "LECLERC DRIVE OUEST CB*7412",
            "AUCHAN HYPERMARCHE CB*8830",
            "MONOPRIX GARE CB*7412",
            "LIDL COMMERCE CB*8830",
            "BIOCOOP NATION CB*7412",
            "GRAND FRAIS CB*8830"
        )
        // Week 1
        addTx("03", "BOULANGERIE ARTISANALE CB*7412", 14.80 + (monthIndex % 5) * 2.10, true, "Courses & Alimentation")
        val s1 = supermarkets[monthIndex % supermarkets.size]
        addTx("08", s1, 86.0 + (monthIndex % 6) * 10.50, true, "Courses & Alimentation")

        // Week 2
        val s2 = supermarkets[(monthIndex + 2) % supermarkets.size]
        addTx("14", s2, 118.0 + (monthIndex % 5) * 12.40, true, "Courses & Alimentation")

        // Week 3
        if (monthIndex % 2 == 0) {
            addTx("17", "MONOPRIX CITY CB*7412", 34.50 + (monthIndex % 4) * 3.80, true, "Courses & Alimentation")
        }
        val s3 = supermarkets[(monthIndex + 4) % supermarkets.size]
        addTx("21", s3, 52.0 + (monthIndex % 7) * 7.60, true, "Courses & Alimentation")

        // Week 4
        val s4 = supermarkets[(monthIndex + 1) % supermarkets.size]
        addTx("26", s4, 94.0 + (monthIndex % 5) * 11.20, true, "Courses & Alimentation")

        // --- 5. Variable: Transport & Fuel ---
        addTx("09", "TOTALENERGIES STATION CB*8830", 58.0 + (monthIndex % 5) * 4.20, true, "Transport & Véhicule")
        if (monthIndex % 3 != 0) {
            addTx("22", "ESSO EXPRESS CB*8830", 47.0 + (monthIndex % 4) * 5.10, true, "Transport & Véhicule")
        }
        // Seasonal travel
        if (month in listOf(7, 8)) {
            addTx("12", "SNCF CONNECT VOYAGE VACANCES CB*7412", 98.00 + (monthIndex % 3) * 14.0, true, "Transport & Véhicule")
            addTx("16", "PEAGE AUTOROUTE APRR CB*8830", 28.60, true, "Transport & Véhicule")
        } else if (month in listOf(2, 12)) {
            addTx("18", "SNCF CONNECT BILLET TGV CB*7412", 76.00 + (monthIndex % 2) * 10.0, true, "Transport & Véhicule")
        } else if (month in listOf(4, 5)) {
            addTx("19", "PEAGE SANEF CB*8830", 18.40, true, "Transport & Véhicule")
        } else {
            addTx("15", "PARKING INDIGO CB*8830", 14.50 + (monthIndex % 3) * 2.50, true, "Transport & Véhicule")
        }

        // --- 6. Variable: Restaurants, Cafés & Food delivery ---
        val restaurants = listOf(
            "RESTAURANT LE BISTROT CB*8830",
            "LA TRATTORIA DA LUIGI CB*8830",
            "BRASSERIE CENTRALE CB*8830",
            "SUSHI SHOP CB*7412",
            "LE PETIT ZINC CB*8830"
        )
        val r1 = restaurants[monthIndex % restaurants.size]
        addTx("13", r1, 48.0 + (monthIndex % 6) * 7.20, true, "Restaurants & Sorties")
        addTx("17", "UBER EATS PARIS CB*7412", 24.50 + (monthIndex % 4) * 3.20, true, "Restaurants & Sorties")

        if (monthIndex % 4 != 0) {
            val r2 = restaurants[(monthIndex + 2) % restaurants.size]
            addTx("24", r2, 54.0 + (monthIndex % 5) * 6.50, true, "Restaurants & Sorties")
        }
        if (monthIndex % 2 == 1) {
            addTx("27", "BAR LE BALTO CB*8830", 18.50 + (monthIndex % 4) * 2.80, true, "Restaurants & Sorties")
        }
        if (month in listOf(6, 7, 8, 12)) {
            addTx("29", "RESTAURANT BRASSERIE CB*8830", 64.00 + (monthIndex % 3) * 7.0, true, "Restaurants & Sorties")
        }

        // --- 7. Variable: Shopping & Leisure ---
        if (month == 12) {
            // Holiday gifts
            addTx("11", "FNAC COMMERCE CB*7412", 78.50, true, "Shopping & Loisirs")
            addTx("18", "AMAZON EU CADEAUX CB*7412", 64.90, true, "Shopping & Loisirs")
            addTx("22", "NATURE ET DECOUVERTES CB*7412", 42.00, true, "Shopping & Loisirs")
        } else if (month in listOf(1, 7)) {
            // Sales / Soldes
            addTx("16", "ZARA BOUTIQUE CB*8830", 89.90, true, "Shopping & Loisirs")
            addTx("23", "DECATHLON SPORT CB*8830", 65.00, true, "Shopping & Loisirs")
        } else if (month in listOf(3, 4, 5)) {
            // Spring outdoor / DIY
            addTx("16", "LEROY MERLIN BRICOLAGE CB*8830", 52.40, true, "Shopping & Loisirs")
            addTx("23", "DECATHLON OUTDOOR CB*8830", 38.00, true, "Shopping & Loisirs")
        } else {
            addTx("15", "AMAZON EU CB*7412", 28.50 + (monthIndex % 4) * 5.50, true, "Shopping & Loisirs")
            addTx("22", "CINEMA UGC CB*7412", 23.80, true, "Shopping & Loisirs")
        }

        // --- 8. Variable: Health & Medical ---
        if (monthIndex % 2 == 0) {
            addTx("16", "PHARMACIE CENTRALE CB*7412", 16.40 + (monthIndex % 4) * 3.10, true, "Santé & Assurances")
        }
        if (monthIndex % 3 == 0) {
            addTx("21", "CONSULTATION DR MARTIN MEDECIN", 26.50, true, "Santé & Assurances")
        }

        // --- 9. Validated transactions for July 2026 ---
        if (month == 7 && year == 2026) {
            addTx("10", "RETRAIT DAB DISTRIBUTEUR BNPPARIBAS", 60.00, true, "Vie Quotidienne & Loisirs", validated = true)
            addTx("14", "VIREMENT COUSIN CADEAU", 40.00, false, "Revenus Complémentaires & Divers", validated = true)
            addTx("20", "SALON COIFFURE STYLE PARIS CB*7412", 38.00, true, "Vie Quotidienne & Loisirs", validated = true)
            addTx("25", "DROUOT ENCHERES LIVRES CB*8830", 25.00, true, "Culture & Livres", validated = true)
        }

        return txs
    }

    fun generateMockTransactions(
        profileId: Int,
        targetMonth: String,
        rules: List<EmpiricalRule>
    ): List<BankTransaction> {
        val monthStr = if (targetMonth.isNotBlank()) targetMonth else "2026-08"
        val year = monthStr.split("-").firstOrNull()?.toIntOrNull() ?: 2026
        val month = monthStr.split("-").getOrNull(1)?.toIntOrNull() ?: 8
        val seed = (year * 12 + month)

        val txs = mutableListOf<BankTransaction>()

        // Categorizable transactions that will match standard rules
        val categorized = listOf(
            Triple("01", "SALAIRE ACME CORP", 2800.0 to false),
            Triple("02", "PRLV SEPA LOYER RESIDENCE", 950.0 to true),
            Triple("03", "PRLV EDF ELECTRICITE", (75.0 + (seed % 5) * 8.0) to true),
            Triple("04", "NETFLIX.COM CB*7412", 17.99 to true),
            Triple("04", "SPOTIFY FRANCE CB*7412", 10.99 to true),
            Triple("05", "VIR SEPA EPARGNE VERS LIVRET A", 250.0 to true),
            Triple("05", "CARREFOUR MARKETS CITY CB*7412", (105.0 + (seed % 6) * 7.5) to true),
            Triple("06", "TOTALENERGIES STATION CB*8830", (58.0 + (seed % 4) * 5.0) to true),
            Triple("07", "LECLERC DRIVE OUEST CB*7412", (92.0 + (seed % 5) * 8.0) to true),
            Triple("08", "UBER EATS PARIS CB*7412", 24.50 to true),
            Triple("09", "MONOPRIX GARE LYON CB*7412", 34.20 to true),
            Triple("10", "CARREFOUR EXPRESS CB*7412", 22.80 to true),
            Triple("11", "RESTAURANT LE BISTROT CB*8830", (52.0 + (seed % 4) * 6.0) to true),
            Triple("12", "DECATHLON SPORT CB*8830", (62.0 + (seed % 3) * 10.0) to true),
            Triple("13", "ZARA MODE SHOP CB*8830", (75.0 + (seed % 4) * 7.0) to true),
            Triple("14", "PHARMACIE DE LA MAIRIE CB*7412", 28.40 to true),
            Triple("15", "AUCHAN HYPERMARCHE CB*8830", (135.0 + (seed % 5) * 9.0) to true),
            Triple("16", "ESSO EXPRESS STATION CB*8830", 54.00 to true),
            Triple("17", "LECLERC SUPERMARCHE CB*7412", 88.70 to true),
            Triple("18", "DELIVEROO BURGER CB*7412", 29.50 to true),
            Triple("19", "RESTAURANT LA TRATTORIA CB*8830", 62.50 to true),
            Triple("20", "MONOPRIX NATION CB*7412", 41.10 to true),
            Triple("21", "CARREFOUR MARKETS NORD CB*7412", 84.30 to true),
            Triple("22", "PHARMACIE CENTRALE CB*7412", 16.50 to true),
            Triple("22", "DECATHLON OUTDOOR CB*8830", 42.00 to true),
            Triple("23", "LIDL COMMERCE CB*8830", 38.40 to true),
            Triple("24", "UBER EATS SUSHI CB*7412", 27.80 to true),
            Triple("24", "TOTALENERGIES RELAIS CB*8830", 48.00 to true),
            Triple("25", "ZARA HOME CB*8830", 55.00 to true),
            Triple("25", "RESTAURANT BRASSERIE CB*8830", 49.00 to true),
            Triple("26", "CARREFOUR EXPRESS SUD CB*7412", 18.90 to true),
            Triple("26", "BIOCOOP NATION CB*7412", 34.60 to true),
            Triple("27", "LECLERC DRIVE NORD CB*7412", 98.20 to true),
            Triple("27", "PHARMACIE DU PARC CB*7412", 22.00 to true),
            Triple("28", "UBER EATS THAI CB*7412", 31.50 to true),
            Triple("28", "CARREFOUR MARKETS CENTRE CB*7412", 71.20 to true),
            Triple("29", "RESTAURANT LE COMPTOIR CB*8830", 52.00 to true),
            Triple("29", "TOTALENERGIES CITY CB*8830", 38.00 to true),
            Triple("30", "MONOPRIX VAUGIRARD CB*7412", 39.80 to true),
            Triple("30", "AMAZON EU LIVRAISON CB*7412", 35.00 to true),
            Triple("30", "ZARA BOUTIQUE CB*8830", 64.00 to true),
            Triple("30", "CARREFOUR EXPRESS EST CB*7412", 14.30 to true),
            Triple("31", "PHARMACIE ST GERMAIN CB*7412", 19.80 to true),
            Triple("31", "GRAND FRAIS MARCHE CB*8830", 46.50 to true),
            Triple("31", "DELIVEROO PIZZA CB*7412", 26.00 to true),
            Triple("31", "RESTAURANT BISTROT CB*8830", 48.50 to true)
        )

        for ((day, label, amtAndDebit) in categorized) {
            val (amount, isDebit) = amtAndDebit
            txs.add(
                BankTransaction(
                    profileId = profileId,
                    date = "$monthStr-$day",
                    label = label,
                    amount = amount.round2(),
                    isDebit = isDebit,
                    categoryId = null,
                    importedAtMonth = monthStr
                )
            )
        }

        // Non-categorized transactions (no rule match)
        val uncategorized = listOf(
            Triple("10", "RETRAIT DAB BANQUE POPULAIRE", 50.0 to true),
            Triple("14", "VIREMENT FANNY CADEAU ANNIV", 30.0 to false),
            Triple("19", "COTISATION ASSURANCE SPECIALE", 42.50 to true),
            Triple("23", "CABINET MEDICAL DR DUPONT", 25.00 to true),
            Triple("28", "COIFFEUR DOWNTOWN SALON CB*7412", 38.00 to true)
        )

        for ((day, label, amtAndDebit) in uncategorized) {
            val (amount, isDebit) = amtAndDebit
            txs.add(
                BankTransaction(
                    profileId = profileId,
                    date = "$monthStr-$day",
                    label = label,
                    amount = amount.round2(),
                    isDebit = isDebit,
                    categoryId = null,
                    importedAtMonth = monthStr
                )
            )
        }

        return txs
    }

    private fun generateMonthsRange(startMonth: String, endMonth: String): List<String> {
        val result = mutableListOf<String>()
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        cal.time = sdf.parse(startMonth) ?: Date()
        val endTime = sdf.parse(endMonth)?.time ?: Date().time

        while (cal.timeInMillis <= endTime) {
            result.add(sdf.format(cal.time))
            cal.add(Calendar.MONTH, 1)
        }
        return result
    }
}
