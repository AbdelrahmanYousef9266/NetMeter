package fixture

fun build(builder: RoomDatabase.Builder<AppDatabase>) =
    builder.enableMultiInstanceInvalidation().build()
