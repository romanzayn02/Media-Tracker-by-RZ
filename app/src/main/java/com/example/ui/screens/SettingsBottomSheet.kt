package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.local.AppSettings
import com.example.data.local.MediaEntity
import com.example.data.local.ThemePreference
import com.example.data.local.UserStatus
import com.example.data.remote.GeminiRecommendationService
import com.example.data.remote.GoogleDocsSyncService
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.ApiConnectionTestState
import com.example.ui.viewmodel.CloudSyncUiState
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.common.api.ApiException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsBottomSheet(
    settings: AppSettings,
    apiTestState: ApiConnectionTestState,
    geminiTestState: ApiConnectionTestState = ApiConnectionTestState(),
    cloudSyncState: CloudSyncUiState,
    allLibraryItems: List<MediaEntity>,
    dismissedCount: Int = 0,
    localBackupMessage: String? = null,
    googleDocsSyncService: GoogleDocsSyncService,
    onDismiss: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onDynamicColorsChange: (Boolean) -> Unit,
    onCompactCardsChange: (Boolean) -> Unit,
    onDefaultStatusChange: (UserStatus) -> Unit,
    onAutoCompleteChange: (Boolean) -> Unit,
    onEpisodeRemindersChange: (Boolean) -> Unit = {},
    onTriggerReminderCheckNow: () -> Unit = {},
    onLanguageChange: (String) -> Unit,
    onIncludeAdultChange: (Boolean) -> Unit,
    onHideDocsAndTalkShowsChange: (Boolean) -> Unit = {},
    onHideKidsAndFamilyChange: (Boolean) -> Unit = {},
    onClearDismissedRecommendations: () -> Unit = {},
    onSaveApiCredentials: (String, String) -> Unit,
    onResetApiCredentials: () -> Unit,
    onTestApiConnection: (String, String) -> Unit,
    onSaveGeminiSettings: (String, String) -> Unit = { _, _ -> },
    onTestGeminiConnection: (String, String) -> Unit = { _, _ -> },
    onExportJsonBackup: (Uri) -> Unit = {},
    onImportJsonBackup: (Uri) -> Unit = {},
    onClearCompleted: () -> Unit,
    onWipeAll: () -> Unit,
    onGoogleIdentityAuthorized: (accessToken: String, email: String, name: String, photoUrl: String) -> Unit,
    onGoogleSignInAccountResult: (GoogleSignInAccount) -> Unit,
    onConsentIntentCompleted: (String?) -> Unit,
    onGoogleAuthError: (String, Boolean) -> Unit,
    onToggle403Helper: () -> Unit,
    onDisconnectGoogleAccount: () -> Unit,
    onToggleAutoSyncGoogleDocs: (Boolean) -> Unit,
    onPushToGoogleDocs: () -> Unit,
    onPullFromGoogleDocs: () -> Unit,
    onAutoRestoreFromGoogleDocs: () -> Unit,
    onLinkExistingGoogleDoc: (String) -> Unit
) {
    val context = LocalContext.current

    // Expandable panel states (collapsed by default for a super clean, organized Settings screen)
    var expandDocsAdvanced by remember { mutableStateOf(false) }
    var expandGeminiPanel by remember { mutableStateOf(false) }
    var expandTmdbPanel by remember { mutableStateOf(false) }
    var expandLanguagePanel by remember { mutableStateOf(false) }
    var showManualTokenInput by remember { mutableStateOf(false) }

    // Form inputs
    var customApiKeyInput by remember(settings.customApiKey) { mutableStateOf(settings.customApiKey) }
    var customBearerInput by remember(settings.customBearerToken) { mutableStateOf(settings.customBearerToken) }
    var tmdbSavedNotice by remember { mutableStateOf(false) }
    var customGeminiKeyInput by remember(settings.customGeminiApiKey) { mutableStateOf(settings.customGeminiApiKey) }
    var selectedGeminiModel by remember(settings.geminiModel) { mutableStateOf(settings.geminiModel) }
    var geminiSavedNotice by remember { mutableStateOf(false) }
    var googleDocLinkInput by remember(settings.syncedGoogleDocId) { mutableStateOf(settings.syncedGoogleDocId) }
    var manualAccessTokenInput by remember { mutableStateOf("") }

    // Dialog & feedback state
    var showClearDoneDialog by remember { mutableStateOf(false) }
    var showWipeAllDialog by remember { mutableStateOf(false) }
    var copiedMessage by remember { mutableStateOf<String?>(null) }
    var copied403Notice by remember { mutableStateOf(false) }

    val formattedLastSync = remember(settings.lastCloudSyncTime) {
        if (settings.lastCloudSyncTime > 0L) {
            SimpleDateFormat("MMM d · h:mm a", Locale.US).format(Date(settings.lastCloudSyncTime))
        } else "Never synced"
    }

    val availableLanguages = remember {
        listOf(
            "en-US" to "English (US)",
            "ja-JP" to "Japanese",
            "ko-KR" to "Korean",
            "es-ES" to "Spanish",
            "fr-FR" to "French",
            "de-DE" to "German"
        )
    }
    val currentLanguageLabel = availableLanguages.find { it.first == settings.contentLanguage }?.second ?: settings.contentLanguage
    val currentModelLabel = GeminiRecommendationService.SUPPORTED_MODELS.find { it.id == settings.geminiModel }?.label ?: settings.geminiModel

    val teal = sakugaTeal()
    val gold = sakugaGold()
    val emerald = sakugaEmerald()
    val coral = sakugaCoral()
    val primary = MaterialTheme.colorScheme.primary

    // Launchers
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> onEpisodeRemindersChange(granted) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportJsonBackup(uri) }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportJsonBackup(uri) }

    val recoverableConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) onConsentIntentCompleted(settings.googleUserEmail)
        else onGoogleAuthError("Google Docs permission consent was cancelled.", true)
    }

    LaunchedEffect(cloudSyncState.pendingConsentIntent) {
        cloudSyncState.pendingConsentIntent?.let { recoverableConsentLauncher.launch(it) }
    }

    val googleSignInFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(activityResult.data)
        try {
            val account = task.getResult(ApiException::class.java)
            if (account != null) onGoogleSignInAccountResult(account)
            else onGoogleAuthError("No Google Account returned.", false)
        } catch (apiEx: ApiException) {
            val code = apiEx.statusCode
            val lastAccount = GoogleSignIn.getLastSignedInAccount(context)
            if (lastAccount != null) onGoogleSignInAccountResult(lastAccount)
            else onGoogleAuthError("Google Sign-In error (code $code): ${apiEx.localizedMessage ?: "Check 403 helper"}", code == 10 || code == 12500 || code == 8)
        } catch (e: Exception) {
            onGoogleAuthError("Google Sign-In failed: ${e.localizedMessage ?: "Unknown error"}", false)
        }
    }

    fun launchGoogleSignInFallbackPicker() {
        val signInClient = googleDocsSyncService.getGoogleSignInClient()
        signInClient.signOut().addOnCompleteListener {
            googleSignInFallbackLauncher.launch(signInClient.signInIntent)
        }
    }

    val identityAuthorizeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        try {
            val authResult = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(activityResult.data)
            val token = authResult.accessToken
            if (!token.isNullOrBlank()) {
                val acct = authResult.toGoogleSignInAccount()
                onGoogleIdentityAuthorized(token, acct?.email.orEmpty(), acct?.displayName.orEmpty(), acct?.photoUrl?.toString().orEmpty())
            } else launchGoogleSignInFallbackPicker()
        } catch (_: Exception) {
            launchGoogleSignInFallbackPicker()
        }
    }

    fun startGoogleAuth(forcePicker: Boolean) {
        if (forcePicker) {
            launchGoogleSignInFallbackPicker()
            return
        }
        Identity.getAuthorizationClient(context)
            .authorize(googleDocsSyncService.buildAuthorizationRequest())
            .addOnSuccessListener { authResult ->
                if (authResult.hasResolution()) {
                    val pi = authResult.pendingIntent
                    if (pi != null) identityAuthorizeLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                    else launchGoogleSignInFallbackPicker()
                } else {
                    val token = authResult.accessToken
                    if (!token.isNullOrBlank()) {
                        val acct = authResult.toGoogleSignInAccount()
                        onGoogleIdentityAuthorized(token, acct?.email.orEmpty(), acct?.displayName.orEmpty(), acct?.photoUrl?.toString().orEmpty())
                    } else launchGoogleSignInFallbackPicker()
                }
            }
            .addOnFailureListener { launchGoogleSignInFallbackPicker() }
    }

    // Confirmation Dialogs
    if (showClearDoneDialog) {
        AlertDialog(
            onDismissRequest = { showClearDoneDialog = false },
            title = { Text("Clear Completed Titles?") },
            text = { Text("Removes all titles marked Completed from your local library.") },
            confirmButton = {
                TextButton(
                    onClick = { showClearDoneDialog = false; onClearCompleted() },
                    colors = ButtonDefaults.textButtonColors(contentColor = coral)
                ) { Text("Clear Completed") }
            },
            dismissButton = { TextButton(onClick = { showClearDoneDialog = false }) { Text("Cancel") } }
        )
    }

    if (showWipeAllDialog) {
        AlertDialog(
            onDismissRequest = { showWipeAllDialog = false },
            title = { Text("Wipe Entire Library?") },
            text = { Text("Permanently removes all ${allLibraryItems.size} tracked items and episode checklists from this device.") },
            confirmButton = {
                TextButton(
                    onClick = { showWipeAllDialog = false; onWipeAll() },
                    colors = ButtonDefaults.textButtonColors(contentColor = coral)
                ) { Text("Wipe Everything") }
            },
            dismissButton = { TextButton(onClick = { showWipeAllDialog = false }) { Text("Cancel") } }
        )
    }

    NonSwipeableModalSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("settings_bottom_sheet")
    ) {
        ExpressiveSheetTopBar(
            title = "Settings",
            subtitle = "Media Tracker by RZ · v2.0",
            onBack = onDismiss
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = UiTokens.PagePadding)
                .padding(top = 12.dp, bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // =====================================================================
            // GROUP 1: CLOUD SYNC & BACKUP
            // =====================================================================
            SettingsGroup(label = "Cloud Sync & Backup") {
                // Account Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (settings.isGoogleSignedIn) emerald.copy(alpha = 0.16f) else primary.copy(alpha = 0.14f))
                        ) {
                            if (settings.googleUserPhotoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = settings.googleUserPhotoUrl,
                                    contentDescription = "Google Avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(44.dp).clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = if (settings.isGoogleSignedIn) Icons.Default.CloudDone else Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    tint = if (settings.isGoogleSignedIn) emerald else primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = settings.googleUserName.ifBlank { if (settings.isGoogleSignedIn) "Google Connected" else "Google Docs Sync" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (settings.isGoogleSignedIn) {
                                    "${settings.googleUserEmail.ifBlank { "Signed in" }} · $formattedLastSync"
                                } else {
                                    "Sign in to sync your library"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    SakugaImpactButton(
                        text = if (settings.isGoogleSignedIn) "Switch" else "Sign In",
                        onClick = { startGoogleAuth(forcePicker = settings.isGoogleSignedIn) },
                        isLoading = cloudSyncState.isAuthenticating,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        height = 36.dp,
                        cornerRadius = UiTokens.ButtonCorner,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.testTag("google_switch_sign_in_button")
                    )
                }

                // Live sync status banner (only when relevant)
                AnimatedVisibility(visible = cloudSyncState.statusMessage != null || settings.hasPendingCloudSync) {
                    val msg = cloudSyncState.statusMessage ?: "Offline edits queued for sync."
                    val bannerColor = if (cloudSyncState.isError) coral else if (settings.hasPendingCloudSync) gold else teal
                    Surface(
                        color = sakugaTintedSurface(bannerColor, 0.12f),
                        shape = UiTokens.ButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (cloudSyncState.isSyncing || cloudSyncState.isRestoring || cloudSyncState.isAuthenticating) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = bannerColor)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(msg, style = MaterialTheme.typography.bodySmall, color = bannerColor, modifier = Modifier.weight(1f))
                            if ((cloudSyncState.isError || settings.hasPendingCloudSync) && settings.isGoogleSignedIn && !cloudSyncState.isSyncing) {
                                TextButton(onClick = onPushToGoogleDocs, modifier = Modifier.testTag("retry_sync_banner_button")) {
                                    Text("Retry", color = bannerColor)
                                }
                            }
                        }
                    }
                }

                // Primary Cloud Action Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SakugaImpactButton(
                        text = "Auto Restore",
                        icon = Icons.Default.CloudDownload,
                        onClick = onAutoRestoreFromGoogleDocs,
                        enabled = !cloudSyncState.isSyncing && !cloudSyncState.isRestoring,
                        height = 38.dp,
                        cornerRadius = UiTokens.ButtonCorner,
                        modifier = Modifier.weight(1f).testTag("auto_restore_google_docs_button")
                    )
                    SakugaImpactButton(
                        text = "Sync Now",
                        icon = Icons.Default.CloudUpload,
                        onClick = onPushToGoogleDocs,
                        enabled = settings.isGoogleSignedIn && !cloudSyncState.isSyncing && !cloudSyncState.isRestoring,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        height = 38.dp,
                        cornerRadius = UiTokens.ButtonCorner,
                        modifier = Modifier.weight(1f).testTag("push_to_google_docs_button")
                    )
                }

                SettingsRowDivider()

                SettingsSwitchRow(
                    title = "Auto-Sync to Google Docs",
                    subtitle = "Automatically push edits when online",
                    checked = settings.autoSyncGoogleDocs,
                    onCheckedChange = onToggleAutoSyncGoogleDocs,
                    testTag = "toggle_auto_sync"
                )

                SettingsRowDivider()

                // Expandable Google Docs Link & Advanced Controls
                SettingsExpandableRow(
                    icon = Icons.Default.Description,
                    iconTint = teal,
                    title = "Google Doc Link & Tools",
                    subtitle = if (settings.syncedGoogleDocId.isNotBlank()) {
                        settings.syncedGoogleDocTitle.ifBlank { "Linked · ${settings.syncedGoogleDocId.take(14)}…" }
                    } else "Link existing Doc URL, Pull, Unlink, or 403 Fix",
                    expanded = expandDocsAdvanced,
                    onToggle = { expandDocsAdvanced = !expandDocsAdvanced }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = googleDocLinkInput,
                            onValueChange = { googleDocLinkInput = it },
                            label = { Text("Google Doc URL or ID") },
                            placeholder = { Text("https://docs.google.com/document/d/.../edit") },
                            singleLine = true,
                            shape = UiTokens.ButtonShape,
                            modifier = Modifier.fillMaxWidth().testTag("google_doc_link_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SakugaImpactButton(
                                text = "Link & Restore",
                                icon = Icons.Default.Link,
                                onClick = { if (googleDocLinkInput.isNotBlank()) onLinkExistingGoogleDoc(googleDocLinkInput.trim()) },
                                enabled = googleDocLinkInput.isNotBlank() && !cloudSyncState.isSyncing && !cloudSyncState.isRestoring,
                                height = 38.dp,
                                cornerRadius = UiTokens.ButtonCorner,
                                modifier = Modifier.weight(1f).testTag("link_google_doc_button")
                            )
                            OutlinedButton(
                                onClick = onPullFromGoogleDocs,
                                enabled = !cloudSyncState.isSyncing && !cloudSyncState.isRestoring,
                                shape = UiTokens.ButtonShape,
                                modifier = Modifier.weight(1f).height(38.dp).testTag("pull_from_google_docs_button")
                            ) {
                                Text("Pull")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (settings.syncedGoogleDocId.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        val url = GoogleDocsSyncService.buildGoogleDocUrl(settings.syncedGoogleDocId)
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                    },
                                    shape = UiTokens.ButtonShape,
                                    modifier = Modifier.weight(1f).height(36.dp).testTag("open_live_google_doc_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Open Doc", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            OutlinedButton(
                                onClick = onToggle403Helper,
                                shape = UiTokens.ButtonShape,
                                modifier = Modifier.weight(1f).height(36.dp).testTag("fix_403_helper_button")
                            ) {
                                Icon(Icons.Default.Build, null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("403 Helper", style = MaterialTheme.typography.labelMedium)
                            }
                            if (settings.isGoogleSignedIn) {
                                OutlinedButton(
                                    onClick = onDisconnectGoogleAccount,
                                    shape = UiTokens.ButtonShape,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = coral),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Default.LinkOff, null, modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        AnimatedVisibility(visible = cloudSyncState.show403Helper) {
                            val reqText = remember(settings.googleUserEmail) {
                                "Add ${settings.googleUserEmail.ifBlank { "<your-email>" }} as Test User for com.rzlabs.watched (documents + drive.file)."
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "If Google shows 403 access_denied, add your email as Test User in Google Cloud Console or paste a manual OAuth2 token:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cb.setPrimaryClip(ClipData.newPlainText("OAuth Request", reqText))
                                            copied403Notice = true
                                        },
                                        shape = UiTokens.ButtonShape,
                                        modifier = Modifier.weight(1f).testTag("copy_403_request_button")
                                    ) {
                                        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (copied403Notice) "Copied" else "Copy Info")
                                    }
                                    OutlinedButton(
                                        onClick = { showManualTokenInput = !showManualTokenInput },
                                        shape = UiTokens.ButtonShape,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Key, null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (showManualTokenInput) "Hide" else "Token")
                                    }
                                }
                                AnimatedVisibility(visible = showManualTokenInput) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = manualAccessTokenInput,
                                            onValueChange = { manualAccessTokenInput = it },
                                            label = { Text("OAuth2 Access Token") },
                                            singleLine = true,
                                            shape = UiTokens.ButtonShape,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        SakugaImpactButton(
                                            text = "Apply Token",
                                            onClick = {
                                                if (manualAccessTokenInput.isNotBlank()) {
                                                    onGoogleIdentityAuthorized(manualAccessTokenInput.trim(), settings.googleUserEmail, settings.googleUserName, settings.googleUserPhotoUrl)
                                                    manualAccessTokenInput = ""
                                                    showManualTokenInput = false
                                                }
                                            },
                                            enabled = manualAccessTokenInput.isNotBlank(),
                                            height = 38.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsRowDivider()

                // Local Offline JSON Backup Row
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Offline JSON Backup", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SakugaImpactButton(
                            text = "Export JSON",
                            icon = Icons.Default.Download,
                            onClick = {
                                val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                exportJsonLauncher.launch("media-tracker-backup-$stamp.json")
                            },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            height = 38.dp,
                            cornerRadius = UiTokens.ButtonCorner,
                            modifier = Modifier.weight(1f).testTag("export_json_backup_button")
                        )
                        SakugaImpactButton(
                            text = "Import JSON",
                            icon = Icons.Default.Upload,
                            onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/*")) },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            height = 38.dp,
                            cornerRadius = UiTokens.ButtonCorner,
                            modifier = Modifier.weight(1f).testTag("import_json_backup_button")
                        )
                    }
                    localBackupMessage?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.labelMedium, color = emerald)
                    }
                }
            }

            // =====================================================================
            // GROUP 2: AI & CATALOG
            // =====================================================================
            SettingsGroup(label = "AI & Catalog") {
                SettingsExpandableRow(
                    icon = Icons.Default.AutoAwesome,
                    iconTint = primary,
                    title = "Gemini AI Recommendations",
                    subtitle = "$currentModelLabel · ${if (settings.hasGeminiKey) "Key Active" else "Key Needed"}",
                    expanded = expandGeminiPanel,
                    onToggle = { expandGeminiPanel = !expandGeminiPanel }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GeminiRecommendationService.SUPPORTED_MODELS.forEach { opt ->
                                val sel = selectedGeminiModel == opt.id
                                FilterChip(
                                    selected = sel,
                                    onClick = { selectedGeminiModel = opt.id; geminiSavedNotice = false },
                                    label = { Text("${opt.label} (${opt.tierBadge})") },
                                    leadingIcon = if (sel) { { Icon(Icons.Default.Check, null, Modifier.size(14.dp)) } } else null,
                                    shape = UiTokens.ChipShape,
                                    colors = sakugaFilterChipColors(selectedAccent = primary),
                                    border = sakugaFilterChipBorder(selected = sel, selectedBorderColor = primary),
                                    modifier = Modifier.testTag("gemini_model_${opt.id}")
                                )
                            }
                        }
                        OutlinedTextField(
                            value = customGeminiKeyInput,
                            onValueChange = { customGeminiKeyInput = it; geminiSavedNotice = false },
                            label = { Text("Custom Gemini API Key (Optional)") },
                            placeholder = { Text("Blank uses built-in .env key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = UiTokens.ButtonShape,
                            modifier = Modifier.fillMaxWidth().testTag("settings_gemini_key_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onSaveGeminiSettings(customGeminiKeyInput, selectedGeminiModel); geminiSavedNotice = true },
                                shape = UiTokens.ButtonShape,
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) {
                                Icon(Icons.Default.Save, null, Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Save")
                            }
                            SakugaImpactButton(
                                text = if (geminiTestState.isTesting) "Testing…" else "Test",
                                icon = Icons.Default.Speed,
                                isLoading = geminiTestState.isTesting,
                                onClick = {
                                    onSaveGeminiSettings(customGeminiKeyInput, selectedGeminiModel)
                                    onTestGeminiConnection(customGeminiKeyInput, selectedGeminiModel)
                                },
                                height = 38.dp,
                                cornerRadius = UiTokens.ButtonCorner,
                                modifier = Modifier.weight(1f).testTag("test_gemini_connection_button")
                            )
                        }
                        if (geminiSavedNotice && geminiTestState.message == null) {
                            Text("Saved.", style = MaterialTheme.typography.labelMedium, color = emerald)
                        }
                        geminiTestState.message?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = when (geminiTestState.isSuccess) {
                                    true -> emerald
                                    false -> coral
                                    null -> primary
                                }
                            )
                        }
                    }
                }

                SettingsRowDivider()

                SettingsExpandableRow(
                    icon = Icons.Default.Api,
                    iconTint = gold,
                    title = "TMDB Catalog Credentials",
                    subtitle = if (settings.isUsingCustomCredentials) "Custom Key Active" else "Built-in RZ Key Active",
                    expanded = expandTmdbPanel,
                    onToggle = { expandTmdbPanel = !expandTmdbPanel }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = customApiKeyInput,
                            onValueChange = { customApiKeyInput = it; tmdbSavedNotice = false },
                            label = { Text("Custom TMDB v3 Key (Optional)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = UiTokens.ButtonShape,
                            modifier = Modifier.fillMaxWidth().testTag("settings_api_key_input")
                        )
                        OutlinedTextField(
                            value = customBearerInput,
                            onValueChange = { customBearerInput = it; tmdbSavedNotice = false },
                            label = { Text("Custom TMDB v4 Bearer (Optional)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = UiTokens.ButtonShape,
                            modifier = Modifier.fillMaxWidth().testTag("settings_bearer_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { customApiKeyInput = ""; customBearerInput = ""; tmdbSavedNotice = false; onResetApiCredentials() },
                                shape = UiTokens.ButtonShape,
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) { Text("Reset") }
                            OutlinedButton(
                                onClick = { onSaveApiCredentials(customApiKeyInput, customBearerInput); tmdbSavedNotice = true },
                                shape = UiTokens.ButtonShape,
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) { Text("Save") }
                            SakugaImpactButton(
                                text = if (apiTestState.isTesting) "…" else "Test",
                                isLoading = apiTestState.isTesting,
                                onClick = {
                                    onSaveApiCredentials(customApiKeyInput, customBearerInput)
                                    onTestApiConnection(customApiKeyInput, customBearerInput)
                                },
                                height = 38.dp,
                                cornerRadius = UiTokens.ButtonCorner,
                                modifier = Modifier.weight(1f).testTag("test_api_connection_button")
                            )
                        }
                        if (tmdbSavedNotice && apiTestState.message == null) {
                            Text("Saved.", style = MaterialTheme.typography.labelMedium, color = emerald)
                        }
                        apiTestState.message?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = when (apiTestState.isSuccess) {
                                    true -> emerald
                                    false -> coral
                                    null -> primary
                                }
                            )
                        }
                    }
                }

                SettingsRowDivider()

                SettingsExpandableRow(
                    icon = Icons.Default.Language,
                    iconTint = teal,
                    title = "Metadata Language",
                    subtitle = currentLanguageLabel,
                    expanded = expandLanguagePanel,
                    onToggle = { expandLanguagePanel = !expandLanguagePanel }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableLanguages.forEach { (code, label) ->
                            val sel = settings.contentLanguage == code
                            FilterChip(
                                selected = sel,
                                onClick = { onLanguageChange(code) },
                                label = { Text(label) },
                                shape = UiTokens.ChipShape,
                                colors = sakugaFilterChipColors(selectedAccent = primary),
                                border = sakugaFilterChipBorder(selected = sel, selectedBorderColor = primary)
                            )
                        }
                    }
                }
            }

            // =====================================================================
            // GROUP 3: TRACKING, ALERTS & FILTERS
            // =====================================================================
            SettingsGroup(label = "Tracking & Alerts") {
                SettingsSwitchRow(
                    title = "Upcoming Episode Alerts",
                    subtitle = "Checks active series every 12 hours for new episodes",
                    checked = settings.episodeRemindersEnabled,
                    onCheckedChange = { enable ->
                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                            if (granted) onEpisodeRemindersChange(true)
                            else notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else onEpisodeRemindersChange(enable)
                    },
                    testTag = "toggle_episode_reminders"
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onTriggerReminderCheckNow, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Icon(Icons.Default.Refresh, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Check Air Dates Now", style = MaterialTheme.typography.labelMedium)
                    }
                }

                SettingsRowDivider()

                SettingsSwitchRow(
                    title = "Auto-Complete on Final Episode",
                    subtitle = "Switch status to Completed at max episodes",
                    checked = settings.autoCompleteOnMaxEpisodes,
                    onCheckedChange = onAutoCompleteChange,
                    testTag = "toggle_auto_complete"
                )

                SettingsRowDivider()

                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Default Watchlist Status", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(UserStatus.PLAN_TO_WATCH, UserStatus.WATCHING, UserStatus.ON_HOLD).forEach { st ->
                            val sel = settings.defaultAddStatus == st
                            val accent = statusColor(st)
                            FilterChip(
                                selected = sel,
                                onClick = { onDefaultStatusChange(st) },
                                label = { Text(st.displayName) },
                                shape = UiTokens.ChipShape,
                                colors = sakugaFilterChipColors(selectedAccent = accent),
                                border = sakugaFilterChipBorder(selected = sel, selectedBorderColor = accent)
                            )
                        }
                    }
                }

                SettingsRowDivider()

                SettingsSwitchRow(
                    title = "Hide Docs, Talk & Reality",
                    subtitle = "Keep Discover focused on scripted cinema & series",
                    checked = settings.hideDocsAndTalkShows,
                    onCheckedChange = onHideDocsAndTalkShowsChange,
                    testTag = "toggle_hide_docs_talk"
                )

                SettingsRowDivider()

                SettingsSwitchRow(
                    title = "Hide Kids & Family",
                    subtitle = "Exclude kids cartoons from recommendations",
                    checked = settings.hideKidsAndFamily,
                    onCheckedChange = onHideKidsAndFamilyChange,
                    testTag = "toggle_hide_kids_family"
                )

                SettingsRowDivider()

                SettingsSwitchRow(
                    title = "Include Adult Titles in Search",
                    subtitle = "Pass include_adult=true to TMDB search",
                    checked = settings.includeAdult,
                    onCheckedChange = onIncludeAdultChange,
                    testTag = "toggle_include_adult"
                )

                if (dismissedCount > 0) {
                    SettingsRowDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onClearDismissedRecommendations)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.RestartAlt, null, tint = primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Reset Hidden Recommendations", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        }
                        Text("$dismissedCount", style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // =====================================================================
            // GROUP 4: APPEARANCE & DATA
            // =====================================================================
            SettingsGroup(label = "Appearance & Data") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, null, tint = primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Theme", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemePreference.entries.forEach { pref ->
                            val sel = settings.themePreference == pref
                            FilterChip(
                                selected = sel,
                                onClick = { onThemeChange(pref) },
                                label = { Text(pref.displayName) },
                                leadingIcon = if (sel) { { Icon(Icons.Default.Check, null, Modifier.size(14.dp)) } } else null,
                                shape = UiTokens.ChipShape,
                                colors = sakugaFilterChipColors(selectedAccent = primary),
                                border = sakugaFilterChipBorder(selected = sel, selectedBorderColor = primary),
                                modifier = Modifier.testTag("theme_chip_${pref.name}")
                            )
                        }
                    }
                }

                SettingsRowDivider()

                SettingsSwitchRow(
                    title = "Material You Dynamic Color",
                    subtitle = "Match wallpaper accent colors (Android 12+)",
                    checked = settings.useDynamicColors,
                    onCheckedChange = onDynamicColorsChange,
                    testTag = "toggle_dynamic_colors"
                )

                SettingsRowDivider()

                SettingsSwitchRow(
                    title = "Compact Library Cards",
                    subtitle = "Show more tracked titles at once",
                    checked = settings.compactCards,
                    onCheckedChange = onCompactCardsChange,
                    testTag = "toggle_compact_cards"
                )

                SettingsRowDivider()

                // Copy Vault Summary Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val summary = buildString {
                                appendLine("Media Tracker by RZ — ${allLibraryItems.size} Titles")
                                allLibraryItems.forEach { item ->
                                    appendLine("• ${item.title} [${item.mediaType}] - ${item.parsedUserStatus.displayName} (S${item.currentSeason} · ${item.watchedEpisodes}/${item.totalEpisodes}) ${item.userRating}/10")
                                }
                            }
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Vault Summary", summary))
                            copiedMessage = "Copied ${allLibraryItems.size} titles."
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ContentCopy, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Copy Text Summary", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = copiedMessage ?: "${allLibraryItems.size} tracked titles",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (copiedMessage != null) emerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                SettingsRowDivider()

                // Danger Zone Row
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showClearDoneDialog = true },
                        shape = UiTokens.ButtonShape,
                        modifier = Modifier.weight(1f).height(40.dp)
                    ) {
                        Icon(Icons.Default.DeleteSweep, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Clear Done")
                    }
                    OutlinedButton(
                        onClick = { showWipeAllDialog = true },
                        shape = UiTokens.ButtonShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = coral),
                        modifier = Modifier.weight(1f).height(40.dp)
                    ) {
                        Icon(Icons.Default.DeleteForever, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Wipe Vault")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(
    label: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = UiTokens.CardShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SettingsExpandableRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(iconTint.copy(alpha = 0.14f))
                ) {
                    Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            content()
        }
    }
}
