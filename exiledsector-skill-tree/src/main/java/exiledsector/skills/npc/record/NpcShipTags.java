package exiledsector.skills.npc.record;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.Easing;
import exiledsector.ExiledSector;
import exiledsector.VariantTags;
import exiledsector.skills.npc.level.NpcTreeConfig;
import org.apache.log4j.Logger;

public final class NpcShipTags {

    public static final String LEVELLED_TAG = "exiledSector_npcLevelled";
    public static final String OLD_LEVEL_CAP_TAG_PREFIX = "exiledSector_npcLevelCap|";
    public static final String RECOVERY_TAG_PREFIX = "exiledSector_npcTreeRecovery|";
    public static final String ELITE_TAG_PREFIX = "exiledSector_npcElite|";
    private static final int FULL_ELITE_PERCENT = 100;
    private static final String KEEP = "keep";
    private static final String WIPE = "wipe";
    private static final Logger LOG = Logger.getLogger(NpcShipTags.class);

    private NpcShipTags() {
    }

    public static void tag(ShipVariantAPI variant, Boolean keepTree, float eliteShare) {
        if (!variant.hasTag(LEVELLED_TAG)) {
            variant.addTag(LEVELLED_TAG);
        }
        tagRecovery(variant, keepTree);
        tagElite(variant, eliteShare);
    }

    public static boolean isTagged(ShipVariantAPI variant) {
        return variant.hasTag(LEVELLED_TAG) || VariantTags.first(variant, OLD_LEVEL_CAP_TAG_PREFIX) != null;
    }

    public static void tagRecovery(ShipVariantAPI variant, Boolean keepTree) {
        replaceTag(variant, RECOVERY_TAG_PREFIX, keepTree == null ? null : RECOVERY_TAG_PREFIX + (keepTree ? KEEP : WIPE));
    }

    public static boolean keepsTreeOnRecovery(ShipVariantAPI variant) {
        String recoveryTag = VariantTags.first(variant, RECOVERY_TAG_PREFIX);
        if (recoveryTag == null) {
            return !NpcTreeConfig.recoveredShipsStartBlank();
        }
        return !WIPE.equals(recoveryTag.substring(RECOVERY_TAG_PREFIX.length()));
    }

    public static void tagElite(ShipVariantAPI variant, float eliteShare) {
        int elitePercent = Math.round(Easing.unit(eliteShare) * FULL_ELITE_PERCENT);
        replaceTag(variant, ELITE_TAG_PREFIX, elitePercent <= 0 ? null : ELITE_TAG_PREFIX + elitePercent);
    }

    public static float eliteShareOf(ShipVariantAPI variant) {
        String eliteTag = VariantTags.first(variant, ELITE_TAG_PREFIX);
        if (eliteTag == null) {
            return 0f;
        }
        try {
            return Easing.unit(Integer.parseInt(eliteTag.substring(ELITE_TAG_PREFIX.length())) / (float) FULL_ELITE_PERCENT);
        } catch (NumberFormatException e) {
            LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring malformed elite tag " + eliteTag);
            return 0f;
        }
    }

    public static void removeTag(ShipVariantAPI variant) {
        variant.removeTag(LEVELLED_TAG);
        VariantTags.removeStartingWith(variant, OLD_LEVEL_CAP_TAG_PREFIX, RECOVERY_TAG_PREFIX, ELITE_TAG_PREFIX);
    }

    private static void replaceTag(ShipVariantAPI variant, String prefix, String wantedTag) {
        if (wantedTag != null && wantedTag.equals(VariantTags.first(variant, prefix))) {
            return;
        }
        VariantTags.removeStartingWith(variant, prefix);
        if (wantedTag != null) {
            variant.addTag(wantedTag);
        }
    }
}
