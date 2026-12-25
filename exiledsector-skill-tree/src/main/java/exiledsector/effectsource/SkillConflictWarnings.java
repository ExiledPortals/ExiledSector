package exiledsector.effectsource;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.VariantTags;

public final class SkillConflictWarnings {

    static final String TAG_PREFIX = "exiledSector_conflictRemoved|";
    private static final String SEPARATOR = "|";

    private SkillConflictWarnings() {
    }

    public static void recordRemoval(ShipVariantAPI variant, String removedHullModId, String causeTypeId) {
        clear(variant);
        variant.addTag(TAG_PREFIX + removedHullModId + SEPARATOR + causeTypeId);
    }

    static void clear(ShipVariantAPI variant) {
        VariantTags.removeStartingWith(variant, TAG_PREFIX);
    }

    public static Removal get(ShipVariantAPI variant) {
        String tag = VariantTags.first(variant, TAG_PREFIX);
        if (tag == null) {
            return null;
        }
        String[] parts = tag.substring(TAG_PREFIX.length()).split("\\" + SEPARATOR, 2);
        return parts.length == 2 ? new Removal(parts[0], parts[1]) : null;
    }

    public record Removal(String removedHullModId, String causeTypeId) {
    }
}
