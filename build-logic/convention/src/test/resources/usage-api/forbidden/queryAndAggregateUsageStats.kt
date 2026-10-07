// Fixture: production code that references queryAndAggregateUsageStats (PRIV-CTRL-012). Must fail.
package fixture

fun aggregate(manager: dynamic) = manager.queryAndAggregateUsageStats(0L, 1L)
