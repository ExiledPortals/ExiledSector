package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.compat.CompatTarget;
import exiledsector.skills.skilleffect.HullSpecCopies;

import java.util.Objects;

public final class ShipSystemSwap {

    static final String HULL_TAG = "exiledSector_systemSwap";
    static final String ORIGINAL_SYSTEM_TAG_PREFIX = HULL_TAG + ":";

    private ShipSystemSwap() {
    }

    public static boolean swapped(ShipHullSpecAPI hullSpec) {
        return hullSpec != null && hullSpec.getTags().stream().anyMatch(ShipSystemSwap::isSwapTag);
    }

    public static String originalSystemId(ShipHullSpecAPI hullSpec) {
        if (hullSpec == null) {
            return null;
        }
        for (String tag : hullSpec.getTags()) {
            if (tag.startsWith(ORIGINAL_SYSTEM_TAG_PREFIX)) {
                return tag.substring(ORIGINAL_SYSTEM_TAG_PREFIX.length());
            }
            if (tag.equals(HULL_TAG)) {
                return null;
            }
        }
        return hullSpec.getShipSystemId();
    }

    public static void sync(ShipVariantAPI variant, String targetSystemId) {
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        if (hullSpec == null) {
            return;
        }
        String originalSystemId = originalSystemId(hullSpec);
        boolean swapWanted = variant.getSource() != VariantSource.STOCK && targetSystemId != null
                && !targetSystemId.equals(originalSystemId) && systemExists(targetSystemId);
        String wantedSystemId = swapWanted ? targetSystemId : originalSystemId;
        if (swapWanted == swapped(hullSpec) && Objects.equals(wantedSystemId, hullSpec.getShipSystemId())) {
            return;
        }
        ShipHullSpecAPI copy = HullSpecCopies.copyOf(hullSpec);
        if (copy == null) {
            return;
        }
        copy.getTags().removeIf(ShipSystemSwap::isSwapTag);
        copy.setShipSystemId(wantedSystemId);
        if (swapWanted) {
            copy.addTag(originalSystemId == null ? HULL_TAG : ORIGINAL_SYSTEM_TAG_PREFIX + originalSystemId);
        }
        variant.setHullSpecAPI(copy);
    }

    public static void restore(ShipVariantAPI variant) {
        sync(variant, null);
    }

    private static boolean isSwapTag(String tag) {
        return tag.equals(HULL_TAG) || tag.startsWith(ORIGINAL_SYSTEM_TAG_PREFIX);
    }

    private static boolean systemExists(String systemId) {
        return Global.getSettings() != null && CompatTarget.specExists(() -> Global.getSettings().getShipSystemSpec(systemId));
    }
}
