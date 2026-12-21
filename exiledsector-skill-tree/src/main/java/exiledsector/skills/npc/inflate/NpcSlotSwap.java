package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class NpcSlotSwap {

    private NpcSlotSwap() {
    }

    public static boolean affordable(NpcOrdnance ordnance, ShipVariantAPI variant, WeaponSpecAPI weapon, List<WeaponSlotAPI> slots) {
        return affordable(ordnance, variant, weapon, slots, 0);
    }

    public static boolean affordable(NpcOrdnance ordnance, ShipVariantAPI variant, WeaponSpecAPI weapon, List<WeaponSlotAPI> slots, int reservedOp) {
        return affordsExtraCost(ordnance, variant, extraCost(ordnance, variant, weapon, slots), reservedOp);
    }

    public static boolean wingAffordable(NpcOrdnance ordnance, ShipVariantAPI variant, int bayIndex, FighterWingSpecAPI wing) {
        FighterWingSpecAPI fitted = wingSpec(variant.getWingId(bayIndex));
        float extraCost = ordnance.wingCost(wing, variant) - (fitted == null ? 0f : ordnance.wingCost(fitted, variant));
        return affordsExtraCost(ordnance, variant, extraCost, 0);
    }

    public static void swap(NpcOrdnance ordnance, ShipVariantAPI variant, WeaponSpecAPI weapon, List<WeaponSlotAPI> slots) {
        for (WeaponSlotAPI slot : slots) {
            variant.clearSlot(slot.getId());
            variant.addWeapon(slot.getId(), weapon.getWeaponId());
        }
        settleOrdnance(ordnance, variant);
    }

    public static void swapWing(NpcOrdnance ordnance, ShipVariantAPI variant, int bayIndex, FighterWingSpecAPI wing) {
        variant.setWingId(bayIndex, wing.getId());
        settleOrdnance(ordnance, variant);
    }

    private static boolean affordsExtraCost(NpcOrdnance ordnance, ShipVariantAPI variant, float extraCost, int reservedOp) {
        return extraCost <= ordnance.spareOrdnance(variant) - reservedOp + variant.getNumFluxVents() + variant.getNumFluxCapacitors();
    }

    private static void settleOrdnance(NpcOrdnance ordnance, ShipVariantAPI variant) {
        float spare = ordnance.spareOrdnance(variant);
        while (spare < 0f && variant.getNumFluxVents() + variant.getNumFluxCapacitors() > 0) {
            if (variant.getNumFluxCapacitors() >= variant.getNumFluxVents()) {
                variant.setNumFluxCapacitors(variant.getNumFluxCapacitors() - 1);
            } else {
                variant.setNumFluxVents(variant.getNumFluxVents() - 1);
            }
            spare += 1f;
        }
        if (spare >= 1f) {
            ordnance.spendSpareOnFlux(variant);
        }
    }

    public static Set<String> applyAll(NpcOrdnance ordnance, ShipVariantAPI variant, Map<String, String> weaponIdsBySlot) {
        Set<String> applied = new LinkedHashSet<>();
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        if (hullSpec == null) {
            return applied;
        }
        for (Map.Entry<String, String> slotWeapon : new TreeMap<>(weaponIdsBySlot).entrySet()) {
            WeaponSlotAPI slot = hullSpec.getWeaponSlotAPI(slotWeapon.getKey());
            WeaponSpecAPI weapon = weaponSpec(slotWeapon.getValue());
            if (weapon == null || !NpcSlotPairs.isFittable(slot) || !slot.weaponFits(weapon)) {
                continue;
            }
            if (!weapon.getWeaponId().equals(variant.getWeaponId(slot.getId()))) {
                if (!affordable(ordnance, variant, weapon, List.of(slot))) {
                    continue;
                }
                swap(ordnance, variant, weapon, List.of(slot));
            }
            applied.add(slot.getId());
        }
        return applied;
    }

    private static float extraCost(NpcOrdnance ordnance, ShipVariantAPI variant, WeaponSpecAPI weapon, List<WeaponSlotAPI> slots) {
        float extraCost = 0f;
        for (WeaponSlotAPI slot : slots) {
            WeaponSpecAPI fitted = variant.getWeaponSpec(slot.getId());
            extraCost += ordnance.weaponCost(weapon, variant) - (fitted == null ? 0f : ordnance.weaponCost(fitted, variant));
        }
        return extraCost;
    }

    private static WeaponSpecAPI weaponSpec(String weaponId) {
        try {
            return weaponId == null ? null : Global.getSettings().getWeaponSpec(weaponId);
        } catch (RuntimeException e) {
            return null;
        }
    }
    static FighterWingSpecAPI wingSpec(String wingId) {
        try {
            return wingId == null || wingId.isEmpty() ? null : Global.getSettings().getFighterWingSpec(wingId);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
