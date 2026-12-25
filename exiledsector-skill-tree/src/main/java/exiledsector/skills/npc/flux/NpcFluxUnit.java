package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.inflate.NpcSlotPairs;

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
        NpcSlotPairs pairs = asymmetric ? NpcSlotPairs.NONE : NpcSlotPairs.of(hullSpec);
        List<NpcFluxUnit> units = new ArrayList<>();
        Set<String> grouped = new HashSet<>();
        for (String slotId : fittedSlotIds) {
            if (!grouped.add(slotId)) {
                continue;
            }
            String partnerSlotId = pairs.partnerOf(slotId);
            if (partnerSlotId != null && fittedSlotIds.contains(partnerSlotId) && grouped.add(partnerSlotId)) {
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
            if (slot == null || !slot.weaponFits(weapon)) {
                return false;
            }
        }
        return true;
    }

    String key() {
        return slotIds.get(0);
    }
}
