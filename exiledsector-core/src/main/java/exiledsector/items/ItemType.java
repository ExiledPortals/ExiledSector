package exiledsector.items;

import exiledsector.data.EnumKeys;

import java.util.Arrays;
import java.util.stream.Collectors;

public enum ItemType {

    SUBROUTINE("subroutine"),
    HULL_ITEM("hull_item"),
    STAR_CHART("star_chart"),
    WORMHOLE_ANCHOR("wormhole_anchor");

    private final String id;

    ItemType(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static ItemType byIdOrNull(String id) {
        return EnumKeys.byId(values(), ItemType::id, id);
    }

    public static String ids() {
        return Arrays.stream(values()).map(ItemType::id).collect(Collectors.joining(", "));
    }
}
