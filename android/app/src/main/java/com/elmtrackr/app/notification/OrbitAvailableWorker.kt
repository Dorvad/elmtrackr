package com.elmtrackr.app.notification

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.elmtrackr.app.MainActivity
import com.elmtrackr.app.R
import com.elmtrackr.app.data.orbit.OrbitEntryPoints
import com.elmtrackr.app.language.withAppLocale
import com.elmtrackr.app.navigation.OrbitDeepLink
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Posts the one "your Orbit is ready" notification of the year.
 *
 * One-time work, scheduled by [schedule] for an evening three days ahead. When that
 * evening comes the worker reads everything again — three days is long enough for the
 * user to have opened Orbit, switched Insights off or started a shift — and
 * [OrbitNotificationPolicy] decides. It posts at most once and records the year when
 * it does; there is no follow-up and no retry of its own.
 */
@HiltWorker
class OrbitAvailableWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val entryPoints: OrbitEntryPoints,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val state = entryPoints.current() ?: return Result.success()
        val decision = OrbitNotificationPolicy.decide(
            notificationApplies = state.notificationApplies,
            shiftRunning = entryPoints.isShiftRunning(),
            permissionGranted = canPost(),
        )
        if (decision != OrbitNotificationPolicy.Decision.POST) return Result.success()

        // Recorded only once the notification is actually out: a year marked as
        // notified is a year that never gets another.
        if (post(state.seasonYear)) entryPoints.markNotified(state.seasonYear)
        return Result.success()
    }

    /**
     * Whether a notification posted now would reach the user: notifications are on
     * for the app, the runtime permission is held (API 33+), and the Highlights
     * channel has not been muted.
     */
    private fun canPost(): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!permitted) return false
        val channel = manager.getNotificationChannel(NotificationChannels.CHANNEL_HIGHLIGHTS)
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun post(year: Int): Boolean {
        val localized = context.withAppLocale()
        val text = localized.getString(R.string.orbit_notification_text)
        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_HIGHLIGHTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(localized.getString(R.string.orbit_notification_title, year))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openOrbit(year))
            .setAutoCancel(true)
            // Nothing in it is private: a year and an invitation, no figure.
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        // Caught rather than only pre-checked: the permission can be revoked between
        // the check and this call, and a missed notification must not crash a worker.
        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    /**
     * Opens the viewer on its first card, through the same deep link a browser or
     * another app would use. The year is named, so a notification tapped in February
     * still opens the year it was about; `start=0` overrides "resume where you
     * stopped", because a tap on "your year is ready" expects the beginning.
     */
    private fun openOrbit(year: Int): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_CODE,
        Intent(Intent.ACTION_VIEW, Uri.parse(OrbitDeepLink.uriFor(year, startCard = 0)))
            .setClass(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val WORK_NAME = "orbit_available_notification"

        /** Clear of the active-shift ids (1001, 1002, 1204) and the billing range (5000 and up). */
        private const val NOTIFICATION_ID = 1301
        private const val REQUEST_CODE = 1301

        /**
         * Schedules the notification for three evenings after [now].
         *
         * `KEEP`, so the first launch that asks sets the evening and every launch
         * until then leaves it alone. Callers ask only while
         * `OrbitEntryPointState.notificationApplies` is true, which stops being the
         * case the moment the notification is recorded as sent — the reason a
         * finished run is never followed by another.
         */
        fun schedule(context: Context, now: ZonedDateTime) {
            val delay = OrbitNotificationPolicy.delayFrom(now)
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<OrbitAvailableWorker>()
                    .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
                    .build(),
            )
        }
    }
}
