package com.example.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

enum class DriveBackupKind {
    RECENT,
    MONTHLY,
    MANUAL,
    PRE_RESTORE
}

data class DriveBackupEntry(
    val id: String,
    val name: String,
    val modifiedTimeIso: String,
    val sizeBytes: Long,
    val kind: DriveBackupKind = DriveBackupKind.RECENT,
    val monthKey: String? = null
)

sealed class DriveAuthResult {
    data class Authorized(val accessToken: String) : DriveAuthResult()
    data class NeedsResolution(val pendingIntent: PendingIntent) : DriveAuthResult()
    data class Error(val message: String) : DriveAuthResult()
}

sealed class DriveApiResult<out T> {
    data class Success<T>(val data: T) : DriveApiResult<T>()
    data object Unauthorized : DriveApiResult<Nothing>()
    data class Error(val message: String) : DriveApiResult<Nothing>()
}

/**
 * Gère l'autorisation Google OAuth (AuthorizationClient) et la rotation des sauvegardes
 * dans l'espace applicatif Google Drive (`appDataFolder`) :
 * - 2 sauvegardes récentes (2 derniers jours d'activité)
 * - 2 sauvegardes mensuelles (dernier état de chacun des 2 derniers mois écoulés)
 * - 1 sauvegarde manuelle (remplace automatiquement la précédente manuelle)
 * - 1 filet de sécurité « Avant restauration »
 */
object GoogleDriveBackupManager {

    const val SCOPE_DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
    const val SCOPE_USERINFO_EMAIL = "https://www.googleapis.com/auth/userinfo.email"

    private const val FILE_PREFIX = "monbudget_"
    private const val DAILY_BACKUP_PREFIX = "monbudget_backup_"
    private const val BACKUP_EXT = ".monbudget"
    private const val MANUAL_BACKUP_FILE_NAME = "monbudget_manual.monbudget"
    private const val PRE_RESTORE_BACKUP_FILE_NAME = "monbudget_pre_restore.monbudget"

    const val MAX_RECENT_DAILY_BACKUPS = 2
    const val MAX_PAST_MONTHLY_BACKUPS = 2

    private const val PREFS_NAME = "drive_backup_prefs"
    private const val KEY_CONNECTED = "is_connected"
    private const val KEY_EMAIL = "account_email"
    private const val KEY_AUTO_BACKUP = "auto_backup_enabled"
    private const val KEY_LAST_BACKUP_MS = "last_backup_ms"

    private val SAFE_DRIVE_FILE_ID = Regex("^[A-Za-z0-9_-]{5,128}$")
    private val DAILY_FILE_REGEX = Regex("^monbudget_backup_(\\d{4}-\\d{2}-\\d{2})\\.monbudget$")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val requestedScopes = listOf(
        Scope(SCOPE_DRIVE_APPDATA),
        Scope(SCOPE_USERINFO_EMAIL)
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isConnected(context: Context): Boolean = prefs(context).getBoolean(KEY_CONNECTED, false)

    fun getSavedEmail(context: Context): String? = prefs(context).getString(KEY_EMAIL, null)

    fun isAutoBackupEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO_BACKUP, true)

    fun getLastBackupTimestampMs(context: Context): Long? {
        val v = prefs(context).getLong(KEY_LAST_BACKUP_MS, -1L)
        return if (v > 0L) v else null
    }

    fun saveConnectionState(context: Context, connected: Boolean, email: String?) {
        prefs(context).edit().apply {
            putBoolean(KEY_CONNECTED, connected)
            if (email != null) putString(KEY_EMAIL, email) else remove(KEY_EMAIL)
            if (!connected) remove(KEY_LAST_BACKUP_MS)
        }.apply()
    }

