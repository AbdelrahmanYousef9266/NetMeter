// Fixture: what NetMeter does use (PRIV-CTRL-012). Must pass.
package fixture

import android.Manifest
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager

/**
 * Documentation may explain the rule: NetMeter never uses UsageStatsManager, UsageEvents, or queryEvents.
 * /* Nested comment mentioning UsageStats. */ Still a comment.
 */
fun summary(manager: NetworkStatsManager): NetworkStats = manager.querySummary(1, null, 0L, 1L)

// Usage Access itself is allowed; only app-use history is not: USAGE_STATS_SERVICE, queryUsageStats.
const val PERMISSION = Manifest.permission.PACKAGE_USAGE_STATS

val url = "https://example.com/path" // A string with slashes, then a comment mentioning UsageEvents.

val escaped = "quote \" then // not a comment start"

val raw = """
    multi-line raw string without the forbidden names
"""
