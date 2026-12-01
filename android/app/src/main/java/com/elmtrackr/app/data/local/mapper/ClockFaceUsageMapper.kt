package com.elmtrackr.app.data.local.mapper

import com.elmtrackr.app.data.local.entity.ClockFaceUsageEntity
import com.elmtrackr.app.domain.model.ClockStyle

/**
 * The face a log row names, or null if this build does not know it.
 *
 * Deliberately not `ClockStyle.fromPersisted`, which answers Classic for anything it
 * cannot read. That is right for the dashboard — it has to draw *some* face — and
 * wrong here: an unknown name counted as Classic would hand Classic hours it never
 * had. An unreadable row is left out of the count instead.
 */
fun ClockFaceUsageEntity.clockStyleOrNull(): ClockStyle? = parseLoggedClockStyle(clockStyle)

/** The form a face name is stored in: trimmed and upper-cased, as `ClockStyle.name` is. */
internal fun normalizeLoggedClockStyle(raw: String?): String? =
    raw?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }

internal fun parseLoggedClockStyle(raw: String?): ClockStyle? {
    val normalized = normalizeLoggedClockStyle(raw) ?: return null
    return ClockStyle.entries.find { it.name == normalized }
}
