package com.example.data.remote

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.example.data.local.AppSettings
import com.example.data.local.DismissedRecommendationEntity
import com.example.data.local.MediaEntity
import com.example.data.local.MediaType
import com.example.data.local.SyncedAppPreferencesPayload
import com.example.data.local.UserStatus
import com.example.data.local.WatchedEpisodeEntity
import com.google.gson.annotations.SerializedName
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class GoogleUserProfile(
    val displayName: String,
    val emailAddress: String,
    val photoLink: String
)

data class GoogleDocsBackupPayload(
    @SerializedName("schemaVersion")
    val schemaVersion: Int = 3,
    @SerializedName("appId")
    val appId: String = "com.rzlabs.watched",
    @SerializedName("appName")
    val appName: String = "Media Tracker by RZ",
    @SerializedName("exportedAtEpochMs")
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    @SerializedName("exportedAtFormatted")
    val exportedAtFormatted: String = "",
    @SerializedName("totalRecords")
    val totalRecords: Int = 0,
    @SerializedName("preferences")
    val preferences: SyncedAppPreferencesPayload? = null,
    @SerializedName("records")
    val records: List<MediaEntity> = emptyList(),
    @SerializedName("watchedEpisodes")
    val watchedEpisodes: List<WatchedEpisodeEntity>? = emptyList(),
    @SerializedName("dismissedRecommendations")
    val dismissedRecommendations: List<DismissedRecommendationEntity>? = emptyList()
)

data class GoogleDocSyncResult(
    val documentId: String,
    val title: String,
    val syncedRecordCount: Int,
    val syncedAtEpochMs: Long,
    val documentUrl: String
)

data class GoogleDocRestoreResult(
    val documentId: String,
    val title: String,
    val payload: GoogleDocsBackupPayload,
    val documentUrl: String
)

sealed class TokenResolutionResult {
    data class Success(
        val accessToken: String,
        val email: String,
        val displayName: String,
        val photoUrl: String
    ) : TokenResolutionResult()

    data class NeedsConsentIntent(val consentIntent: Intent, val accountEmail: String) : TokenResolutionResult()
    data class Error(val message: String, val is403TestingMode: Boolean = false) : TokenResolutionResult()
}

/**
 * Serverless Two-Way Google Docs Live Sync & Cloud Backup Service
 * Uses Google Docs API v1 + Google Drive API v3 via OkHttp and Play Services Auth.
 * Stores both a clean human-readable report at the top of the Google Doc and a
 * machine-readable JSON block between ===APP_SYNC_JSON_START=== and ===APP_SYNC_JSON_END=== at the bottom.
 */
class GoogleDocsSyncService(context: Context) {

    private val appContext = context.applicationContext

