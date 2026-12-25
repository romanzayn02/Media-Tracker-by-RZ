package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rz_watched_datastore")

enum class ThemePreference(val displayName: String) {
    DARK("Obsidian Dark"),
    LIGHT("Daylight Light"),
    SYSTEM("Follow System")
}

enum class LibrarySortOrder(val displayName: String) {
    RECENTLY_UPDATED("Recently Updated"),
    HIGHEST_RATED("Highest Rated"),
    TITLE_AZ("Title A–Z"),
    RELEASE_YEAR("Release Year"),
    PROGRESS_DESC("Most Progress"),
    WATCH_TIME_DESC("Most Time Logged")
}

data class SyncedAppPreferencesPayload(
    @SerializedName("themePreference")
    val themePreference: String = ThemePreference.DARK.name,
    @SerializedName("useDynamicColors")
    val useDynamicColors: Boolean = false,
    @SerializedName("compactCards")
    val compactCards: Boolean = false,
    @SerializedName("contentLanguage")
    val contentLanguage: String = "en-US",
    @SerializedName("includeAdult")
    val includeAdult: Boolean = false,
    @SerializedName("hideDocsAndTalkShows")
    val hideDocsAndTalkShows: Boolean = true,
    @SerializedName("hideKidsAndFamily")
    val hideKidsAndFamily: Boolean = true,
    @SerializedName("defaultAddStatus")
    val defaultAddStatus: String = UserStatus.PLAN_TO_WATCH.name,
    @SerializedName("autoCompleteOnMaxEpisodes")
    val autoCompleteOnMaxEpisodes: Boolean = true,
    @SerializedName("autoSyncGoogleDocs")
    val autoSyncGoogleDocs: Boolean = true,
    @SerializedName("episodeRemindersEnabled")
    val episodeRemindersEnabled: Boolean = true,
    @SerializedName("librarySortOrder")
    val librarySortOrder: String = LibrarySortOrder.RECENTLY_UPDATED.name,
    @SerializedName("geminiModel")
    val geminiModel: String = AppSettings.DEFAULT_GEMINI_MODEL
)

