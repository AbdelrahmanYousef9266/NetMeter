package fixture

/**
 * Migrations only. Never fallbackToDestructiveMigration() or fallbackToDestructiveMigrationOnDowngrade():
 * they would delete the user's history without asking (PRIV-CTRL-013). Comments may name them.
 */
fun build(builder: RoomDatabase.Builder<AppDatabase>) =
    builder.addMigrations(MIGRATION_1_2).build() // not fallbackToDestructiveMigrationFrom
