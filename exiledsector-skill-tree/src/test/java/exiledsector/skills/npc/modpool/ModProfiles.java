package exiledsector.skills.npc.modpool;

import exiledsector.skills.npc.inflate.VanillaShipData;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONObject;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class ModProfiles {

    static final int MIN_PACK_ITEMS = 10;
    static final float WEAPON_PACK_WEAPONS_PER_HULL = 2f;
    static final float SCRIPT_HEAVY_SHARE = 0.4f;
    static final int MIN_SCRIPTED_ITEMS = 5;
    static final float FAR_FROM_VANILLA_DISTANCE = 0.3f;
    static final int MIN_COMPARED_ITEMS = 3;
    private static final String SHIP_SYSTEMS_PATH = "shipsystems/ship_systems.csv";
    private static final String MISSILE_TYPE = "MISSILE";
    private static final String FIGHTER_SIZE = "FIGHTER";

    public record ModProfile(ModPool.PoolMod mod, int weapons, int scriptedWeapons, int hulls, int hullsWithOwnSystem, int hullMods,
                             Set<String> ownFactionIds, float distanceFromVanilla, Set<ModArchetype> archetypes, List<String> skipped) {

        public float scriptedShare() {
            int items = weapons + hulls;
            return items == 0 ? 0f : (scriptedWeapons + hullsWithOwnSystem) / (float) items;
        }
    }

    private record Measures(Map<String, List<Float>> valuesByMetric, int weapons, int scriptedWeapons, int hulls, int hullsWithOwnSystem) {
    }

    private final Measures vanilla;
    private final Set<String> vanillaFactionIds = new HashSet<>();
    private final Set<String> vanillaSystemIds = new HashSet<>();

    private ModProfiles() {
        GameContent vanillaContent = GameContent.vanilla();
        vanillaContent.csvRows(SHIP_SYSTEMS_PATH).forEach(row -> vanillaSystemIds.add(text(row, "id")));
        vanillaContent.factions().forEach(faction -> vanillaFactionIds.add(faction.optString("id")));
        this.vanilla = measure(vanillaContent, vanillaContent);
    }

    public static ModProfiles againstVanilla() {
        return new ModProfiles();
    }

    public ModProfile of(ModPool.PoolMod mod) {
        GameContent own = GameContent.of(List.of(mod.source()));
        GameContent withVanilla = GameContent.withMods(List.of(mod.source()));
        Measures measures = measure(own, withVanilla);
        Set<String> ownFactionIds = new TreeSet<>();
        for (JSONObject faction : own.mergedJson(VanillaWeaponData.FACTIONS_PATH, GameContent.FACTION_EXTENSION)) {
            String factionId = faction.optString("id");
            if (!factionId.isBlank() && !vanillaFactionIds.contains(factionId) && faction.optJSONObject("knownShips") != null) {
                ownFactionIds.add(factionId);
            }
        }
        int hullMods = own.csvRows("hullmods/hull_mods.csv").size();
        float distance = distanceFromVanilla(measures);
        List<String> skipped = new ArrayList<>(own.skipped());
        skipped.addAll(withVanilla.skipped());
        ModProfile unlabelled = new ModProfile(mod, measures.weapons(), measures.scriptedWeapons(), measures.hulls(), measures.hullsWithOwnSystem(),
                hullMods, ownFactionIds, distance, Set.of(), skipped);
        return new ModProfile(mod, measures.weapons(), measures.scriptedWeapons(), measures.hulls(), measures.hullsWithOwnSystem(), hullMods,
                ownFactionIds, distance, archetypesOf(unlabelled), skipped);
    }

    static Set<ModArchetype> archetypesOf(ModProfile profile) {
        Set<ModArchetype> archetypes = EnumSet.noneOf(ModArchetype.class);
        if (!profile.ownFactionIds().isEmpty()) {
            archetypes.add(profile.distanceFromVanilla() >= FAR_FROM_VANILLA_DISTANCE ? ModArchetype.FAR_FROM_VANILLA_FACTION
                    : ModArchetype.VANILLA_LIKE_FACTION);
        } else if (profile.weapons() >= MIN_PACK_ITEMS && profile.weapons() >= WEAPON_PACK_WEAPONS_PER_HULL * profile.hulls()) {
            archetypes.add(ModArchetype.WEAPON_PACK);
        } else if (profile.hulls() >= MIN_PACK_ITEMS) {
            archetypes.add(ModArchetype.HULL_PACK);
        }
        if (profile.scriptedWeapons() + profile.hullsWithOwnSystem() >= MIN_SCRIPTED_ITEMS && profile.scriptedShare() >= SCRIPT_HEAVY_SHARE) {
            archetypes.add(ModArchetype.SCRIPT_HEAVY);
        }
        return archetypes;
    }

    private float distanceFromVanilla(Measures measures) {
        float total = 0f;
        int compared = 0;
        for (Map.Entry<String, List<Float>> metric : measures.valuesByMetric().entrySet()) {
            List<Float> vanillaValues = vanilla.valuesByMetric().getOrDefault(metric.getKey(), List.of());
            if (metric.getValue().size() < MIN_COMPARED_ITEMS || vanillaValues.size() < MIN_COMPARED_ITEMS) {
                continue;
            }
            total += (float) Math.abs(Math.log(median(metric.getValue()) / median(vanillaValues)));
            compared++;
        }
        return compared == 0 ? 0f : total / compared;
    }

    private Measures measure(GameContent rows, GameContent files) {
        Map<String, List<Float>> valuesByMetric = new TreeMap<>();
        int weapons = 0;
        int scriptedWeapons = 0;
        for (Map<String, String> row : rows.csvRows(VanillaWeaponData.WEAPON_DATA_PATH)) {
            String weaponId = text(row, "id");
            JSONObject weaponFile = files.json(files.file(VanillaWeaponData.weaponFilePath(weaponId)));
            if (weaponFile == null) {
                continue;
            }
            weapons++;
            String projectileId = weaponFile.optString("projectileSpecId");
            Path projectilePath = projectileId.isBlank() ? null : files.file("weapons/proj/" + projectileId + ".proj");
            if (ScriptedWeapons.scripted(weaponFile, files.json(projectilePath))) {
                scriptedWeapons++;
            }
            float ordnancePoints = number(row, "OPs");
            float damagePerSecond = damagePerSecond(row, weaponFile);
            String size = weaponFile.optString("size");
            if (!MISSILE_TYPE.equals(weaponFile.optString("type")) && ordnancePoints > 0f && damagePerSecond > 0f) {
                valuesByMetric.computeIfAbsent("weapon damage per OP " + size, key -> new ArrayList<>()).add(damagePerSecond / ordnancePoints);
                valuesByMetric.computeIfAbsent("weapon range " + size, key -> new ArrayList<>()).add(Math.max(1f, number(row, "range")));
            }
        }
        Map<String, String> sizeByHull = new HashMap<>();
        for (Path shipFile : files.files(VanillaShipData.HULLS_PATH, ".ship", true)) {
            JSONObject ship = files.json(shipFile);
            if (ship != null) {
                sizeByHull.put(ship.optString("hullId"), ship.optString("hullSize"));
            }
        }
        int hulls = 0;
        int hullsWithOwnSystem = 0;
        for (Map<String, String> row : rows.csvRows(VanillaShipData.SHIP_DATA_PATH)) {
            String size = sizeByHull.get(text(row, "id"));
            float deploymentPoints = number(row, "supplies/rec");
            if (size == null || FIGHTER_SIZE.equals(size) || deploymentPoints <= 0f || number(row, "ordnance points") <= 0f) {
                continue;
            }
            hulls++;
            String systemId = text(row, "system id");
            if (!systemId.isEmpty() && !vanillaSystemIds.contains(systemId)) {
                hullsWithOwnSystem++;
            }
            addPositive(valuesByMetric, "hull hitpoints per DP " + size, number(row, "hitpoints") / deploymentPoints);
            addPositive(valuesByMetric, "hull armour " + size, number(row, "armor rating"));
            addPositive(valuesByMetric, "hull dissipation per DP " + size, number(row, "flux dissipation") / deploymentPoints);
            addPositive(valuesByMetric, "hull OP per DP " + size, number(row, "ordnance points") / deploymentPoints);
        }
        return new Measures(valuesByMetric, weapons, scriptedWeapons, hulls, hullsWithOwnSystem);
    }

    private static void addPositive(Map<String, List<Float>> valuesByMetric, String metric, float value) {
        if (value > 0f && !Float.isNaN(value) && !Float.isInfinite(value)) {
            valuesByMetric.computeIfAbsent(metric, key -> new ArrayList<>()).add(value);
        }
    }

    static float damagePerSecond(Map<String, String> row, JSONObject weaponFile) {
        if ("beam".equalsIgnoreCase(weaponFile.optString("specClass"))) {
            return number(row, "damage/second");
        }
        float burstSize = Math.max(1f, number(row, "burst size"));
        float cycle = number(row, "chargeup") + number(row, "chargedown") + number(row, "burst delay") * (burstSize - 1f);
        return cycle <= 0f ? 0f : number(row, "damage/shot") * burstSize / cycle;
    }

    private static float median(List<Float> values) {
        List<Float> sorted = values.stream().sorted().toList();
        return sorted.get(sorted.size() / 2);
    }

    private static String text(Map<String, String> row, String column) {
        return row.getOrDefault(column, "").trim();
    }

    private static float number(Map<String, String> row, String column) {
        try {
            String numberText = text(row, column);
            return numberText.isEmpty() ? 0f : Float.parseFloat(numberText);
        } catch (NumberFormatException e) {
            return 0f;
        }
    }
}
