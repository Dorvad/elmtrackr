package com.elmtrackr.app.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.elmtrackr.app.R
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import java.time.LocalDate
import java.time.ZoneId

/**
 * Debug-only screen that pins the calendar to a chosen date.
 *
 * The plan called for this in "the developer settings", which the app does not have;
 * debug tooling here is a debug-source-set activity started from adb, as
 * [TabletPreviewActivity] is. Replace the package with the build's applicationId:
 *
 * ```
 * # open the screen
 * adb shell am start -n com.elmlaunch.myapp/com.elmtrackr.app.debug.DateOverrideActivity
 * # pin a date without touching the screen
 * adb shell am start -n com.elmlaunch.myapp/com.elmtrackr.app.debug.DateOverrideActivity --es date 2026-12-31
 * # back to the real calendar
 * adb shell am start -n com.elmlaunch.myapp/com.elmtrackr.app.debug.DateOverrideActivity --ez clear true
 * ```
 *
 * See [DateOverride] for what the override does and does not move.
 */
class DateOverrideActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyIntentExtras()
        setContent {
            ElmTrackrTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    DateOverrideScreen(
                        initial = DateOverride.stored(this),
                        realToday = LocalDate.now(ZoneId.systemDefault()),
                        onPin = { DateOverride.set(this, it) },
                    )
                }
            }
        }
    }

    private fun applyIntentExtras() {
        if (intent.getBooleanExtra(EXTRA_CLEAR, false)) {
            DateOverride.set(this, null)
            return
        }
        val requested = intent.getStringExtra(EXTRA_DATE) ?: return
        runCatching { LocalDate.parse(requested.trim()) }.getOrNull()?.let { DateOverride.set(this, it) }
    }

    companion object {
        const val EXTRA_DATE = "date"
        const val EXTRA_CLEAR = "clear"
    }
}

@Composable
private fun DateOverrideScreen(
    initial: LocalDate?,
    realToday: LocalDate,
    onPin: (LocalDate?) -> Unit,
) {
    var pinned by remember { mutableStateOf(initial) }
    var text by remember { mutableStateOf((initial ?: realToday).toString()) }
    var invalid by remember { mutableStateOf(false) }

    fun pin(date: LocalDate?) {
        onPin(date)
        pinned = date
        invalid = false
        if (date != null) text = date.toString()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.debug_date_override_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.debug_date_override_explainer), style = MaterialTheme.typography.bodyMedium)
        val current = pinned
        Text(
            text = if (current == null) {
                stringResource(R.string.debug_date_override_current_real, realToday.toString())
            } else {
                stringResource(R.string.debug_date_override_current_pinned, current.toString(), realToday.toString())
            },
            style = MaterialTheme.typography.titleMedium,
        )
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                invalid = false
            },
            label = { Text(stringResource(R.string.debug_date_override_field_label)) },
            isError = invalid,
            supportingText = if (invalid) {
                { Text(stringResource(R.string.debug_date_override_field_error)) }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                val parsed = runCatching { LocalDate.parse(text.trim()) }.getOrNull()
                if (parsed == null) invalid = true else pin(parsed)
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.debug_date_override_apply)) }
        OutlinedButton(onClick = { pin(null) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.debug_date_override_clear))
        }
        Text(stringResource(R.string.debug_date_override_presets), style = MaterialTheme.typography.titleSmall)
        for (preset in seasonBoundaries(realToday.year)) {
            OutlinedButton(onClick = { pin(preset) }, modifier = Modifier.fillMaxWidth()) {
                Text(preset.toString())
            }
        }
    }
}

/**
 * The six dates the Orbit and December plans test against: the day before the
 * season, its first and last day, and the start, last day and day after the January
 * "Final" edition.
 */
internal fun seasonBoundaries(year: Int): List<LocalDate> = listOf(
    LocalDate.of(year, 11, 30),
    LocalDate.of(year, 12, 1),
    LocalDate.of(year, 12, 31),
    LocalDate.of(year + 1, 1, 1),
    LocalDate.of(year + 1, 1, 31),
    LocalDate.of(year + 1, 2, 1),
)
