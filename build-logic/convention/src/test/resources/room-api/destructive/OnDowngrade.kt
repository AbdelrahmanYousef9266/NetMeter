package fixture

fun build(builder: RoomDatabase.Builder<AppDatabase>) =
    builder.fallbackToDestructiveMigrationOnDowngrade(true).build()
