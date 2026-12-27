package com.example.data

import android.content.Context
import com.example.data.DemoProfileUtils.round2

object DemoCoupleProfileGenerator {

    suspend fun create(context: Context, dao: BudgetDao): UserProfile {
        // 1. Create UserProfile
        val profile = UserProfile(
            name = "Emma & Lucas - Jeune Couple 👫",
            photoUri = null,
            safetyMargin = 0.12,
            isSetupComplete = true
        )
        val pid = dao.upsertProfile(profile).toInt()
        val createdProfile = profile.copy(id = pid)

        // 2. Bank Cards (3 cards: Joint account, Emma, Lucas)
        CardManager.setCardName(context, pid, "4180", "CB Commune Joint (4180)")
        CardManager.setCardName(context, pid, "6291", "CB Emma Perso (6291)")
        CardManager.setCardName(context, pid, "8504", "CB Lucas Perso (8504)")

        // 3. Create Categories (Total Debits 5,175€ > Credit 4,600€ => Negative balance / deficit)
        val categories = listOf(
            Category(profileId = pid, name = "Salaires du Couple", estimatedBudget = 4600.0, categoryType = "CREDIT", isDebitBudget = false),
            Category(profileId = pid, name = "Loyer & Charges Appartement", estimatedBudget = 1450.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Courses & Marché du Couple", estimatedBudget = 750.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Restaurants & Sorties à Deux", estimatedBudget = 480.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Énergie & Box Fibre", estimatedBudget = 195.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Abonnements & Loisirs Duo", estimatedBudget = 130.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Transport, Véhicule & Essence", estimatedBudget = 420.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Maison, Déco & Aménagement", estimatedBudget = 350.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Voyages & Week-ends", estimatedBudget = 400.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Santé & Mutuelle Commune", estimatedBudget = 150.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Prêt Auto & Équipement", estimatedBudget = 350.0, categoryType = "DEBIT", isDebitBudget = true),
            Category(profileId = pid, name = "Épargne & Projet Logement", estimatedBudget = 500.0, categoryType = "SAVINGS", isDebitBudget = true)
        )

        val catMap = mutableMapOf<String, Int>()
        for (cat in categories) {
            val cid = dao.insertCategory(cat).toInt()
            catMap[cat.name] = cid
        }

        // 4. Empirical Rules
        val rulesToCreate = listOf(
            "SALAIRE EMMA" to "Salaires du Couple",
            "SALAIRE LUCAS" to "Salaires du Couple",
            "LOYER" to "Loyer & Charges Appartement",
            "SYNDIC" to "Loyer & Charges Appartement",
            "GRAND FRAIS" to "Courses & Marché du Couple",
            "LECLERC" to "Courses & Marché du Couple",
            "BIOCOOP" to "Courses & Marché du Couple",
            "MARCHE" to "Courses & Marché du Couple",
            "CARREFOUR" to "Courses & Marché du Couple",
            "BOULANGERIE" to "Courses & Marché du Couple",
            "RESTAURANT" to "Restaurants & Sorties à Deux",
            "TRATTORIA" to "Restaurants & Sorties à Deux",
            "BISTROT" to "Restaurants & Sorties à Deux",
            "SUSHI" to "Restaurants & Sorties à Deux",
            "UBER EATS" to "Restaurants & Sorties à Deux",
            "DELIVEROO" to "Restaurants & Sorties à Deux",
            "EDF" to "Énergie & Box Fibre",
            "SFR" to "Énergie & Box Fibre",
            "NETFLIX" to "Abonnements & Loisirs Duo",
            "SPOTIFY" to "Abonnements & Loisirs Duo",
            "BASIC FIT" to "Abonnements & Loisirs Duo",
            "TOTALENERGIES" to "Transport, Véhicule & Essence",
            "BP" to "Transport, Véhicule & Essence",
            "PEAGE" to "Transport, Véhicule & Essence",
            "IKEA" to "Maison, Déco & Aménagement",
            "LEROY MERLIN" to "Maison, Déco & Aménagement",
            "MAISONS DU MONDE" to "Maison, Déco & Aménagement",
            "JARDILAND" to "Maison, Déco & Aménagement",
            "AIRBNB" to "Voyages & Week-ends",
            "BOOKING" to "Voyages & Week-ends",
            "SNCF" to "Voyages & Week-ends",
            "EASYJET" to "Voyages & Week-ends",
            "PHARMACIE" to "Santé & Mutuelle Commune",
            "ALAN" to "Santé & Mutuelle Commune",
            "MUTUELLE" to "Santé & Mutuelle Commune",
            "SOFINCO" to "Prêt Auto & Équipement",
            "CREDIT AUTO" to "Prêt Auto & Équipement",
            "VIR SEPA EPARGNE" to "Épargne & Projet Logement",
            "VIR VERS PEL" to "Épargne & Projet Logement",
            "VIR VERS LIVRET" to "Épargne & Projet Logement",
            "VIR EPARGNE" to "Épargne & Projet Logement",
            "VIREMENT EPARGNE" to "Épargne & Projet Logement"
        )

        for ((kw, catName) in rulesToCreate) {
            val catId = catMap[catName] ?: continue
            dao.upsertRule(EmpiricalRule(profileId = pid, keyword = kw, categoryId = catId))
        }

        // 5. Savings Accounts (Joint + Individual + PEL)
        val tranchesLivretAJoint = listOf(
            AccountTranche(label = "Disponible immédiatement", amount = 11000.0, availabilityDate = null)
        )
        val accLivretAJoint = Account(
            profileId = pid,
            name = "Livret A Commun",
            balance = 11000.0
        ).withTranches(tranchesLivretAJoint)
        dao.upsertAccount(accLivretAJoint)

        val tranchesPEL = listOf(
            AccountTranche(label = "Épargne bloquée projet immobilier (Taux 2.25%)", amount = 18000.0, availabilityDate = "2027-09")
        )
        val accPEL = Account(
            profileId = pid,
            name = "Plan Épargne Logement (PEL)",
            balance = 18000.0
        ).withTranches(tranchesPEL)
        dao.upsertAccount(accPEL)

        val tranchesLDDSEmma = listOf(
            AccountTranche(label = "Disponible immédiatement", amount = 4500.0, availabilityDate = null)
        )
        val accLDDSEmma = Account(
            profileId = pid,
            name = "LDDS Emma",
            balance = 4500.0
        ).withTranches(tranchesLDDSEmma)
        dao.upsertAccount(accLDDSEmma)

        val tranchesLivretALucas = listOf(
            AccountTranche(label = "Disponible immédiatement", amount = 5200.0, availabilityDate = null)
        )
        val accLivretALucas = Account(
            profileId = pid,
            name = "Livret A Lucas",
            balance = 5200.0
        ).withTranches(tranchesLivretALucas)
        dao.upsertAccount(accLivretALucas)

        val savedAccounts = dao.getAllAccountsList().filter { it.profileId == pid }
        val savedLivretAJoint = savedAccounts.firstOrNull { it.name == "Livret A Commun" } ?: accLivretAJoint
        val savedPEL = savedAccounts.firstOrNull { it.name.contains("PEL") } ?: accPEL
        val savedLDDSEmma = savedAccounts.firstOrNull { it.name == "LDDS Emma" } ?: accLDDSEmma
        val savedLivretALucas = savedAccounts.firstOrNull { it.name == "Livret A Lucas" } ?: accLivretALucas

        // 6. Project Goals
        val goals = listOf(
            ProjectGoal(
                profileId = pid,
                name = "Mariage & Réception",
                targetAmount = 14000.0,
                currentAmount = 8500.0,
                emoji = "💍",
                targetDate = "2027-07"
            ),
            ProjectGoal(
                profileId = pid,
                name = "Apport Achat Résidence Principale",
                targetAmount = 30000.0,
                currentAmount = 18000.0,
                emoji = "🏡",
                targetDate = "2028-03"
            ),
            ProjectGoal(
                profileId = pid,
                name = "Voyage de Noces Bali",
                targetAmount = 4000.0,
                currentAmount = 2100.0,
                emoji = "🌴",
                targetDate = "2027-10"
            ),
            ProjectGoal(
                profileId = pid,
                name = "Épargne de précaution Couple",
                targetAmount = 8000.0,
                currentAmount = 6000.0,
                emoji = "🛡️",
                targetDate = "2026-12"
            )
        )
        for (g in goals) {
            dao.upsertProjectGoal(g)
        }

        // 7. Generate 2-Year History (2024-08 to 2026-07)
        val monthsList = DemoProfileUtils.generateMonthsRange("2024-08", "2026-07")
        var runningCheckingBalance = 2500.0

        for ((idx, mKey) in monthsList.withIndex()) {
            val year = mKey.substring(0, 4).toInt()
            val month = mKey.substring(5, 7).toInt()

            // Savings history
            val jointBal = 8200.0 + idx * 115.0 + (if (idx >= 6) 200.0 else 0.0)
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedLivretAJoint.id,
                    accountName = savedLivretAJoint.name,
                    balance = round2(jointBal),
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(AccountTranche(label = "Disponible immédiatement", amount = round2(jointBal), availabilityDate = null))
                    )
                )
            )

