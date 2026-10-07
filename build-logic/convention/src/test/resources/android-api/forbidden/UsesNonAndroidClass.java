package fixture;

// java.net.http does not exist on Android at all.
public class UsesNonAndroidClass {
    public static Object client() {
        return java.net.http.HttpClient.newHttpClient();
    }
}
