import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.sentry.android.gradle)
}

val localPropsFile = rootProject.file("local.properties")
val localProps = Properties().apply {
    if (localPropsFile.exists()) load(localPropsFile.inputStream())
}
val sentryDsn = localProps.getProperty("sentry.dsn", "")

// Mirrors :app exactly. Nothing is uploaded from a build machine: the mapping for
// a watch release has to be attached deliberately, because a wear crash arrives
// with renamed classes even though the keep file preserves SourceFile and
// LineNumberTable. See wear-play-resubmission-2026-08.md.
sentry {
    autoUploadProguardMapping.set(false)
    autoUploadNativeSymbols.set(false)
    includeSourceContext.set(false)
    telemetry.set(false)
    // Off, unlike :app, and the dependency is declared by hand below instead.
    //
    // Auto-installation adds the whole `sentry-android` bundle. On the phone that is
    // a fair trade; on a watch it is not. Measured on this module's release APK:
    //
    //   3.58 MB  before crash reporting
    //   7.33 MB  with the auto-installed bundle
    //   4.20 MB  with sentry-android-core alone
    //
    // The 3.1 MB in between is mostly sentry-android-ndk, whose libsentry.so is
    // 785 KB in each of four ABIs, plus -replay. Neither earns its place on a wrist:
    // the crashes this module needs to see are JVM crashes on the launch path, and
    // session replay has no business recording a watch screen.
    autoInstallation {
        enabled.set(false)
    }
}

android {
    namespace = "com.elmtrackr.wear"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.elmlaunch.myapp"
        minSdk = 30
        targetSdk = 36
        // Play requires a watch artifact's versionCode to be unique across all
        // form factors of the listing, and the phone module shares this
        // applicationId — so the wear module keeps its own range:
        // 10000 + the phone :app versionCode. Bump both together.
        //
        // 10057 = 10000 + the phone's 57. Play refuses any code at or below one
        // it has already seen. Burned: 10041 (August crash), 10052 (September
        // crash), 10055 (17 Sep 2026 crash + listing missing tile/complication),
        // 10056 (22 Sep 2026: text overlap at large font sizes + no ongoing
        // activity while a shift runs).
        //
        // Whatever ships next must be built from the same commit as its phone
        // counterpart — the two share :wear-sync, so a watch built from a
        // different tree than the phone it talks to is a wire mismatch waiting
        // to happen.
        //
        // 10058 follows the phone's 58 (see app/build.gradle.kts). The watch
        // artifact itself is unchanged by that fix; it moves only to keep the
        // 10000 + phone invariant.
        //
        // 10059 follows the phone's 59 for the December release, 1.4.0. Nothing in
        // the watch app changes in that release; it moves to keep the invariant and
        // so that phone and watch are built from the same commit.
        versionCode = 10059
        versionName = "1.4.0"

        buildConfigField("String", "SENTRY_DSN", "\"$sentryDsn\"")
    }

    // The Play Store only delivers the watch app to a paired watch when it is
    // signed with the SAME certificate as the phone app. This mirrors the phone
    // module (:app) so a release bundle built with the release keystore is a
    // valid companion; without it the wear release would be debug-signed and
    // Play would refuse to pair it with the release-signed phone build.
    val releaseKeystoreFile =
        rootProject.file(localProps.getProperty("KEYSTORE_PATH") ?: "keystore/elmtrackr-release.jks")

    // Same rule as the phone module: a distributable release needs a real key, a
    // verification build has to ask for the debug fallback. The watch APK ships in
    // the same release as the phone one, so a silent debug-signed wear artifact is
    // the same defect.
    val releaseArtifactRequested = gradle.startParameter.taskNames.any {
        Regex("(assemble|bundle|package|install)Release", RegexOption.IGNORE_CASE).containsMatchIn(it)
    }
    val allowDebugSignedRelease =
        (project.findProperty("allowDebugSignedRelease") as String?)?.toBoolean() == true

    signingConfigs {
        create("release") {
            storeFile = releaseKeystoreFile
            storePassword = localProps.getProperty("KEYSTORE_PASSWORD") ?: ""
            keyAlias = localProps.getProperty("KEY_ALIAS") ?: ""
            keyPassword = localProps.getProperty("KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Match the phone module: fall back to debug signing when the upload
            // keystore is absent so release builds stay verifiable locally and on
            // CI. Debug-signed builds are rejected by Play, so this cannot ship by
            // accident.
            signingConfig = when {
                releaseKeystoreFile.exists() -> signingConfigs.getByName("release")
                !releaseArtifactRequested -> signingConfigs.getByName("debug")
                allowDebugSignedRelease -> {
                    logger.warn(
                        "Release keystore not found at $releaseKeystoreFile — signing the wear " +
                            "release build with the DEBUG key because " +
                            "-PallowDebugSignedRelease=true was passed. Verification only.",
                    )
                    signingConfigs.getByName("debug")
                }
                else -> throw GradleException(
                    "Release keystore not found at $releaseKeystoreFile — cannot sign the wear " +
                        "release build. See the phone module's message for the properties to set, " +
                        "or pass -PallowDebugSignedRelease=true for a verification build.",
                )
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    testOptions {
        // Robolectric needs the merged resources to inflate the watch theme.
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    bundle {
        language {
            // Same reason as :app — the watch UI follows the language chosen in
            // the phone app, not the device's, so Play must not install only one.
            enableSplit = false
        }
    }

    androidResources {
        localeFilters += listOf("en", "iw", "ar", "ru")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":wear-sync"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.services.wearable)
    // Crash reporting, core only — see the `sentry` block above for why this is
    // declared here rather than auto-installed.
    implementation(libs.sentry.android.core)
    implementation(libs.androidx.work.runtime.ktx)
    implementation("androidx.concurrent:concurrent-futures-ktx:1.2.0")

    implementation(platform(libs.androidx.compose.bom))
    implementation("androidx.compose.animation:animation")
    implementation(libs.androidx.wear.compose.material3)
    implementation(libs.androidx.wear.compose.foundation)
    implementation(libs.androidx.wear.compose.navigation)

    implementation(libs.androidx.wear.tiles)
    implementation(libs.androidx.wear.tiles.material)
    implementation(libs.androidx.wear.watchface.complications)
    implementation(libs.androidx.wear.ongoing)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // Robolectric, so the launch path is exercised on the JVM in CI.
    //
    // Play rejected this module twice for "does not install or launch without
    // crashing" and the crash was never reproduced, because nothing ran the
    // Application, the tile service or the complication provider anywhere. An
    // emulator is the real test; this is the part of it that can run on every
    // commit.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
