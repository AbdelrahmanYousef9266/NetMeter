package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.ui.graphics.ImageBitmap
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.domain.usecase.UpdateFindingMarksUseCase
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import java.io.IOException
import java.time.ZoneId

/** Fixed display lookups: every app is called "Name of <package>", version "1.0", no icon. */
internal class FakeAppDisplaySource : AppDisplaySource {
    override suspend fun label(packageName: String): String = "Name of $packageName"

    override suspend fun icon(packageName: String, sizePx: Int): ImageBitmap? = null

    override suspend fun version(packageName: String): String = "1.0"
}

/**
 * An [InstalledAppsRepository] whose reads wait for [release] (one per read), so a test can look at the screen while
 * a scan runs, cancel it, or let it fail.
 */
internal class GatedInstalledApps(var apps: List<InstalledApp> = emptyList()) : InstalledAppsRepository {
    override val ownPackageName: String = AppSecurityTestData.NETMETER
    private var gate = CompletableDeferred<Boolean>()
    var reads = 0
        private set

    override suspend fun installedApps(): List<InstalledApp> {
        reads++
        val succeed = gate.await()
        gate = CompletableDeferred()
        if (!succeed) throw IOException("package list")
        return apps
    }

    /** Lets the waiting read finish ([succeed]) or fail. */
    fun release(succeed: Boolean = true) {
        gate.complete(succeed)
    }
}

/** The session the ViewModels share, over [installed] and [marks]; the scan date is 2026-10-09 (UTC). */
internal fun testSession(
    installed: InstalledAppsRepository,
    marks: FakeFindingMarkRepository,
    dispatcher: CoroutineDispatcher,
): AppScanSession {
    val clock = FakeClock(now = AppSecurityTestData.scanTime, zone = ZoneId.of("UTC"))
    return AppScanSession(
        ScanAppsUseCase(
            installed,
            marks,
            clock,
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        ),
        UpdateFindingMarksUseCase(marks, clock),
        clock,
        dispatcher,
    )
}

/** A sideloaded app with accessibility and notification access: one R-01 finding ("Review recommended"). */
internal val reviewApp = app(
    packageName = "com.example.reader",
    installer = fromFile,
    specialAccess = access(SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS),
)

/** A debuggable app from Google Play: one R-08 finding ("For your information"). */
internal val infoApp = app(packageName = "com.example.debug", debuggable = true)

/** An app without findings. */
internal val plainApp = app(packageName = "com.example.plain")
