// Fixture: production code that references USAGE_STATS_SERVICE (PRIV-CTRL-012). Must fail.
package fixture

fun service(context: android.content.Context) = context.getSystemService(android.content.Context.USAGE_STATS_SERVICE)
