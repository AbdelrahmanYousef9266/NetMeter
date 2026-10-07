package fixture;

import java.time.LocalDate;

// LocalDate.EPOCH: a field added on Android in API 34.
public class UsesEpochField {
    public static LocalDate epoch() {
        return LocalDate.EPOCH;
    }
}
