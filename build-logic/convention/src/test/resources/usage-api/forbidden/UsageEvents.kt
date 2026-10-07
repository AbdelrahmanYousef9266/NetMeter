// Fixture: production code that references UsageEvents (PRIV-CTRL-012). Must fail.
package fixture

fun read(events: android.app.usage.UsageEvents) = events.hasNextEvent()
