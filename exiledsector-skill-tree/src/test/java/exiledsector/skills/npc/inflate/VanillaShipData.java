package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.data.EnumKeys;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestWeaponSlot;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

public final class VanillaShipData {

    private static final Path HULLS_FOLDER = VanillaWeaponData.GAME_DATA_FOLDER.resolve("hulls");
    private static final Path SKINS_FOLDER = HULLS_FOLDER.resolve("skins");
    private static final Path SHIP_DATA_FILE = HULLS_FOLDER.resolve("ship_data.csv");
    private static final Path WEAPON_DATA_FILE = VanillaWeaponData.GAME_DATA_FOLDER.resolve("weapons/weapon_data.csv");
    private static final Path VARIANTS_FOLDER = VanillaWeaponData.GAME_DATA_FOLDER.resolve("variants");
    private static final Path FACTIONS_FOLDER = VanillaWeaponData.GAME_DATA_FOLDER.resolve("world/factions");
    private static final Set<WeaponType> UNFITTABLE_SLOT_TYPES = Set.of(WeaponType.DECORATIVE, WeaponType.SYSTEM, WeaponType.LAUNCH_BAY,
            WeaponType.STATION_MODULE);

    public record Hull(String hullId, ShipHullSpecAPI spec, int ordnancePoints, Set<String> tags) {
    }

    public record StockVariant(String variantId, String hullId, Map<String, String> weaponIdsBySlot, int vents, int capacitors) {
    }

    private record HullSource(JSONArray slots, Map<String, String> builtInWeapons, int ordnancePoints, Set<String> tags, HullSize hullSize) {
    }

    private final Map<String, Hull> hullsById;
    private final List<StockVariant> variants;
    private final Map<String, Float> ordnanceByWeapon;

    private VanillaShipData(Map<String, Hull> hullsById, List<StockVariant> variants, Map<String, Float> ordnanceByWeapon) {
        this.hullsById = hullsById;
        this.variants = variants;
        this.ordnanceByWeapon = ordnanceByWeapon;
    }

    public static VanillaShipData load() throws IOException, JSONException {
        Map<String, Integer> ordnanceByHull = new TreeMap<>();
        Map<String, Set<String>> tagsByHull = new TreeMap<>();
        for (Map<String, String> row : VanillaWeaponData.csvRows(SHIP_DATA_FILE)) {
            String hullId = row.getOrDefault("id", "").trim();
            if (!hullId.isEmpty()) {
                ordnanceByHull.put(hullId, Math.round(number(row.get("ordnance points"))));
                tagsByHull.put(hullId, new HashSet<>(VanillaWeaponData.listEntries(row.getOrDefault("tags", ""))));
            }
        }
        Map<String, HullSource> sources = new TreeMap<>();
        for (Path shipFile : files(HULLS_FOLDER, ".ship")) {
            JSONObject ship = VanillaWeaponData.readLenientJson(shipFile);
            String hullId = ship.optString("hullId");
            sources.put(hullId, new HullSource(ship.optJSONArray("weaponSlots"), stringMap(ship.optJSONObject("builtInWeapons")),
                    ordnanceByHull.getOrDefault(hullId, 0), tagsByHull.getOrDefault(hullId, Set.of()),
                    EnumKeys.parseOr(HullSize.class, ship.optString("hullSize"), HullSize.DEFAULT)));
        }
        for (Path skinFile : files(SKINS_FOLDER, ".skin")) {
            JSONObject skin = VanillaWeaponData.readLenientJson(skinFile);
            HullSource base = sources.get(skin.optString("baseHullId"));
            if (base != null) {
                sources.put(skin.optString("skinHullId"), skinned(base, skin));
            }
        }
        Map<String, Hull> hullsById = new TreeMap<>();
        sources.forEach((hullId, source) -> hullsById.put(hullId, new Hull(hullId, hullSpec(hullId, source), source.ordnancePoints(), source.tags())));
        Map<String, Float> ordnanceByWeapon = new TreeMap<>();
        for (Map<String, String> row : VanillaWeaponData.csvRows(WEAPON_DATA_FILE)) {
            ordnanceByWeapon.put(row.getOrDefault("id", "").trim(), number(row.get("OPs")));
        }
        return new VanillaShipData(hullsById, stockVariants(hullsById), ordnanceByWeapon);
    }

