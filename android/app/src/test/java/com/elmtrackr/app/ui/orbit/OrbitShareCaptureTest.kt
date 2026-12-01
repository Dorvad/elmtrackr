package com.elmtrackr.app.ui.orbit

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.elmtrackr.app.domain.orbit.OrbitBuilder
import com.elmtrackr.app.domain.orbit.OrbitFixtures
import com.elmtrackr.app.domain.orbit.OrbitYear
import com.elmtrackr.app.ui.design.LocalReduceMotion
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/**
 * The picture that leaves the phone, taken the way the app takes it.
 *
 * `OrbitViewerScreenshotTest` shows what the share image looks like. This one goes
 * through the capture itself — the off-screen composition, the recording, the
 * playback onto a bitmap — because that path is the one a user's tap on Share runs,
 * and a preview that looks right says nothing about whether it works.
 */
class OrbitShareCaptureTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 720, screenHeight = 1600))

    private val year: OrbitYear = OrbitBuilder.build(
        OrbitFixtures.inputs(OrbitFixtures.weekdayShifts(40, minutes = 600)),
        LocalDate.of(2026, 12, 10),
    )!!

    @Test
    fun `nothing has been recorded before the card is drawn`() {
        assertNull(OrbitShareRecorder().toBitmap())
    }

    @Test
    fun `the capture is 1080 by 1920 and has the card on it`() {
        val image = capture(hidePay = true)

        assertEquals(ORBIT_SHARE_WIDTH_PX, image.width)
        assertEquals(ORBIT_SHARE_HEIGHT_PX, image.height)
        // The dark page in the corners, the light card in the middle: a blank or
        // single-colour bitmap is what a capture that recorded nothing looks like.
        val corner = image.getPixel(8, 8)
        val centre = image.getPixel(image.width / 2, image.height / 2)
        assertTrue("the corner should be the dark page", luminance(corner) < 0.2)
        assertTrue("the centre should be the light card", luminance(centre) > 0.6)
    }

    @Test
    fun `the image is the same whatever the phone's screen density and font size`() {
        val plain = capture(hidePay = true, density = 2f, fontScale = 1f)
        val largeText = capture(hidePay = true, density = 2f, fontScale = 2f)
        val denseScreen = capture(hidePay = true, density = 3.5f, fontScale = 1.3f)

        assertTrue("font size changed the shared image", plain.sameAs(largeText))
        assertTrue("screen density changed the shared image", plain.sameAs(denseScreen))
    }

    @Test
    fun `turning 'Hide pay amounts' off changes the image, and only then is pay on it`() {
        // The fixture has a rate, so there is a figure to show.
        assertNotNull(year.persona.estimatedGross)

        val hidden = capture(hidePay = true)
        val shown = capture(hidePay = false)

        assertFalse("pay shown and pay hidden produced the same image", hidden.sameAs(shown))
    }

    /** Composes the off-screen share image as the viewer does and plays it back. */
    private fun capture(hidePay: Boolean, density: Float = 2f, fontScale: Float = 1f): Bitmap {
        val recorder = OrbitShareRecorder()
        paparazzi.snapshot(name = "orbit-share-capture-host") {
            CompositionLocalProvider(
                LocalDensity provides Density(density, fontScale),
                LocalReduceMotion provides true,
            ) {
                ElmTrackrTheme(darkTheme = false) {
                    Box(Modifier.size(200.dp, 400.dp)) {
                        OrbitShareCapture(recorder, rememberOrbitShareModel(year, hidePay))
                    }
                }
            }
        }
        return checkNotNull(recorder.toBitmap()) { "the share image was never drawn" }
    }

    private fun luminance(argb: Int): Double {
        val r = (argb shr 16 and 0xFF) / 255.0
        val g = (argb shr 8 and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }
}
