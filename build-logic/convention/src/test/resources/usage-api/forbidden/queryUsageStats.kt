// Fixture: production code that references queryUsageStats (PRIV-CTRL-012). Must fail.
package fixture

fun daily(manager: Any) = (manager as android.app.usage.UsageStatsManager).queryUsageStats(0, 0L, 1L)