    private val gson: Gson = GsonBuilder()
        .disableHtmlEscaping()
        .create()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    companion object {
        const val SCOPE_DOCUMENTS = "https://www.googleapis.com/auth/documents"
        const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"

        const val JSON_START_MARKER = "===APP_SYNC_JSON_START==="
        const val JSON_END_MARKER = "===APP_SYNC_JSON_END==="

        const val DEFAULT_DOC_TITLE = "Media Tracker by RZ — Cloud Backup"

        private const val DOCS_BASE_URL = "https://docs.googleapis.com/v1/documents"
        private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
        private const val DRIVE_ABOUT_URL = "https://www.googleapis.com/drive/v3/about"

        const val SERVER_CLIENT_ID = "119515780455-jo896ohk63udn3f0a73o3ab9e9vtd365.apps.googleusercontent.com"

        fun buildGoogleDocUrl(documentId: String): String {
            return "https://docs.google.com/document/d/${documentId.trim()}/edit"
        }

        /**
         * Extracts a clean Google Document ID from either a full Google Docs URL
         * (e.g., https://docs.google.com/document/d/1AbCdEfGhIjKlMnOpQrStUvWxYz/edit?usp=sharing)
         * or a raw Document ID string.
         */
        fun extractDocIdFromInput(rawInput: String): String {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) return ""
            val urlRegex = Regex("""/document/d/([a-zA-Z0-9_-]+)""")
            val match = urlRegex.find(trimmed)
            if (match != null && match.groupValues.size > 1) {
                return match.groupValues[1]
            }
            return trimmed
                .substringBefore("?")
                .substringBefore("#")
                .substringBefore("/")
                .trim()
        }
    }

    // =========================================================================
    // 1. OAuth2 Authentication, Fallback & Drive Profile Fetching
    // =========================================================================

    fun buildAuthorizationRequest(): AuthorizationRequest {
        return AuthorizationRequest.builder()
            .setRequestedScopes(
                listOf(
                    Scope(SCOPE_DOCUMENTS),
                    Scope(SCOPE_DRIVE_FILE)
                )
            )
            .build()
    }

    fun getGoogleSignInClient(): GoogleSignInClient {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
            .requestIdToken(SERVER_CLIENT_ID)
            .requestScopes(
                Scope(SCOPE_DOCUMENTS),
                Scope(SCOPE_DRIVE_FILE)
            )
            .build()
        return GoogleSignIn.getClient(appContext, gso)
    }

    /**
     * Fallback token acquisition using GoogleAuthUtil.getToken() for a signed-in GoogleSignInAccount
     * or email address, supporting account switching and explicit consent intents.
     */
    suspend fun fetchTokenWithGoogleAuthUtil(
        account: Account?,
        fallbackEmail: String? = null,
        fallbackDisplayName: String? = null,
        fallbackPhotoUrl: String? = null
    ): TokenResolutionResult = withContext(Dispatchers.IO) {
        val resolvedAccount = account
            ?: GoogleSignIn.getLastSignedInAccount(appContext)?.account
            ?: fallbackEmail?.takeIf { it.isNotBlank() }?.let { Account(it, "com.google") }

        if (resolvedAccount == null) {
            return@withContext TokenResolutionResult.Error(
                message = "No Google Account selected. Tap 'Switch / Sign In' to choose your Google account."
            )
        }

        val scopeString = "oauth2:$SCOPE_DOCUMENTS $SCOPE_DRIVE_FILE"
        try {
            val token = GoogleAuthUtil.getToken(appContext, resolvedAccount, scopeString)
            val profile = fetchDriveUserProfile(token).getOrNull()
            TokenResolutionResult.Success(
                accessToken = token,
                email = profile?.emailAddress?.ifBlank { resolvedAccount.name } ?: resolvedAccount.name,
                displayName = profile?.displayName?.ifBlank { fallbackDisplayName.orEmpty() }
                    ?: fallbackDisplayName.orEmpty().ifBlank { resolvedAccount.name.substringBefore("@") },
                photoUrl = profile?.photoLink?.ifBlank { fallbackPhotoUrl.orEmpty() }
                    ?: fallbackPhotoUrl.orEmpty()
            )
        } catch (recoverable: UserRecoverableAuthException) {
            val intent = recoverable.intent
            if (intent != null) {
                TokenResolutionResult.NeedsConsentIntent(
                    consentIntent = intent,
                    accountEmail = resolvedAccount.name
                )
            } else {
                TokenResolutionResult.Error(
                    message = "Additional Google Docs/Drive permission required: ${recoverable.localizedMessage}",
                    is403TestingMode = true
                )
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage.orEmpty()
            val is403 = msg.contains("403") ||
                msg.contains("access_denied", ignoreCase = true) ||
                msg.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true) ||
                msg.contains("restricted_client", ignoreCase = true)
            TokenResolutionResult.Error(
                message = "Google OAuth token error: ${msg.ifBlank { "Unable to authenticate with Google Docs API" }}",
                is403TestingMode = is403
            )
        }
    }

    suspend fun fetchTokenFromSignedInAccount(signInAccount: GoogleSignInAccount): TokenResolutionResult {
        return fetchTokenWithGoogleAuthUtil(
            account = signInAccount.account,
            fallbackEmail = signInAccount.email,
            fallbackDisplayName = signInAccount.displayName,
            fallbackPhotoUrl = signInAccount.photoUrl?.toString()
        )
    }

    /**
     * Clears any expired/stale access token in GoogleAuthUtil and silently acquires a fresh
     * OAuth2 access token using Identity.getAuthorizationClient, GoogleSignIn.silentSignIn,
     * and GoogleAuthUtil.getToken so the user does NOT have to re-select their Google account.
     */
    suspend fun invalidateAndRefreshToken(
        staleToken: String?,
        fallbackEmail: String? = null,
        fallbackDisplayName: String? = null,
        fallbackPhotoUrl: String? = null
    ): TokenResolutionResult = withContext(Dispatchers.IO) {
        if (!staleToken.isNullOrBlank()) {
            runCatching {
                GoogleAuthUtil.clearToken(appContext, staleToken.trim())
            }
        }

        // 1. Try silent authorization via Identity.getAuthorizationClient
        runCatching {
            val authResult = Tasks.await(
                Identity.getAuthorizationClient(appContext).authorize(buildAuthorizationRequest()),
                12,
                TimeUnit.SECONDS
            )
            if (!authResult.hasResolution() && !authResult.accessToken.isNullOrBlank()) {
                val newToken = authResult.accessToken!!.trim()
                val acct = authResult.toGoogleSignInAccount()
                val profile = fetchDriveUserProfile(newToken).getOrNull()
                return@withContext TokenResolutionResult.Success(
                    accessToken = newToken,
                    email = profile?.emailAddress?.ifBlank { acct?.email ?: fallbackEmail.orEmpty() }
                        ?: acct?.email ?: fallbackEmail.orEmpty(),
                    displayName = profile?.displayName?.ifBlank { acct?.displayName ?: fallbackDisplayName.orEmpty() }
                        ?: acct?.displayName ?: fallbackDisplayName.orEmpty(),
                    photoUrl = profile?.photoLink?.ifBlank { acct?.photoUrl?.toString() ?: fallbackPhotoUrl.orEmpty() }
                        ?: acct?.photoUrl?.toString() ?: fallbackPhotoUrl.orEmpty()
                )
            }
        }

        // 2. Try silentSignIn via GoogleSignInClient to refresh cached account session
        val silentAccount = runCatching {
            Tasks.await(getGoogleSignInClient().silentSignIn(), 10, TimeUnit.SECONDS)
        }.getOrNull()?.account

        // 3. Mint fresh token via GoogleAuthUtil for the saved email / account
        fetchTokenWithGoogleAuthUtil(
            account = silentAccount,
            fallbackEmail = fallbackEmail,
            fallbackDisplayName = fallbackDisplayName,
            fallbackPhotoUrl = fallbackPhotoUrl
        )
    }

    fun isAuthOrTokenExpiredError(error: Throwable): Boolean {
        val msg = error.localizedMessage.orEmpty()
        return msg.contains("HTTP 401") ||
            msg.contains("(401)") ||
            msg.contains("UNAUTHENTICATED", ignoreCase = true) ||
            msg.contains("Invalid Credentials", ignoreCase = true) ||
            msg.contains("authError", ignoreCase = true) ||
            msg.contains("Request had invalid authentication credentials", ignoreCase = true)
    }

    /**
     * Fetches and caches the user's Google profile photo URL, display name, and email address from:
     * GET https://www.googleapis.com/drive/v3/about?fields=user(displayName,emailAddress,photoLink)
     */
    suspend fun fetchDriveUserProfile(accessToken: String): Result<GoogleUserProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = DRIVE_ABOUT_URL.toHttpUrl().newBuilder()
                    .addQueryParameter("fields", "user(displayName,emailAddress,photoLink)")
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .addHeader("Authorization", "Bearer $accessToken")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IOException("Drive about API error (${response.code}): ${extractGoogleApiError(bodyStr)}")
                    }
                    val root = JsonParser.parseString(bodyStr).asJsonObject
                    val userObj = root.getAsJsonObject("user")
                    val displayName = userObj?.get("displayName")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                    val emailAddress = userObj?.get("emailAddress")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                    val photoLink = userObj?.get("photoLink")?.takeIf { !it.isJsonNull }?.asString.orEmpty()

                    GoogleUserProfile(
                        displayName = displayName.ifBlank { emailAddress.substringBefore("@") },
                        emailAddress = emailAddress,
                        photoLink = photoLink
                    )
                }
            }
        }

    // =========================================================================
    // 2. Dual-Format Google Doc Structure (Human-Readable Report + Machine JSON)
    // =========================================================================

    /**
     * Builds the complete dual-format Google Doc content:
     * - Top Section: Clean, human-readable formatted report of all app data
     *   (title, last synced timestamp, summary totals, and itemized records)
     * - Bottom Section: Machine-readable JSON backup payload wrapped between
     *   ===APP_SYNC_JSON_START=== and ===APP_SYNC_JSON_END===
     */
    fun buildDualFormatDocumentContent(
        items: List<MediaEntity>,
        settings: AppSettings,
        syncTimestampMs: Long = System.currentTimeMillis(),
        watchedEpisodes: List<WatchedEpisodeEntity> = emptyList(),
        dismissedRecommendations: List<DismissedRecommendationEntity> = emptyList()
    ): String {
        val dateFormat = SimpleDateFormat("MMMM d, yyyy 'at' h:mm:ss a z", Locale.US)
        val formattedDate = dateFormat.format(Date(syncTimestampMs))

        val totalCount = items.size
        val tvCount = items.count { it.parsedMediaType == MediaType.TV }
        val animeCount = items.count { it.parsedMediaType == MediaType.ANIME }
        val movieCount = items.count { it.isMovie }
        val totalEpisodesWatched = items.sumOf { it.watchedEpisodes }

        val watchingCount = items.count { it.parsedUserStatus == UserStatus.WATCHING }
        val completedCount = items.count { it.parsedUserStatus == UserStatus.COMPLETED }
        val planCount = items.count { it.parsedUserStatus == UserStatus.PLAN_TO_WATCH }
        val onHoldCount = items.count { it.parsedUserStatus == UserStatus.ON_HOLD }
        val droppedCount = items.count { it.parsedUserStatus == UserStatus.DROPPED }

        val ratedItems = items.filter { it.userRating > 0f }
        val meanScore = if (ratedItems.isNotEmpty()) {
            String.format(Locale.US, "%.2f / 10", ratedItems.map { it.userRating }.average())
        } else {
            "N/A"
        }

        val payload = GoogleDocsBackupPayload(
            schemaVersion = 3,
            appId = "com.rzlabs.watched",
            appName = "Media Tracker by RZ",
            exportedAtEpochMs = syncTimestampMs,
            exportedAtFormatted = formattedDate,
            totalRecords = items.size,
            preferences = settings.toSyncedPreferencesPayload(),
            records = items,
            watchedEpisodes = watchedEpisodes,
            dismissedRecommendations = dismissedRecommendations
        )
        val rawJsonPayload = gson.toJson(payload)

        return buildString {
            appendLine("======================================================================")
            appendLine("MEDIA TRACKER BY RZ — LIVE CLOUD VAULT & BACKUP REPORT")
            appendLine("======================================================================")
            appendLine("Last Synced: $formattedDate")
            if (settings.googleUserEmail.isNotBlank()) {
                appendLine("Account: ${settings.googleUserName.ifBlank { "Google User" }} <${settings.googleUserEmail}>")
            }
            appendLine("App Package: com.rzlabs.watched")
            appendLine()
            appendLine("----------------------------------------------------------------------")
            appendLine("1. SUMMARY TOTALS")
            appendLine("----------------------------------------------------------------------")
            appendLine("• Total Tracked Titles : $totalCount")
            appendLine("• Breakdown by Type    : TV Series ($tvCount) | Anime ($animeCount) | Movies ($movieCount)")
            appendLine("• Total Episodes Seen  : $totalEpisodesWatched episodes")
            appendLine("• Mean Personal Rating : $meanScore (${ratedItems.size} rated)")
            appendLine("• Status Breakdown     : Watching ($watchingCount) | Completed ($completedCount) | Plan to Watch ($planCount) | On Hold ($onHoldCount) | Dropped ($droppedCount)")
            appendLine()
            appendLine("----------------------------------------------------------------------")
            appendLine("2. ITEMIZED MEDIA RECORDS ($totalCount)")
            appendLine("----------------------------------------------------------------------")
            if (items.isEmpty()) {
                appendLine("(No titles currently in local vault.)")
            } else {
                items.sortedWith(
                    compareBy<MediaEntity> { it.parsedUserStatus.ordinal }
                        .thenByDescending { it.userRating }
                        .thenBy { it.title }
                ).forEachIndexed { index, item ->
                    val ratingLabel = if (item.userRating > 0f) {
                        String.format(Locale.US, "★ %.1f/10", item.userRating)
                    } else {
                        "Unrated"
                    }
                    val progressLabel = if (item.isMovie) {
                        if (item.parsedUserStatus == UserStatus.COMPLETED || item.watchedEpisodes >= 1) {
                            "Watched (1/1)"
                        } else {
                            "Unwatched (0/1)"
                        }
                    } else {
                        "Season ${item.currentSeason}/${item.totalSeasons.coerceAtLeast(1)} • Ep ${item.watchedEpisodes}/${item.totalEpisodes.coerceAtLeast(1)}"
                    }
                    appendLine("${index + 1}. ${item.title} [${item.parsedMediaType.displayName}] (TMDB #${item.tmdbId})")
                    appendLine("   Status: ${item.parsedUserStatus.displayName} | Progress: $progressLabel | Rating: $ratingLabel")
                    if (!item.releaseDate.isNullOrBlank() || item.genres.isNotBlank()) {
                        appendLine("   Release: ${item.releaseDate ?: "N/A"} | Genres: ${item.genres}")
                    }
                    if (item.userNotes.isNotBlank()) {
                        appendLine("   Notes: ${item.userNotes.replace("\n", " ")}")
                    }
                    appendLine()
                }
            }
            appendLine("----------------------------------------------------------------------")
            appendLine("3. MACHINE-READABLE CLOUD SYNC PAYLOAD (DO NOT EDIT BELOW THIS LINE)")
            appendLine("----------------------------------------------------------------------")
            appendLine(JSON_START_MARKER)
            appendLine(rawJsonPayload)
            appendLine(JSON_END_MARKER)
        }
    }

    /**
     * Pushes the entire local database and settings to Google Docs:
     * - If `existingDocId` is provided, clears and rewrites that Google Doc via
     *   `POST /v1/documents/{documentId}:batchUpdate` (falling back to creating a new Doc if 404).
     * - If `existingDocId` is blank, first checks Drive for an existing backup Google Doc,
     *   or creates a new Google Doc via `POST /v1/documents` and writes the dual-format content.
     */
    suspend fun syncToGoogleDoc(
        accessToken: String,
        items: List<MediaEntity>,
        settings: AppSettings,
        existingDocId: String = settings.syncedGoogleDocId,
        watchedEpisodes: List<WatchedEpisodeEntity> = emptyList(),
        dismissedRecommendations: List<DismissedRecommendationEntity> = emptyList(),
        allowEmptyOverwrite: Boolean = false
    ): Result<GoogleDocSyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = accessToken.trim()
            if (cleanToken.isEmpty()) {
                throw IllegalStateException("Google Access Token is empty. Please sign in with your Google Account.")
            }
            if (items.isEmpty() && !allowEmptyOverwrite) {
                throw IllegalStateException(
                    "Safety guard: Refused to overwrite Google Doc with 0 titles. Use Pull / Restore or Auto Restore first."
                )
            }

            val syncTimeMs = System.currentTimeMillis()
            val documentText = buildDualFormatDocumentContent(
                items = items,
                settings = settings,
                syncTimestampMs = syncTimeMs,
                watchedEpisodes = watchedEpisodes,
                dismissedRecommendations = dismissedRecommendations
            )

            var targetDocId = extractDocIdFromInput(existingDocId)
            var targetDocTitle = settings.syncedGoogleDocTitle.ifBlank { DEFAULT_DOC_TITLE }

            // If we have an existing Document ID, inspect it first to get its endIndex & title
            var existingEndIndex: Int? = null
            if (targetDocId.isNotBlank()) {
                val metaAttempt = fetchDocumentEndIndexAndTitle(cleanToken, targetDocId)
                if (metaAttempt != null) {
                    existingEndIndex = metaAttempt.first
                    targetDocTitle = metaAttempt.second.ifBlank { targetDocTitle }
                } else {
                    // Document was deleted or inaccessible (404) — reset so we create or discover a fresh one
                    targetDocId = ""
                }
            }

            // If no linked doc ID yet, try to find an existing backup doc on Drive before creating a new one
            if (targetDocId.isBlank()) {
                val discovered = findLatestBackupDocMetadataOnDrive(cleanToken)
                if (discovered != null) {
                    val metaAttempt = fetchDocumentEndIndexAndTitle(cleanToken, discovered.first)
                    if (metaAttempt != null) {
                        targetDocId = discovered.first
                        existingEndIndex = metaAttempt.first
                        targetDocTitle = metaAttempt.second.ifBlank { discovered.second }
                    }
                }
            }

            // Create a brand new Google Doc via POST /v1/documents if none exists
            if (targetDocId.isBlank()) {
                val created = createNewGoogleDoc(cleanToken, DEFAULT_DOC_TITLE)
                targetDocId = created.first
                targetDocTitle = created.second
                existingEndIndex = 2 // Newly created empty Google Doc has a single newline at index 1..2
            }

            // Clear and rewrite the Google Doc via POST /v1/documents/{documentId}:batchUpdate
            clearAndWriteGoogleDoc(
                accessToken = cleanToken,
                documentId = targetDocId,
                currentEndIndex = existingEndIndex ?: 2,
                fullContent = documentText
            )

            GoogleDocSyncResult(
                documentId = targetDocId,
                title = targetDocTitle,
                syncedRecordCount = items.size,
                syncedAtEpochMs = syncTimeMs,
                documentUrl = buildGoogleDocUrl(targetDocId)
            )
        }
    }

    /**
     * Creates a new Google Doc via `POST https://docs.googleapis.com/v1/documents`
     * Returns Pair(documentId, title).
     */
    private fun createNewGoogleDoc(accessToken: String, title: String): Pair<String, String> {
        val bodyJson = JsonObject().apply {
            addProperty("title", title)
        }
        val request = Request.Builder()
            .url(DOCS_BASE_URL)
            .addHeader("Authorization", "Bearer $accessToken")
            .addHeader("Content-Type", "application/json; charset=utf-8")
            .post(gson.toJson(bodyJson).toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val respBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(
                    "Google Docs create failed (HTTP ${response.code}): ${extractGoogleApiError(respBody)}"
                )
            }
            val json = JsonParser.parseString(respBody).asJsonObject
            val docId = json.get("documentId")?.asString
                ?: throw IOException("Google Docs API did not return a documentId.")
            val docTitle = json.get("title")?.asString ?: title
            return docId to docTitle
        }
    }

    /**
     * Fetches a Google Doc via `GET https://docs.googleapis.com/v1/documents/{documentId}`
     * and returns Pair(endIndex, title), or null if 404 Not Found.
     */
    private fun fetchDocumentEndIndexAndTitle(accessToken: String, documentId: String): Pair<Int, String>? {
        val request = Request.Builder()
            .url("$DOCS_BASE_URL/$documentId")
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (response.code == 404) {
                return null
            }
            val respBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(
                    "Failed to inspect Google Doc (HTTP ${response.code}): ${extractGoogleApiError(respBody)}"
                )
            }
            val root = JsonParser.parseString(respBody).asJsonObject
            val title = root.get("title")?.asString.orEmpty()
            val contentArray = root.getAsJsonObject("body")?.getAsJsonArray("content")
            var maxEndIndex = 2
            if (contentArray != null && contentArray.size() > 0) {
                val lastElement = contentArray.get(contentArray.size() - 1).asJsonObject
                maxEndIndex = lastElement.get("endIndex")?.asInt ?: 2
            }
            return maxEndIndex to title
        }
    }

    /**
     * Clears existing body content (if endIndex > 2) and inserts `fullContent` at index 1
     * using `POST https://docs.googleapis.com/v1/documents/{documentId}:batchUpdate`.
     */
    private fun clearAndWriteGoogleDoc(
        accessToken: String,
        documentId: String,
        currentEndIndex: Int,
        fullContent: String
    ) {
        val requestsArray = JsonArray()

        // Google Docs requires keeping the trailing newline at `currentEndIndex - 1`.
        if (currentEndIndex > 2) {
            val deleteRangeObj = JsonObject().apply {
                add("range", JsonObject().apply {
                    addProperty("startIndex", 1)
                    addProperty("endIndex", currentEndIndex - 1)
                })
            }
            requestsArray.add(JsonObject().apply {
                add("deleteContentRange", deleteRangeObj)
            })
        }

        val insertTextObj = JsonObject().apply {
            add("location", JsonObject().apply {
                addProperty("index", 1)
            })
            addProperty("text", fullContent)
        }
        requestsArray.add(JsonObject().apply {
            add("insertText", insertTextObj)
        })

        val batchPayload = JsonObject().apply {
            add("requests", requestsArray)
        }

        val request = Request.Builder()
            .url("$DOCS_BASE_URL/$documentId:batchUpdate")
            .addHeader("Authorization", "Bearer $accessToken")
            .addHeader("Content-Type", "application/json; charset=utf-8")
            .post(gson.toJson(batchPayload).toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val respBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(
                    "Google Docs batchUpdate failed (HTTP ${response.code}): ${extractGoogleApiError(respBody)}"
                )
            }
        }
    }

    // =========================================================================
    // 3. Two-Way Restore & 1-Tap Auto-Discovery
    // =========================================================================

    /**
     * Fetches the Google Doc via `GET https://docs.googleapis.com/v1/documents/{documentId}`,
     * extracts all paragraph text elements (`body.content` -> `paragraph.elements` -> `textRun.content`),
     * and parses the JSON payload between `===APP_SYNC_JSON_START===` and `===APP_SYNC_JSON_END===`.
     */
    suspend fun restoreFromGoogleDoc(
        accessToken: String,
        documentIdOrUrl: String
    ): Result<GoogleDocRestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = accessToken.trim()
            if (cleanToken.isEmpty()) {
                throw IllegalStateException("Google Access Token is empty. Please sign in first.")
            }
            val docId = extractDocIdFromInput(documentIdOrUrl)
            if (docId.isEmpty()) {
                throw IllegalArgumentException("Invalid Google Doc ID or URL.")
            }

            val request = Request.Builder()
                .url("$DOCS_BASE_URL/$docId")
                .addHeader("Authorization", "Bearer $cleanToken")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val respBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException(
                        "Unable to fetch Google Doc (HTTP ${response.code}): ${extractGoogleApiError(respBody)}"
                    )
                }

                val root = JsonParser.parseString(respBody).asJsonObject
                val docTitle = root.get("title")?.asString ?: DEFAULT_DOC_TITLE
                val fullText = extractPlainTextFromGoogleDocJson(root)
                val backupPayload = parseBackupPayloadFromDocText(fullText)

                GoogleDocRestoreResult(
                    documentId = docId,
                    title = docTitle,
                    payload = backupPayload,
                    documentUrl = buildGoogleDocUrl(docId)
                )
            }
        }
    }

    /**
     * 1-Tap Auto-Restore (Zero-Config Discovery):
     * Queries `GET https://www.googleapis.com/drive/v3/files?q=mimeType='application/vnd.google-apps.document' and trashed=false&orderBy=modifiedTime desc`
     * to find the latest backup Google Doc created by the app, extracts the JSON block between
     * `===APP_SYNC_JSON_START===` and `===APP_SYNC_JSON_END===`, and returns it for atomic Room restore.
     */
    suspend fun autoDiscoverAndRestoreFromDrive(
        accessToken: String
    ): Result<GoogleDocRestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = accessToken.trim()
            if (cleanToken.isEmpty()) {
                throw IllegalStateException("Please sign in with your Google Account first.")
            }

            val candidateDocs = listRecentGoogleDocsOnDrive(cleanToken)
            if (candidateDocs.isEmpty()) {
                throw IllegalStateException(
                    "No Google Docs backups found in your Google Drive. Tap 'Push to Docs' to create your first cloud backup!"
                )
            }

            // Prioritize docs whose title matches our app or contains "Media Tracker" / "RZ", then check others
            val sortedCandidates = candidateDocs.sortedByDescending { (_, title) ->
                title.contains("Media Tracker", ignoreCase = true) ||
                    title.contains("RZ", ignoreCase = true) ||
                    title.contains("Watched", ignoreCase = true)
            }

            var lastError: Throwable? = null
            for ((docId, _) in sortedCandidates) {
                val attempt = restoreFromGoogleDoc(cleanToken, docId)
                if (attempt.isSuccess) {
                    return@runCatching attempt.getOrThrow()
                } else {
                    lastError = attempt.exceptionOrNull()
                }
            }

            throw IllegalStateException(
                lastError?.localizedMessage
                    ?: "Found Google Docs in Drive, but none contained a valid $JSON_START_MARKER backup block."
            )
        }
    }

    private fun findLatestBackupDocMetadataOnDrive(accessToken: String): Pair<String, String>? {
        val docs = runCatching { listRecentGoogleDocsOnDrive(accessToken) }.getOrDefault(emptyList())
        return docs.firstOrNull { (_, name) ->
            name.equals(DEFAULT_DOC_TITLE, ignoreCase = true) ||
                name.contains("Media Tracker by RZ", ignoreCase = true) ||
                name.contains("Media_Tracker_by_RZ", ignoreCase = true)
        }
    }

    /**
     * Queries Google Drive API v3 for non-trashed Google Docs ordered by `modifiedTime desc`.
     * Exact query required: `mimeType='application/vnd.google-apps.document' and trashed=false`
     */
    private fun listRecentGoogleDocsOnDrive(accessToken: String): List<Pair<String, String>> {
        val url = DRIVE_FILES_URL.toHttpUrl().newBuilder()
            .addQueryParameter("q", "mimeType='application/vnd.google-apps.document' and trashed=false")
            .addQueryParameter("orderBy", "modifiedTime desc")
            .addQueryParameter("pageSize", "15")
            .addQueryParameter("fields", "files(id,name,modifiedTime)")
            .build()

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            val respBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(
                    "Google Drive search failed (HTTP ${response.code}): ${extractGoogleApiError(respBody)}"
                )
            }
            val root = JsonParser.parseString(respBody).asJsonObject
            val filesArray = root.getAsJsonArray("files") ?: return emptyList()
            val results = mutableListOf<Pair<String, String>>()
            for (elem in filesArray) {
                val obj = elem.asJsonObject
                val id = obj.get("id")?.asString.orEmpty()
                val name = obj.get("name")?.asString.orEmpty()
                if (id.isNotBlank()) {
                    results.add(id to name)
                }
            }
            return results
        }
    }

    /**
     * Extracts all paragraph text elements from a Google Docs API v1 `Document` JSON object.
     */
    fun extractPlainTextFromGoogleDocJson(documentRoot: JsonObject): String {
        val sb = StringBuilder()
        val contentArray = documentRoot
            .getAsJsonObject("body")
            ?.getAsJsonArray("content")
            ?: return ""

        for (structuralElement in contentArray) {
            val structObj = structuralElement.asJsonObject
            val paragraph = structObj.getAsJsonObject("paragraph") ?: continue
            val elements = paragraph.getAsJsonArray("elements") ?: continue
            for (elem in elements) {
                val textRun = elem.asJsonObject.getAsJsonObject("textRun") ?: continue
                val content = textRun.get("content")?.takeIf { !it.isJsonNull }?.asString
                if (content != null) {
                    sb.append(content)
                }
            }
        }
        return sb.toString()
    }

    /**
     * Parses the machine-readable JSON block wrapped between
     * `===APP_SYNC_JSON_START===` and `===APP_SYNC_JSON_END===`.
     */
    fun parseBackupPayloadFromDocText(fullDocText: String): GoogleDocsBackupPayload {
        val startIdx = fullDocText.indexOf(JSON_START_MARKER)
        val endIdx = fullDocText.indexOf(JSON_END_MARKER)

        if (startIdx == -1 || endIdx == -1 || endIdx <= startIdx) {
            throw IllegalStateException(
                "This Google Doc does not contain a valid $JSON_START_MARKER ... $JSON_END_MARKER backup payload."
            )
        }

        val rawJson = fullDocText
            .substring(startIdx + JSON_START_MARKER.length, endIdx)
            .trim()

        val rootElement = JsonParser.parseString(rawJson)
        if (!rootElement.isJsonObject) {
            throw IllegalStateException("Backup JSON payload is malformed.")
        }

        val obj = rootElement.asJsonObject
        return parsePayloadJsonObject(obj)
    }

    fun buildLocalJsonBackup(
        items: List<MediaEntity>,
        watchedEpisodes: List<WatchedEpisodeEntity>,
        dismissedRecommendations: List<DismissedRecommendationEntity>,
        settings: AppSettings
    ): String {
        val now = System.currentTimeMillis()
        val formattedDate = SimpleDateFormat("MMMM d, yyyy 'at' h:mm:ss a z", Locale.US).format(Date(now))
        val payload = GoogleDocsBackupPayload(
            schemaVersion = 3,
            appId = "com.rzlabs.watched",
            appName = "Media Tracker by RZ",
            exportedAtEpochMs = now,
            exportedAtFormatted = formattedDate,
            totalRecords = items.size,
            preferences = settings.toSyncedPreferencesPayload(),
            records = items,
            watchedEpisodes = watchedEpisodes,
            dismissedRecommendations = dismissedRecommendations
        )
        return gson.toJson(payload)
    }

    fun parseLocalJsonBackup(rawJson: String): GoogleDocsBackupPayload {
        val trimmed = rawJson.trim()
        if (trimmed.contains(JSON_START_MARKER)) {
            return parseBackupPayloadFromDocText(trimmed)
        }
        val rootElement = JsonParser.parseString(trimmed)
        if (!rootElement.isJsonObject) {
            throw IllegalStateException("Selected file is not a valid Media Tracker JSON backup.")
        }
        return parsePayloadJsonObject(rootElement.asJsonObject)
    }

    private fun parsePayloadJsonObject(obj: JsonObject): GoogleDocsBackupPayload {
        val parsed = gson.fromJson(obj, GoogleDocsBackupPayload::class.java)
        val safeRecords = parsed.records.orEmpty().map { it.normalized() }
        val safeEpisodes = parsed.watchedEpisodes.orEmpty().filter {
            it.mediaKey.isNotBlank() && it.seasonNumber >= 0 && it.episodeNumber > 0
        }
        val safeDismissed = parsed.dismissedRecommendations.orEmpty().filter {
            it.mediaKey.isNotBlank()
        }
        return parsed.copy(
            totalRecords = safeRecords.size,
            records = safeRecords,
            watchedEpisodes = safeEpisodes,
            dismissedRecommendations = safeDismissed
        )
    }

    private fun extractGoogleApiError(rawBody: String): String {
        if (rawBody.isBlank()) return "Empty response from Google API"
        return runCatching {
            val root = JsonParser.parseString(rawBody).asJsonObject
            val errObj = root.getAsJsonObject("error")
            val message = errObj?.get("message")?.asString
            val status = errObj?.get("status")?.asString
            when {
                !message.isNullOrBlank() && !status.isNullOrBlank() -> "$message ($status)"
                !message.isNullOrBlank() -> message
                else -> rawBody.take(180)
            }
        }.getOrDefault(rawBody.take(180))
    }
}
