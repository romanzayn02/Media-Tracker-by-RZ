package com.example.data.remote

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsRepository
import java.util.Locale
import java.util.concurrent.TimeUnit

class EpisodeReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val WORK_NAME = "rz_episode_reminder_periodic"
        const val CHANNEL_ID = "episode_reminders"
        const val EXTRA_OPEN_MEDIA_KEY = "extra_open_media_key"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<EpisodeReminderWorker>(12, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun runNow(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<EpisodeReminderWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueue(req)
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Upcoming Episode Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when a new episode or season releases for your tracked series."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    override suspend fun doWork(): Result {
        val settingsRepo = SettingsRepository(applicationContext)
        val settings = settingsRepo.settingsFlow.value
        if (!settings.episodeRemindersEnabled) {
            return Result.success()
        }

        TmdbClient.applyCredentials(settings.customApiKey, settings.customBearerToken)
        val dao = AppDatabase.getDatabase(applicationContext).mediaDao()
        val seriesList = dao.getSeriesForScheduleRefresh()
        if (seriesList.isEmpty()) return Result.success()

        val today = currentIsoDateString()
        val notifiedKeys = settings.lastNotifiedEpisodeKey
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        var newlyNotified = false

        for (series in seriesList.take(40)) {
            runCatching {
                val detail = TmdbClient.apiService.getTvDetails(
                    seriesId = series.tmdbId,
                    appendToResponse = "",
                    language = settings.contentLanguage
                )
                val nextEp = detail.nextEpisodeToAir
                val updated = series.copy(
                    totalSeasons = (detail.numberOfSeasons ?: series.totalSeasons).coerceAtLeast(1),
                    totalEpisodes = (detail.numberOfEpisodes ?: series.totalEpisodes).coerceAtLeast(1),
                    seriesStatus = detail.status.orEmpty(),
                    nextEpisodeAirDate = nextEp?.airDate.orEmpty(),
                    nextEpisodeSeason = nextEp?.seasonNumber ?: 0,
                    nextEpisodeNumber = nextEp?.episodeNumber ?: 0,
                    nextEpisodeTitle = nextEp?.resolvedName.orEmpty(),
                    nextEpisodeStillPath = nextEp?.stillPath
                )
                dao.upsertMedia(updated)

                if (!series.reminderEnabled) return@runCatching

                // Notify if next episode airs today OR if last_episode_to_air just aired today
                val airCandidate = when {
                    nextEp != null && nextEp.airDate?.take(10) == today -> nextEp
                    detail.lastEpisodeToAir != null && detail.lastEpisodeToAir.airDate?.take(10) == today -> detail.lastEpisodeToAir
                    else -> null
                } ?: return@runCatching

                val epCode = String.format(Locale.US, "S%02dE%02d", airCandidate.seasonNumber, airCandidate.episodeNumber)
                val dedupeKey = "${series.mediaKey}_$epCode"
                if (!notifiedKeys.contains(dedupeKey)) {
                    postEpisodeNotification(
                        mediaKey = series.mediaKey,
                        notificationId = dedupeKey.hashCode(),
                        seriesTitle = updated.title,
                        episodeCode = epCode,
                        episodeTitle = airCandidate.resolvedName
                    )
                    notifiedKeys.add(dedupeKey)
                    newlyNotified = true
                }
            }
        }

        if (newlyNotified) {
            val trimmedHistory = notifiedKeys.toList().takeLast(60).joinToString(",")
            settingsRepo.updateSettings { it.copy(lastNotifiedEpisodeKey = trimmedHistory) }
        }

        return Result.success()
    }

    private fun postEpisodeNotification(
        mediaKey: String,
        notificationId: Int,
        seriesTitle: String,
        episodeCode: String,
        episodeTitle: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannel(applicationContext)

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_MEDIA_KEY, mediaKey)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("New Episode Out — $seriesTitle")
            .setContentText("$episodeCode · $episodeTitle is now available to log.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
        }
    }
}
