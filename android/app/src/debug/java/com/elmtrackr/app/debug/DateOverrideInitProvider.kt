package com.elmtrackr.app.debug

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri

/**
 * Re-applies the stored date override at process start.
 *
 * A provider because it is the one hook the `debug` source set can add from its own
 * manifest that runs before `Application.onCreate` and before any activity: the
 * Application class lives in `main`, which cannot name debug-only code. It stores and
 * serves nothing.
 */
class DateOverrideInitProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        context?.let { DateOverride.applyStored(it) }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
