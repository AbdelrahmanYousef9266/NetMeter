package fixture

/*
 * Passes: the forbidden names appear only in comments. NetMeter never uses androidx.work, WorkManager,
 * android.app.job, JobScheduler, JobService, JobInfo, AlarmManager, ALARM_SERVICE, AlarmManagerCompat,
 * startForegroundService, startForeground, LifecycleService, AbstractThreadedSyncAdapter, or SyncAdapter,
 * and no class here extends Service or BroadcastReceiver ("class Sync : Service()").
 */

// Look-alike names are allowed: whole words only.
class ServiceLocator(private val workManagerLike: Int)

interface DataService {
    fun startForegroundTimer()
}

class Scan : DataService {
    override fun startForegroundTimer() = Unit
}

val visibleOnly = "Runs only while a screen is visible."
