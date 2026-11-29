package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShieldSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.skills.skilleffect.HullSpecCopies;
import exiledsector.skills.skilleffect.shield.ShieldSpecWriter.Shield;

import java.util.Map;

public final class ConcordShieldSwap {

    static final String HULL_TAG = "exiledSector_concordShield";
    static final float UPKEEP = 0.4f;
    static final float EFFICIENCY = 0.6f;
    static final float SMALL_HULL_ARC = 150f;
    static final float LARGE_HULL_ARC = 210f;
    private static final Map<HullSize, Float> ARC_BY_HULL_SIZE = Map.of(HullSize.FRIGATE, SMALL_HULL_ARC, HullSize.DESTROYER, SMALL_HULL_ARC,
            HullSize.CRUISER, LARGE_HULL_ARC, HullSize.CAPITAL_SHIP, LARGE_HULL_ARC);

    private ConcordShieldSwap() {
    }

    public static boolean swapped(ShipHullSpecAPI hullSpec) {
        return hullSpec != null && hullSpec.getTags().contains(HULL_TAG);
    }

    public static void sync(ShipVariantAPI variant, boolean wanted) {
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        if (hullSpec == null) {
            return;
        }
        boolean swapped = swapped(hullSpec);
        boolean swapWanted = wanted && variant.getSource() != VariantSource.STOCK && (swapped || convertible(hullSpec));
        if (swapWanted == swapped) {
            return;
        }
        ShipHullSpecAPI copy = HullSpecCopies.copyOf(hullSpec);
        if (copy != null && (swapWanted ? grant(copy) : restore(copy))) {
            variant.setHullSpecAPI(copy);
        }
    }

    public static void restore(ShipVariantAPI variant) {
        sync(variant, false);
    }

    static float arc(HullSize hullSize) {
        return ARC_BY_HULL_SIZE.getOrDefault(hullSize, SMALL_HULL_ARC);
    }

    private static boolean convertible(ShipHullSpecAPI hullSpec) {
        return hullSpec.getShieldSpec() != null && hullSpec.getShieldType() == ShieldType.PHASE && hullSpec.isPhase();
    }

    private static boolean grant(ShipHullSpecAPI copy) {
        ShieldSpecAPI shield = copy.getShieldSpec();
        if (shield == null || !ShieldSpecWriter.write(shield, new Shield(ShieldType.OMNI, arc(copy.getHullSize()), UPKEEP, EFFICIENCY))) {
            return false;
        }
        ShieldSpecAPI concordShield = SecretsOfTheFrontierCompat.concordShield();
        if (concordShield != null) {
            shield.setRingColor(concordShield.getRingColor());
            shield.setInnerColor(concordShield.getInnerColor());
        }
        copy.getHints().add(ShipTypeHints.PHASE);
        copy.addTag(HULL_TAG);
        return true;
    }

    private static boolean restore(ShipHullSpecAPI copy) {
        ShipHullSpecAPI original = Global.getSettings() == null ? null : Global.getSettings().getHullSpec(copy.getHullId());
        ShieldSpecAPI originalShield = original == null ? null : original.getShieldSpec();
        ShieldSpecAPI shield = copy.getShieldSpec();
        if (originalShield == null || shield == null || !ShieldSpecWriter.write(shield, Shield.of(originalShield))) {
            return false;
        }
        shield.setRingColor(originalShield.getRingColor());
        shield.setInnerColor(originalShield.getInnerColor());
        if (!original.getHints().contains(ShipTypeHints.PHASE)) {
            copy.getHints().remove(ShipTypeHints.PHASE);
        }
        copy.getTags().remove(HULL_TAG);
        return true;
    }
}
