package exiledsector.skills.npc.level;

import exiledsector.ModSettings;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.skilleffect.render.Fade;

import java.util.Random;

public final class NpcElite {

    public static final String TREE_SIZE_MIN_PERCENT_FIELD_ID = "exiledSector_npcEliteTreeSizeMinPercent";
    public static final String TREE_SIZE_MAX_PERCENT_FIELD_ID = "exiledSector_npcEliteTreeSizeMaxPercent";
    public static final String OTHER_SHIP_CHANCE_FIELD_ID = "exiledSector_npcEliteOtherShipChance";
    public static final String BONUS_MULTIPLIER_FIELD_ID = "exiledSector_npcEliteBonusMultiplier";
    public static final String NODE_CAP_BONUS_PERCENT_FIELD_ID = "exiledSector_npcEliteNodeCapBonusPercent";

    public static final int DEFAULT_TREE_SIZE_MIN_PERCENT = 110;
    public static final int DEFAULT_TREE_SIZE_MAX_PERCENT = 140;
    public static final int DEFAULT_OTHER_SHIP_CHANCE_PERCENT = 100;
    public static final float DEFAULT_BONUS_MULTIPLIER = 1.3f;
    public static final int DEFAULT_NODE_CAP_BONUS_PERCENT = 25;
    public static final int MAX_NODE_CAP_BONUS_PERCENT = 200;
    static final NpcTreeSize.PercentRange UNSCALED_CHART_RANGE = new NpcTreeSize.PercentRange(100, 100);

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

    public static int chartNodeCount(int chartNodes, float eliteShare, int maxNodes, Random random) {
        if (eliteShare <= 0f) {
            return chartNodes;
        }
        NpcTreeSize.PercentRange eliteRange = NpcTreeSize.rangeOf(ModSettings.intOr(TREE_SIZE_MIN_PERCENT_FIELD_ID, DEFAULT_TREE_SIZE_MIN_PERCENT),
                ModSettings.intOr(TREE_SIZE_MAX_PERCENT_FIELD_ID, DEFAULT_TREE_SIZE_MAX_PERCENT));
        NpcTreeSize.PercentRange percentRange = blend(UNSCALED_CHART_RANGE, eliteRange, eliteShare);
        int percent = percentRange.min() + random.nextInt(percentRange.max() - percentRange.min() + 1);
        return Math.max(chartNodes, Math.min(maxNodes, NpcTreeSize.nodesFor(chartNodes, percent)));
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

    public static int nodeCap(int regularCap, float eliteShare) {
        if (eliteShare <= 0f) {
            return regularCap;
        }
        int bonusPercent = Math.max(0, Math.min(MAX_NODE_CAP_BONUS_PERCENT,
                ModSettings.intOr(NODE_CAP_BONUS_PERCENT_FIELD_ID, DEFAULT_NODE_CAP_BONUS_PERCENT)));
        return nodeCap(regularCap, ShipLevelConfig.maxAllocatedNodesBesidesRoot(), bonusPercent, eliteShare);
    }

    static int nodeCap(int regularCap, int playerNodeCap, int bonusPercent, float eliteShare) {
        int eliteCap = Math.max(regularCap, Math.round(playerNodeCap * (1f + bonusPercent / 100f)));
        return Math.round(Fade.lerp(regularCap, eliteCap, Fade.unit(eliteShare)));
    }

    public static float configuredBonusMultiplier() {
        return Math.max(1f, ModSettings.floatOr(BONUS_MULTIPLIER_FIELD_ID, DEFAULT_BONUS_MULTIPLIER));
    }

    public static float bonusMultiplier(float eliteShare, float eliteMultiplier) {
        return Fade.lerp(1f, eliteMultiplier, Fade.unit(eliteShare));
    }
}
