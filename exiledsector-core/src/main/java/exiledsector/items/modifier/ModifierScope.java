package exiledsector.items.modifier;

import exiledsector.data.EnumKeys;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum ModifierScope {

    SUBROUTINE("subroutine", ItemType.HULL_ITEM, HullItemType.nonSections()),
    UNIQUE_SUBROUTINE("unique_subroutine", ItemType.HULL_ITEM, HullItemType.nonSections()),
    DOCTRINE("doctrine", ItemType.HULL_ITEM, HullItemType.nonSections()),
    SECTION_ITEM("hull_item", ItemType.HULL_ITEM, HullItemType.sections()),
    STAR_CHART("star_chart", ItemType.STAR_CHART, List.of()),
    WORMHOLE_ANCHOR("wormhole_anchor", ItemType.WORMHOLE_ANCHOR, List.of()),
    WEAPON("unlocked_weapon", ItemType.WEAPON, List.of()),
    LPC("unlocked_lpc", ItemType.LPC, List.of());

    private final String id;
    private final ItemType itemType;
    private final List<HullItemType> hullItemTypes;

    ModifierScope(String id, ItemType itemType, List<HullItemType> hullItemTypes) {
        this.id = id;
        this.itemType = itemType;
        this.hullItemTypes = hullItemTypes;
    }

    public String id() {
        return id;
    }

    public ItemType itemType() {
        return itemType;
    }

    public boolean covers(ItemDefinition definition) {
        return definition != null && definition.type() == itemType
                && (hullItemTypes.isEmpty() || hullItemTypes.contains(definition.hullItemType()));
    }

    public static ModifierScope byIdOrNull(String id) {
        return EnumKeys.byId(values(), ModifierScope::id, id);
    }

    public static String ids() {
        return Arrays.stream(values()).map(ModifierScope::id).collect(Collectors.joining(", "));
    }
}
