package exiledsector.items.subroutine.doctrine;

import exiledsector.data.EnumKeys;

public enum DoctrineInfestation {

    THREAT,
    SHROUD;

    public static DoctrineInfestation byDataKeyOrNull(String dataKey) {
        return EnumKeys.parse(DoctrineInfestation.class, dataKey);
    }

    public static String dataKeys() {
        return String.join(", ", EnumKeys.keys(DoctrineInfestation.class));
    }
}
