package com.elmtrackr.app.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.elmtrackr.app.R
import com.elmtrackr.app.language.withAppLocale

object NotificationChannels {
    const val CHANNEL_ACTIVE_SHIFT = "active_shift"
    const val CHANNEL_REMINDERS = "reminders"

    /** Its own channel so a user can silence billing nudges without losing shift reminders. */
    const val CHANNEL_PROJECT_BILLING = "project_billing"

    /**
     * Occasional notes that are not reminders: once a year, "your Orbit is ready".
     * Its own channel so a user can mute it without losing shift reminders.
     */
    const val CHANNEL_HIGHLIGHTS = "highlights"

    fun createAll(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val localized = context.withAppLocale()

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ACTIVE_SHIFT,
                localized.getString(R.string.notif_channel_active_shift),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = localized.getString(R.string.notif_channel_active_shift_desc)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_REMINDERS,
                localized.getString(R.string.notif_channel_reminders),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = localized.getString(R.string.notif_channel_reminders_desc)
            },
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PROJECT_BILLING,
                localized.getString(R.string.notif_channel_project_billing),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = localized.getString(R.string.notif_channel_project_billing_desc)
            },
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_HIGHLIGHTS,
                localized.getString(R.string.notif_channel_highlights),
                // Not LOW: it is sent once a year and is meant to be noticed. Not HIGH
                // either — nothing about it is urgent enough to interrupt.
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = localized.getString(R.string.notif_channel_highlights_desc)
            },
        )
    }
}
