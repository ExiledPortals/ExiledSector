package exiledsector.harness;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.effectsource.OpReserveHullMods;
import exiledsector.effectsource.SkillConflictWarningHullMod;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.hullmod.InstalledHullMods;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

record ShipFitSnapshot(Map<String, String> weaponsBySlot, List<String> wingIds, Set<String> hullModIds, Set<String> sModIds, int fluxVents,
                       int fluxCapacitors) {

    static final String EMPTY_BAY = "";

    ShipFitSnapshot {
        weaponsBySlot = new TreeMap<>(weaponsBySlot);
        wingIds = List.copyOf(wingIds);
        hullModIds = new TreeSet<>(hullModIds);
        sModIds = new TreeSet<>(sModIds);
    }

    static ShipFitSnapshot of(ShipVariantAPI variant) {
        Map<String, String> weaponsBySlot = new TreeMap<>();
        for (String slotId : variant.getFittedWeaponSlots()) {
            weaponsBySlot.put(slotId, variant.getWeaponId(slotId));
        }
        List<String> wingIds = new ArrayList<>();
        for (String wingId : variant.getWings()) {
            wingIds.add(wingId == null ? EMPTY_BAY : wingId);
        }
        Set<String> hullModIds = new TreeSet<>();
        for (String hullModId : variant.getHullMods()) {
            if (!placedByTheTree(variant, hullModId)) {
                hullModIds.add(hullModId);
            }
        }
        return new ShipFitSnapshot(weaponsBySlot, wingIds, hullModIds, variant.getSMods(), variant.getNumFluxVents(), variant.getNumFluxCapacitors());
    }

    static boolean placedByTheTree(ShipVariantAPI variant, String hullModId) {
        return SkillTreeHullMod.ID.equals(hullModId) || SkillConflictWarningHullMod.ID.equals(hullModId) || OpReserveHullMods.isReserveHullMod(hullModId)
                || InstalledHullMods.isInstalledBySkillTree(variant, hullModId);
    }

    List<String> differencesFrom(ShipFitSnapshot kept) {
        List<String> differences = new ArrayList<>();
        Set<String> slotIds = new TreeSet<>(kept.weaponsBySlot.keySet());
        slotIds.addAll(weaponsBySlot.keySet());
        for (String slotId : slotIds) {
            String keptWeapon = kept.weaponsBySlot.get(slotId);
            String weapon = weaponsBySlot.get(slotId);
            if (!Objects.equals(keptWeapon, weapon)) {
                differences.add(slotId + " holds " + (weapon == null ? "nothing" : weapon) + " instead of " + (keptWeapon == null ? "nothing" : keptWeapon));
            }
        }
        if (!wingIds.equals(kept.wingIds)) {
            differences.add("wings " + wingIds + " instead of " + kept.wingIds);
        }
        addSetDifferences(differences, "hull mod", hullModIds, kept.hullModIds);
        addSetDifferences(differences, "s-mod", sModIds, kept.sModIds);
        if (fluxVents != kept.fluxVents) {
            differences.add(fluxVents + " vents instead of " + kept.fluxVents);
        }
        if (fluxCapacitors != kept.fluxCapacitors) {
            differences.add(fluxCapacitors + " capacitors instead of " + kept.fluxCapacitors);
        }
        return differences;
    }

    private static void addSetDifferences(List<String> differences, String kind, Set<String> current, Set<String> kept) {
        for (String id : kept) {
            if (!current.contains(id)) {
                differences.add("lost " + kind + " " + id);
            }
        }
        for (String id : current) {
            if (!kept.contains(id)) {
                differences.add("gained " + kind + " " + id);
            }
        }
    }

    void restoreOnto(ShipVariantAPI variant) {
        boolean weaponsChanged = false;
        for (String slotId : new ArrayList<>(variant.getFittedWeaponSlots())) {
            if (!weaponsBySlot.containsKey(slotId)) {
                variant.clearSlot(slotId);
                weaponsChanged = true;
            }
        }
        for (Map.Entry<String, String> fitted : weaponsBySlot.entrySet()) {
            if (!fitted.getValue().equals(variant.getWeaponId(fitted.getKey()))) {
                variant.clearSlot(fitted.getKey());
                variant.addWeapon(fitted.getKey(), fitted.getValue());
                weaponsChanged = true;
            }
        }
        if (weaponsChanged) {
            variant.autoGenerateWeaponGroups();
        }
        for (int bay = 0; bay < wingIds.size(); bay++) {
            String wingId = wingIds.get(bay);
            if (!Objects.equals(wingId.isEmpty() ? null : wingId, variant.getWingId(bay))) {
                variant.setWingId(bay, wingId.isEmpty() ? null : wingId);
            }
        }
        for (String hullModId : new ArrayList<>(variant.getHullMods())) {
            if (!hullModIds.contains(hullModId) && !placedByTheTree(variant, hullModId) && !variant.getPermaMods().contains(hullModId)) {
                variant.removeMod(hullModId);
            }
        }
        for (String hullModId : hullModIds) {
            if (!variant.hasHullMod(hullModId)) {
                variant.addMod(hullModId);
            }
        }
        variant.setNumFluxVents(fluxVents);
        variant.setNumFluxCapacitors(fluxCapacitors);
    }

    JSONObject toJson() throws JSONException {
        JSONObject weapons = new JSONObject();
        for (Map.Entry<String, String> fitted : weaponsBySlot.entrySet()) {
            weapons.put(fitted.getKey(), fitted.getValue());
        }
        return new JSONObject().put("weapons", weapons).put("wings", new JSONArray(wingIds)).put("hullMods", new JSONArray(hullModIds))
                .put("sMods", new JSONArray(sModIds)).put("vents", fluxVents).put("capacitors", fluxCapacitors);
    }
}
