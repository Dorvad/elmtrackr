package com.elmtrackr.app.data.seasonal

import com.elmtrackr.app.BuildConfig
import javax.inject.Inject

/**
 * Whether the seasonal look is in this build.
 *
 * `BuildConfig.SEASONAL_ENABLED`, behind a class for the reason `OrbitFeatureFlag`
 * is: something that reads the constant in place can only ever be tested with the
 * value the test build was compiled with. The composition reads the constant
 * directly in `MainActivity`; this is for the code outside composition that has to
 * agree with it — the "What's new" sequence, whose first card introduces the look.
 */
open class SeasonalFeatureFlag @Inject constructor() {
    open val enabled: Boolean get() = BuildConfig.SEASONAL_ENABLED
}
