package fixture

abstract class Runner {
    fun go(notification: android.app.Notification) {
        startForeground(1, notification)
    }

    abstract fun startForeground(id: Int, notification: android.app.Notification)
}
