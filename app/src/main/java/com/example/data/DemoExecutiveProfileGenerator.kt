package com.example.data

import android.content.Context
import com.example.data.DemoProfileUtils.round2

object DemoExecutiveProfileGenerator {

    suspend fun create(context: Context, dao: BudgetDao): UserProfile {
        // 1. Create UserProfile
        val profile = UserProfile(
            name = "Alexandre - Cadre Sup 💼",
            photoUri = null,
            safetyMargin = 0.15,
            isSetupComplete = true
        )
        val pid = dao.upsertProfile(profile).toInt()
        val createdProfile = profile.copy(id = pid)

        // 2. Bank Cards (Premium cards: Visa Infinite, Amex Platinum)
        CardManager.setCardName(context, pid, "9901", "Visa Infinite (9901)")
        CardManager.setCardName(context, pid, "1045", "American Express Platinum (1045)")

        // 3. Create Categories
        val categories = listOf(
            Category(profileId = pid, name = "Salaire Direction & Honoraires", estimatedBudget = 6800.0, categoryType = "CREDIT", isDebitBudget = false),
            Category(profileId = pid, name = "Revenus Locatifs & SCPI", estimatedBudget = 1000.0, categoryType = "CREDIT", isDebitBudget = false),
            Category(profileId = pid, name = "Bonus & Dividendes", estimatedBudget = 1200.0, categoryType = "CREDIT", isDebitBudget = false),
            Category(profileId = pid, name = "Prêt Résidence Principale", estimatedBudget = 2400.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Impôts sur le Revenu", estimatedBudget = 1150.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Alimentation Fine & Marché Bio", estimatedBudget = 850.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Gastronomie, Restos & Vins", estimatedBudget = 650.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Véhicule Premium & Télépéage", estimatedBudget = 550.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Voyages, Hôtels Luxe & Séjours", estimatedBudget = 750.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Écoles Privées & Activités Enfants", estimatedBudget = 620.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Golf, Tennis & Clubs Privés", estimatedBudget = 350.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Assurance & Prévoyance Haut de Gamme", estimatedBudget = 280.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Dons & Mécénat", estimatedBudget = 100.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Épargne & Investissements", estimatedBudget = 1000.0, categoryType = "SAVINGS", isDebitBudget = true)
        )

        val catMap = mutableMapOf<String, Int>()
        for (cat in categories) {
            val cid = dao.insertCategory(cat).toInt()
            catMap[cat.name] = cid
        }

        // 4. Empirical Rules
        val rulesToCreate = listOf(
            "SALAIRE NEXUS" to "Salaire Direction & Honoraires",
            "DIRECTION" to "Salaire Direction & Honoraires",
            "LOCATAIRE LMNP" to "Revenus Locatifs & SCPI",
            "CORUM" to "Revenus Locatifs & SCPI",
            "PRIMOPIERRE" to "Revenus Locatifs & SCPI",
            "BONUS ANNUEL" to "Bonus & Dividendes",
            "DIVIDENDES" to "Bonus & Dividendes",
            "CREDIT IMMOBILIER" to "Prêt Résidence Principale",
            "DGFIP" to "Impôts sur le Revenu",
            "DIRECTION GENERALE DES FINANCES" to "Impôts sur le Revenu",
            "MONOPRIX GOURMET" to "Alimentation Fine & Marché Bio",
            "LA GRANDE EPICERIE" to "Alimentation Fine & Marché Bio",
            "BOUCHERIE" to "Alimentation Fine & Marché Bio",
            "POISSONNERIE" to "Alimentation Fine & Marché Bio",
            "BIOCOOP" to "Alimentation Fine & Marché Bio",
            "RESTAURANT ETOILE" to "Gastronomie, Restos & Vins",
            "LE GABRIEL" to "Gastronomie, Restos & Vins",
            "BRASSERIE DES ARTS" to "Gastronomie, Restos & Vins",
            "CAVE NICOLAS" to "Gastronomie, Restos & Vins",
            "BMW FINANCIAL" to "Véhicule Premium & Télépéage",
            "TESLA" to "Véhicule Premium & Télépéage",
            "BIP&GO" to "Véhicule Premium & Télépéage",
            "TOTALENERGIES" to "Véhicule Premium & Télépéage",
            "RELAIS & CHATEAUX" to "Voyages, Hôtels Luxe & Séjours",
            "AIR FRANCE" to "Voyages, Hôtels Luxe & Séjours",
            "ACCOR LUXURY" to "Voyages, Hôtels Luxe & Séjours",
            "ECOLE PRIVEE" to "Écoles Privées & Activités Enfants",
            "CONSERVATOIRE" to "Écoles Privées & Activités Enfants",
            "GOLF" to "Golf, Tennis & Clubs Privés",
            "RACING CLUB" to "Golf, Tennis & Clubs Privés",
            "SWISS LIFE" to "Assurance & Prévoyance Haut de Gamme",
            "AXA WEALTH" to "Assurance & Prévoyance Haut de Gamme",
            "FONDATION" to "Dons & Mécénat",
            "CROIX ROUGE" to "Dons & Mécénat",
            "VIR VERS PEA" to "Épargne & Investissements",
            "VIR SEPA BOURSE" to "Épargne & Investissements",
            "VIR ASSURANCE VIE" to "Épargne & Investissements",
            "VIR EPARGNE" to "Épargne & Investissements",
            "VIREMENT EPARGNE" to "Épargne & Investissements",
            "VERSEMENT PROGRAMME" to "Épargne & Investissements"
        )

        for ((kw, catName) in rulesToCreate) {
            val catId = catMap[catName] ?: continue
            dao.upsertRule(EmpiricalRule(profileId = pid, keyword = kw, categoryId = catId))
        }

        // 5. Savings Accounts (Substantial portfolio with tranches & legal caps)
        val tranchesLivretA = listOf(
            AccountTranche(label = "Disponible immédiatement (Plafond légal 22 950€)", amount = 22950.0, availabilityDate = null)
        )
        val accLivretA = Account(
            profileId = pid,
            name = "Livret A (Plafond atteint)",
            balance = 22950.0
        ).withTranches(tranchesLivretA)
        dao.upsertAccount(accLivretA)

        val tranchesLDDS = listOf(
            AccountTranche(label = "Disponible immédiatement (Plafond légal 12 000€)", amount = 12000.0, availabilityDate = null)
        )
        val accLDDS = Account(
            profileId = pid,
            name = "LDDS (Plafond atteint)",
            balance = 12000.0
        ).withTranches(tranchesLDDS)
        dao.upsertAccount(accLDDS)

        val tranchesPEA = listOf(
            AccountTranche(label = "Avoirs débloqués (+5 ans exonérés IR)", amount = 25000.0, availabilityDate = null),
            AccountTranche(label = "Versements 2023-2024 (Exonération à terme)", amount = 20000.0, availabilityDate = "2028-10")
        )
        val accPEA = Account(
            profileId = pid,
            name = "PEA Bourse (ETF World & Tech)",
            balance = 45000.0
        ).withTranches(tranchesPEA)
        dao.upsertAccount(accPEA)

        val tranchesAssuranceVie = listOf(
            AccountTranche(label = "Fonds Euros Sécurisé (Disponible)", amount = 30000.0, availabilityDate = null),
            AccountTranche(label = "Unités de Compte Horizon Long Terme (+8 ans)", amount = 35000.0, availabilityDate = "2029-04")
        )
        val accAssuranceVie = Account(
            profileId = pid,
            name = "Assurance-Vie Gestion Privée",
            balance = 65000.0
        ).withTranches(tranchesAssuranceVie)
        dao.upsertAccount(accAssuranceVie)

        val tranchesSCPI = listOf(
            AccountTranche(label = "Parts SCPI Européennes (Non coté - Capitalisation)", amount = 35000.0, availabilityDate = "2030-01")
        )
        val accSCPI = Account(
            profileId = pid,
            name = "Parts SCPI Rendement",
            balance = 35000.0
        ).withTranches(tranchesSCPI)
        dao.upsertAccount(accSCPI)

        val savedAccounts = dao.getAllAccountsList().filter { it.profileId == pid }
        val savedLivretA = savedAccounts.firstOrNull { it.name.contains("Livret A") } ?: accLivretA
        val savedLDDS = savedAccounts.firstOrNull { it.name.contains("LDDS") } ?: accLDDS
        val savedPEA = savedAccounts.firstOrNull { it.name.contains("PEA") } ?: accPEA
        val savedAssuranceVie = savedAccounts.firstOrNull { it.name.contains("Assurance-Vie") } ?: accAssuranceVie
        val savedSCPI = savedAccounts.firstOrNull { it.name.contains("SCPI") } ?: accSCPI

        // 6. Project Goals
        val goals = listOf(
            ProjectGoal(
                profileId = pid,
                name = "Résidence Secondaire Arcachon",
                targetAmount = 80000.0,
                currentAmount = 45000.0,
                emoji = "🏖️",
                targetDate = "2028-06"
            ),
            ProjectGoal(
                profileId = pid,
                name = "Fonds Études Supérieures Enfants",
                targetAmount = 40000.0,
                currentAmount = 26000.0,
                emoji = "🎓",
                targetDate = "2029-09"
            ),
            ProjectGoal(
                profileId = pid,
                name = "Voiture Passion / Collection",
                targetAmount = 25000.0,
                currentAmount = 14000.0,
                emoji = "🏎️",
                targetDate = "2027-05"
            ),
            ProjectGoal(
                profileId = pid,
                name = "Épargne de précaution Patrimoniale",
                targetAmount = 30000.0,
                currentAmount = 25000.0,
                emoji = "🛡️",
                targetDate = "2026-12"
            )
        )
        for (g in goals) {
            dao.upsertProjectGoal(g)
        }

        // 7. Generate 2-Year History (2024-08 to 2026-07)
        val monthsList = DemoProfileUtils.generateMonthsRange("2024-08", "2026-07")
        var runningCheckingBalance = 6500.0

        for ((idx, mKey) in monthsList.withIndex()) {
            val year = mKey.substring(0, 4).toInt()
            val month = mKey.substring(5, 7).toInt()

            // Livret A & LDDS at maximum ceiling
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedLivretA.id,
                    accountName = savedLivretA.name,
                    balance = 22950.0,
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(AccountTranche(label = "Disponible immédiatement (Plafond légal 22 950€)", amount = 22950.0, availabilityDate = null))
                    )
                )
            )

            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedLDDS.id,
                    accountName = savedLDDS.name,
                    balance = 12000.0,
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(AccountTranche(label = "Disponible immédiatement (Plafond légal 12 000€)", amount = 12000.0, availabilityDate = null))
                    )
                )
            )

            // PEA grows from 38k to 45k
            val peaBal = 38000.0 + idx * 300.0
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedPEA.id,
                    accountName = savedPEA.name,
                    balance = round2(peaBal),
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(
                            AccountTranche(label = "Avoirs débloqués (+5 ans exonérés IR)", amount = round2(peaBal * 0.55), availabilityDate = null),
                            AccountTranche(label = "Versements 2023-2024 (Exonération à terme)", amount = round2(peaBal * 0.45), availabilityDate = "2028-10")
                        )
                    )
                )
            )

            // Assurance-Vie grows from 58k to 65k
            val avBal = 58000.0 + idx * 300.0
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedAssuranceVie.id,
                    accountName = savedAssuranceVie.name,
                    balance = round2(avBal),
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(
                            AccountTranche(label = "Fonds Euros Sécurisé (Disponible)", amount = 30000.0, availabilityDate = null),
                            AccountTranche(label = "Unités de Compte Horizon Long Terme (+8 ans)", amount = round2(avBal - 30000.0), availabilityDate = "2029-04")
                        )
                    )
                )
            )

            // SCPI stable at 35k
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedSCPI.id,
                    accountName = savedSCPI.name,
                    balance = 35000.0,
                    date = "$mKey-28",
                    availabilityDate = "2030-01",
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(AccountTranche(label = "Parts SCPI Européennes (Non coté - Capitalisation)", amount = 35000.0, availabilityDate = "2030-01"))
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
        // Salary net
        addTx("28", "SALAIRE NEXUS CORP DIRECTION", 6800.00, false, "Salaire Direction & Honoraires")
        // Rental income (LMNP furnished flat)
        addTx("06", "VIREMENT LOCATAIRE LMNP LOYER", 850.00, false, "Revenus Locatifs & SCPI")
        // Quarterly SCPI dividends in Jan, Apr, Jul, Oct
        if (month in listOf(1, 4, 7, 10)) {
            addTx("18", "CORUM CONVICTIONS SCPI DIVIDENDE", 460.00, false, "Revenus Locatifs & SCPI")
        }
        // Annual executive bonus in March
        if (month == 3) {
            addTx("20", "BONUS ANNUEL PERFORMANCE DIRECTION", 9500.00, false, "Bonus & Dividendes")
        }
        // PEA dividends in June
        if (month == 6) {
            addTx("22", "DIVIDENDES PORTEFEUILLE PEA", 1850.00, false, "Bonus & Dividendes")
        }

        // 2. Fixed Housing, Taxes & Insurance
        addTx("05", "PRLV SEPA CREDIT IMMOBILIER RESIDENCE", 2400.00, true, "Prêt Résidence Principale")
        addTx("15", "PRLV DGFIP IMPOT SUR LE REVENU", 1150.00, true, "Impôts sur le Revenu")
        addTx("08", "SWISS LIFE PREVOYANCE CADRE DIRIGEANT", 280.00, true, "Assurance & Prévoyance Haut de Gamme")
        addTx("10", "ECOLE PRIVEE STE GENEVIEVE FRAIS SCOL", 620.00, true, "Écoles Privées & Activités Enfants")

        // 3. Vehicle & Transport
        addTx("07", "BMW FINANCIAL SERVICES LOA CB*9901", 490.00, true, "Véhicule Premium & Télépéage")
        addTx("12", "BIP&GO TELEPEAGE AUTOROUTE", 45.00 + (monthIndex % 4) * 8.0, true, "Véhicule Premium & Télépéage")
        addTx("19", "TOTALENERGIES EXCELLIUM CARBURANT CB*1045", 85.00 + (monthIndex % 3) * 10.0, true, "Véhicule Premium & Télépéage")

        // 4. Food & Premium Gourmet Groceries
        addTx("03", "LA GRANDE EPICERIE DE PARIS CB*1045", 145.00 + (monthIndex % 4) * 15.0, true, "Alimentation Fine & Marché Bio")
        addTx("11", "MONOPRIX GOURMET CENTRE CB*9901", 125.00 + (monthIndex % 5) * 12.0, true, "Alimentation Fine & Marché Bio")
        addTx("16", "BOUCHERIE ARTISANALE DU QUARTIER CB*9901", 72.00 + (monthIndex % 3) * 9.0, true, "Alimentation Fine & Marché Bio")
        addTx("22", "POISSONNERIE DU MARCHE CB*9901", 64.00 + (monthIndex % 3) * 8.0, true, "Alimentation Fine & Marché Bio")
        addTx("26", "BIOCOOP NATION CB*1045", 58.00 + (monthIndex % 4) * 6.0, true, "Alimentation Fine & Marché Bio")

        // 5. Gastronomy, Cellar & Fine Dining
        addTx("09", "CAVE NICOLAS GRANDS CRUS CB*1045", 98.00 + (monthIndex % 4) * 20.0, true, "Gastronomie, Restos & Vins")
        addTx("17", "RESTAURANT ETOILE LE GABRIEL CB*1045", 240.00 + (monthIndex % 3) * 35.0, true, "Gastronomie, Restos & Vins")
        addTx("24", "BRASSERIE DES ARTS AFFAIRES CB*9901", 115.00 + (monthIndex % 4) * 15.0, true, "Gastronomie, Restos & Vins")

        // 6. Leisure, Golf & Charity
        addTx("04", "GOLF CLUB SAINT CLOUD COTISATION CB*1045", 350.00, true, "Golf, Tennis & Clubs Privés")
        addTx("20", "DON FONDATION DE FRANCE CB*9901", 100.00, true, "Dons & Mécénat")

        // 7. Monthly Savings & Investments (Programmed Wealth Accumulation)
        addTx("05", "VIR VERS PEA BOURSE VERSEMENT PROGRAMME", 500.00, true, "Épargne & Investissements")
        addTx("08", "VIR ASSURANCE VIE GESTION PRIVEE", 500.00, true, "Épargne & Investissements")
        if (month == 3) {
            addTx("25", "VIR SEPA BOURSE INVESTISSEMENT PEA", 4000.00, true, "Épargne & Investissements")
        }

        // 8. Travel & Luxury Getaways
        if (month in listOf(2, 7, 8, 12)) {
            addTx("14", "RELAIS & CHATEAUX WEEKEND CB*1045", 480.00 + (monthIndex % 3) * 60.0, true, "Voyages, Hôtels Luxe & Séjours")
            addTx("21", "AIR FRANCE VOLS VACANCES CB*1045", 380.00 + (monthIndex % 2) * 50.0, true, "Voyages, Hôtels Luxe & Séjours")
        } else if (monthIndex % 2 == 0) {
            addTx("18", "ACCOR LUXURY SOFITEL ESCAPADE CB*1045", 260.00, true, "Voyages, Hôtels Luxe & Séjours")
        }

        // 8. Validated transactions for July 2026
        if (month == 7 && year == 2026) {
            addTx("08", "CAVE NICOLAS BORDEAUX MILLESIME CB*1045", 145.00, true, "Restaurants Gastronomiques & Réceptions", validated = true)
            addTx("14", "HOTEL RELAIS DU SILENCE ARCACHON CB*1045", 380.00, true, "Voyages, Hôtels Luxe & Séjours", validated = true)
            addTx("21", "CONCESSION BMW REVISION ANNUELLE CB*9901", 285.00, true, "Véhicule Premium (BMW Série 5)", validated = true)
            addTx("25", "CLUB HOUSE RESTAURANT GOLF CB*1045", 78.00, true, "Golf, Tennis & Clubs Privés", validated = true)
        }

        return txs
    }
}
