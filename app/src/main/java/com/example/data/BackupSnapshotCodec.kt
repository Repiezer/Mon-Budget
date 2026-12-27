package com.example.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ProfileImportAction {
    REPLACE_EXISTING,
    ADD_AS_NEW,
    SKIP
}

data class ImportProfilePreview(
    val sourceProfileId: Int,
    val sourceProfileUid: String?,
    val name: String,
    val matchedLocalProfileId: Int?,
    val matchedLocalProfileName: String?,
    val txCount: Int,
    val accountsCount: Int,
    val goalsCount: Int,
    val defaultAction: ProfileImportAction
)

data class BackupInspectionResult(
    val isValid: Boolean,
    val isParametersOnly: Boolean = false,
    val profiles: List<ImportProfilePreview> = emptyList(),
    val errorMessage: String? = null
)

data class RestoreSnapshotResult(
    val success: Boolean,
    val message: String,
    val firstProfileId: Int? = null
)

/**
 * Sérialise, inspecte et importe les sauvegardes `.monbudget` (globales ou sélectives par profil)
 * avec reconnaissance inter-appareils par UUID (`profileUid`) et réattribution complète des IDs locaux.
 */
object BackupSnapshotCodec {

    suspend fun exportFullBackupJson(
        dao: BudgetDao,
        context: Context,
        activeProfileId: Int = 0,
        markValidatedMonthKey: String? = null
    ): String = exportBackupJson(
        dao = dao,
        context = context,
        selectedProfileIds = null,
        isParametersOnly = false,
        activeProfileId = activeProfileId,
        markValidatedMonthKey = markValidatedMonthKey,
        prettyPrint = false
    )

    suspend fun exportBackupJson(
        dao: BudgetDao,
        context: Context,
        selectedProfileIds: Set<Int>? = null,
        isParametersOnly: Boolean = false,
        activeProfileId: Int = 0,
        markValidatedMonthKey: String? = null,
        prettyPrint: Boolean = true
    ): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        if (isParametersOnly) {
            root.put("isParametersOnly", true)
        }

        val allProfs = dao.getAllProfilesList()
        val selectedProfs = if (selectedProfileIds == null) {
            allProfs
        } else {
            allProfs.filter { it.id in selectedProfileIds }
        }
        val allowedIds = selectedProfs.map { it.id }.toSet()

        val profilesArray = JSONArray()
        selectedProfs.forEach { rawProfile ->
            val ensuredUid = rawProfile.profileUid.ifBlank {
                val generated = UUID.randomUUID().toString()
                dao.upsertProfile(rawProfile.copy(profileUid = generated))
                generated
            }
            profilesArray.put(JSONObject().apply {
                put("id", rawProfile.id)
                put("profileUid", ensuredUid)
                put("name", rawProfile.name)
                put("safetyMargin", rawProfile.safetyMargin)
                put("isSetupComplete", rawProfile.isSetupComplete)
                put("enableSavings", rawProfile.enableSavings)
                put("enableGoals", rawProfile.isGoalsEnabled)
                if (rawProfile.photoUri != null) put("photoUri", rawProfile.photoUri)
            })
        }
        root.put("profiles", profilesArray)

        val categoriesArray = JSONArray()
        dao.getAllCategoriesList()
            .filter { it.profileId in allowedIds }
            .forEach { c ->
                categoriesArray.put(JSONObject().apply {
                    put("id", c.id)
                    put("profileId", c.profileId)
                    put("name", c.name)
                    put("isSuperficial", c.isSuperficial)
                    put("estimatedBudget", c.estimatedBudget)
                    put("coefficient", c.coefficient)
                    put("categoryType", c.categoryType)
                    put("isDebitBudget", c.isDebitBudget)
                })
            }
        root.put("categories", categoriesArray)

        val rulesArray = JSONArray()
        dao.getAllRulesList()
            .filter { it.profileId in allowedIds }
            .forEach { r ->
                rulesArray.put(JSONObject().apply {
                    put("id", r.id)
                    put("profileId", r.profileId)
                    put("keyword", r.keyword)
                    put("categoryId", r.categoryId)
                    put("occurrenceCount", r.occurrenceCount)
                })
            }
        root.put("rules", rulesArray)

