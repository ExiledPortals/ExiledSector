package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.inflate.NpcSlotPairs;
import exiledsector.skills.npc.splash.NpcAutofitRules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

record NpcFluxUnit(List<String> slotIds) {

    NpcFluxUnit {
        slotIds = List.copyOf(slotIds);
    }

    static List<NpcFluxUnit> of(ShipVariantAPI variant, boolean asymmetric) {
        ShipHullSpecAPI hullSpec = variant.getHullSpec();
        Set<String> fittedSlotIds = new TreeSet<>();
        Collection<String> fittedWeaponSlots = variant.getFittedWeaponSlots();
        if (hullSpec == null || fittedWeaponSlots == null) {
            return List.of();
        }
        for (String slotId : fittedWeaponSlots) {
            if (variant.getWeaponSpec(slotId) != null && NpcSlotPairs.isFittable(hullSpec.getWeaponSlotAPI(slotId))) {
                fittedSlotIds.add(slotId);
            }
        }
        return paired(fittedSlotIds, pairsOf(hullSpec, asymmetric));
    }

    static List<NpcFluxUnit> withEmptyMounts(ShipVariantAPI variant, boolean asymmetric) {
        List<NpcFluxUnit> units = new ArrayList<>(of(variant, asymmetric));
        ShipHullSpecAPI hullSpec = variant.getHullSpec();
        if (hullSpec == null) {
            return units;
        }
        Set<String> emptySlotIds = new TreeSet<>();
        for (WeaponSlotAPI slot : hullSpec.getAllWeaponSlotsCopy()) {
            if (NpcSlotPairs.isFittable(slot) && variant.getWeaponSpec(slot.getId()) == null) {
                emptySlotIds.add(slot.getId());
            }
        }
        units.addAll(paired(emptySlotIds, pairsOf(hullSpec, asymmetric)));
        return units;
    }

    private static NpcSlotPairs pairsOf(ShipHullSpecAPI hullSpec, boolean asymmetric) {
        return asymmetric ? NpcSlotPairs.NONE : NpcSlotPairs.of(hullSpec);
    }

    private static List<NpcFluxUnit> paired(Set<String> slotIds, NpcSlotPairs pairs) {
        List<NpcFluxUnit> units = new ArrayList<>();
        Set<String> grouped = new HashSet<>();
        for (String slotId : slotIds) {
            if (!grouped.add(slotId)) {
                continue;
            }
            String partnerSlotId = pairs.partnerOf(slotId);
            if (partnerSlotId != null && slotIds.contains(partnerSlotId) && grouped.add(partnerSlotId)) {
                units.add(new NpcFluxUnit(List.of(slotId, partnerSlotId)));
            } else {
                units.add(new NpcFluxUnit(List.of(slotId)));
            }
        }
        return units;
    }

    static List<WeaponSpecAPI> builtInWeapons(ShipVariantAPI variant) {
        ShipHullSpecAPI hullSpec = variant.getHullSpec();
        Collection<String> fittedWeaponSlots = variant.getFittedWeaponSlots();
        if (hullSpec == null || fittedWeaponSlots == null) {
            return List.of();
        }
        List<WeaponSpecAPI> builtInWeapons = new ArrayList<>();
        for (String slotId : new TreeSet<>(fittedWeaponSlots)) {
            WeaponSlotAPI slot = hullSpec.getWeaponSlotAPI(slotId);
            WeaponSpecAPI weapon = variant.getWeaponSpec(slotId);
            if (weapon != null && slot != null && slot.isBuiltIn() && !slot.isDecorative() && !slot.isSystemSlot()) {
                builtInWeapons.add(weapon);
            }
        }
        return builtInWeapons;
    }

    List<WeaponSpecAPI> weapons(ShipVariantAPI variant) {
        List<WeaponSpecAPI> weapons = new ArrayList<>(slotIds.size());
        for (String slotId : slotIds) {
            WeaponSpecAPI weapon = variant.getWeaponSpec(slotId);
            if (weapon != null) {
                weapons.add(weapon);
            }
        }
        return weapons;
    }

    boolean fitsEverySlot(ShipVariantAPI variant, WeaponSpecAPI weapon) {
        for (String slotId : slotIds) {
            WeaponSlotAPI slot = variant.getHullSpec().getWeaponSlotAPI(slotId);
            if (slot == null || !slot.weaponFits(weapon) || !NpcAutofitRules.arcAllows(slot, weapon)) {
                return false;
            }
        }
        return true;
    }

    String key() {
        return slotIds.get(0);
    }
}
