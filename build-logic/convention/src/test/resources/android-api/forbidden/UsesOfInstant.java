package fixture;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

// RISK-041: LocalDate.ofInstant is Java 9, but on Android only from API 34.
public class UsesOfInstant {
    public static LocalDate today(Instant now, ZoneId zone) {
        return LocalDate.ofInstant(now, zone);
    }
}
