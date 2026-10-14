package fixture

fun alarms(context: android.content.Context) =
    context.getSystemService(AlarmManager::class.java)
