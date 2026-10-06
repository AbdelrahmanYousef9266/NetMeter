// Fixture: production code that references UsageStatsManager (PRIV-CTRL-012). Must fail.
package fixture

import android.app.usage.UsageStatsManager

fun manager(context: android.content.Context) = context.getSystemService(UsageStatsManager::class.java)