            val pelBal = 14500.0 + idx * 145.0
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedPEL.id,
                    accountName = savedPEL.name,
                    balance = round2(pelBal),
                    date = "$mKey-28",
                    availabilityDate = "2027-09",
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(AccountTranche(label = "Épargne bloquée projet immobilier (Taux 2.25%)", amount = round2(pelBal), availabilityDate = "2027-09"))
                    )
                )
            )

            val emmaBal = 3200.0 + idx * 55.0
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedLDDSEmma.id,
                    accountName = savedLDDSEmma.name,
                    balance = round2(emmaBal),
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(AccountTranche(label = "Disponible immédiatement", amount = round2(emmaBal), availabilityDate = null))
                    )
                )
            )

            val lucasBal = 3800.0 + idx * 60.0
            dao.insertAccountHistory(
                AccountHistory(
                    profileId = pid,
                    accountId = savedLivretALucas.id,
                    accountName = savedLivretALucas.name,
                    balance = round2(lucasBal),
                    date = "$mKey-28",
                    availabilityDate = null,
                    tranchesJson = TrancheJsonParser.encode(
                        listOf(AccountTranche(label = "Disponible immédiatement", amount = round2(lucasBal), availabilityDate = null))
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

        // 1. Incomes: strictly the 2 Salaries (Total 4,600 €)
        addTx("27", "SALAIRE EMMA DESIGN STUDIO", 2150.00, false, "Salaires du Couple")
        addTx("28", "SALAIRE LUCAS TECH LABS", 2450.00, false, "Salaires du Couple")

        // 2. Fixed Housing & Energy (~1,640 €)
        addTx("02", "PRLV LOYER APPARTEMENT T3 CB*4180", 1350.00, true, "Loyer & Charges Appartement")
        addTx("03", "PRLV SYNDIC CHARGES COPROPRIETE CB*4180", 120.00, true, "Loyer & Charges Appartement")
        val edfAmount = if (month in listOf(12, 1, 2)) 145.0 else if (month in listOf(6, 7, 8)) 95.0 else 125.0
        addTx("05", "PRLV EDF ENERGIE", edfAmount, true, "Énergie & Box Fibre")
        addTx("06", "PRLV SFR FIBRE BOX DUO", 39.99, true, "Énergie & Box Fibre")

        // 3. Subscriptions & Health (~225 €)
        addTx("08", "NETFLIX STANDARD DUO CB*4180", 19.99, true, "Abonnements & Loisirs Duo")
        addTx("09", "SPOTIFY PREMIUM DUO CB*4180", 14.99, true, "Abonnements & Loisirs Duo")
        addTx("10", "BASIC FIT ABONNEMENT DUO CB*4180", 39.99, true, "Abonnements & Loisirs Duo")
        addTx("12", "ALAN ASSURANCE MUTUELLE SANTE", 105.00, true, "Santé & Mutuelle Commune")
        addTx("18", "PHARMACIE CENTRALE SOINS CB*6291", 45.00, true, "Santé & Mutuelle Commune")

        // 4. Monthly Savings & Auto Loan (~930 € committed outflows)
        addTx("07", "PRLV SOFINCO CREDIT AUTO CB*4180", 380.00, true, "Prêt Auto & Équipement")
        addTx("05", "VIR SEPA EPARGNE VERS PEL", 300.00, true, "Épargne & Projet Logement")
        addTx("06", "VIR VERS LIVRET A COMMUN", 150.00, true, "Épargne & Projet Logement")
        addTx("08", "VIR EPARGNE VERS LDDS", 100.00, true, "Épargne & Projet Logement")

        // 5. Groceries (~610 €)
        addTx("04", "GRAND FRAIS DUO CB*4180", 150.00 + (monthIndex % 4) * 8.0, true, "Courses & Marché du Couple")
        addTx("11", "LECLERC DRIVE OUEST CB*4180", 210.00 + (monthIndex % 5) * 10.0, true, "Courses & Marché du Couple")
        addTx("17", "BIOCOOP COEUR DE VILLE CB*6291", 85.00 + (monthIndex % 3) * 6.0, true, "Courses & Marché du Couple")
        addTx("21", "MARCHE DU DIMANCHE FRAIS CB*4180", 75.00 + (monthIndex % 4) * 5.0, true, "Courses & Marché du Couple")
        addTx("25", "CARREFOUR CITY SOIR CB*8504", 60.00 + (monthIndex % 3) * 4.0, true, "Courses & Marché du Couple")
        addTx("27", "BOULANGERIE ARTISANALE CB*4180", 30.00, true, "Courses & Marché du Couple")

        // 6. Commute & 2 Vehicles (~380 €)
        addTx("07", "TOTALENERGIES STATION CB*4180", 125.00 + (monthIndex % 4) * 6.0, true, "Transport, Véhicule & Essence")
        addTx("14", "BP EXPRESS CARBURANT CB*8504", 115.00 + (monthIndex % 3) * 5.0, true, "Transport, Véhicule & Essence")
        addTx("22", "TOTALENERGIES STATION CB*6291", 95.00 + (monthIndex % 4) * 4.0, true, "Transport, Véhicule & Essence")
        addTx("26", "PEAGE AUTOROUTE APRR CB*4180", 45.00, true, "Transport, Véhicule & Essence")

        // 7. Restaurants & Sorties (~470 €)
        addTx("13", "LA TRATTORIA EN AMIS CB*4180", 135.00 + (monthIndex % 4) * 8.0, true, "Restaurants & Sorties à Deux")
        addTx("16", "UBER EATS DUO CB*6291", 65.00 + (monthIndex % 3) * 5.0, true, "Restaurants & Sorties à Deux")
        addTx("24", "RESTAURANT LE BISTROT DU PORT CB*4180", 145.00 + (monthIndex % 5) * 7.0, true, "Restaurants & Sorties à Deux")
        addTx("29", "SUSHI SHOP SOIRÉE FILM CB*8504", 75.00 + (monthIndex % 3) * 4.0, true, "Restaurants & Sorties à Deux")
        addTx("20", "BAR BRASSERIE DES QUILLES CB*8504", 50.00, true, "Restaurants & Sorties à Deux")

        // 8. Home & Deco (~385 €)
        addTx("15", "IKEA MOBILIER APPART CB*4180", 180.00 + (monthIndex % 3) * 15.0, true, "Maison, Déco & Aménagement")
        addTx("19", "LEROY MERLIN BRICOLAGE CB*8504", 110.00 + (monthIndex % 3) * 10.0, true, "Maison, Déco & Aménagement")
        addTx("23", "MAISONS DU MONDE DECO CB*6291", 95.00, true, "Maison, Déco & Aménagement")

        // 9. Week-ends & Trips (~380 €)
        addTx("16", "AIRBNB WEEKEND ESCAPADE CB*4180", 240.00 + (monthIndex % 3) * 20.0, true, "Voyages & Week-ends")
        addTx("20", "SNCF CONNECT BILLETS ESCAPADE CB*4180", 140.00 + (monthIndex % 3) * 10.0, true, "Voyages & Week-ends")

        // 10. Validated transactions for July 2026
        if (month == 7 && year == 2026) {
            addTx("13", "ACOMPTE PHOTOGRAPHE MARIAGE", 200.00, true, "Sorties & Restaurants", validated = true)
            addTx("17", "BILLETTERIE FESTIVAL MUSIQUE CB*6291", 95.00, true, "Sorties & Restaurants", validated = true)
            addTx("20", "JARDILAND PLANTES BALCON CB*4180", 38.50, true, "Courses & Supermarché", validated = true)
            addTx("26", "RESTAURANT TAPAS BORD DE MER CB*8504", 54.00, true, "Sorties & Restaurants", validated = true)
        }

        return txs
    }
}
