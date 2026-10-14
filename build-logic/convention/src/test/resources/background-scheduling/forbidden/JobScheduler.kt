package fixture

fun scheduler(context: android.content.Context) =
    context.getSystemService(JobScheduler::class.java)
