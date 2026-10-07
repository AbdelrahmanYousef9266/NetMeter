// Fixture: production code that references queryEventStats (PRIV-CTRL-012). Must fail.
package fixture

fun eventStats(manager: dynamic) = manager.queryEventStats(0, 0L, 1L)