        val goalsArray = JSONArray()
        dao.getAllProjectGoalsList()
            .filter { it.profileId in allowedIds }
            .forEach { g ->
                goalsArray.put(JSONObject().apply {
                    put("id", g.id)
                    put("profileId", g.profileId)
                    put("name", g.name)
                    put("targetAmount", g.targetAmount)
                    put("currentAmount", g.currentAmount)
                    put("emoji", g.emoji)
                    if (g.targetDate != null) put("targetDate", g.targetDate)
                    if (g.recurrence != null) put("recurrence", g.recurrence)
                })
            }
        root.put("goals", goalsArray)

        if (!isParametersOnly) {
            val accountsArray = JSONArray()
            dao.getAllAccountsList()
                .filter { it.profileId in allowedIds }
                .forEach { a ->
                    accountsArray.put(JSONObject().apply {
                        put("id", a.id)
                        put("profileId", a.profileId)
                        put("name", a.name)
                        put("balance", a.balance)
                        if (a.availabilityDate != null) put("availabilityDate", a.availabilityDate)
                        if (a.tranchesJson != null) put("tranchesJson", a.tranchesJson)
                    })
                }
            root.put("accounts", accountsArray)

            val historyArray = JSONArray()
            dao.getAllAccountHistoryList()
                .filter { it.profileId in allowedIds }
                .forEach { h ->
                    historyArray.put(JSONObject().apply {
                        put("id", h.id)
                        put("profileId", h.profileId)
                        put("accountId", h.accountId)
                        put("accountName", h.accountName)
                        put("balance", h.balance)
                        put("date", h.date)
                        if (h.tranchesJson != null) put("tranchesJson", h.tranchesJson)
                    })
                }
            root.put("account_history", historyArray)

            val txArray = JSONArray()
            dao.getAllTransactionsList()
                .filter { it.profileId in allowedIds }
                .forEach { t ->
                    val effectiveValidated = t.isValidated || (
                        markValidatedMonthKey != null &&
                            t.profileId == activeProfileId &&
                            t.importedAtMonth == markValidatedMonthKey
                        )
                    txArray.put(JSONObject().apply {
                        put("id", t.id)
                        put("profileId", t.profileId)
                        put("date", t.date)
                        put("label", t.label)
                        put("amount", t.amount)
                        put("isDebit", t.isDebit)
                        if (t.categoryId != null) put("categoryId", t.categoryId)
                        put("isValidated", effectiveValidated)
                        put("importedAtMonth", t.importedAtMonth)
                    })
                }
            root.put("transactions", txArray)

            val checkingBalancesArray = JSONArray()
            dao.getAllCheckingBalancesList()
                .filter { it.profileId in allowedIds }
                .forEach { cb ->
                    val effectiveMonthValidated = cb.isValidatedMonth || (
                        markValidatedMonthKey != null &&
                            cb.profileId == activeProfileId &&
                            cb.monthKey == markValidatedMonthKey
                        )
                    checkingBalancesArray.put(JSONObject().apply {
                        put("monthKey", cb.monthKey)
                        put("profileId", cb.profileId)
                        if (cb.startBalance != null) put("startBalance", cb.startBalance)
                        if (cb.endBalance != null) put("endBalance", cb.endBalance)
                        if (cb.importedEndBalance != null) put("importedEndBalance", cb.importedEndBalance)
                        if (cb.balanceDate != null) put("balanceDate", cb.balanceDate)
                        put("isValidatedMonth", effectiveMonthValidated)
                    })
                }
            root.put("checking_balances", checkingBalancesArray)
        }

        val cardsMapByProfile = JSONObject()
        selectedProfs.forEach { p ->
            val pCards = CardManager.getAllCards(context, p.id)
            if (pCards.isNotEmpty()) {
                val pObj = JSONObject()
                pCards.forEach { (k, v) -> pObj.put(k, v) }
                cardsMapByProfile.put(p.id.toString(), pObj)
            }
        }
        root.put("cardsMapByProfile", cardsMapByProfile)

        if (activeProfileId > 0 && activeProfileId in allowedIds) {
            val cardsMap = CardManager.getAllCards(context, activeProfileId)
            val cardsObj = JSONObject()
            cardsMap.forEach { (k, v) -> cardsObj.put(k, v) }
            root.put("cardsMap", cardsObj)
        }

