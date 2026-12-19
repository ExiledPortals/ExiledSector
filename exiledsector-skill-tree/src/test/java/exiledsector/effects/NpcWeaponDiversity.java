package exiledsector.effects;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

record NpcWeaponDiversity(int mounts, Set<String> distinctWeaponIds, int foreignMounts, int modMounts, int scriptedModMounts, int sameHullPairs,
                          int identicalSameHullPairs) {

    static final String DISTINCT_PER_FLEET = "distinct weapons per fleet";
    static final String FOREIGN_SHARE = "picks from outside the faction's known weapons";
    static final String MOD_SHARE = "picks from mods";
    static final String SCRIPTED_MOD_SHARE = "picks of scripted mod weapons";
    static final String IDENTICAL_SAME_HULL = "same-hull ship pairs with identical weapons";
    static final List<String> MEASURES = List.of(DISTINCT_PER_FLEET, FOREIGN_SHARE, MOD_SHARE, SCRIPTED_MOD_SHARE, IDENTICAL_SAME_HULL);
    private static final char SHIP_INDEX_SEPARATOR = '#';

    static NpcWeaponDiversity of(NpcPaperFleets fleets, String factionId, NpcPaperFleets.PipelineFleet fleet) {
        int mounts = 0;
        int foreignMounts = 0;
        int modMounts = 0;
        int scriptedModMounts = 0;
        Set<String> distinct = new TreeSet<>();
        for (List<String> weaponIds : fleet.weaponIdsByShip().values()) {
            for (String weaponId : weaponIds) {
                mounts++;
                distinct.add(weaponId);
                foreignMounts += fleets.nativeTo(factionId, weaponId) ? 0 : 1;
                modMounts += fleets.fromMod(weaponId) ? 1 : 0;
                scriptedModMounts += fleets.fromMod(weaponId) && fleets.scripted(weaponId) ? 1 : 0;
            }
        }
        int sameHullPairs = 0;
        int identicalSameHullPairs = 0;
        List<Map.Entry<String, List<String>>> ships = new ArrayList<>(fleet.weaponIdsByShip().entrySet());
        for (int first = 0; first < ships.size(); first++) {
            for (int second = first + 1; second < ships.size(); second++) {
                if (variantOf(ships.get(first).getKey()).equals(variantOf(ships.get(second).getKey()))) {
                    sameHullPairs++;
                    identicalSameHullPairs += ships.get(first).getValue().equals(ships.get(second).getValue()) ? 1 : 0;
                }
            }
        }
        return new NpcWeaponDiversity(mounts, distinct, foreignMounts, modMounts, scriptedModMounts, sameHullPairs, identicalSameHullPairs);
    }

    Map<String, Float> measures() {
        Map<String, Float> measures = new LinkedHashMap<>();
        measures.put(DISTINCT_PER_FLEET, (float) distinctWeaponIds.size());
        if (mounts > 0) {
            measures.put(FOREIGN_SHARE, foreignMounts / (float) mounts);
            measures.put(MOD_SHARE, modMounts / (float) mounts);
            measures.put(SCRIPTED_MOD_SHARE, scriptedModMounts / (float) mounts);
        }
        if (sameHullPairs > 0) {
            measures.put(IDENTICAL_SAME_HULL, identicalSameHullPairs / (float) sameHullPairs);
        }
        return measures;
    }

    private static String variantOf(String shipName) {
        int separator = shipName.lastIndexOf(SHIP_INDEX_SEPARATOR);
        return separator < 0 ? shipName : shipName.substring(0, separator);
    }
}
