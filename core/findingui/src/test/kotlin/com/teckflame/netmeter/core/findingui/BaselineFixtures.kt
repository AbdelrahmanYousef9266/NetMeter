package com.teckflame.netmeter.core.findingui

import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import java.time.LocalDate
import java.time.ZoneId

/**
 * B-01 findings for the text tests (V0.9 step 8): one app not pre-installed, from an app store, steady at 2 MB a day
 * with 60 MB on the last two days of the 31-day window, through the real rule (two phases, as the scan runs it).
 */
internal object BaselineFixtures {
    private val window = BaselineWindow.before(LocalDate.of(2026, 10, 14), ZoneId.of("UTC"))
    private val at = window.end.plusSeconds(HALF_DAY)

    fun scanned(): List<ScannedApp> {
        val app = AppSecurityTestData.app(packageName = "test.base.text", installer = AppSecurityTestData.noInstaller)
        val source = InstallSource(InstallSourceCategory.APP_STORE, null)
        val from = window.from.toEpochDay()
        val rows = (0 until window.days).map { day ->
            AppDaySent(app.packageName, from + day, if (day >= window.days - 2) UNUSUAL else USUAL)
        }
        val history = BaselineHistory.Days.of(window, rows, mapOf(app.packageName to from))
        val covered = CoveredRange(from, from + window.days - 1, from)
        val entry = AppFindings(app, source, TestFindingRules.app.evaluate(app, source, at))
        val assessment = TestFindingRules.baseline.assess(history, covered, emptyMap())
        val outcome = TestFindingRules.baseline.evaluate(listOf(entry), assessment, at)
        check(outcome.findings.size == 1) { "the fixture makes one B-01 finding" }
        return listOf(ScannedApp(app, source, entry.findings + outcome.findings))
    }

    private const val HALF_DAY = 43_200L
    private const val USUAL = 2_000_000L
    private const val UNUSUAL = 60_000_000L
}
