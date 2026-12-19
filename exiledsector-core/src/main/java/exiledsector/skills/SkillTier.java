package exiledsector.skills;

import exiledsector.items.ItemType;

public enum SkillTier {

    SMALL(1f),
    NOTABLE(1f),
    KEYSTONE(1f),
    WORMHOLE(1.3f),
    WORMHOLE_EXIT(1.3f),
    ROOT(2.5f),
    SOCKET(1.2f),
    STABLE_LOCATION(1.2f);

    private final float sizeMultiplier;

    SkillTier(float sizeMultiplier) {
        this.sizeMultiplier = sizeMultiplier;
    }

    public float getSizeMultiplier() {
        return sizeMultiplier;
    }

    public boolean isWormhole() {
        return this == WORMHOLE || this == WORMHOLE_EXIT;
    }

    public boolean holdsItem() {
        return ItemType.anyHeldBy(this);
    }
}
