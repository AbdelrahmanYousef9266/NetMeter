# NetMeter R8 rules for the release build (SEC-CTRL-004).
#
# Libraries (AndroidX, Compose, Hilt, kotlinx-serialization) ship their own consumer rules.
# Add a keep rule here only for a concrete, documented failure, never speculatively.

# NFR-SECURITY-009: remove verbose, debug, and info logging from release builds.
# Warning and error logs are kept so that platform crash reports stay useful.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static boolean isLoggable(java.lang.String, int);
}
