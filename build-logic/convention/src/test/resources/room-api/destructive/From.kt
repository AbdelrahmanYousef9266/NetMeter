package fixture

fun build(builder: RoomDatabase.Builder<AppDatabase>) =
    builder.fallbackToDestructiveMigrationFrom(true, 1, 2).build()
