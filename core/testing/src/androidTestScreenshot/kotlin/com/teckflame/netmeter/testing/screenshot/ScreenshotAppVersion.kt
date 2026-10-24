package com.teckflame.netmeter.testing.screenshot

/**
 * V0.96 step 5: the app's version as Settings and About & Privacy show it in the screenshots (a feature module's test
 * can't read `:app`'s `BuildConfig`). `ScreenshotAppVersionTest` (`:feature:settings`, JVM) checks that it equals
 * `versionName` and `versionCode` in `app/build.gradle.kts`, so the screenshots never show an old version again.
 */
object ScreenshotAppVersion {
    const val NAME: String = "0.96.0"
    const val CODE: Long = 9600
}
