package fixture

/**
 * Builds the database for one process. Never call enableMultiInstanceInvalidation() or
 * setMultiInstanceInvalidationServiceIntent(): the service is removed (SEC-CTRL-018). Comments may name them.
 */
fun build(builder: RoomDatabase.Builder<AppDatabase>) =
    builder.setDriver(AndroidSQLiteDriver()).build() // not enableMultiInstanceInvalidation
