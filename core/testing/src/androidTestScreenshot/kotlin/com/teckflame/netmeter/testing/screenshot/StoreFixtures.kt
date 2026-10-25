package com.teckflame.netmeter.testing.screenshot

/**
 * V0.96 step 7: the invented, neutral app names of the Play store screenshots ([ScreenshotRule.captureStore]). No
 * real brand, app, or person name: each was searched for and is not an existing app's or brand's name as far as the
 * search shows (names close to a known brand were replaced: "Pocket Reader" (Pocket), "Daylog" (Daylio), "Sync Box"
 * (Box, Syncbox), "Photo Shelf" (PhotoShelter)). The packages are the fixtures' `com.example.*` (a reserved
 * documentation domain) and Android's package installer, which is named like an invented file manager here. A
 * package without a name here fails the test instead of showing its package name or a made-up "Name of …".
 */
object StoreFixtures {
    /** The apps of the store screenshots, by package. */
    val APP_NAMES: Map<String, String> = mapOf(
        "com.example.reader" to "Plain Reader",
        "com.example.sync" to "Night Backup",
        "com.example.debug" to "Picture Drawer",
        "com.example.diary" to "Small Diary",
        "com.google.android.packageinstaller" to "Tidy Files",
    )

    /** The App usage rows, most data first (no packages: the rows show names only). */
    val USAGE_NAMES: List<String> = listOf("Plain Reader", "Night Backup", "Small Diary", "Picture Drawer", "Tidy Files")

    /** The invented name of [packageName]; fails for a package that has none. */
    fun appName(packageName: String): String =
        requireNotNull(APP_NAMES[packageName]) { "No invented store name for $packageName" }
}
