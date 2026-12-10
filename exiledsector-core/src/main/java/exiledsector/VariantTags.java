package exiledsector;

import com.fs.starfarer.api.combat.ShipVariantAPI;

import java.util.ArrayList;
import java.util.List;

public final class VariantTags {

    private VariantTags() {
    }

    public static String first(ShipVariantAPI variant, String prefix) {
        if (variant == null || variant.getTags() == null) {
            return null;
        }
        for (String tag : variant.getTags()) {
            if (tag.startsWith(prefix)) {
                return tag;
            }
        }
        return null;
    }

    public static void removeStartingWith(ShipVariantAPI variant, String... prefixes) {
        if (variant == null || variant.getTags() == null) {
            return;
        }
        List<String> matching = new ArrayList<>();
        for (String tag : variant.getTags()) {
            if (startsWithAny(tag, prefixes)) {
                matching.add(tag);
            }
        }
        matching.forEach(variant::removeTag);
    }

    private static boolean startsWithAny(String tag, String[] prefixes) {
        for (String prefix : prefixes) {
            if (tag.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
