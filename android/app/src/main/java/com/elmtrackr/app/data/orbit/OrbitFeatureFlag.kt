package com.elmtrackr.app.data.orbit

import com.elmtrackr.app.BuildConfig
import javax.inject.Inject

/**
 * Whether ElmTrackr Orbit is in this build.
 *
 * `BuildConfig.ORBIT_ENABLED`, behind a class so that the things it switches off —
 * the viewer, the deep link, and the entry points that follow — can be tested both
 * ways. A constant read in place cannot be: a test would only ever see the value the
 * test build was compiled with.
 */
open class OrbitFeatureFlag @Inject constructor() {
    open val enabled: Boolean get() = BuildConfig.ORBIT_ENABLED
}
