package exiledsector.items.subroutine.doctrine;

import exiledsector.data.EnumKeys;

import java.util.Arrays;
import java.util.stream.Collectors;

public enum DoctrineBehaviour {

    REWRITE,
    AUGMENT;

    public String id() {
        return name();
    }

    public static DoctrineBehaviour byIdOrNull(String id) {
        return EnumKeys.parse(DoctrineBehaviour.class, id);
    }

    public static String ids() {
        return Arrays.stream(values()).map(DoctrineBehaviour::id).collect(Collectors.joining(", "));
    }
}
