package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.data.EnumKeys;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestWeaponSlot;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

public final class VanillaShipData {

    public static final String HULLS_PATH = "hulls";
    public static final String SKINS_PATH = "hulls/skins";
    public static final String SHIP_DATA_PATH = "hulls/ship_data.csv";
    private static final Set<WeaponType> UNFITTABLE_SLOT_TYPES = Set.of(WeaponType.DECORATIVE, WeaponType.SYSTEM, WeaponType.LAUNCH_BAY,
            WeaponType.STATION_MODULE);

    public record Hull(String hullId, ShipHullSpecAPI spec, int ordnancePoints, Set<String> tags, Set<String> hints) {
    }

    public record StockVariant(String variantId, String hullId, Map<String, String> weaponIdsBySlot, int vents, int capacitors,
                               Map<String, String> moduleVariantIdsBySlot) {
    }

    private record HullSource(JSONArray slots, Map<String, String> builtInWeapons, int ordnancePoints, Set<String> tags, Set<String> hints, HullSize hullSize) {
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
        Map<String, Set<String>> hintsByHull = new TreeMap<>();
        GameContent content = GameContent.current();
        for (Map<String, String> row : content.csvRows(SHIP_DATA_PATH)) {
            String hullId = row.getOrDefault("id", "").trim();
            if (!hullId.isEmpty()) {
                ordnanceByHull.put(hullId, Math.round(number(row.get("ordnance points"))));
                tagsByHull.put(hullId, new HashSet<>(VanillaWeaponData.listEntries(row.getOrDefault("tags", ""))));
                hintsByHull.put(hullId, hintsOf(row.getOrDefault("hints", "")));
            }
        }
        Map<String, HullSource> sources = new TreeMap<>();
        Map<String, String> modByHull = new TreeMap<>();
        for (Path shipFile : content.files(HULLS_PATH, ".ship", false)) {
            JSONObject ship = content.json(shipFile);
            if (ship == null) {
                continue;
            }
            String hullId = ship.optString("hullId");
            modByHull.put(hullId, content.modOf(shipFile));
            sources.put(hullId, new HullSource(ship.optJSONArray("weaponSlots"), stringMap(ship.optJSONObject("builtInWeapons")),
                    ordnanceByHull.getOrDefault(hullId, 0), tagsByHull.getOrDefault(hullId, Set.of()), hintsByHull.getOrDefault(hullId, Set.of()),
                    EnumKeys.parseOr(HullSize.class, ship.optString("hullSize"), HullSize.DEFAULT)));
        }
        for (Path skinFile : content.files(SKINS_PATH, ".skin", false)) {
            JSONObject skin = content.json(skinFile);
            HullSource base = skin == null ? null : sources.get(skin.optString("baseHullId"));
            if (base == null) {
                continue;
            }
            try {
                sources.put(skin.optString("skinHullId"), skinned(base, skin));
            } catch (JSONException e) {
                content.skip(content.modOf(skinFile), skinFile.getFileName().toString(), "odd skin changes");
            }
        }
        Map<String, Hull> hullsById = new TreeMap<>();
        sources.forEach((hullId, source) -> {
            try {
                hullsById.put(hullId, new Hull(hullId, hullSpec(hullId, source), source.ordnancePoints(), source.tags(), source.hints()));
            } catch (RuntimeException e) {
                content.skip(modByHull.getOrDefault(hullId, GameContent.VANILLA_SOURCE_ID), "hull " + hullId, e.getClass().getSimpleName());
            }
        });
        Map<String, Float> ordnanceByWeapon = new TreeMap<>();
        for (Map<String, String> row : content.csvRows(VanillaWeaponData.WEAPON_DATA_PATH)) {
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
        for (JSONObject faction : GameContent.current().factions()) {
            JSONObject knownShips = faction.optJSONObject("knownShips");
            if (knownShips == null) {
                continue;
            }
            Set<String> blueprintTags = new HashSet<>(VanillaWeaponData.strings(knownShips.optJSONArray("tags")));
            Set<String> known = new TreeSet<>(VanillaWeaponData.strings(knownShips.optJSONArray("hulls")));
            hullsById.values().stream().filter(hull -> !Collections.disjoint(hull.tags(), blueprintTags)).forEach(hull -> known.add(hull.hullId()));
            known.retainAll(hullsById.keySet());
            knownByFaction.computeIfAbsent(faction.optString("id"), factionId -> new TreeSet<>()).addAll(known);
        }
        return knownByFaction;
    }

    private static HullSource skinned(HullSource base, JSONObject skin) throws JSONException {
        JSONArray skinTags = skin.optJSONArray("tags");
        Set<String> tags = skinTags == null ? base.tags() : new HashSet<>(VanillaWeaponData.strings(skinTags));
        return new HullSource(skinnedSlots(base.slots(), skin), skinnedBuiltInWeapons(base.builtInWeapons(), skin),
                skin.optInt("ordnancePoints", base.ordnancePoints()), tags, skinnedHints(base.hints(), skin), base.hullSize());
    }

