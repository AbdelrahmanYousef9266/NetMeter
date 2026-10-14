package fixture

import android.content.Context

fun alarms(context: Context) = context.getSystemService(Context.ALARM_SERVICE)