        if (prettyPrint) root.toString(2) else root.toString()
    }

    /**
     * Analyse un fichier `.monbudget` avant import pour identifier les profils déjà présents
     * sur l'appareil uniquement via leur `profileUid` universel (jamais via l'ID local ou le nom).
     */
    suspend fun inspectBackup(
        dao: BudgetDao,
        jsonString: String
    ): BackupInspectionResult = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(jsonString)
            val profilesArr = root.optJSONArray("profiles")
            if (profilesArr == null || profilesArr.length() == 0) {
                return@withContext BackupInspectionResult(
                    isValid = false,
                    errorMessage = "Fichier invalide : aucun profil trouvé."
                )
            }
            val isParamOnly = root.optBoolean("isParametersOnly", false)
            val localProfiles = dao.getAllProfilesList()
            val localByUid = localProfiles
                .filter { it.profileUid.isNotBlank() }
                .associateBy { it.profileUid }

            val txCounts = countByProfileId(root.optJSONArray("transactions"))
            val accCounts = countByProfileId(root.optJSONArray("accounts"))
            val goalCounts = countByProfileId(root.optJSONArray("goals"))

            val previews = mutableListOf<ImportProfilePreview>()
            for (i in 0 until profilesArr.length()) {
                val obj = profilesArr.getJSONObject(i)
                val sourceId = obj.optInt("id", i + 1)
                val sourceUid = obj.optString("profileUid", "").takeIf { it.isNotBlank() }
                val name = obj.optString("name", "Profil").ifBlank { "Profil" }
                val matchedLocal = sourceUid?.let { localByUid[it] }

                previews.add(
                    ImportProfilePreview(
                        sourceProfileId = sourceId,
                        sourceProfileUid = sourceUid,
                        name = name,
                        matchedLocalProfileId = matchedLocal?.id,
                        matchedLocalProfileName = matchedLocal?.name,
                        txCount = txCounts[sourceId] ?: 0,
                        accountsCount = accCounts[sourceId] ?: 0,
                        goalsCount = goalCounts[sourceId] ?: 0,
                        defaultAction = if (matchedLocal != null) {
                            ProfileImportAction.REPLACE_EXISTING
                        } else {
                            ProfileImportAction.ADD_AS_NEW
                        }
                    )
                )
            }

            BackupInspectionResult(
                isValid = true,
                isParametersOnly = isParamOnly,
                profiles = previews
            )
        } catch (e: Exception) {
            BackupInspectionResult(
                isValid = false,
                errorMessage = "Fichier de sauvegarde invalide."
            )
        }
    }

    private fun countByProfileId(arr: JSONArray?): Map<Int, Int> {
        if (arr == null) return emptyMap()
        val counts = mutableMapOf<Int, Int>()
        for (i in 0 until arr.length()) {
            val pid = arr.optJSONObject(i)?.optInt("profileId", 0) ?: 0
            counts[pid] = (counts[pid] ?: 0) + 1
        }
        return counts
    }

    /**
     * Import intelligent profil par profil :
     * - REPLACE_EXISTING : remplace uniquement les données du profil local qui possède le même `profileUid`
     *   (sans toucher aux autres profils de l'appareil).
     * - ADD_AS_NEW : ajoute un nouveau profil avec réattribution complète de tous les IDs internes
     *   (catégories, comptes, règles, transactions, historique, soldes, cartes) pour zéro collision.
     */
    suspend fun importProfilesSmart(
        database: AppDatabase,
        dao: BudgetDao,
        context: Context,
        jsonString: String,
        actionsBySourceProfileId: Map<Int, ProfileImportAction>
    ): RestoreSnapshotResult = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(jsonString)
            val profilesArr = root.optJSONArray("profiles")
            if (profilesArr == null || profilesArr.length() == 0) {
                return@withContext RestoreSnapshotResult(false, "Fichier invalide : aucun profil trouvé.")
            }

            val isParamOnly = root.optBoolean("isParametersOnly", false)
            val localProfiles = dao.getAllProfilesList()
            val localByUid = localProfiles
                .filter { it.profileUid.isNotBlank() }
                .associateBy { it.profileUid }

            val categoriesArr = root.optJSONArray("categories")
            val accountsArr = root.optJSONArray("accounts")
            val historyArr = root.optJSONArray("account_history")
            val goalsArr = root.optJSONArray("goals")
            val rulesArr = root.optJSONArray("rules")
            val txArr = root.optJSONArray("transactions")
            val checkingArr = root.optJSONArray("checking_balances")
            val cardsByProfileObj = root.optJSONObject("cardsMapByProfile")
            val legacyCardsObj = root.optJSONObject("cardsMap")

            var firstImportedProfileId: Int? = null
            var replacedCount = 0
            var addedCount = 0
            val cardsToApply = mutableListOf<Pair<Int, Map<String, String>>>()

            database.withTransaction {
                val usedUids = localByUid.keys.toMutableSet()

                for (i in 0 until profilesArr.length()) {
                    val pObj = profilesArr.getJSONObject(i)
                    val sourcePid = pObj.optInt("id", i + 1)
                    val sourceUid = pObj.optString("profileUid", "").takeIf { it.isNotBlank() }
                    val matchedLocal = sourceUid?.let { localByUid[it] }
                    val requestedAction = actionsBySourceProfileId[sourcePid]
                        ?: if (matchedLocal != null) ProfileImportAction.REPLACE_EXISTING else ProfileImportAction.ADD_AS_NEW

                    if (requestedAction == ProfileImportAction.SKIP) continue

                    val name = pObj.optString("name", "Profil").ifBlank { "Profil" }
                    val safetyMargin = pObj.optDouble("safetyMargin", 0.1)
                    val isSetupComplete = pObj.optBoolean("isSetupComplete", true)
                    val enableSavings = pObj.optBoolean("enableSavings", true)
                    val enableGoals = enableSavings && pObj.optBoolean("enableGoals", true)
                    val photoUri = when {
                        pObj.has("photoUri") && !pObj.isNull("photoUri") -> pObj.getString("photoUri")
                        pObj.has("avatarUri") && !pObj.isNull("avatarUri") -> pObj.getString("avatarUri")
                        else -> null
                    }

                    val isReplacing = requestedAction == ProfileImportAction.REPLACE_EXISTING && matchedLocal != null
                    val targetProfileId: Int
                    if (isReplacing) {
                        targetProfileId = matchedLocal!!.id
                        if (!isParamOnly) {
                            dao.clearProfileChildren(targetProfileId)
                        } else {
                            dao.deleteEmpiricalRulesByProfile(targetProfileId)
                            dao.deleteProjectGoalsByProfile(targetProfileId)
                        }
                        dao.upsertProfile(
                            UserProfile(
                                id = targetProfileId,
                                name = name,
                                photoUri = photoUri,
                                safetyMargin = safetyMargin,
                                isSetupComplete = isSetupComplete,
                                enableSavings = enableSavings,
                                enableGoals = enableGoals,
                                profileUid = matchedLocal.profileUid
                            )
                        )
                        replacedCount++
                    } else {
                        val resolvedUid = if (sourceUid != null && sourceUid !in usedUids) {
                            sourceUid
                        } else {
                            UUID.randomUUID().toString()
                        }
                        usedUids.add(resolvedUid)
                        targetProfileId = dao.upsertProfile(
                            UserProfile(
                                id = 0,
                                name = name,
                                photoUri = photoUri,
                                safetyMargin = safetyMargin,
                                isSetupComplete = isSetupComplete,
                                enableSavings = enableSavings,
                                enableGoals = enableGoals,
                                profileUid = resolvedUid
                            )
                        ).toInt()
                        addedCount++
                    }

                    if (firstImportedProfileId == null && isSetupComplete) {
                        firstImportedProfileId = targetProfileId
                    }

                    // 1. Remap Categories
                    val categoryIdMap = mutableMapOf<Int, Int>()
                    val existingCatsByName = if (isReplacing && isParamOnly) {
                        dao.getCategoriesSync(targetProfileId)
                            .associateBy { it.name.trim().lowercase() }
                    } else {
                        emptyMap()
                    }

                    if (categoriesArr != null) {
                        for (j in 0 until categoriesArr.length()) {
                            val obj = categoriesArr.getJSONObject(j)
                            if (obj.optInt("profileId", sourcePid) != sourcePid) continue
                            val oldCatId = obj.optInt("id", 0)
                            val catName = obj.getString("name")
                            val categoryType = if (obj.has("categoryType")) obj.getString("categoryType") else "DEBIT"
                            val isDebitBudget = if (obj.has("isDebitBudget")) {
                                obj.getBoolean("isDebitBudget")
                            } else {
                                categoryType != "REVENUE" && categoryType != "CREDIT" && categoryType != "INCOME"
                            }
                            val matchedExistingCat = existingCatsByName[catName.trim().lowercase()]
                            val newCatId = dao.insertCategory(
                                Category(
                                    id = matchedExistingCat?.id ?: 0,
                                    profileId = targetProfileId,
                                    name = catName,
                                    isSuperficial = obj.optBoolean("isSuperficial", false),
                                    estimatedBudget = obj.optDouble("estimatedBudget", 0.0),
                                    coefficient = obj.optDouble("coefficient", 1.0),
                                    categoryType = categoryType,
                                    isDebitBudget = isDebitBudget
                                )
                            ).toInt()
                            if (oldCatId > 0) {
                                categoryIdMap[oldCatId] = newCatId
                            }
                        }
                    }

                    // 2. Remap Rules
                    if (rulesArr != null) {
                        for (j in 0 until rulesArr.length()) {
                            val obj = rulesArr.getJSONObject(j)
                            if (obj.optInt("profileId", sourcePid) != sourcePid) continue
                            val oldCatId = obj.optInt("categoryId", 0)
                            val mappedCatId = categoryIdMap[oldCatId] ?: continue
                            dao.upsertRule(
                                EmpiricalRule(
                                    id = 0,
                                    profileId = targetProfileId,
                                    keyword = obj.getString("keyword"),
                                    categoryId = mappedCatId,
                                    occurrenceCount = obj.optInt("occurrenceCount", 1)
                                )
                            )
                        }
                    }

                    // 3. Remap Goals
                    if (goalsArr != null) {
                        for (j in 0 until goalsArr.length()) {
                            val obj = goalsArr.getJSONObject(j)
                            if (obj.optInt("profileId", sourcePid) != sourcePid) continue
                            dao.upsertProjectGoal(
                                ProjectGoal(
                                    id = 0,
                                    profileId = targetProfileId,
                                    name = obj.getString("name"),
                                    targetAmount = obj.getDouble("targetAmount"),
                                    currentAmount = obj.optDouble("currentAmount", 0.0),
                                    emoji = obj.optString("emoji", "📌"),
                                    targetDate = if (obj.has("targetDate") && !obj.isNull("targetDate")) obj.getString("targetDate") else null,
                                    recurrence = if (obj.has("recurrence") && !obj.isNull("recurrence")) obj.getString("recurrence") else null
                                )
                            )
                        }
                    }

                    if (!isParamOnly) {
                        // 4. Remap Accounts
                        val accountIdMap = mutableMapOf<Int, Int>()
                        if (accountsArr != null) {
                            for (j in 0 until accountsArr.length()) {
                                val obj = accountsArr.getJSONObject(j)
                                if (obj.optInt("profileId", sourcePid) != sourcePid) continue
                                val oldAccId = obj.optInt("id", 0)
                                val newAccId = dao.insertAccountReturningId(
                                    Account(
                                        id = 0,
                                        profileId = targetProfileId,
                                        name = obj.getString("name"),
                                        balance = obj.getDouble("balance"),
                                        availabilityDate = if (obj.has("availabilityDate") && !obj.isNull("availabilityDate")) obj.getString("availabilityDate") else null,
                                        tranchesJson = if (obj.has("tranchesJson") && !obj.isNull("tranchesJson")) obj.getString("tranchesJson") else null
                                    )
                                ).toInt()
                                if (oldAccId > 0) {
                                    accountIdMap[oldAccId] = newAccId
                                }
                            }
                        }

                        // 5. Remap Account History
                        if (historyArr != null) {
                            for (j in 0 until historyArr.length()) {
                                val obj = historyArr.getJSONObject(j)
                                if (obj.optInt("profileId", sourcePid) != sourcePid) continue
                                val oldAccId = obj.optInt("accountId", 0)
                                dao.insertAccountHistory(
                                    AccountHistory(
                                        id = 0,
                                        profileId = targetProfileId,
                                        accountId = accountIdMap[oldAccId] ?: 0,
                                        accountName = obj.optString("accountName", "Compte"),
                                        balance = obj.optDouble("balance", 0.0),
                                        date = obj.optString("date", ""),
                                        tranchesJson = if (obj.has("tranchesJson") && !obj.isNull("tranchesJson")) obj.getString("tranchesJson") else null
                                    )
                                )
                            }
                        }

                        // 6. Remap Transactions
                        if (txArr != null) {
                            val txList = mutableListOf<BankTransaction>()
                            for (j in 0 until txArr.length()) {
                                val obj = txArr.getJSONObject(j)
                                if (obj.optInt("profileId", sourcePid) != sourcePid) continue
                                val oldCatId = if (obj.has("categoryId") && !obj.isNull("categoryId")) obj.getInt("categoryId") else null
                                val mappedCatId = oldCatId?.let { categoryIdMap[it] }
                                txList.add(
                                    BankTransaction(
                                        id = 0,
                                        profileId = targetProfileId,
                                        date = obj.optString("date", ""),
                                        label = obj.optString("label", ""),
                                        amount = obj.optDouble("amount", 0.0),
                                        isDebit = obj.optBoolean("isDebit", true),
                                        categoryId = mappedCatId,
                                        isValidated = obj.optBoolean("isValidated", false),
                                        importedAtMonth = obj.optString("importedAtMonth", "")
                                    )
                                )
                            }
                            if (txList.isNotEmpty()) {
                                dao.insertTransactions(txList)
                            }
                        }

                        // 7. Remap Checking Balances
                        if (checkingArr != null) {
                            for (j in 0 until checkingArr.length()) {
                                val obj = checkingArr.getJSONObject(j)
                                if (obj.optInt("profileId", sourcePid) != sourcePid) continue
                                val monthKey = obj.optString("monthKey", "")
                                if (monthKey.isBlank()) continue
                                val endBalance = if (obj.has("endBalance") && !obj.isNull("endBalance")) obj.getDouble("endBalance") else null
                                val importedEndBalance = if (obj.has("importedEndBalance") && !obj.isNull("importedEndBalance")) obj.getDouble("importedEndBalance") else endBalance
                                dao.upsertCheckingBalance(
                                    CheckingBalance(
                                        monthKey = monthKey,
                                        profileId = targetProfileId,
                                        startBalance = if (obj.has("startBalance") && !obj.isNull("startBalance")) obj.getDouble("startBalance") else null,
                                        endBalance = endBalance,
                                        balanceDate = if (obj.has("balanceDate") && !obj.isNull("balanceDate")) obj.getString("balanceDate") else null,
                                        isValidatedMonth = obj.optBoolean("isValidatedMonth", false),
                                        importedEndBalance = importedEndBalance
                                    )
                                )
                            }
                        }
                    }

                    // 8. Collect Cards for targetProfileId
                    val pCardsObj = cardsByProfileObj?.optJSONObject(sourcePid.toString())
                        ?: if (profilesArr.length() == 1) legacyCardsObj else null
                    if (pCardsObj != null) {
                        val map = mutableMapOf<String, String>()
                        pCardsObj.keys().forEach { digits ->
                            map[digits] = pCardsObj.getString(digits)
                        }
                        if (map.isNotEmpty()) {
                            cardsToApply.add(targetProfileId to map)
                        }
                    }
                }
            }

            cardsToApply.forEach { (pid, map) ->
                map.forEach { (digits, cardName) ->
                    CardManager.setCardName(context, pid, digits, cardName)
                }
            }

            val total = replacedCount + addedCount
            if (total == 0) {
                return@withContext RestoreSnapshotResult(false, "Aucun profil sélectionné pour l'import.")
            }

            val summaryParts = buildList {
                if (addedCount > 0) add("$addedCount ajouté(s)")
                if (replacedCount > 0) add("$replacedCount mis à jour")
            }.joinToString(", ")

            RestoreSnapshotResult(
                success = true,
                message = "Import réussi ($summaryParts) !",
                firstProfileId = firstImportedProfileId
            )
        } catch (e: Exception) {
            RestoreSnapshotResult(false, "Fichier de sauvegarde invalide : ${e.localizedMessage}")
        }
    }

    /**
     * Restauration intégrale d'un snapshot Google Drive (remplace l'état complet de l'appareil
     * tout en préservant les `profileUid` de chaque profil).
     */
    suspend fun restoreFullBackup(
        database: AppDatabase,
        dao: BudgetDao,
        context: Context,
        jsonString: String,
        replaceAllExisting: Boolean = true
    ): RestoreSnapshotResult = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(jsonString)
            val profilesArr = root.optJSONArray("profiles")
            if (profilesArr == null || profilesArr.length() == 0) {
                return@withContext RestoreSnapshotResult(false, "Sauvegarde invalide : aucun profil trouvé.")
            }
            val isParamOnly = root.optBoolean("isParametersOnly", false)
            var firstRestoredPid: Int? = null

            database.withTransaction {
                if (replaceAllExisting && !isParamOnly) {
                    dao.clearAllUserData()
                }

                for (i in 0 until profilesArr.length()) {
                    val obj = profilesArr.getJSONObject(i)
                    val id = obj.optInt("id", 0)
                    val name = obj.getString("name")
                    val safetyMargin = obj.optDouble("safetyMargin", 0.1)
                    val isSetupComplete = obj.optBoolean("isSetupComplete", true)
                    val enableSavings = obj.optBoolean("enableSavings", true)
                    val enableGoals = enableSavings && obj.optBoolean("enableGoals", true)
                    val profileUid = obj.optString("profileUid", "").ifBlank { UUID.randomUUID().toString() }
                    val photoUri = when {
                        obj.has("photoUri") && !obj.isNull("photoUri") -> obj.getString("photoUri")
                        obj.has("avatarUri") && !obj.isNull("avatarUri") -> obj.getString("avatarUri")
                        else -> null
                    }
                    val insertedId = dao.upsertProfile(
                        UserProfile(
                            id = id,
                            name = name,
                            photoUri = photoUri,
                            safetyMargin = safetyMargin,
                            isSetupComplete = isSetupComplete,
                            enableSavings = enableSavings,
                            enableGoals = enableGoals,
                            profileUid = profileUid
                        )
                    ).toInt()
                    val resolvedPid = if (id > 0) id else insertedId
                    if (firstRestoredPid == null && isSetupComplete) {
                        firstRestoredPid = resolvedPid
                    }
                }

                val fallbackPid = firstRestoredPid ?: 1

                if (root.has("accounts")) {
                    val arr = root.getJSONArray("accounts")
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        dao.upsertAccount(
                            Account(
                                id = obj.optInt("id", 0),
                                profileId = obj.optInt("profileId", fallbackPid),
                                name = obj.getString("name"),
                                balance = obj.getDouble("balance"),
                                availabilityDate = if (obj.has("availabilityDate") && !obj.isNull("availabilityDate")) obj.getString("availabilityDate") else null,
                                tranchesJson = if (obj.has("tranchesJson") && !obj.isNull("tranchesJson")) obj.getString("tranchesJson") else null
                            )
                        )
                    }
                }

                if (root.has("account_history")) {
                    val arr = root.getJSONArray("account_history")
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        dao.insertAccountHistory(
                            AccountHistory(
                                id = obj.optInt("id", 0),
                                profileId = obj.optInt("profileId", fallbackPid),
                                accountId = obj.optInt("accountId", 0),
                                accountName = obj.optString("accountName", "Compte"),
                                balance = obj.optDouble("balance", 0.0),
                                date = obj.optString("date", ""),
                                tranchesJson = if (obj.has("tranchesJson") && !obj.isNull("tranchesJson")) obj.getString("tranchesJson") else null
                            )
                        )
                    }
                }

                if (root.has("goals")) {
                    val arr = root.getJSONArray("goals")
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        dao.upsertProjectGoal(
                            ProjectGoal(
                                id = obj.optInt("id", 0),
                                profileId = obj.optInt("profileId", fallbackPid),
                                name = obj.getString("name"),
                                targetAmount = obj.getDouble("targetAmount"),
                                currentAmount = obj.optDouble("currentAmount", 0.0),
                                emoji = obj.optString("emoji", "📌"),
                                targetDate = if (obj.has("targetDate") && !obj.isNull("targetDate")) obj.getString("targetDate") else null,
                                recurrence = if (obj.has("recurrence") && !obj.isNull("recurrence")) obj.getString("recurrence") else null
                            )
                        )
                    }
                }

                if (root.has("categories")) {
                    val arr = root.getJSONArray("categories")
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val categoryType = if (obj.has("categoryType")) obj.getString("categoryType") else "DEBIT"
                        val isDebitBudget = if (obj.has("isDebitBudget")) {
                            obj.getBoolean("isDebitBudget")
                        } else {
                            categoryType != "REVENUE" && categoryType != "CREDIT" && categoryType != "INCOME"
                        }
                        dao.insertCategory(
                            Category(
                                id = obj.optInt("id", 0),
                                profileId = obj.optInt("profileId", fallbackPid),
                                name = obj.getString("name"),
                                isSuperficial = obj.optBoolean("isSuperficial", false),
                                estimatedBudget = obj.optDouble("estimatedBudget", 0.0),
                                coefficient = obj.optDouble("coefficient", 1.0),
                                categoryType = categoryType,
                                isDebitBudget = isDebitBudget
                            )
                        )
                    }
                }

                if (root.has("rules")) {
                    val arr = root.getJSONArray("rules")
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        dao.upsertRule(
                            EmpiricalRule(
                                id = obj.optInt("id", 0),
                                profileId = obj.optInt("profileId", fallbackPid),
                                keyword = obj.getString("keyword"),
                                categoryId = obj.getInt("categoryId"),
                                occurrenceCount = obj.optInt("occurrenceCount", 1)
                            )
                        )
                    }
                }

                if (root.has("transactions")) {
                    val arr = root.getJSONArray("transactions")
                    val txList = mutableListOf<BankTransaction>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        txList.add(
                            BankTransaction(
                                id = obj.optInt("id", 0),
                                profileId = obj.optInt("profileId", fallbackPid),
                                date = obj.optString("date", ""),
                                label = obj.optString("label", ""),
                                amount = obj.optDouble("amount", 0.0),
                                isDebit = obj.optBoolean("isDebit", true),
                                categoryId = if (obj.has("categoryId") && !obj.isNull("categoryId")) obj.getInt("categoryId") else null,
                                isValidated = obj.optBoolean("isValidated", false),
                                importedAtMonth = obj.optString("importedAtMonth", "")
                            )
                        )
                    }
                    if (txList.isNotEmpty()) {
                        dao.insertTransactions(txList)
                    }
                }

                if (root.has("checking_balances")) {
                    val arr = root.getJSONArray("checking_balances")
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val monthKey = obj.optString("monthKey", "")
                        if (monthKey.isNotBlank()) {
                            val endBalance = if (obj.has("endBalance") && !obj.isNull("endBalance")) obj.getDouble("endBalance") else null
                            val importedEndBalance = if (obj.has("importedEndBalance") && !obj.isNull("importedEndBalance")) obj.getDouble("importedEndBalance") else endBalance
                            dao.upsertCheckingBalance(
                                CheckingBalance(
                                    monthKey = monthKey,
                                    profileId = obj.optInt("profileId", fallbackPid),
                                    startBalance = if (obj.has("startBalance") && !obj.isNull("startBalance")) obj.getDouble("startBalance") else null,
                                    endBalance = endBalance,
                                    balanceDate = if (obj.has("balanceDate") && !obj.isNull("balanceDate")) obj.getString("balanceDate") else null,
                                    isValidatedMonth = obj.optBoolean("isValidatedMonth", false),
                                    importedEndBalance = importedEndBalance
                                )
                            )
                        }
                    }
                }
            }

            if (root.has("cardsMapByProfile")) {
                val mapByProfileObj = root.getJSONObject("cardsMapByProfile")
                mapByProfileObj.keys().forEach { pidStr ->
                    val pidInt = pidStr.toIntOrNull() ?: 0
                    if (pidInt > 0) {
                        val cardsObj = mapByProfileObj.getJSONObject(pidStr)
                        cardsObj.keys().forEach { digits ->
                            CardManager.setCardName(context, pidInt, digits, cardsObj.getString(digits))
                        }
                    }
                }
            }

            if (root.has("cardsMap")) {
                val cardsObj = root.getJSONObject("cardsMap")
                val targetPid = firstRestoredPid ?: 1
                cardsObj.keys().forEach { digits ->
                    CardManager.setCardName(context, targetPid, digits, cardsObj.getString(digits))
                }
            }

            RestoreSnapshotResult(
                success = true,
                message = "Sauvegarde Google Drive restaurée avec succès !",
                firstProfileId = firstRestoredPid
            )
        } catch (e: Exception) {
            RestoreSnapshotResult(false, "Impossible de lire la sauvegarde Google Drive.")
        }
    }
}
