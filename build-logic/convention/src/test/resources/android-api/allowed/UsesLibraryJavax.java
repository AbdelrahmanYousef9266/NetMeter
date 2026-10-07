package fixture;

import javax.inject.Provider;

// javax.inject is not in Android's API; a library on the app's runtime classpath ships it in the APK.
public class UsesLibraryJavax {
    public static String get(Provider<String> provider) {
        return provider.get();
    }
}