    public Map<String, Hull> hullsById() {
        return hullsById;
    }

    public List<StockVariant> variants() {
        return variants;
    }

    float ordnanceOf(WeaponSpecAPI weapon) {
        return weapon == null ? 0f : ordnanceByWeapon.getOrDefault(weapon.getWeaponId(), 0f);
    }

    public Map<String, Set<String>> knownHullIdsByFaction() throws IOException, JSONException {
        Map<String, Set<String>> knownByFaction = new TreeMap<>();
        for (Path factionFile : files(FACTIONS_FOLDER, ".faction")) {
            JSONObject faction = VanillaWeaponData.readLenientJson(factionFile);
            JSONObject knownShips = faction.optJSONObject("knownShips");
            if (knownShips == null) {
                continue;
            }
            Set<String> blueprintTags = new HashSet<>(VanillaWeaponData.strings(knownShips.optJSONArray("tags")));
            Set<String> known = new TreeSet<>(VanillaWeaponData.strings(knownShips.optJSONArray("hulls")));
            hullsById.values().stream().filter(hull -> !Collections.disjoint(hull.tags(), blueprintTags)).forEach(hull -> known.add(hull.hullId()));
            known.retainAll(hullsById.keySet());
            knownByFaction.put(faction.optString("id"), known);
        }
        return knownByFaction;
    }

    private static HullSource skinned(HullSource base, JSONObject skin) throws JSONException {
        Set<String> removedSlots = new HashSet<>(VanillaWeaponData.strings(skin.optJSONArray("removeWeaponSlots")));
        JSONObject slotChanges = skin.optJSONObject("weaponSlotChanges");
        JSONArray slots = new JSONArray();
        for (int index = 0; base.slots() != null && index < base.slots().length(); index++) {
            JSONObject slot = new JSONObject(base.slots().getJSONObject(index).toString());
            if (removedSlots.contains(slot.optString("id"))) {
                continue;
            }
            JSONObject change = slotChanges == null ? null : slotChanges.optJSONObject(slot.optString("id"));
            Iterator<?> keys = change == null ? List.of().iterator() : change.keys();
            while (keys.hasNext()) {
                String key = String.valueOf(keys.next());
                slot.put(key, change.get(key));
            }
            slots.put(slot);
        }
        Map<String, String> builtInWeapons = new LinkedHashMap<>(base.builtInWeapons());
        VanillaWeaponData.strings(skin.optJSONArray("removeBuiltInWeapons")).forEach(builtInWeapons::remove);
        builtInWeapons.putAll(stringMap(skin.optJSONObject("builtInWeapons")));
        JSONArray skinTags = skin.optJSONArray("tags");
        Set<String> tags = skinTags == null ? base.tags() : new HashSet<>(VanillaWeaponData.strings(skinTags));
        return new HullSource(slots, builtInWeapons, skin.optInt("ordnancePoints", base.ordnancePoints()), tags, base.hullSize());
    }

    private static ShipHullSpecAPI hullSpec(String hullId, HullSource source) {
        TestHullSpec hull = TestHullSpec.hullSpec(hullId).hullSize(source.hullSize()).ordnancePoints(source.ordnancePoints());
        source.builtInWeapons().forEach(hull::builtInWeapon);
        for (int index = 0; source.slots() != null && index < source.slots().length(); index++) {
            JSONObject slotJson = source.slots().optJSONObject(index);
            WeaponType slotType = EnumKeys.parseOr(WeaponType.class, slotJson.optString("type"), WeaponType.DECORATIVE);
            if (UNFITTABLE_SLOT_TYPES.contains(slotType) || "HIDDEN".equalsIgnoreCase(slotJson.optString("mount"))) {
                continue;
            }
            hull.weaponSlots(slot(slotJson, slotType, source.builtInWeapons().containsKey(slotJson.optString("id"))));
        }
        return hull.build();
    }