    fun saveAutoBackupEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_BACKUP, enabled).apply()
    }

    fun saveLastBackupTimestampMs(context: Context, timestampMs: Long) {
        prefs(context).edit().putLong(KEY_LAST_BACKUP_MS, timestampMs).apply()
    }

    suspend fun authorize(context: Context): DriveAuthResult = suspendCancellableCoroutine { cont ->
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(requestedScopes)
            .build()

        Identity.getAuthorizationClient(context.applicationContext)
            .authorize(request)
            .addOnSuccessListener { result ->
                if (!cont.isActive) return@addOnSuccessListener
                val pending = result.pendingIntent
                val token = result.accessToken
                when {
                    result.hasResolution() && pending != null ->
                        cont.resume(DriveAuthResult.NeedsResolution(pending))
                    !token.isNullOrBlank() ->
                        cont.resume(DriveAuthResult.Authorized(token))
                    else ->
                        cont.resume(DriveAuthResult.Error("Impossible d'obtenir l'autorisation Google Drive."))
                }
            }
            .addOnFailureListener { e ->
                if (!cont.isActive) return@addOnFailureListener
                val msg = mapAuthExceptionMessage(e)
                cont.resume(DriveAuthResult.Error(msg))
            }
    }

    fun extractTokenFromIntent(context: Context, data: Intent?): DriveAuthResult {
        if (data == null) {
            return DriveAuthResult.Error("Autorisation Google Drive annulée.")
        }
        return try {
            val result = Identity.getAuthorizationClient(context.applicationContext)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                DriveAuthResult.Authorized(token)
            } else {
                DriveAuthResult.Error("Jeton Google Drive indisponible.")
            }
        } catch (e: ApiException) {
            DriveAuthResult.Error(mapAuthExceptionMessage(e))
        } catch (e: Exception) {
            DriveAuthResult.Error("Erreur lors de la connexion Google Drive.")
        }
    }

    suspend fun clearToken(context: Context, token: String) = withContext(Dispatchers.IO) {
        runCatching {
            GoogleAuthUtil.clearToken(context.applicationContext, token)
        }
        Unit
    }

    private fun mapAuthExceptionMessage(e: Exception): String {
        val code = (e as? ApiException)?.statusCode
        return when (code) {
            10 -> "Configuration OAuth Android manquante dans Google Cloud (empreinte SHA-1)."
            12501, 16 -> "Connexion Google annulée."
            7 -> "Connexion réseau requise pour accéder à Google Drive."
            else -> "Connexion Google Drive impossible (code ${code ?: "?"})."
        }
    }

    fun buildTodayBackupFileName(now: Date = Date()): String {
        val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
        return "$DAILY_BACKUP_PREFIX$dayKey$BACKUP_EXT"
    }

    private fun currentMonthKey(now: Date = Date()): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(now)

    private fun extractDailyDateKey(fileName: String): String? =
        DAILY_FILE_REGEX.matchEntire(fileName)?.groupValues?.getOrNull(1)

    private fun classifyEntry(
        id: String,
        name: String,
        modifiedTimeIso: String,
        sizeBytes: Long,
        currentMonth: String
    ): DriveBackupEntry? {
        return when {
            name == MANUAL_BACKUP_FILE_NAME -> DriveBackupEntry(
                id = id,
                name = name,
                modifiedTimeIso = modifiedTimeIso,
                sizeBytes = sizeBytes,
                kind = DriveBackupKind.MANUAL
            )
            name == PRE_RESTORE_BACKUP_FILE_NAME -> DriveBackupEntry(
                id = id,
                name = name,
                modifiedTimeIso = modifiedTimeIso,
                sizeBytes = sizeBytes,
                kind = DriveBackupKind.PRE_RESTORE
            )
            else -> {
                val dateKey = extractDailyDateKey(name) ?: return null
                val monthKey = dateKey.substring(0, 7)
                val kind = if (monthKey < currentMonth) {
                    DriveBackupKind.MONTHLY
                } else {
                    DriveBackupKind.RECENT
                }
                DriveBackupEntry(
                    id = id,
                    name = name,
                    modifiedTimeIso = modifiedTimeIso,
                    sizeBytes = sizeBytes,
                    kind = kind,
                    monthKey = monthKey
                )
            }
        }
    }

    suspend fun fetchAccountEmail(accessToken: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://www.googleapis.com/oauth2/v3/userinfo")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                val json = JSONObject(body)
                json.optString("email", "").takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    suspend fun listBackups(
        accessToken: String,
        now: Date = Date()
    ): DriveApiResult<List<DriveBackupEntry>> =
        withContext(Dispatchers.IO) {
            try {
                val query = URLEncoder.encode(
                    "name contains '$FILE_PREFIX' and trashed = false",
                    "UTF-8"
                )
                val fields = URLEncoder.encode("files(id,name,modifiedTime,size)", "UTF-8")
                val orderBy = URLEncoder.encode("modifiedTime desc", "UTF-8")
                val url = "https://www.googleapis.com/drive/v3/files" +
                    "?spaces=appDataFolder&q=$query&fields=$fields&orderBy=$orderBy&pageSize=30"

                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()

                val curMonth = currentMonthKey(now)
                httpClient.newCall(request).execute().use { response ->
                    if (response.code == 401) return@withContext DriveApiResult.Unauthorized
                    if (!response.isSuccessful) {
                        return@withContext DriveApiResult.Error("Erreur Google Drive (${response.code}).")
                    }
                    val raw = response.body?.string() ?: "{}"
                    val arr = JSONObject(raw).optJSONArray("files") ?: JSONArray()
                    val items = mutableListOf<DriveBackupEntry>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val id = obj.optString("id", "")
                        val name = obj.optString("name", "")
                        if (!SAFE_DRIVE_FILE_ID.matches(id)) continue
                        val entry = classifyEntry(
                            id = id,
                            name = name,
                            modifiedTimeIso = obj.optString("modifiedTime", ""),
                            sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L,
                            currentMonth = curMonth
                        )
                        if (entry != null) {
                            items.add(entry)
                        }
                    }
                    DriveApiResult.Success(items.sortedByDescending { it.modifiedTimeIso })
                }
            } catch (e: Exception) {
                DriveApiResult.Error("Impossible de contacter Google Drive.")
            }
        }

    /**
     * Envoie la sauvegarde automatique dans l'emplacement du jour (`monbudget_backup_YYYY-MM-DD.monbudget`),
     * puis applique la rétention :
     * - 2 sauvegardes récentes (2 derniers jours d'activité)
     * - 2 sauvegardes mensuelles (dernier état des 2 derniers mois écoulés)
     * Ne touche jamais aux sauvegardes manuelles ni au filet « Avant restauration ».
     */
    suspend fun uploadDailyBackup(
        accessToken: String,
        jsonContent: String,
        now: Date = Date()
    ): DriveApiResult<List<DriveBackupEntry>> = withContext(Dispatchers.IO) {
        val todayFileName = buildTodayBackupFileName(now)
        val existingListResult = listBackups(accessToken, now)
        if (existingListResult is DriveApiResult.Unauthorized) return@withContext DriveApiResult.Unauthorized
        if (existingListResult is DriveApiResult.Error) return@withContext existingListResult

        val existingBackups = (existingListResult as DriveApiResult.Success).data
        val todayEntry = existingBackups.firstOrNull { it.name == todayFileName }

        val uploadResult = if (todayEntry != null) {
            updateBackupContent(accessToken, todayEntry.id, jsonContent)
        } else {
            createBackupFile(accessToken, todayFileName, jsonContent)
        }

        if (uploadResult is DriveApiResult.Unauthorized) return@withContext DriveApiResult.Unauthorized
        if (uploadResult is DriveApiResult.Error) return@withContext uploadResult

        val refreshedResult = listBackups(accessToken, now)
        if (refreshedResult !is DriveApiResult.Success) return@withContext refreshedResult

        val allAfterUpload = refreshedResult.data
        val dailyPatternEntries = allAfterUpload.filter { extractDailyDateKey(it.name) != null }
        val nonDailyEntries = allAfterUpload.filter { extractDailyDateKey(it.name) == null }

        // Deduplicate by dateKey (keep newest modifiedTime per day)
        val byDateKey = dailyPatternEntries
            .sortedWith(
                compareByDescending<DriveBackupEntry> { extractDailyDateKey(it.name) ?: "" }
                    .thenByDescending { it.modifiedTimeIso }
            )
            .groupBy { extractDailyDateKey(it.name) ?: "" }

        val uniqueDailySorted = byDateKey.values.mapNotNull { it.firstOrNull() }
            .sortedWith(
                compareByDescending<DriveBackupEntry> { extractDailyDateKey(it.name) ?: "" }
                    .thenByDescending { it.modifiedTimeIso }
            )

        // 1. Keep the 2 most recent daily backups
        val recentKeep = uniqueDailySorted.take(MAX_RECENT_DAILY_BACKUPS)

        // 2. Keep the latest backup of each of the 2 most recent past months
        val curMonth = currentMonthKey(now)
        val monthlyKeep = uniqueDailySorted
            .filter { entry ->
                val mk = entry.monthKey ?: extractDailyDateKey(entry.name)?.substring(0, 7)
                mk != null && mk < curMonth
            }
            .groupBy { it.monthKey ?: extractDailyDateKey(it.name)!!.substring(0, 7) }
            .entries
            .sortedByDescending { it.key }
            .take(MAX_PAST_MONTHLY_BACKUPS)
            .mapNotNull { (_, entriesInMonth) -> entriesInMonth.firstOrNull() }

        val keepIds = (recentKeep + monthlyKeep).map { it.id }.toSet()
        val toDelete = dailyPatternEntries.filter { it.id !in keepIds }
        toDelete.forEach { oldEntry ->
            deleteBackupFile(accessToken, oldEntry.id)
        }

        val keptDaily = dailyPatternEntries.filter { it.id in keepIds }
        val finalSorted = (keptDaily + nonDailyEntries).sortedByDescending { it.modifiedTimeIso }
        DriveApiResult.Success(finalSorted)
    }

    /**
     * Enregistre une sauvegarde manuelle dédiée (`monbudget_manual.monbudget`),
     * en remplaçant automatiquement la précédente sauvegarde manuelle.
     */
    suspend fun uploadManualBackup(
        accessToken: String,
        jsonContent: String,
        now: Date = Date()
    ): DriveApiResult<List<DriveBackupEntry>> =
        uploadSingleSlotBackup(accessToken, MANUAL_BACKUP_FILE_NAME, jsonContent, now)

    /**
     * Enregistre le filet de sécurité « Avant restauration » (`monbudget_pre_restore.monbudget`),
     * en remplaçant automatiquement le précédent filet de sécurité.
     */
    suspend fun uploadPreRestoreBackup(
        accessToken: String,
        jsonContent: String,
        now: Date = Date()
    ): DriveApiResult<List<DriveBackupEntry>> =
        uploadSingleSlotBackup(accessToken, PRE_RESTORE_BACKUP_FILE_NAME, jsonContent, now)

    private suspend fun uploadSingleSlotBackup(
        accessToken: String,
        fileName: String,
        jsonContent: String,
        now: Date
    ): DriveApiResult<List<DriveBackupEntry>> = withContext(Dispatchers.IO) {
        val existingListResult = listBackups(accessToken, now)
        if (existingListResult is DriveApiResult.Unauthorized) return@withContext DriveApiResult.Unauthorized
        if (existingListResult is DriveApiResult.Error) return@withContext existingListResult

        val existingMatches = (existingListResult as DriveApiResult.Success).data
            .filter { it.name == fileName }
            .sortedByDescending { it.modifiedTimeIso }

        val primary = existingMatches.firstOrNull()
        val uploadResult = if (primary != null) {
            updateBackupContent(accessToken, primary.id, jsonContent)
        } else {
            createBackupFile(accessToken, fileName, jsonContent)
        }

        if (uploadResult is DriveApiResult.Unauthorized) return@withContext DriveApiResult.Unauthorized
        if (uploadResult is DriveApiResult.Error) return@withContext uploadResult

        // Remove any stray duplicate files sharing the same single-slot name
        if (existingMatches.size > 1) {
            existingMatches.drop(1).forEach { dup ->
                deleteBackupFile(accessToken, dup.id)
            }
        }

        listBackups(accessToken, now)
    }

    private fun updateBackupContent(
        accessToken: String,
        fileId: String,
        jsonContent: String
    ): DriveApiResult<Unit> {
        if (!SAFE_DRIVE_FILE_ID.matches(fileId)) {
            return DriveApiResult.Error("Identifiant de sauvegarde invalide.")
        }
        return try {
            val url = "https://www.googleapis.com/upload/drive/v3/files/$fileId?uploadType=media"
            val body = jsonContent.toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .patch(body)
                .build()
            httpClient.newCall(request).execute().use { response ->
                when {
                    response.code == 401 -> DriveApiResult.Unauthorized
                    response.isSuccessful -> DriveApiResult.Success(Unit)
                    else -> DriveApiResult.Error("Échec de la mise à jour Drive (${response.code}).")
                }
            }
        } catch (e: Exception) {
            DriveApiResult.Error("Erreur réseau lors de la sauvegarde Drive.")
        }
    }

    private fun createBackupFile(
        accessToken: String,
        fileName: String,
        jsonContent: String
    ): DriveApiResult<Unit> {
        return try {
            val boundary = "monbudget_${System.currentTimeMillis()}"
            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("parents", JSONArray().put("appDataFolder"))
                put("mimeType", "application/json")
            }.toString()

            val multipartPayload = buildString {
                append("--").append(boundary).append("\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metadataJson).append("\r\n")
                append("--").append(boundary).append("\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(jsonContent).append("\r\n")
                append("--").append(boundary).append("--")
            }

            val body = multipartPayload.toRequestBody("multipart/related; boundary=$boundary".toMediaType())
            val request = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
                .header("Authorization", "Bearer $accessToken")
                .post(body)
                .build()

            httpClient.newCall(request).execute().use { response ->
                when {
                    response.code == 401 -> DriveApiResult.Unauthorized
                    response.isSuccessful -> DriveApiResult.Success(Unit)
                    else -> DriveApiResult.Error("Échec de l'envoi Drive (${response.code}).")
                }
            }
        } catch (e: Exception) {
            DriveApiResult.Error("Erreur réseau lors de l'envoi sur Drive.")
        }
    }

    private fun deleteBackupFile(accessToken: String, fileId: String) {
        if (!SAFE_DRIVE_FILE_ID.matches(fileId)) return
        runCatching {
            val request = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            httpClient.newCall(request).execute().close()
        }
    }

    suspend fun downloadBackup(accessToken: String, fileId: String): DriveApiResult<String> =
        withContext(Dispatchers.IO) {
            if (!SAFE_DRIVE_FILE_ID.matches(fileId)) {
                return@withContext DriveApiResult.Error("Identifiant de sauvegarde invalide.")
            }
            try {
                val request = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    when {
                        response.code == 401 -> DriveApiResult.Unauthorized
                        response.isSuccessful -> {
                            val text = response.body?.string()
                            if (text.isNullOrBlank()) {
                                DriveApiResult.Error("La sauvegarde Drive est vide.")
                            } else {
                                DriveApiResult.Success(text)
                            }
                        }
                        else -> DriveApiResult.Error("Impossible de télécharger la sauvegarde (${response.code}).")
                    }
                }
            } catch (e: Exception) {
                DriveApiResult.Error("Erreur réseau lors de la restauration Drive.")
            }
        }
}
