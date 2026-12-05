package exiledsector.skills.npc.level;

import exiledsector.ModSettings;
import exiledsector.skills.skilleffect.render.Fade;

public final class NpcElite {

    public static final String TREE_SIZE_MIN_PERCENT_FIELD_ID = "exiledSector_npcEliteTreeSizeMinPercent";
    public static final String TREE_SIZE_MAX_PERCENT_FIELD_ID = "exiledSector_npcEliteTreeSizeMaxPercent";
    public static final String OTHER_SHIP_CHANCE_FIELD_ID = "exiledSector_npcEliteOtherShipChance";
    public static final String BONUS_MULTIPLIER_FIELD_ID = "exiledSector_npcEliteBonusMultiplier";

    public static final int DEFAULT_TREE_SIZE_MIN_PERCENT = 110;
    public static final int DEFAULT_TREE_SIZE_MAX_PERCENT = 140;
    public static final int DEFAULT_OTHER_SHIP_CHANCE_PERCENT = 100;
    public static final float DEFAULT_BONUS_MULTIPLIER = 1.3f;

    private NpcElite() {
    }

    public static NpcTreeSize.PercentRange treeSizeRange(float eliteShare) {
        NpcTreeSize.PercentRange regularRange = NpcTreeSize.percentRange();
        if (eliteShare <= 0f) {
            return regularRange;
        }
        NpcTreeSize.PercentRange eliteRange = NpcTreeSize.rangeOf(ModSettings.intOr(TREE_SIZE_MIN_PERCENT_FIELD_ID, DEFAULT_TREE_SIZE_MIN_PERCENT),
                ModSettings.intOr(TREE_SIZE_MAX_PERCENT_FIELD_ID, DEFAULT_TREE_SIZE_MAX_PERCENT));
        return blend(regularRange, eliteRange, eliteShare);
    }

    static NpcTreeSize.PercentRange blend(NpcTreeSize.PercentRange regularRange, NpcTreeSize.PercentRange eliteRange, float eliteShare) {
        float share = Fade.unit(eliteShare);
        return new NpcTreeSize.PercentRange(Math.round(Fade.lerp(regularRange.min(), eliteRange.min(), share)),
                Math.round(Fade.lerp(regularRange.max(), eliteRange.max(), share)));
    }

    public static float otherShipChance(float eliteShare) {
        float regularChance = NpcTreeConfig.otherShipChance();
        if (eliteShare <= 0f) {
            return regularChance;
        }
        float eliteChance = ModSettings.percentOr(OTHER_SHIP_CHANCE_FIELD_ID, DEFAULT_OTHER_SHIP_CHANCE_PERCENT) / 100f;
        return Fade.lerp(regularChance, eliteChance, Fade.unit(eliteShare));
    }

    public static float configuredBonusMultiplier() {
        return Math.max(1f, ModSettings.floatOr(BONUS_MULTIPLIER_FIELD_ID, DEFAULT_BONUS_MULTIPLIER));
    }

    public static float bonusMultiplier(float eliteShare, float eliteMultiplier) {
        return Fade.lerp(1f, eliteMultiplier, Fade.unit(eliteShare));
    }
}