    private static WeaponSlotAPI slot(JSONObject slotJson, WeaponType slotType, boolean builtIn) {
        WeaponSize slotSize = EnumKeys.parseOr(WeaponSize.class, slotJson.optString("size"), WeaponSize.SMALL);
        JSONArray locations = slotJson.optJSONArray("locations");
        TestWeaponSlot slot = TestWeaponSlot.slot(slotJson.optString("id")).type(slotType).size(slotSize)
                .at(locations == null ? 0f : (float) locations.optDouble(0, 0d), locations == null ? 0f : (float) locations.optDouble(1, 0d))
                .angle((float) slotJson.optDouble("angle", 0d)).arc((float) slotJson.optDouble("arc", 0d));
        if ("HARDPOINT".equalsIgnoreCase(slotJson.optString("mount"))) {
            slot.hardpoint();
        }
        if (builtIn || slotType == WeaponType.BUILT_IN) {
            slot.builtIn();
        }
        WeaponSlotAPI built = slot.build();
        when(built.weaponFits(any())).thenAnswer(call -> {
            WeaponSpecAPI weapon = call.getArgument(0);
            return weapon.getSize() == slotSize && fits(slotType, weapon.getType());
        });
        return built;
    }

    private static boolean fits(WeaponType slotType, WeaponType weaponType) {
        return switch (slotType) {
            case UNIVERSAL -> true;
            case HYBRID -> weaponType == WeaponType.BALLISTIC || weaponType == WeaponType.ENERGY;
            case COMPOSITE -> weaponType == WeaponType.BALLISTIC || weaponType == WeaponType.MISSILE;
            case SYNERGY -> weaponType == WeaponType.ENERGY || weaponType == WeaponType.MISSILE;
            default -> slotType == weaponType;
        };
    }

    private static List<StockVariant> stockVariants(Map<String, Hull> hullsById) throws IOException, JSONException {
        List<StockVariant> variants = new ArrayList<>();
        List<Path> variantFiles;
        try (Stream<Path> files = Files.walk(VARIANTS_FOLDER)) {
            variantFiles = files.filter(path -> path.toString().endsWith(".variant")).sorted().toList();
        }
        for (Path variantFile : variantFiles) {
            JSONObject variant = VanillaWeaponData.readLenientJson(variantFile);
            String hullId = variant.optString("hullId");
            if (!hullsById.containsKey(hullId)) {
                continue;
            }
            Map<String, String> weaponIdsBySlot = new LinkedHashMap<>();
            JSONArray weaponGroups = variant.optJSONArray("weaponGroups");
            for (int groupIndex = 0; weaponGroups != null && groupIndex < weaponGroups.length(); groupIndex++) {
                weaponIdsBySlot.putAll(stringMap(weaponGroups.getJSONObject(groupIndex).optJSONObject("weapons")));
            }
            variants.add(new StockVariant(variant.optString("variantId"), hullId, weaponIdsBySlot, variant.optInt("fluxVents", 0),
                    variant.optInt("fluxCapacitors", 0)));
        }
        return variants;
    }

    private static Map<String, String> stringMap(JSONObject json) throws JSONException {
        Map<String, String> strings = new LinkedHashMap<>();
        Iterator<?> keys = json == null ? List.of().iterator() : json.keys();
        while (keys.hasNext()) {
            String key = String.valueOf(keys.next());
            strings.put(key, json.getString(key));
        }
        return strings;
    }

    private static List<Path> files(Path folder, String extension) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(path -> path.toString().endsWith(extension)).sorted().toList();
        }
    }

    private static float number(String text) {
        try {
            return text == null || text.isBlank() ? 0f : Float.parseFloat(text.trim());
        } catch (NumberFormatException e) {
            return 0f;
        }
    }
}
