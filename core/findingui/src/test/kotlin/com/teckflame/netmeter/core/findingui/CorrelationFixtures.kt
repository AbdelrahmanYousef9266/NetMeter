package com.teckflame.netmeter.core.findingui

import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.rules.TestFindingRules

/**
 * C-01 and C-02 findings for the text tests (V0.7 step 10b): the apps of `CorrelationOutputSnapshotTest` that are in
 * scope (not pre-installed, every other install source, every capability set, no shared user ID) under the histories
 * that make the rules fire there (3 days at T, 4 days above T, 7 days at T), through the real rules.
 */
internal object CorrelationFixtures {
    val at = CorrelationTestData.window.end.plusSeconds(HALF_DAY)

    /** Every app with its findings after correlation, once per firing history. */
    fun scanned(): List<ScannedApp> {
        val entries = InstallSourceCategory.entries.filter { it != InstallSourceCategory.APP_STORE }
            .flatMapIndexed { categoryIndex, category ->
                CAPABILITIES.mapIndexed { index, (granted, access) ->
                    val app = AppSecurityTestData.app(
                        packageName = "test.corr.%02d%02d".format(categoryIndex, index),
                        installer = AppSecurityTestData.noInstaller,
                        granted = granted,
                        specialAccess = AppSecurityTestData.access(*access.toTypedArray()),
                    )
                    val source = InstallSource(category, null)
                    AppFindings(app, source, TestFindingRules.app.evaluate(app, source, at))
                }
            }
        val packages = entries.map { it.app.packageName }
        return HISTORIES.flatMap { days ->
            val history = CorrelationTestData.history(packages.associateWith { days })
            TestFindingRules.correlation.evaluate(entries, history, at).apps
                .map { ScannedApp(it.app, it.source, it.findings) }
        }
    }

    private const val HALF_DAY = 43_200L
    private const val MICROPHONE = "android.permission.RECORD_AUDIO"
    private const val CAMERA = "android.permission.CAMERA"

    private val HISTORIES = listOf(
        CorrelationTestData.days(3),
        CorrelationTestData.days(4, CorrelationTestData.T * 3),
        CorrelationTestData.days(7),
    )

    private val CAPABILITIES: List<Pair<Set<String>, List<SpecialAccess>>> = listOf(
        setOf(MICROPHONE) to emptyList(),
        setOf(CAMERA) to emptyList(),
        setOf(MICROPHONE, CAMERA) to emptyList(),
        emptySet<String>() to listOf(SpecialAccess.ACCESSIBILITY),
        setOf(MICROPHONE) to listOf(SpecialAccess.ACCESSIBILITY),
    )
}
