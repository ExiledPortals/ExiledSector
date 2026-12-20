package exiledsector.items;

import exiledsector.data.EnumKeys;
import exiledsector.skills.SkillTier;

public enum ItemType {

    HULL_ITEM("hull_item", SkillTier.SOCKET),
    STAR_CHART("star_chart", null),
    WORMHOLE_ANCHOR("wormhole_anchor", SkillTier.STABLE_LOCATION),
    WEAPON("unlocked_weapon", null),
    LPC("unlocked_lpc", null);

    private static final ItemType[] ALL = values();

    private final String id;
    private final SkillTier holdingTier;

    ItemType(String id, SkillTier holdingTier) {
        this.id = id;
        this.holdingTier = holdingTier;
    }

    public String id() {
        return id;
    }

    public SkillTier holdingTier() {
        return holdingTier;
    }

    public boolean socketable() {
        return holdingTier != null;
    }

    public boolean heldBy(SkillTier tier) {
        return socketable() && holdingTier == tier;
    }

    public static boolean anyHeldBy(SkillTier tier) {
        for (ItemType type : ALL) {
            if (type.heldBy(tier)) {
                return true;
            }
        }
        return false;
    }

    public static ItemType byIdOrNull(String id) {
        return EnumKeys.byId(values(), ItemType::id, id);
    }
}
