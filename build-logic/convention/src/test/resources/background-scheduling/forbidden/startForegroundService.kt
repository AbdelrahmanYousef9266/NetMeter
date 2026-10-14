package fixture

fun start(context: android.content.Context, intent: android.content.Intent) {
    context.startForegroundService(intent)
}
