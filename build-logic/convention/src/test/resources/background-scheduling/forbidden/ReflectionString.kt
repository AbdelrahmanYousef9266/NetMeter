package fixture

// Reflection by name is caught: string literals are checked, only comments are ignored.
val workManager: Class<*> = Class.forName("androidx.work.WorkManager")
