package exiledsector.items.subroutine;

import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.HullItem;
import exiledsector.items.Item;
import exiledsector.skills.radius.RadiusSize;

public final class SubroutineRadius {

    public record Footprint(String centreNodeId, RadiusSize size, String factionId) {
    }

    private SubroutineRadius() {
    }

    public static RadiusSize sizeOf(Item item) {
        return item instanceof HullItem hullItem ? hullItem.radiusSize() : null;
    }

    public static Footprint footprint(Item item, String socketNodeId) {
        if (!(item instanceof HullItem hullItem) || socketNodeId == null) {
            return null;
        }
        RadiusSize size = hullItem.radiusSize();
        return size == null ? null : new Footprint(socketNodeId, size, hullItem.radiusFactionId());
    }

    public static boolean hasRadius(Item item) {
        return sizeOf(item) != null;
    }

    public static String radiusName(RadiusSize size) {
        return Translation.text("socketable.radius." + size.dataKey());
    }

    public static StyledText radiusLine(RadiusSize size) {
        return Translation.msg("socketable.radiusLine").arg("radius", radiusName(size)).styled();
    }
}
