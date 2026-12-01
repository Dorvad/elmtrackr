package com.elmtrackr.app.ui.orbit

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Picture
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.elmtrackr.app.R
import com.elmtrackr.app.domain.orbit.OrbitRankingMode
import com.elmtrackr.app.domain.orbit.OrbitYear
import com.elmtrackr.app.ui.common.appLocale
import com.elmtrackr.app.ui.common.formattedEach
import com.elmtrackr.app.ui.settings.clockStyleDisplayName
import com.elmtrackr.app.ui.theme.OrbitGlowWarm
import com.elmtrackr.app.ui.theme.OrbitInkSoft
import com.elmtrackr.app.ui.theme.OrbitShareBandStops
import com.elmtrackr.app.ui.theme.OrbitShareBrand
import com.elmtrackr.app.ui.theme.OrbitShareInk
import com.elmtrackr.app.ui.theme.OrbitShareInkSoft
import com.elmtrackr.app.ui.theme.OrbitShareSurface
import com.elmtrackr.app.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * What the share card says, as finished text.
 *
 * Built in one place so that the preview on card 11 and the image that leaves the
 * phone cannot differ, and so that what must never be on the image is decided once:
 *
 *  - **Pay** is present only when the user has turned "Hide pay amounts" off, for
 *    this viewing.
 *  - **Job and employer names** are never present. "Top task" is a task; when the
 *    year is ranked by job instead, the row is left out, because a job's name is
 *    very often an employer's.
 *  - Notes, refund amounts and sick days have no field here at all.
 */
@Immutable
internal data class OrbitShareModel(
    val year: Int,
    val persona: String,
    val hours: String,
    val shifts: String,
    val topTask: String?,
    val favouriteClock: String?,
    val estimatedGross: String?,
)

@Composable
internal fun rememberOrbitShareModel(year: OrbitYear, hidePay: Boolean): OrbitShareModel {
    val locale = appLocale()
    return OrbitShareModel(
        year = year.year,
        persona = orbitPersonaName(year.persona.persona),
        hours = stringResource(R.string.orbit_share_hours_value, orbitCount(year.bigNumber.hours, locale)),
        shifts = orbitCount(year.shiftCount, locale),
        topTask = year.topTasks
            ?.takeIf { it.mode == OrbitRankingMode.TASKS }
            ?.entries?.firstOrNull()?.name,
        favouriteClock = year.favouriteClock?.let { clockStyleDisplayName(it.face) },
        estimatedGross = if (hidePay) null else year.persona.estimatedGross?.formattedEach(),
    )
}

/** The card itself: a coloured band with the persona, and the year's figures under it. */
@Composable
internal fun OrbitShareCard(model: OrbitShareModel, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(28.dp)).background(OrbitShareSurface)) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(OrbitShareBandStops))
                .padding(horizontal = Spacing.s18, vertical = Spacing.s16),
        ) {
            Text(
                stringResource(R.string.orbit_share_title, model.year).uppercase(appLocale()),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
                color = androidx.compose.ui.graphics.Color.White,
            )
            Spacer(Modifier.height(Spacing.s2))
            Text(
                model.persona,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = androidx.compose.ui.graphics.Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(
            Modifier.padding(horizontal = Spacing.s18, vertical = Spacing.s14),
            verticalArrangement = Arrangement.spacedBy(Spacing.s8),
        ) {
            OrbitShareRow(stringResource(R.string.orbit_share_hours), model.hours)
            OrbitShareRow(stringResource(R.string.orbit_share_shifts), model.shifts)
            model.topTask?.let { OrbitShareRow(stringResource(R.string.orbit_share_top_task), it) }
            model.favouriteClock?.let { OrbitShareRow(stringResource(R.string.orbit_share_favourite_clock), it) }
            model.estimatedGross?.let { OrbitShareRow(stringResource(R.string.orbit_share_estimated_gross), it) }
            Spacer(Modifier.height(Spacing.s2))
            Text(
                stringResource(R.string.orbit_share_wordmark),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = OrbitShareBrand,
            )
        }
    }
}

@Composable
private fun OrbitShareRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = OrbitShareInkSoft)
        Spacer(Modifier.width(Spacing.s12))
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = OrbitShareInk,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The picture that is shared: the card on Orbit's page, 9 by 16.
 *
 * Laid out on a 360 × 640 dp canvas. [OrbitShareCapture] composes it at a density of
 * 3, which is what makes the result 1080 × 1920 px on every phone, whatever its
 * screen or font-size setting.
 */
