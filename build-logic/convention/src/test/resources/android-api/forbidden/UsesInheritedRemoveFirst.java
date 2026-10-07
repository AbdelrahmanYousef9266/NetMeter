package fixture;

import java.util.ArrayList;

// The call is compiled against ArrayList, but Android lists removeFirst() only on SequencedCollection (API 35),
// which List implements from API 35.
public class UsesInheritedRemoveFirst {
    public static String first(ArrayList<String> list) {
        return list.removeFirst();
    }
}
