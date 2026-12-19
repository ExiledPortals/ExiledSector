package exiledsector.skills.npc.modpool;

import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public final class GeneratedContent {

    public static final String MOD_ID = "generated_extremes";
    public static final String SEED_PROPERTY = "exiledsector.paperGenerated";
    public static final String FACTION_ID = "generated_extremes";
    static final String BLUEPRINT_TAG = "generated_bp";
    static final List<String> PATCHED_FACTION_IDS = List.of("hegemony", "tritachyon", "luddic_church", "sindrian_diktat", "persean", "independent",
            "pirates");
    private static final String MISSILE_PROJECTILE_ID = "harpoon_mrm";
    private static final List<String> SIZES = List.of("SMALL", "MEDIUM", "LARGE");
    private static final List<String> TYPES = List.of("BALLISTIC", "ENERGY", "MISSILE");
    private static final List<String> HULL_SIZES = List.of("FRIGATE", "DESTROYER", "CRUISER", "CAPITAL_SHIP");
    private static final float[] DEPLOYMENT_POINTS = {5f, 10f, 20f, 40f};
    private static final float[] HITPOINTS = {2000f, 5000f, 9000f, 16000f};
    private static final float[] ARMOUR = {250f, 500f, 900f, 1400f};
    private static final float[] FLUX = {2500f, 5000f, 10000f, 20000f};
    private static final float[] DISSIPATION = {150f, 300f, 600f, 1100f};
    private static final float[] ORDNANCE = {50f, 100f, 170f, 320f};
    private static final float[] SPEED = {150f, 100f, 70f, 40f};
    private static final float[] SPRITE = {60f, 110f, 180f, 320f};
    private static final float[] WEAPON_OP = {5f, 10f, 22f};
    private static final float[] WEAPON_DPS = {100f, 200f, 400f};
    private static final List<String> WEAPON_COLUMNS = List.of("name", "id", "tier", "rarity", "base value", "range", "damage/second", "damage/shot", "emp",
            "impact", "turn rate", "OPs", "ammo", "ammo/sec", "reload size", "type", "energy/shot", "energy/second", "chargeup", "chargedown",
            "burst size", "burst delay", "min spread", "max spread", "spread/shot", "spread decay/sec", "beam speed", "proj speed", "launch speed",
            "flight time", "proj hitpoints", "autofireAccBonus", "extraArcForAI", "hints", "tags", "groupTag", "tech/manufacturer");
    private static final List<String> HULL_COLUMNS = List.of("name", "id", "designation", "tech/manufacturer", "system id", "fleet pts", "hitpoints",
            "armor rating", "max flux", "8/6/5/4%", "flux dissipation", "ordnance points", "fighter bays", "max speed", "acceleration", "deceleration",
            "max turn rate", "turn acceleration", "mass", "shield type", "defense id", "shield arc", "shield upkeep", "shield efficiency", "phase cost",
            "phase upkeep", "min crew", "max crew", "cargo", "fuel", "fuel/ly", "range", "max burn", "base value", "cr %/day", "CR to deploy",
            "peak CR sec", "CR loss/sec", "supplies/rec", "supplies/mo", "hints", "tags");

    enum WeaponExtreme { PLAIN, EXTREME_RANGE, POINT_BLANK, ZERO_FLUX, HUGE_FLUX, FRAGMENTATION, TINY_OP, GIANT_OP, ONE_BIG_SHOT, POINT_DEFENSE, BEAM }

    enum HullExtreme { PLAIN, GLASS, STRONG_ARMOUR_WEAK_SHIELD, NO_SHIELD, FLUX_STARVED, FLUX_RICH, TINY_OP, GIANT_OP, MANY_SMALL_MOUNTS, UNIVERSAL_MOUNTS,
        PHASE }

    record GeneratedWeapon(String id, String type, String size, WeaponExtreme extreme) {
    }

    private GeneratedContent() {
    }

    public static GameContent.Source write(Path modFolder, long seed) throws IOException {
        Path data = modFolder.resolve("data");
        Random random = new Random(seed);
        try {
            List<GeneratedWeapon> weapons = writeWeapons(data, random);
            writeHulls(data, weapons, random);
            writeFactions(data);
        } catch (JSONException e) {
            throw new IOException(e);
        }
        return new GameContent.Source(MOD_ID, data);
    }

    private static List<GeneratedWeapon> writeWeapons(Path data, Random random) throws IOException, JSONException {
        List<GeneratedWeapon> weapons = new ArrayList<>();
        StringBuilder csv = new StringBuilder(String.join(",", WEAPON_COLUMNS)).append('\n');
        for (int sizeIndex = 0; sizeIndex < SIZES.size(); sizeIndex++) {
            for (String type : TYPES) {
                for (WeaponExtreme extreme : WeaponExtreme.values()) {
                    if (extreme == WeaponExtreme.BEAM && !type.equals("ENERGY") || extreme == WeaponExtreme.POINT_DEFENSE && type.equals("MISSILE")) {
                        continue;
                    }
                    GeneratedWeapon weapon = new GeneratedWeapon(("gen_" + type + "_" + SIZES.get(sizeIndex) + "_" + extreme).toLowerCase(Locale.ROOT),
                            type, SIZES.get(sizeIndex), extreme);
                    weapons.add(weapon);
                    csv.append(csvLine(WEAPON_COLUMNS, weaponRow(weapon, sizeIndex, random))).append('\n');
                    JSONObject weaponFile = new JSONObject();
                    weaponFile.put("id", weapon.id());
                    weaponFile.put("specClass", extreme == WeaponExtreme.BEAM ? "beam" : "projectile");
                    weaponFile.put("type", type);
                    weaponFile.put("size", weapon.size());
                    weaponFile.put("barrelMode", "ALTERNATING");
                    weaponFile.put("turretOffsets", new JSONArray(List.of(0, 0)));
                    if (type.equals("MISSILE")) {
                        weaponFile.put("projectileSpecId", MISSILE_PROJECTILE_ID);
                    }
                    writeText(data.resolve("weapons").resolve(weapon.id() + ".wpn"), weaponFile.toString(2));
                }
            }
        }
        writeText(data.resolve("weapons/weapon_data.csv"), csv.toString());
        return weapons;
    }

    private static Map<String, String> weaponRow(GeneratedWeapon weapon, int sizeIndex, Random random) {
        WeaponExtreme extreme = weapon.extreme();
        boolean missile = weapon.type().equals("MISSILE");
        float jitter = 0.8f + 0.4f * random.nextFloat();
        float ordnancePoints = switch (extreme) {
            case TINY_OP -> 1f;
            case GIANT_OP -> WEAPON_OP[sizeIndex] * 3f;
            default -> Math.round(WEAPON_OP[sizeIndex] * jitter);
        };
        float range = switch (extreme) {
            case EXTREME_RANGE -> 2500f;
            case POINT_BLANK -> 150f;
            case POINT_DEFENSE -> 350f;
            default -> missile ? 1500f : Math.round((500f + 150f * sizeIndex) * jitter / 50f) * 50f;
        };
        float damagePerSecond = WEAPON_DPS[sizeIndex] * jitter * (extreme == WeaponExtreme.GIANT_OP ? 2.5f : extreme == WeaponExtreme.TINY_OP ? 0.3f : 1f);
        float refire = extreme == WeaponExtreme.ONE_BIG_SHOT ? 20f : extreme == WeaponExtreme.POINT_DEFENSE ? 0.1f : missile ? 8f : 0.5f + random.nextFloat();
        float damagePerShot = damagePerSecond * refire;
        float fluxPerDamage = switch (extreme) {
            case ZERO_FLUX -> 0f;
            case HUGE_FLUX -> 5f;
            default -> missile ? 0f : 0.8f + 0.4f * random.nextFloat();
        };
        String damageType = extreme == WeaponExtreme.FRAGMENTATION || extreme == WeaponExtreme.POINT_DEFENSE ? "FRAGMENTATION"
                : weapon.type().equals("ENERGY") ? "ENERGY" : random.nextBoolean() ? "KINETIC" : "HIGH_EXPLOSIVE";
        boolean beam = extreme == WeaponExtreme.BEAM;
        int level = 1 + random.nextInt(18);
        String category = extreme == WeaponExtreme.POINT_DEFENSE ? "pd" : missile ? "missile" : beam ? "beam"
                : weapon.type().equals("ENERGY") ? "energy" : damageType.equals("HIGH_EXPLOSIVE") ? "he" : "kinetic";
        List<String> tags = new ArrayList<>(List.of(category + level, BLUEPRINT_TAG));
        if (range >= 900f && !missile) {
            tags.add("LR");
        } else if (range <= 400f) {
            tags.add("SR");
        }
        Map<String, String> row = new LinkedHashMap<>();
        row.put("name", "Generated " + weapon.id());
        row.put("id", weapon.id());
        row.put("tier", Integer.toString(random.nextInt(4)));
        row.put("rarity", "1");
        row.put("base value", "1000");
        row.put("range", number(range));
        row.put(beam ? "damage/second" : "damage/shot", number(beam ? damagePerSecond : damagePerShot));
        row.put("turn rate", "20");
        row.put("OPs", number(ordnancePoints));
        row.put("type", damageType);
        row.put(beam ? "energy/second" : "energy/shot", number(beam ? damagePerSecond * fluxPerDamage : damagePerShot * fluxPerDamage));
        row.put("chargeup", "0");
        row.put("chargedown", beam ? "0" : number(refire));
        row.put("burst size", beam ? "" : "1");
        row.put("proj speed", "800");
        row.put("proj hitpoints", missile ? "150" : "");
        row.put("flight time", missile ? "8" : "");
        if (missile) {
            row.put("ammo", Integer.toString(extreme == WeaponExtreme.ONE_BIG_SHOT ? 1 : 4 + random.nextInt(20)));
        }
        row.put("hints", extreme == WeaponExtreme.POINT_DEFENSE ? "PD" : missile ? "DO_NOT_AIM" : extreme == WeaponExtreme.ONE_BIG_SHOT ? "STRIKE" : "");
        row.put("tags", String.join(", ", tags));
        row.put("tech/manufacturer", "Generated");
        return row;
    }

    private static void writeHulls(Path data, List<GeneratedWeapon> weapons, Random random) throws IOException, JSONException {
        StringBuilder csv = new StringBuilder(String.join(",", HULL_COLUMNS)).append('\n');
        for (int sizeIndex = 0; sizeIndex < HULL_SIZES.size(); sizeIndex++) {
            for (HullExtreme extreme : HullExtreme.values()) {
                String hullId = ("gen_" + HULL_SIZES.get(sizeIndex) + "_" + extreme).toLowerCase(Locale.ROOT);
                csv.append(csvLine(HULL_COLUMNS, hullRow(hullId, sizeIndex, extreme, random))).append('\n');
                JSONArray slots = slots(sizeIndex, extreme, random);
                JSONObject ship = new JSONObject();
                ship.put("hullId", hullId);
                ship.put("hullName", "Generated " + hullId);
                ship.put("hullSize", HULL_SIZES.get(sizeIndex));
                ship.put("width", SPRITE[sizeIndex] * 0.6f);
                ship.put("height", SPRITE[sizeIndex]);
                ship.put("center", new JSONArray(List.of(SPRITE[sizeIndex] * 0.3f, SPRITE[sizeIndex] * 0.5f)));
                ship.put("weaponSlots", slots);
                ship.put("builtInMods", new JSONArray());
                writeText(data.resolve("hulls").resolve(hullId + ".ship"), ship.toString(2));
                writeText(data.resolve("variants").resolve(hullId + "_generated.variant"), variant(hullId, slots, weapons, random).toString(2));
            }
        }
        writeText(data.resolve("hulls/ship_data.csv"), csv.toString());
    }

    private static Map<String, String> hullRow(String hullId, int sizeIndex, HullExtreme extreme, Random random) {
        float jitter = 0.85f + 0.3f * random.nextFloat();
        float armour = ARMOUR[sizeIndex] * jitter * (extreme == HullExtreme.GLASS ? 0.3f : extreme == HullExtreme.STRONG_ARMOUR_WEAK_SHIELD
                || extreme == HullExtreme.NO_SHIELD ? 2.5f : 1f);
        float dissipation = DISSIPATION[sizeIndex] * jitter * (extreme == HullExtreme.FLUX_STARVED ? 0.2f : extreme == HullExtreme.FLUX_RICH ? 3f : 1f);
        float capacity = FLUX[sizeIndex] * jitter * (extreme == HullExtreme.FLUX_STARVED ? 0.3f : extreme == HullExtreme.FLUX_RICH ? 3f : 1f);
        float ordnancePoints = extreme == HullExtreme.TINY_OP ? 5f : ORDNANCE[sizeIndex] * jitter * (extreme == HullExtreme.GIANT_OP ? 3f : 1f);
        String shieldType = extreme == HullExtreme.NO_SHIELD ? "NONE" : extreme == HullExtreme.PHASE ? "PHASE"
                : extreme == HullExtreme.STRONG_ARMOUR_WEAK_SHIELD ? "FRONT" : random.nextBoolean() ? "OMNI" : "FRONT";
        Map<String, String> row = new LinkedHashMap<>();
        row.put("name", "Generated " + hullId);
        row.put("id", hullId);
        row.put("designation", "Generated");
        row.put("tech/manufacturer", "Generated");
        row.put("fleet pts", number(DEPLOYMENT_POINTS[sizeIndex]));
        row.put("hitpoints", number(HITPOINTS[sizeIndex] * jitter));
        row.put("armor rating", number(armour));
        row.put("max flux", number(capacity));
        row.put("flux dissipation", number(dissipation));
        row.put("ordnance points", number(ordnancePoints));
        row.put("max speed", number(SPEED[sizeIndex] * jitter));
        row.put("shield type", shieldType);
        if (extreme == HullExtreme.PHASE) {
            row.put("defense id", "phasecloak");
            row.put("phase cost", "0.05");
            row.put("phase upkeep", "0.05");
        } else if (extreme != HullExtreme.NO_SHIELD) {
            row.put("shield arc", extreme == HullExtreme.STRONG_ARMOUR_WEAK_SHIELD ? "90" : extreme == HullExtreme.GLASS ? "360" : "180");
            row.put("shield upkeep", "0.4");
            row.put("shield efficiency", extreme == HullExtreme.STRONG_ARMOUR_WEAK_SHIELD ? "1.4" : extreme == HullExtreme.GLASS ? "0.6" : "1");
        }
        row.put("supplies/rec", number(DEPLOYMENT_POINTS[sizeIndex]));
        row.put("supplies/mo", number(DEPLOYMENT_POINTS[sizeIndex]));
        row.put("tags", BLUEPRINT_TAG);
        return row;
    }

    private static JSONArray slots(int sizeIndex, HullExtreme extreme, Random random) throws JSONException {
        JSONArray slots = new JSONArray();
        int pairs = extreme == HullExtreme.MANY_SMALL_MOUNTS ? 6 + 2 * sizeIndex : 2 + sizeIndex;
        for (int pair = 0; pair < pairs; pair++) {
            String size = extreme == HullExtreme.MANY_SMALL_MOUNTS ? "SMALL" : SIZES.get(pair == 0 ? Math.min(2, sizeIndex)
                    : random.nextInt(Math.min(3, sizeIndex + 1)));
            String type = extreme == HullExtreme.UNIVERSAL_MOUNTS ? "UNIVERSAL" : TYPES.get(random.nextInt(TYPES.size()));
            float alongHull = SPRITE[sizeIndex] * (0.4f - 0.8f * pair / pairs);
            float offCentre = SPRITE[sizeIndex] * 0.15f;
            boolean hardpoint = pair == 0;
            for (int side = -1; side <= 1; side += 2) {
                JSONObject slot = new JSONObject();
                slot.put("id", String.format(Locale.ROOT, "WS %03d", slots.length() + 1));
                slot.put("size", size);
                slot.put("type", type);
                slot.put("mount", hardpoint ? "HARDPOINT" : "TURRET");
                slot.put("angle", hardpoint ? 0 : side * 20);
                slot.put("arc", hardpoint ? 5 : 200);
                slot.put("locations", new JSONArray(List.of(alongHull, side * offCentre)));
                slots.put(slot);
            }
        }
        return slots;
    }

    private static JSONObject variant(String hullId, JSONArray slots, List<GeneratedWeapon> weapons, Random random) throws JSONException {
        JSONObject fitted = new JSONObject();
        for (int index = 0; index < slots.length(); index += 2) {
            JSONObject slot = slots.getJSONObject(index);
            String slotSize = slot.getString("size");
            String slotType = slot.getString("type");
            List<GeneratedWeapon> fitting = weapons.stream().filter(weapon -> weapon.size().equals(slotSize)
                    && (slotType.equals("UNIVERSAL") || slotType.equals(weapon.type()))).toList();
            GeneratedWeapon pick = fitting.get(random.nextInt(fitting.size()));
            fitted.put(slot.getString("id"), pick.id());
            fitted.put(slots.getJSONObject(index + 1).getString("id"), pick.id());
        }
        JSONObject group = new JSONObject();
        group.put("autofire", true);
        group.put("mode", "LINKED");
        group.put("weapons", fitted);
        JSONObject variant = new JSONObject();
        variant.put("variantId", hullId + "_generated");
        variant.put("hullId", hullId);
        variant.put("displayName", "Generated");
        variant.put("fluxVents", random.nextInt(10));
        variant.put("fluxCapacitors", random.nextInt(10));
        variant.put("hullMods", new JSONArray());
        variant.put("permaMods", new JSONArray());
        variant.put("wings", new JSONArray());
        variant.put("weaponGroups", new JSONArray(List.of(group)));
        return variant;
    }

    private static void writeFactions(Path data) throws IOException, JSONException {
        Map<String, String> fileNamesByFactionId = new LinkedHashMap<>();
        for (Path factionFile : GameContent.vanilla().files(VanillaWeaponData.FACTIONS_PATH, GameContent.FACTION_EXTENSION, false)) {
            fileNamesByFactionId.put(VanillaWeaponData.readLenientJson(factionFile).optString("id"), factionFile.getFileName().toString());
        }
        for (String factionId : PATCHED_FACTION_IDS) {
            String fileName = fileNamesByFactionId.get(factionId);
            if (fileName == null) {
                throw new IOException("No vanilla faction file for " + factionId);
            }
            writeText(data.resolve(VanillaWeaponData.FACTIONS_PATH).resolve(fileName), knowing(List.of(BLUEPRINT_TAG)).toString(2));
        }
        JSONObject generatedFaction = knowing(List.of(BLUEPRINT_TAG, "base_bp"));
        generatedFaction.put("id", FACTION_ID);
        writeText(data.resolve(VanillaWeaponData.FACTIONS_PATH).resolve(FACTION_ID + GameContent.FACTION_EXTENSION), generatedFaction.toString(2));
    }

    private static JSONObject knowing(List<String> blueprintTags) throws JSONException {
        JSONObject known = new JSONObject();
        known.put("tags", new JSONArray(blueprintTags));
        JSONObject knownShips = new JSONObject();
        knownShips.put("tags", new JSONArray(List.of(BLUEPRINT_TAG)));
        JSONObject faction = new JSONObject();
        faction.put("knownWeapons", known);
        faction.put("knownShips", knownShips);
        return faction;
    }

    private static String csvLine(List<String> columns, Map<String, String> row) {
        List<String> cells = new ArrayList<>();
        for (String column : columns) {
            String cell = row.getOrDefault(column, "");
            cells.add(cell.contains(",") ? "\"" + cell + "\"" : cell);
        }
        return String.join(",", cells);
    }

    private static String number(float value) {
        return value == Math.rint(value) ? Long.toString((long) value) : String.format(Locale.ROOT, "%.2f", value);
    }

    private static void writeText(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }
}