@Composable
internal fun OrbitShareImage(model: OrbitShareModel, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        OrbitMeshBackground(OrbitGlowWarm, Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OrbitShareCard(model, Modifier.fillMaxWidth())
            if (model.estimatedGross != null) {
                Spacer(Modifier.height(Spacing.s16))
                // Money on the image carries the same caveat it carries in the app.
                Text(
                    stringResource(R.string.orbit_money_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = OrbitInkSoft,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The share image's size in pixels, and the density that turns its dp canvas into it. */
internal const val ORBIT_SHARE_WIDTH_PX = 1080
internal const val ORBIT_SHARE_HEIGHT_PX = 1920
private const val ORBIT_SHARE_DENSITY = 3f

/**
 * Where the share image is recorded, and what turns the recording into a bitmap.
 *
 * A [Picture], not a graphics layer. The plan proposed `GraphicsLayer.toImageBitmap()`
 * and asked for it to be checked for a composable that is never shown, on the oldest
 * Android the app supports; it could not be checked, and under the screenshot renderer
 * it returned nothing. A `Picture` is a plain list of drawing commands that has been
 * in Android since the first release: the share image is recorded into one each time
 * it is drawn, and played back onto an ordinary bitmap when the user taps Share. A
 * test does exactly that and looks at the result.
 */
internal class OrbitShareRecorder {
    private val picture = Picture()
    private var recorded = false

    /** Called from the draw pass with the share image's content. */
    fun record(scope: ContentDrawScope) {
        val canvas = ComposeCanvas(picture.beginRecording(ORBIT_SHARE_WIDTH_PX, ORBIT_SHARE_HEIGHT_PX))
        try {
            with(scope) {
                draw(
                    density = this,
                    layoutDirection = layoutDirection,
                    canvas = canvas,
                    size = Size(ORBIT_SHARE_WIDTH_PX.toFloat(), ORBIT_SHARE_HEIGHT_PX.toFloat()),
                ) { scope.drawContent() }
            }
        } finally {
            picture.endRecording()
        }
        recorded = true
    }

    /**
     * The image as 1080 × 1920 pixels, or null if nothing has been drawn yet — a tap
     * on Share in the frame before the card first draws.
     */
    fun toBitmap(): Bitmap? {
        if (!recorded) return null
        return Bitmap.createBitmap(ORBIT_SHARE_WIDTH_PX, ORBIT_SHARE_HEIGHT_PX, Bitmap.Config.ARGB_8888)
            .also { android.graphics.Canvas(it).drawPicture(picture) }
    }
}

@Composable
internal fun rememberOrbitShareRecorder(): OrbitShareRecorder = remember { OrbitShareRecorder() }

/**
 * Composes the share image off to the side and records it into [recorder].
 *
 * It takes no room — it measures its content at exactly 1080 × 1920 and reports a
 * size of zero — and it draws nothing on screen: the draw pass records the content
 * and stops there.
 *
 * The density is fixed and the font scale is 1, so the image is the same for someone
 * on a small phone with large text as for anyone else. It is hidden from
 * accessibility services; the preview on the card is what describes it.
 */
@Composable
internal fun OrbitShareCapture(recorder: OrbitShareRecorder, model: OrbitShareModel) {
    Box(
        Modifier
            .layout { measurable, _ ->
                val placeable = measurable.measure(
                    Constraints.fixed(ORBIT_SHARE_WIDTH_PX, ORBIT_SHARE_HEIGHT_PX),
                )
                layout(0, 0) { placeable.place(0, 0) }
            }
            .drawWithContent { recorder.record(this) }
            .clearAndSetSemantics { },
    ) {
        CompositionLocalProvider(LocalDensity provides Density(ORBIT_SHARE_DENSITY, fontScale = 1f)) {
            OrbitShareImage(model)
        }
    }
}

/**
 * Hands a finished share image to the Android share sheet.
 *
 * The file goes to the cache's `exports` directory, the one `export_paths.xml`
 * already opens to the app's FileProvider for report exports, so this adds no new
 * path and no new permission. The receiving app is granted read access to that one
 * file for as long as it holds the intent.
 */
internal object OrbitShareExporter {

    suspend fun share(context: Context, image: Bitmap, year: Int, chooserTitle: String) {
        val file = withContext(Dispatchers.IO) {
            File(context.cacheDir, "exports").apply { mkdirs() }
                .resolve("elmtrackr-orbit-$year.png")
                .also { target ->
                    target.outputStream().use { out ->
                        check(image.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG encoding failed" }
                    }
                }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
