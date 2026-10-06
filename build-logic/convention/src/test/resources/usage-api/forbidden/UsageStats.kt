// Fixture: production code that references UsageStats (PRIV-CTRL-012). Must fail.
package fixture

fun firstUse(stats: android.app.usage.UsageStats) = stats.firstTimeStamp