    private static Set<String> hintsOf(String hintsText) {
        Set<String> hints = new HashSet<>();
        VanillaWeaponData.listEntries(hintsText).forEach(hint -> hints.add(hint.trim()));
        return hints;
    }

    private static Set<String> skinnedHints(Set<String> baseHints, JSONObject skin) throws JSONException {
        Set<String> hints = new HashSet<>(baseHints);
        VanillaWeaponData.strings(skin.optJSONArray("removeHints")).forEach(hints::remove);
        hints.addAll(VanillaWeaponData.strings(skin.optJSONArray("addHints")));
        return hints;
    }

    public static JSONArray skinnedSlots(JSONArray baseSlots, JSONObject skin) throws JSONException {
        Set<String> removedSlots = new HashSet<>(VanillaWeaponData.strings(skin.optJSONArray("removeWeaponSlots")));
        JSONObject slotChanges = skin.optJSONObject("weaponSlotChanges");
        JSONArray slots = new JSONArray();
        for (int index = 0; baseSlots != null && index < baseSlots.length(); index++) {
            JSONObject slot = new JSONObject(baseSlots.getJSONObject(index).toString());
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
        return slots;
    }

    public static Map<String, String> skinnedBuiltInWeapons(Map<String, String> baseBuiltInWeapons, JSONObject skin) throws JSONException {
        Map<String, String> builtInWeapons = new LinkedHashMap<>(baseBuiltInWeapons);
        VanillaWeaponData.strings(skin.optJSONArray("removeBuiltInWeapons")).forEach(builtInWeapons::remove);
        builtInWeapons.putAll(stringMap(skin.optJSONObject("builtInWeapons")));
        return builtInWeapons;
    }

    private static ShipHullSpecAPI hullSpec(String hullId, HullSource source) {
        TestHullSpec hull = TestHullSpec.hullSpec(hullId).hullSize(source.hullSize()).ordnancePoints(source.ordnancePoints());
        source.builtInWeapons().forEach(hull::builtInWeapon);
        source.hints().stream().map(hint -> EnumKeys.parse(ShipTypeHints.class, hint)).filter(Objects::nonNull).forEach(hull::hints);
        for (int index = 0; source.slots() != null && index < source.slots().length(); index++) {
            JSONObject slotJson = source.slots().optJSONObject(index);
            if (slotJson == null) {
                continue;
            }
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
        GameContent content = GameContent.current();
        Set<String> seenVariantIds = new HashSet<>();
        for (Path variantFile : content.files(VanillaWeaponData.VARIANTS_PATH, ".variant", true)) {
            JSONObject variant = content.json(variantFile);
            String hullId = variant == null ? "" : variant.optString("hullId");
            if (!hullsById.containsKey(hullId) || content.modded() && !seenVariantIds.add(variant.optString("variantId"))) {
                continue;
            }
            Map<String, String> weaponIdsBySlot = new LinkedHashMap<>();
            JSONArray weaponGroups = variant.optJSONArray("weaponGroups");
            for (int groupIndex = 0; weaponGroups != null && groupIndex < weaponGroups.length(); groupIndex++) {
                JSONObject weaponGroup = weaponGroups.optJSONObject(groupIndex);
                weaponIdsBySlot.putAll(stringMap(weaponGroup == null ? null : weaponGroup.optJSONObject("weapons")));
            }
            Map<String, String> moduleVariantIdsBySlot = new LinkedHashMap<>();
            JSONArray modules = variant.optJSONArray("modules");
            for (int moduleIndex = 0; modules != null && moduleIndex < modules.length(); moduleIndex++) {
                moduleVariantIdsBySlot.putAll(stringMap(modules.optJSONObject(moduleIndex)));
            }
            variants.add(new StockVariant(variant.optString("variantId"), hullId, weaponIdsBySlot, variant.optInt("fluxVents", 0),
                    variant.optInt("fluxCapacitors", 0), moduleVariantIdsBySlot));
        }
        return variants;
    }

    public static Map<String, String> stringMap(JSONObject json) throws JSONException {
        Map<String, String> strings = new LinkedHashMap<>();
        Iterator<?> keys = json == null ? List.of().iterator() : json.keys();
        while (keys.hasNext()) {
            String key = String.valueOf(keys.next());
            strings.put(key, json.optString(key));
        }
        return strings;
    }

    private static float number(String text) {
        try {
            return text == null || text.isBlank() ? 0f : Float.parseFloat(text.trim());
        } catch (NumberFormatException e) {
            return 0f;
        }
    }
}