data class AppSettings(
    val themePreference: ThemePreference = ThemePreference.DARK,
    val useDynamicColors: Boolean = false,
    val compactCards: Boolean = false,
    val discoverPosterGridMode: Boolean = false,
    val customApiKey: String = "",
    val customBearerToken: String = "",
    val customGeminiApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val contentLanguage: String = "en-US",
    val includeAdult: Boolean = false,
    val hideDocsAndTalkShows: Boolean = true,
    val hideKidsAndFamily: Boolean = true,
    val defaultAddStatus: UserStatus = UserStatus.PLAN_TO_WATCH,
    val autoCompleteOnMaxEpisodes: Boolean = true,
    val episodeRemindersEnabled: Boolean = true,
    val librarySortOrder: LibrarySortOrder = LibrarySortOrder.RECENTLY_UPDATED,
    val lastNotifiedEpisodeKey: String = "",
    // Google Docs Live Sync & Cloud Backup settings
    val autoSyncGoogleDocs: Boolean = true,
    val syncedGoogleDocId: String = "",
    val syncedGoogleDocTitle: String = "",
    val hasPendingCloudSync: Boolean = false,
    val googleUserEmail: String = "",
    val googleUserName: String = "",
    val googleUserPhotoUrl: String = "",
    val googleAccessToken: String = "",
    val lastCloudSyncTime: Long = 0L
) {
    companion object {
        const val DEFAULT_API_KEY = "c56df31fea3b9a2b5fb8312a62284a5c"
        const val DEFAULT_BEARER_TOKEN =
            "eyJhbGciOiJIUzI1NiJ9.eyJhdWQiOiJjNTZkZjMxZmVhM2I5YTJiNWZiODMxMmE2MjI4NGE1YyIsIm5iZiI6MTc5MzAwNDA1My40NzYsInN1YiI6IjZhZGYxMjE1ZDU2NjY3ZTkwMTNmMmRlZCIsInNjb3BlcyI6WyJhcGlfcmVhZCJdLCJ2ZXJzaW9uIjoxfQ.dHUZ0I-cIuym73MPJrTqXDEoux9o_T418-YkS6pFVTs"
        const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
        const val DEFAULT_GOOGLE_DOC_TITLE = "Media Tracker by RZ — Cloud Backup"
    }

    val effectiveApiKey: String
        get() = customApiKey.trim().takeIf { it.isNotEmpty() }
            ?: BuildConfig.TMDB_API_KEY.takeIf { it.isNotBlank() }
            ?: DEFAULT_API_KEY

    val effectiveBearerToken: String
        get() = customBearerToken.trim().takeIf { it.isNotEmpty() }
            ?: BuildConfig.TMDB_BEARER_TOKEN.takeIf { it.isNotBlank() }
            ?: DEFAULT_BEARER_TOKEN

    val effectiveGeminiApiKey: String
        get() = customGeminiApiKey.trim().takeIf { it.isNotEmpty() }
            ?: BuildConfig.GEMINI_API_KEY.trim()

    val isUsingCustomCredentials: Boolean
        get() = customApiKey.isNotBlank() || customBearerToken.isNotBlank()

    val isUsingCustomGeminiKey: Boolean
        get() = customGeminiApiKey.isNotBlank()

    val hasGeminiKey: Boolean
        get() = effectiveGeminiApiKey.isNotBlank()

    val isGoogleSignedIn: Boolean
        get() = googleUserEmail.isNotBlank() || googleAccessToken.isNotBlank()

    val isGoogleDocLinked: Boolean
        get() = syncedGoogleDocId.isNotBlank()

    fun toSyncedPreferencesPayload(): SyncedAppPreferencesPayload = SyncedAppPreferencesPayload(
        themePreference = themePreference.name,
        useDynamicColors = useDynamicColors,
        compactCards = compactCards,
        contentLanguage = contentLanguage,
        includeAdult = includeAdult,
        hideDocsAndTalkShows = hideDocsAndTalkShows,
        hideKidsAndFamily = hideKidsAndFamily,
        defaultAddStatus = defaultAddStatus.name,
        autoCompleteOnMaxEpisodes = autoCompleteOnMaxEpisodes,
        autoSyncGoogleDocs = autoSyncGoogleDocs,
        episodeRemindersEnabled = episodeRemindersEnabled,
        librarySortOrder = librarySortOrder.name,
        geminiModel = geminiModel
    )
}

class SettingsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.dataStore
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("com.rzlabs.watched.prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val stateLock = Any()

    private val _settingsFlow = MutableStateFlow(loadInitialSettingsFromCache())
    val settingsFlow: StateFlow<AppSettings> = _settingsFlow.asStateFlow()

    init {
        // Perform a ONE-SHOT initial hydration from DataStore ONLY if the local mirror prefs
        // have never been written yet (avoids continuous collection overwriting newer edits!).
        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            scope.launch {
                val snapshot = runCatching { dataStore.data.first() }.getOrNull() ?: return@launch
                val hydrated = synchronized(stateLock) {
                    val current = _settingsFlow.value
                    val themeStr = snapshot[PREF_THEME] ?: current.themePreference.name
                    val statusStr = snapshot[PREF_DEFAULT_STATUS] ?: current.defaultAddStatus.name
                    val sortStr = snapshot[PREF_LIBRARY_SORT_ORDER] ?: current.librarySortOrder.name
                    val merged = current.copy(
                        themePreference = runCatching { ThemePreference.valueOf(themeStr) }
                            .getOrDefault(ThemePreference.DARK),
                        useDynamicColors = snapshot[PREF_DYNAMIC_COLORS] ?: current.useDynamicColors,
                        compactCards = snapshot[PREF_COMPACT_CARDS] ?: current.compactCards,
                        discoverPosterGridMode = snapshot[PREF_DISCOVER_POSTER_GRID] ?: current.discoverPosterGridMode,
                        customApiKey = snapshot[PREF_CUSTOM_API_KEY] ?: current.customApiKey,
                        customBearerToken = snapshot[PREF_CUSTOM_BEARER] ?: current.customBearerToken,
                        customGeminiApiKey = snapshot[PREF_CUSTOM_GEMINI_KEY] ?: current.customGeminiApiKey,
                        geminiModel = snapshot[PREF_GEMINI_MODEL]?.takeIf { it.isNotBlank() } ?: current.geminiModel,
                        contentLanguage = snapshot[PREF_LANGUAGE] ?: current.contentLanguage,
                        includeAdult = snapshot[PREF_INCLUDE_ADULT] ?: current.includeAdult,
                        hideDocsAndTalkShows = snapshot[PREF_HIDE_DOCS_TALK] ?: current.hideDocsAndTalkShows,
                        hideKidsAndFamily = snapshot[PREF_HIDE_KIDS_FAMILY] ?: current.hideKidsAndFamily,
                        defaultAddStatus = runCatching { UserStatus.valueOf(statusStr) }
                            .getOrDefault(UserStatus.PLAN_TO_WATCH),
                        autoCompleteOnMaxEpisodes = snapshot[PREF_AUTO_COMPLETE] ?: current.autoCompleteOnMaxEpisodes,
                        episodeRemindersEnabled = snapshot[PREF_EPISODE_REMINDERS] ?: current.episodeRemindersEnabled,
                        librarySortOrder = runCatching { LibrarySortOrder.valueOf(sortStr) }
                            .getOrDefault(LibrarySortOrder.RECENTLY_UPDATED),
                        lastNotifiedEpisodeKey = snapshot[PREF_LAST_NOTIFIED_EP] ?: current.lastNotifiedEpisodeKey,
                        autoSyncGoogleDocs = snapshot[PREF_AUTO_SYNC_GOOGLE_DOCS] ?: current.autoSyncGoogleDocs,
                        syncedGoogleDocId = snapshot[PREF_SYNCED_GOOGLE_DOC_ID] ?: current.syncedGoogleDocId,
                        syncedGoogleDocTitle = snapshot[PREF_SYNCED_GOOGLE_DOC_TITLE] ?: current.syncedGoogleDocTitle,
                        hasPendingCloudSync = snapshot[PREF_HAS_PENDING_CLOUD_SYNC] ?: current.hasPendingCloudSync,
                        googleUserEmail = snapshot[PREF_GOOGLE_USER_EMAIL] ?: current.googleUserEmail,
                        googleUserName = snapshot[PREF_GOOGLE_USER_NAME] ?: current.googleUserName,
                        googleUserPhotoUrl = snapshot[PREF_GOOGLE_USER_PHOTO] ?: current.googleUserPhotoUrl,
                        googleAccessToken = snapshot[PREF_GOOGLE_ACCESS_TOKEN] ?: current.googleAccessToken,
                        lastCloudSyncTime = snapshot[PREF_LAST_SYNC_TIME] ?: current.lastCloudSyncTime
                    )
                    if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
                        _settingsFlow.value = merged
                        writeMirrorPrefs(merged)
                    }
                    _settingsFlow.value
                }
                persistDataStore(hydrated)
            }
        }
    }

    private fun loadInitialSettingsFromCache(): AppSettings {
        val themeStr = prefs.getString(KEY_THEME, ThemePreference.DARK.name) ?: ThemePreference.DARK.name
        val theme = runCatching { ThemePreference.valueOf(themeStr) }.getOrDefault(ThemePreference.DARK)
        val statusStr = prefs.getString(KEY_DEFAULT_STATUS, UserStatus.PLAN_TO_WATCH.name)
            ?: UserStatus.PLAN_TO_WATCH.name
        val defaultStatus = runCatching { UserStatus.valueOf(statusStr) }.getOrDefault(UserStatus.PLAN_TO_WATCH)
        val sortStr = prefs.getString(KEY_LIBRARY_SORT_ORDER, LibrarySortOrder.RECENTLY_UPDATED.name)
            ?: LibrarySortOrder.RECENTLY_UPDATED.name
        val sortOrder = runCatching { LibrarySortOrder.valueOf(sortStr) }
            .getOrDefault(LibrarySortOrder.RECENTLY_UPDATED)

        return AppSettings(
            themePreference = theme,
            useDynamicColors = prefs.getBoolean(KEY_DYNAMIC_COLORS, false),
            compactCards = prefs.getBoolean(KEY_COMPACT_CARDS, false),
            discoverPosterGridMode = prefs.getBoolean(KEY_DISCOVER_POSTER_GRID, false),
            customApiKey = prefs.getString(KEY_CUSTOM_API_KEY, "") ?: "",
            customBearerToken = prefs.getString(KEY_CUSTOM_BEARER, "") ?: "",
            customGeminiApiKey = prefs.getString(KEY_CUSTOM_GEMINI_KEY, "") ?: "",
            geminiModel = prefs.getString(KEY_GEMINI_MODEL, AppSettings.DEFAULT_GEMINI_MODEL)
                ?.takeIf { it.isNotBlank() } ?: AppSettings.DEFAULT_GEMINI_MODEL,
            contentLanguage = prefs.getString(KEY_LANGUAGE, "en-US") ?: "en-US",
            includeAdult = prefs.getBoolean(KEY_INCLUDE_ADULT, false),
            hideDocsAndTalkShows = prefs.getBoolean(KEY_HIDE_DOCS_TALK, true),
            hideKidsAndFamily = prefs.getBoolean(KEY_HIDE_KIDS_FAMILY, true),
            defaultAddStatus = defaultStatus,
            autoCompleteOnMaxEpisodes = prefs.getBoolean(KEY_AUTO_COMPLETE, true),
            episodeRemindersEnabled = prefs.getBoolean(KEY_EPISODE_REMINDERS, true),
            librarySortOrder = sortOrder,
            lastNotifiedEpisodeKey = prefs.getString(KEY_LAST_NOTIFIED_EP, "") ?: "",
            autoSyncGoogleDocs = prefs.getBoolean(KEY_AUTO_SYNC_GOOGLE_DOCS, true),
            syncedGoogleDocId = prefs.getString(KEY_SYNCED_GOOGLE_DOC_ID, "") ?: "",
            syncedGoogleDocTitle = prefs.getString(KEY_SYNCED_GOOGLE_DOC_TITLE, "") ?: "",
            hasPendingCloudSync = prefs.getBoolean(KEY_HAS_PENDING_CLOUD_SYNC, false),
            googleUserEmail = prefs.getString(KEY_GOOGLE_EMAIL, "") ?: "",
            googleUserName = prefs.getString(KEY_GOOGLE_NAME, "") ?: "",
            googleUserPhotoUrl = prefs.getString(KEY_GOOGLE_PHOTO, "") ?: "",
            googleAccessToken = prefs.getString(KEY_GOOGLE_ACCESS_TOKEN, "") ?: "",
            lastCloudSyncTime = prefs.getLong(KEY_LAST_SYNC_TIME, 0L)
        )
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings): AppSettings {
        val updated = synchronized(stateLock) {
            val next = transform(_settingsFlow.value)
            _settingsFlow.value = next
            writeMirrorPrefs(next)
            next
        }
        scope.launch {
            persistDataStore(updated)
        }
        return updated
    }

    private fun writeMirrorPrefs(updated: AppSettings) {
        prefs.edit()
            .putBoolean(KEY_INITIALIZED, true)
            .putString(KEY_THEME, updated.themePreference.name)
            .putBoolean(KEY_DYNAMIC_COLORS, updated.useDynamicColors)
            .putBoolean(KEY_COMPACT_CARDS, updated.compactCards)
            .putBoolean(KEY_DISCOVER_POSTER_GRID, updated.discoverPosterGridMode)
            .putString(KEY_CUSTOM_API_KEY, updated.customApiKey.trim())
            .putString(KEY_CUSTOM_BEARER, updated.customBearerToken.trim())
            .putString(KEY_CUSTOM_GEMINI_KEY, updated.customGeminiApiKey.trim())
            .putString(KEY_GEMINI_MODEL, updated.geminiModel.ifBlank { AppSettings.DEFAULT_GEMINI_MODEL })
            .putString(KEY_LANGUAGE, updated.contentLanguage)
            .putBoolean(KEY_INCLUDE_ADULT, updated.includeAdult)
            .putBoolean(KEY_HIDE_DOCS_TALK, updated.hideDocsAndTalkShows)
            .putBoolean(KEY_HIDE_KIDS_FAMILY, updated.hideKidsAndFamily)
            .putString(KEY_DEFAULT_STATUS, updated.defaultAddStatus.name)
            .putBoolean(KEY_AUTO_COMPLETE, updated.autoCompleteOnMaxEpisodes)
            .putBoolean(KEY_EPISODE_REMINDERS, updated.episodeRemindersEnabled)
            .putString(KEY_LIBRARY_SORT_ORDER, updated.librarySortOrder.name)
            .putString(KEY_LAST_NOTIFIED_EP, updated.lastNotifiedEpisodeKey)
            .putBoolean(KEY_AUTO_SYNC_GOOGLE_DOCS, updated.autoSyncGoogleDocs)
            .putString(KEY_SYNCED_GOOGLE_DOC_ID, updated.syncedGoogleDocId.trim())
            .putString(KEY_SYNCED_GOOGLE_DOC_TITLE, updated.syncedGoogleDocTitle.trim())
            .putBoolean(KEY_HAS_PENDING_CLOUD_SYNC, updated.hasPendingCloudSync)
            .putString(KEY_GOOGLE_EMAIL, updated.googleUserEmail)
            .putString(KEY_GOOGLE_NAME, updated.googleUserName)
            .putString(KEY_GOOGLE_PHOTO, updated.googleUserPhotoUrl)
            .putString(KEY_GOOGLE_ACCESS_TOKEN, updated.googleAccessToken)
            .putLong(KEY_LAST_SYNC_TIME, updated.lastCloudSyncTime)
            .apply()
    }

    private suspend fun persistDataStore(updated: AppSettings) {
        writeMutex.withLock {
            runCatching {
                dataStore.edit { preferences ->
                    preferences[PREF_THEME] = updated.themePreference.name
                    preferences[PREF_DYNAMIC_COLORS] = updated.useDynamicColors
                    preferences[PREF_COMPACT_CARDS] = updated.compactCards
                    preferences[PREF_DISCOVER_POSTER_GRID] = updated.discoverPosterGridMode
                    preferences[PREF_CUSTOM_API_KEY] = updated.customApiKey.trim()
                    preferences[PREF_CUSTOM_BEARER] = updated.customBearerToken.trim()
                    preferences[PREF_CUSTOM_GEMINI_KEY] = updated.customGeminiApiKey.trim()
                    preferences[PREF_GEMINI_MODEL] = updated.geminiModel.ifBlank { AppSettings.DEFAULT_GEMINI_MODEL }
                    preferences[PREF_LANGUAGE] = updated.contentLanguage
                    preferences[PREF_INCLUDE_ADULT] = updated.includeAdult
                    preferences[PREF_HIDE_DOCS_TALK] = updated.hideDocsAndTalkShows
                    preferences[PREF_HIDE_KIDS_FAMILY] = updated.hideKidsAndFamily
                    preferences[PREF_DEFAULT_STATUS] = updated.defaultAddStatus.name
                    preferences[PREF_AUTO_COMPLETE] = updated.autoCompleteOnMaxEpisodes
                    preferences[PREF_EPISODE_REMINDERS] = updated.episodeRemindersEnabled
                    preferences[PREF_LIBRARY_SORT_ORDER] = updated.librarySortOrder.name
                    preferences[PREF_LAST_NOTIFIED_EP] = updated.lastNotifiedEpisodeKey
                    preferences[PREF_AUTO_SYNC_GOOGLE_DOCS] = updated.autoSyncGoogleDocs
                    preferences[PREF_SYNCED_GOOGLE_DOC_ID] = updated.syncedGoogleDocId.trim()
                    preferences[PREF_SYNCED_GOOGLE_DOC_TITLE] = updated.syncedGoogleDocTitle.trim()
                    preferences[PREF_HAS_PENDING_CLOUD_SYNC] = updated.hasPendingCloudSync
                    preferences[PREF_GOOGLE_USER_EMAIL] = updated.googleUserEmail
                    preferences[PREF_GOOGLE_USER_NAME] = updated.googleUserName
                    preferences[PREF_GOOGLE_USER_PHOTO] = updated.googleUserPhotoUrl
                    preferences[PREF_GOOGLE_ACCESS_TOKEN] = updated.googleAccessToken
                    preferences[PREF_LAST_SYNC_TIME] = updated.lastCloudSyncTime
                }
            }
        }
    }

    fun applyRestoredPreferences(payload: SyncedAppPreferencesPayload) {
        updateSettings { current ->
            current.copy(
                themePreference = runCatching { ThemePreference.valueOf(payload.themePreference) }
                    .getOrDefault(current.themePreference),
                useDynamicColors = payload.useDynamicColors,
                compactCards = payload.compactCards,
                contentLanguage = payload.contentLanguage.ifBlank { current.contentLanguage },
                includeAdult = payload.includeAdult,
                hideDocsAndTalkShows = payload.hideDocsAndTalkShows,
                hideKidsAndFamily = payload.hideKidsAndFamily,
                defaultAddStatus = runCatching { UserStatus.valueOf(payload.defaultAddStatus) }
                    .getOrDefault(current.defaultAddStatus),
                autoCompleteOnMaxEpisodes = payload.autoCompleteOnMaxEpisodes,
                autoSyncGoogleDocs = payload.autoSyncGoogleDocs,
                episodeRemindersEnabled = payload.episodeRemindersEnabled,
                librarySortOrder = runCatching { LibrarySortOrder.valueOf(payload.librarySortOrder) }
                    .getOrDefault(current.librarySortOrder),
                geminiModel = payload.geminiModel.ifBlank { current.geminiModel }
            )
        }
    }

    fun resetApiCredentials(): AppSettings = updateSettings {
        it.copy(customApiKey = "", customBearerToken = "")
    }

    companion object {
        private const val KEY_INITIALIZED = "mirror_prefs_initialized_v3"
        private const val KEY_THEME = "theme_preference"
        private const val KEY_DYNAMIC_COLORS = "use_dynamic_colors"
        private const val KEY_COMPACT_CARDS = "compact_cards"
        private const val KEY_DISCOVER_POSTER_GRID = "discover_poster_grid_mode"
        private const val KEY_CUSTOM_API_KEY = "custom_api_key"
        private const val KEY_CUSTOM_BEARER = "custom_bearer_token"
        private const val KEY_CUSTOM_GEMINI_KEY = "custom_gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_LANGUAGE = "content_language"
        private const val KEY_INCLUDE_ADULT = "include_adult"
        private const val KEY_HIDE_DOCS_TALK = "hide_docs_talk_shows"
        private const val KEY_HIDE_KIDS_FAMILY = "hide_kids_and_family"
        private const val KEY_DEFAULT_STATUS = "default_add_status"
        private const val KEY_AUTO_COMPLETE = "auto_complete_max_ep"
        private const val KEY_EPISODE_REMINDERS = "episode_reminders_enabled"
        private const val KEY_LIBRARY_SORT_ORDER = "library_sort_order"
        private const val KEY_LAST_NOTIFIED_EP = "last_notified_episode_key"
        private const val KEY_AUTO_SYNC_GOOGLE_DOCS = "auto_sync_google_docs"
        private const val KEY_SYNCED_GOOGLE_DOC_ID = "synced_google_doc_id"
        private const val KEY_SYNCED_GOOGLE_DOC_TITLE = "synced_google_doc_title"
        private const val KEY_HAS_PENDING_CLOUD_SYNC = "has_pending_cloud_sync"
        private const val KEY_GOOGLE_EMAIL = "google_user_email"
        private const val KEY_GOOGLE_NAME = "google_user_name"
        private const val KEY_GOOGLE_PHOTO = "google_user_photo_url"
        private const val KEY_GOOGLE_ACCESS_TOKEN = "google_access_token"
        private const val KEY_LAST_SYNC_TIME = "last_cloud_sync_time"

        private val PREF_THEME = stringPreferencesKey(KEY_THEME)
        private val PREF_DYNAMIC_COLORS = booleanPreferencesKey(KEY_DYNAMIC_COLORS)
        private val PREF_COMPACT_CARDS = booleanPreferencesKey(KEY_COMPACT_CARDS)
        private val PREF_DISCOVER_POSTER_GRID = booleanPreferencesKey(KEY_DISCOVER_POSTER_GRID)
        private val PREF_CUSTOM_API_KEY = stringPreferencesKey(KEY_CUSTOM_API_KEY)
        private val PREF_CUSTOM_BEARER = stringPreferencesKey(KEY_CUSTOM_BEARER)
        private val PREF_CUSTOM_GEMINI_KEY = stringPreferencesKey(KEY_CUSTOM_GEMINI_KEY)
        private val PREF_GEMINI_MODEL = stringPreferencesKey(KEY_GEMINI_MODEL)
        private val PREF_LANGUAGE = stringPreferencesKey(KEY_LANGUAGE)
        private val PREF_INCLUDE_ADULT = booleanPreferencesKey(KEY_INCLUDE_ADULT)
        private val PREF_HIDE_DOCS_TALK = booleanPreferencesKey(KEY_HIDE_DOCS_TALK)
        private val PREF_HIDE_KIDS_FAMILY = booleanPreferencesKey(KEY_HIDE_KIDS_FAMILY)
        private val PREF_DEFAULT_STATUS = stringPreferencesKey(KEY_DEFAULT_STATUS)
        private val PREF_AUTO_COMPLETE = booleanPreferencesKey(KEY_AUTO_COMPLETE)
        private val PREF_EPISODE_REMINDERS = booleanPreferencesKey(KEY_EPISODE_REMINDERS)
        private val PREF_LIBRARY_SORT_ORDER = stringPreferencesKey(KEY_LIBRARY_SORT_ORDER)
        private val PREF_LAST_NOTIFIED_EP = stringPreferencesKey(KEY_LAST_NOTIFIED_EP)
        private val PREF_AUTO_SYNC_GOOGLE_DOCS = booleanPreferencesKey(KEY_AUTO_SYNC_GOOGLE_DOCS)
        private val PREF_SYNCED_GOOGLE_DOC_ID = stringPreferencesKey(KEY_SYNCED_GOOGLE_DOC_ID)
        private val PREF_SYNCED_GOOGLE_DOC_TITLE = stringPreferencesKey(KEY_SYNCED_GOOGLE_DOC_TITLE)
        private val PREF_HAS_PENDING_CLOUD_SYNC = booleanPreferencesKey(KEY_HAS_PENDING_CLOUD_SYNC)
        private val PREF_GOOGLE_USER_EMAIL = stringPreferencesKey(KEY_GOOGLE_EMAIL)
        private val PREF_GOOGLE_USER_NAME = stringPreferencesKey(KEY_GOOGLE_NAME)
        private val PREF_GOOGLE_USER_PHOTO = stringPreferencesKey(KEY_GOOGLE_PHOTO)
        private val PREF_GOOGLE_ACCESS_TOKEN = stringPreferencesKey(KEY_GOOGLE_ACCESS_TOKEN)
        private val PREF_LAST_SYNC_TIME = longPreferencesKey(KEY_LAST_SYNC_TIME)
    }
}
