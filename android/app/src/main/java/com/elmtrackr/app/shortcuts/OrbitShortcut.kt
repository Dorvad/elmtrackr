package com.elmtrackr.app.shortcuts

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri
import com.elmtrackr.app.MainActivity
import com.elmtrackr.app.R
import com.elmtrackr.app.language.withAppLocale
import com.elmtrackr.app.navigation.OrbitDeepLink

/**
 * The "Replay your year" launcher shortcut.
 *
 * Dynamic, like Clock Out, because it is seasonal: present through December and
 * January, gone from 1 February. Whether it should exist is not decided here — that
 * is `OrbitEntryPointState.shortcutApplies`, which also holds eligibility, the
 * Insights setting and the build's kill switch.
 *
 * It opens the plain Orbit deep link, with no year and no card: "the season's year,
 * where I left off". A shortcut is kept by the launcher between visits, and a year
 * written into it in December would be the wrong one to find there a season later.
 */
internal object OrbitShortcut {

    const val ID = "shortcut_orbit_replay"

    /** Adds or refreshes the shortcut when [present], and removes it otherwise. */
    fun update(context: Context, present: Boolean) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        if (!present) {
            manager.removeDynamicShortcuts(listOf(ID))
            return
        }

        val localized = context.withAppLocale()
        val shortcut = ShortcutInfo.Builder(context, ID)
            .setShortLabel(localized.getString(R.string.orbit_shortcut_short))
            .setLongLabel(localized.getString(R.string.orbit_shortcut_long))
            .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(
                Intent(Intent.ACTION_VIEW, Uri.parse(OrbitDeepLink.uriFor()))
                    .setClass(context, MainActivity::class.java),
            )
            // After Clock Out, which is the one a user in a hurry is reaching for.
            .setRank(RANK)
            .build()

        // add, not set: setting the list would take Clock Out down with it. Adding a
        // shortcut whose id already exists updates it in place. The call can refuse —
        // the launcher's limit, a locked user — and a missing shortcut is not worth
        // more than trying again on the next resume.
        runCatching { manager.addDynamicShortcuts(listOf(shortcut)) }
    }

    private const val RANK = 1
}
