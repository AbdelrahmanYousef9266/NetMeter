package com.teckflame.netmeter.core.data.traffic

import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.network.EmulatorOnly
import com.teckflame.netmeter.core.data.repository.DefaultAppUsageRepository
import com.teckflame.netmeter.core.data.source.usage.AndroidAppIdentityDataSource
import com.teckflame.netmeter.core.data.source.usage.AndroidNetworkStatsDataSource
import com.teckflame.netmeter.core.data.source.usage.AndroidUsageAccessDataSource
import com.teckflame.netmeter.core.data.time.AndroidClock
import com.teckflame.netmeter.core.domain.model.traffic.AppUsageResult
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.GetAppUsageUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V03-013 (FR-TRAFFIC-003..005, ADR-0013): the Usage Access path against the real platform on a CI emulator.
 * The test grants and revokes Usage Access for its own package (`com.teckflame.netmeter.core.data.test`) with
 * `appops set` through `UiAutomation`, and restores the default afterwards.
 *
 * Two guards, both required, as for the V0.2 transition tests: the instrumentation argument
 * `runEmulatorOnlyTests=true` (set only by the CI workflow on scheduled and manual runs) and an emulator build. On a
 * phone, or without the argument, every test is skipped, so `connectedDebugAndroidTest` never changes the phone's
 * Usage Access setting.
 */
@EmulatorOnly
@RunWith(AndroidJUnit4::class)
class UsageAccessEmulatorTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = DefaultAppUsageRepository(
        networkStats = AndroidNetworkStatsDataSource(context),
        usageAccess = AndroidUsageAccessDataSource(context),
        appIdentity = AndroidAppIdentityDataSource(context),
        ioDispatcher = Dispatchers.IO,
    )
    private val clock = AndroidClock()
    private var changedSetting = false

    @Before
    fun onlyOnRequestedEmulatorRuns() {
        val requested = InstrumentationRegistry.getArguments().getString(RUN_ARGUMENT) == "true"
        assumeTrue("Runs only with the instrumentation argument $RUN_ARGUMENT=true", requested)
        assumeTrue("Never runs on a physical device", Build.HARDWARE in setOf("ranchu", "goldfish"))
    }

    /** Restores the default Usage Access state, whatever the test did. Runs only if a test changed it. */
    @After
    fun restoreUsageAccess() {
        if (changedSetting) setUsageAccess("default")
    }

    @Test
    fun grantedUsageAccessQueriesRealUsage(): Unit = runBlocking {
        setUsageAccess("allow")

        assertEquals(UsageAccess.GRANTED, repository.usageAccess())
        val interval = UsageRange.LAST_24_HOURS.interval(clock.now(), clock.zone())
        assertTrue("Per-app query succeeds", repository.uidUsage(interval) is DomainResult.Success)
        assertTrue("Whole-device query succeeds", repository.deviceUsage(interval) is DomainResult.Success)
        val result = GetAppUsageUseCase(repository, clock)(UsageRange.TODAY)
        assertTrue("Use case returns a report: $result", result is AppUsageResult.Report)
    }

    /**
     * Without Usage Access Android does not throw: it returns only the caller's own usage (probe P1 and P5 on the
     * phone: `Success(value=[])`). So no other app's usage can appear, and the use case reports NotGranted because it
     * checks access before querying.
     */
    @Test
    fun revokedUsageAccessShowsNoOtherAppsUsage(): Unit = runBlocking {
        setUsageAccess("ignore")

        assertEquals(UsageAccess.NOT_GRANTED, repository.usageAccess())
        val interval = UsageRange.LAST_24_HOURS.interval(clock.now(), clock.zone())
        val usage = repository.uidUsage(interval)
        assertTrue("Query answered: $usage", usage is DomainResult.Success)
        val otherUids = (usage as DomainResult.Success).value.map { it.uid }.filter { it != Process.myUid() }
        assertEquals("No other app's usage without Usage Access", emptyList<Int>(), otherUids)
        assertEquals(AppUsageResult.NotGranted, GetAppUsageUseCase(repository, clock)(UsageRange.TODAY))
    }

    private fun setUsageAccess(mode: String) {
        changedSetting = true
        shell("appops set ${context.packageName} GET_USAGE_STATS $mode")
    }

    private fun shell(command: String): String {
        val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
    }

    private companion object {
        const val RUN_ARGUMENT = "runEmulatorOnlyTests"
    }
}
