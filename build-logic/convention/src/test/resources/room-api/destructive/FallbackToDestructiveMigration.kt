package fixture

fun build(builder: RoomDatabase.Builder<AppDatabase>) =
    builder.fallbackToDestructiveMigration(dropAllTables = true).build()
