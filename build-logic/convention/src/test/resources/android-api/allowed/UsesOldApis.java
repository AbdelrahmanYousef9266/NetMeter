package fixture;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.function.Supplier;

// Everything here is on Android at API 29 or lower. isAfter is listed only on ChronoLocalDate, stream() only on
// Collection; the lambda and the string concatenation compile to invokedynamic bootstraps that D8 rewrites.
public class UsesOldApis {
    public static String all(Instant now, ZoneId zone, ArrayList<String> list) {
        LocalDate today = now.atZone(zone).toLocalDate();
        boolean after = today.isAfter(LocalDate.MAX);
        long count = list.stream().count();
        Supplier<String> label = () -> "day " + today;
        return label.get() + after + count;
    }
}
