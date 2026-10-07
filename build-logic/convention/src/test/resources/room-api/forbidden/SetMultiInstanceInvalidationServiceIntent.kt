package fixture

fun build(builder: RoomDatabase.Builder<AppDatabase>, intent: Intent) =
    builder.setMultiInstanceInvalidationServiceIntent(intent).build()
