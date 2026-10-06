// Fixture: production code that references queryEvents (PRIV-CTRL-012). Must fail.
package fixture

fun events(manager: dynamic) = manager.queryEvents(0L, 1L)
