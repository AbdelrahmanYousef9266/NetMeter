// Fixture: reflection by name in Java (PRIV-CTRL-012). Must fail.
package fixture;

class Reflection {
    Object load() throws ClassNotFoundException {
        return Class.forName("android.app.usage.UsageStatsManager");
    }
}
