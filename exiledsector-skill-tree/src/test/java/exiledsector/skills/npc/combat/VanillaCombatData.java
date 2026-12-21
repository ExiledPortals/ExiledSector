package exiledsector.skills.npc.combat;

import exiledsector.npc.combat.PaperRules;
import exiledsector.skills.npc.inflate.VanillaShipData;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.modpool.ScriptedWeapons;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

public final class VanillaCombatData {

    public static final Path DATA_FOLDER = VanillaWeaponData.GAME_DATA_FOLDER;
    private static final Path SKILLS_FOLDER = DATA_FOLDER.resolve("characters/skills");
    public static final String HULL_MODS_PATH = "hullmods/hull_mods.csv";
    private static final Path SETTINGS_FILE = DATA_FOLDER.resolve("config/settings.json");
    private static final String MISSILE_SPEC_CLASS = "missile";
    private static final String MIRV_BEHAVIOR = "MIRV";
    private static final String LINKED_BARREL_MODE = "LINKED";
    private static final float DEFAULT_WING_RANGE = 4000f;
    private static final String PHASE_CLOAK_DEFENSE = "phasecloak";

    public record HullRow(String hullId, String size, float hitpoints, float armour, float maxFlux, float dissipation, float maxSpeed,
                          String shieldType, float shieldArc, float shieldUpkeep, float shieldEfficiency, float phaseCost, float phaseUpkeep,
                          float deploymentPoints, int fighterBays, float spriteWidth, float spriteHeight, float centerX, float centerY,
                          List<String> builtInMods, Map<String, String> builtInWeapons, List<String> builtInWings, String manufacturer,
                          String systemId, String defenseId, float suppliesPerMonth, int fleetPoints, String largestBallisticSlot) {

        public boolean phase() {
            return "PHASE".equals(shieldType) && PHASE_CLOAK_DEFENSE.equals(defenseId);
        }

        HullRow withBuiltInMods(List<String> keptBuiltInMods) {
            return new HullRow(hullId, size, hitpoints, armour, maxFlux, dissipation, maxSpeed, shieldType, shieldArc, shieldUpkeep, shieldEfficiency,
                    phaseCost, phaseUpkeep, deploymentPoints, fighterBays, spriteWidth, spriteHeight, centerX, centerY, keptBuiltInMods, builtInWeapons,
                    builtInWings, manufacturer, systemId, defenseId, suppliesPerMonth, fleetPoints, largestBallisticSlot);
        }

        public boolean shielded() {
            return "FRONT".equals(shieldType) || "OMNI".equals(shieldType);
        }
    }

    public record WeaponRow(String id, String weaponType, String damageType, boolean beam, float range, float damagePerShot, float damagePerSecond,
                            float energyPerShot, float energyPerSecond, float chargeUp, float chargeDown, float burstSize, float burstDelay, int ammo,
                            float ammoPerSecond, int reloadSize, float projectileSpeed, float projectileHitpoints, Set<String> hints, Set<String> tags,
                            int barrels, boolean missile, boolean fullChargeOnly, String size, String mountType, float flightSeconds,
                            int submunitions, String sourceModId, boolean scripted) {

        public boolean fromMod() {
            return !GameContent.VANILLA_SOURCE_ID.equals(sourceModId);
        }
    }

    public record WingRow(String wingId, String variantId, int fighters, float refitSeconds, float range, String role, Set<String> tags) {
    }

    public record VariantExtras(List<String> hullMods, List<String> permaMods, List<String> wings) {

        static final VariantExtras NONE = new VariantExtras(List.of(), List.of(), List.of());
    }

    public record HullModRow(String id, String script, int[] costsBySize, Set<String> tags) {
    }

    public record SkillEffectRow(int requiredLevel, String type, String script) {
    }

    private final Map<String, HullRow> hullsById;
    private final Map<String, WeaponRow> weaponsById;
    private final Map<String, WingRow> wingsById;
    private final Map<String, VariantExtras> extrasByVariant;
    private final Map<String, Map<String, String>> weaponsByVariant;
    private final Map<String, String> hullByVariant;
    private final Map<String, HullModRow> hullModsById;
    private final Map<String, List<SkillEffectRow>> skillEffectsById;

    private VanillaCombatData(Map<String, HullRow> hullsById, Map<String, WeaponRow> weaponsById, Map<String, WingRow> wingsById,
                              Map<String, VariantExtras> extrasByVariant, Map<String, Map<String, String>> weaponsByVariant,
                              Map<String, String> hullByVariant, Map<String, HullModRow> hullModsById,
                              Map<String, List<SkillEffectRow>> skillEffectsById) {
        this.hullsById = hullsById;
        this.weaponsById = weaponsById;
        this.wingsById = wingsById;
        this.extrasByVariant = extrasByVariant;
        this.weaponsByVariant = weaponsByVariant;
        this.hullByVariant = hullByVariant;
        this.hullModsById = hullModsById;
        this.skillEffectsById = skillEffectsById;
    }

    public static VanillaCombatData load() throws IOException, JSONException {
        Map<String, Map<String, String>> weaponsByVariant = new HashMap<>();
        Map<String, String> hullByVariant = new HashMap<>();
        Map<String, VariantExtras> extrasByVariant = new HashMap<>();
        GameContent content = GameContent.current();
        for (Path variantFile : content.files(VanillaWeaponData.VARIANTS_PATH, ".variant", true)) {
            JSONObject variant = content.json(variantFile);
            String variantId = variant == null ? "" : variant.optString("variantId");
            if (variant == null || extrasByVariant.containsKey(variantId)) {
                continue;
            }
            try {
                Map<String, String> weaponIdsBySlot = weaponIdsBySlot(variant);
                extrasByVariant.put(variantId, new VariantExtras(VanillaWeaponData.strings(variant.optJSONArray("hullMods")),
                        VanillaWeaponData.strings(variant.optJSONArray("permaMods")), VanillaWeaponData.strings(variant.optJSONArray("wings"))));
                weaponsByVariant.put(variantId, weaponIdsBySlot);
                hullByVariant.put(variantId, variant.optString("hullId"));
            } catch (JSONException e) {
                content.skip(content.modOf(variantFile), variantFile.getFileName().toString(), "odd weapon groups");
            }
        }
        Map<String, HullModRow> hullModsById = hullModRows();
        Map<String, WingRow> wingsById = wings();
        Map<String, HullRow> hullsById = hulls();
        if (content.modded()) {
            extrasByVariant.replaceAll((variantId, extras) -> new VariantExtras(
                    known(extras.hullMods(), hullModsById.keySet(), "variant " + variantId, "hull mod", content),
                    known(extras.permaMods(), hullModsById.keySet(), "variant " + variantId, "hull mod", content),
                    known(extras.wings(), wingsById.keySet(), "variant " + variantId, "wing", content)));
            hullsById.replaceAll((hullId, hull) -> hull.withBuiltInMods(known(hull.builtInMods(), hullModsById.keySet(), "hull " + hullId, "hull mod",
                    content)));
        }
        return new VanillaCombatData(hullsById, weapons(), wingsById, extrasByVariant, weaponsByVariant, hullByVariant, hullModsById, skills());
    }

    private static List<String> known(List<String> ids, Set<String> knownIds, String owner, String kind, GameContent content) {
        List<String> kept = new ArrayList<>();
        for (String id : ids) {
            if (knownIds.contains(id)) {
                kept.add(id);
            } else if (!id.isEmpty()) {
                content.skip(GameContent.UNKNOWN_SOURCE_ID, owner, "names " + kind + " " + id + ", which no loaded mod has");
            }
        }
        return kept;
    }

    public HullRow hull(String hullId) {
        return hullsById.get(hullId);
    }

    public WeaponRow weapon(String weaponId) {
        return weaponsById.get(weaponId);
    }

    public WingRow wing(String wingId) {
        return wingsById.get(wingId);
    }

    public VariantExtras extras(String variantId) {
        return extrasByVariant.getOrDefault(variantId, VariantExtras.NONE);
    }

    public Map<String, String> variantWeapons(String variantId) {
        return weaponsByVariant.getOrDefault(variantId, Map.of());
    }

    public String variantHull(String variantId) {
        return hullByVariant.get(variantId);
    }

    public Map<String, HullModRow> hullMods() {
        return hullModsById;
    }

    public Map<String, Set<String>> knownHullModIdsByFaction() throws IOException, JSONException {
        Map<String, Set<String>> tagsByHullMod = new HashMap<>();
        hullModsById.values().forEach(row -> tagsByHullMod.put(row.id(), row.tags()));
        return knownIdsByFaction("knownHullMods", "hullMods", tagsByHullMod);
    }

    public Map<String, Set<String>> knownWeaponIdsByFaction() throws IOException, JSONException {
        Map<String, Set<String>> tagsByWeapon = new HashMap<>();
        weaponsById.values().forEach(row -> tagsByWeapon.put(row.id(), row.tags()));
        return knownIdsByFaction("knownWeapons", "weapons", tagsByWeapon);
    }

    public Map<String, Set<String>> knownWingIdsByFaction() throws IOException, JSONException {
        Map<String, Set<String>> tagsByWing = new HashMap<>();
        wingsById.values().forEach(row -> tagsByWing.put(row.wingId(), row.tags()));
        return knownIdsByFaction("knownFighters", "fighters", tagsByWing);
    }

    private static Map<String, Set<String>> knownIdsByFaction(String knownKey, String listKey, Map<String, Set<String>> tagsById)
            throws IOException, JSONException {
        Map<String, Set<String>> knownByFaction = new TreeMap<>();
        for (JSONObject faction : GameContent.current().factions()) {
            JSONObject knownBlueprints = faction.optJSONObject(knownKey);
            if (knownBlueprints == null) {
                continue;
            }
            Set<String> blueprintTags = new HashSet<>(VanillaWeaponData.strings(knownBlueprints.optJSONArray("tags")));
            Set<String> known = new TreeSet<>(VanillaWeaponData.strings(knownBlueprints.optJSONArray(listKey)));
            tagsById.forEach((id, tags) -> {
                if (!Collections.disjoint(tags, blueprintTags)) {
                    known.add(id);
                }
            });
            known.retainAll(tagsById.keySet());
            knownByFaction.computeIfAbsent(faction.optString("id"), factionId -> new TreeSet<>()).addAll(known);
        }
        return knownByFaction;
    }

    public static float setting(String settingId) throws IOException, JSONException {
        return (float) VanillaWeaponData.readLenientJson(SETTINGS_FILE).getDouble(settingId);
    }

    public List<SkillEffectRow> skillEffects(String skillId) {
        return skillEffectsById.getOrDefault(skillId, List.of());
    }

    private static Map<String, HullRow> hulls() throws IOException, JSONException {
        GameContent content = GameContent.current();
        Map<String, JSONObject> shipFilesByHull = new HashMap<>();
        for (Path shipFile : content.files(VanillaShipData.HULLS_PATH, ".ship", true)) {
            JSONObject ship = content.json(shipFile);
            if (ship != null) {
                shipFilesByHull.put(ship.optString("hullId"), ship);
            }
        }
        Map<String, HullRow> hullsById = new LinkedHashMap<>();
        for (Map<String, String> row : content.csvRows(VanillaShipData.SHIP_DATA_PATH)) {
            String hullId = text(row, "id");
            JSONObject ship = shipFilesByHull.get(hullId);
            if (hullId.isEmpty() || ship == null) {
                continue;
            }
            hullsById.put(hullId, hullRow(hullId, row, ship));
        }
        for (Path skinFile : content.files(VanillaShipData.SKINS_PATH, ".skin", true)) {
            JSONObject skin = content.json(skinFile);
            if (skin == null) {
                continue;
            }
            HullRow base = hullsById.get(skin.optString("baseHullId"));
            if (base != null && !hullsById.containsKey(skin.optString("skinHullId"))) {
                Map<String, String> builtInWeapons = new LinkedHashMap<>(base.builtInWeapons());
                builtInWeapons.putAll(stringMap(skin.optJSONObject("builtInWeapons")));
                List<String> builtInMods = new ArrayList<>(base.builtInMods());
                VanillaWeaponData.strings(skin.optJSONArray("removeBuiltInMods")).forEach(builtInMods::remove);
                builtInMods.addAll(VanillaWeaponData.strings(skin.optJSONArray("builtInMods")));
                hullsById.put(skin.optString("skinHullId"), new HullRow(skin.optString("skinHullId"), base.size(), base.hitpoints(), base.armour(),
                        base.maxFlux(), base.dissipation(), base.maxSpeed(), base.shieldType(), base.shieldArc(), base.shieldUpkeep(),
                        base.shieldEfficiency(), base.phaseCost(), base.phaseUpkeep(), base.deploymentPoints(), base.fighterBays(), base.spriteWidth(),
                        base.spriteHeight(), base.centerX(), base.centerY(), builtInMods, builtInWeapons, base.builtInWings(),
                        skin.optString("tech", base.manufacturer()), skin.optString("systemId", base.systemId()), base.defenseId(),
                        base.suppliesPerMonth(), base.fleetPoints(), base.largestBallisticSlot()));
            }
        }
        return hullsById;
    }

    private static HullRow hullRow(String hullId, Map<String, String> row, JSONObject ship) throws JSONException {
        JSONArray center = ship.optJSONArray("center");
        float height = (float) ship.optDouble("height", 0d);
        return new HullRow(hullId, ship.optString("hullSize"), number(row, "hitpoints"), number(row, "armor rating"), number(row, "max flux"),
                number(row, "flux dissipation"), number(row, "max speed"), text(row, "shield type"), number(row, "shield arc"),
                number(row, "shield upkeep"), number(row, "shield efficiency"), number(row, "phase cost"), number(row, "phase upkeep"),
                number(row, "supplies/rec"), Math.round(number(row, "fighter bays")), (float) ship.optDouble("width", 0d), height,
                center == null ? 0f : (float) center.optDouble(0, 0d), center == null ? 0f : (float) center.optDouble(1, 0d),
                VanillaWeaponData.strings(ship.optJSONArray("builtInMods")), stringMap(ship.optJSONObject("builtInWeapons")),
                VanillaWeaponData.strings(ship.optJSONArray("builtInWings")), text(row, "tech/manufacturer"), text(row, "system id"),
                text(row, "defense id"), number(row, "supplies/mo"), Math.round(number(row, "fleet pts")), largestBallisticSlot(ship));
    }

    private static String largestBallisticSlot(JSONObject ship) {
        List<String> sizesSmallestFirst = List.of("SMALL", "MEDIUM", "LARGE");
        JSONArray slots = ship.optJSONArray("weaponSlots");
        String largest = null;
        for (int index = 0; slots != null && index < slots.length(); index++) {
            JSONObject slot = slots.optJSONObject(index);
            String size = slot == null ? null : slot.optString("size");
            if (slot != null && "BALLISTIC".equals(slot.optString("type")) && sizesSmallestFirst.contains(size)
                    && (largest == null || sizesSmallestFirst.indexOf(size) > sizesSmallestFirst.indexOf(largest))) {
                largest = size;
            }
        }
        return largest;
    }

    private static Map<String, WeaponRow> weapons() throws IOException, JSONException {
        Map<String, WeaponRow> weaponsById = new LinkedHashMap<>();
        GameContent content = GameContent.current();
        for (Map<String, String> row : content.csvRows(VanillaWeaponData.WEAPON_DATA_PATH)) {
            String weaponId = text(row, "id");
            JSONObject weaponFile = weaponId.isEmpty() || weaponsById.containsKey(weaponId) ? null
                    : content.json(content.file(VanillaWeaponData.weaponFilePath(weaponId)));
            if (weaponFile != null) {
                weaponsById.put(weaponId, weaponRow(weaponId, row, weaponFile));
            }
        }
        return weaponsById;
    }

    private static WeaponRow weaponRow(String weaponId, Map<String, String> row, JSONObject weaponFile) throws IOException, JSONException {
        boolean beam = "beam".equalsIgnoreCase(weaponFile.optString("specClass"));
        JSONObject projectile = projectileFile(weaponFile.optString("projectileSpecId"));
        JSONObject behavior = projectile == null ? null : projectile.optJSONObject("behaviorSpec");
        boolean mirv = behavior != null && MIRV_BEHAVIOR.equals(behavior.optString("behavior"));
        boolean missile = projectile != null && MISSILE_SPEC_CLASS.equalsIgnoreCase(projectile.optString("specClass"));
        int submunitions = mirv ? Math.max(1, behavior.optInt("numShots", 1)) : 1;
        float damagePerShot = mirv ? (float) behavior.optDouble("damage", 0d) * submunitions : number(row, "damage/shot");
        float flightSeconds = number(row, "flight time");
        String damageType = mirv && behavior.has("damageType") ? behavior.optString("damageType") : text(row, "type");
        int barrels = LINKED_BARREL_MODE.equalsIgnoreCase(weaponFile.optString("barrelMode")) && weaponFile.optJSONArray("turretOffsets") != null
                ? Math.max(1, weaponFile.optJSONArray("turretOffsets").length() / 2) : 1;
        int reloadSize = Math.round(number(row, "reload size"));
        return new WeaponRow(weaponId, weaponFile.optString("type"), damageType, beam, number(row, "range"), damagePerShot,
                number(row, "damage/second"), number(row, "energy/shot"), number(row, "energy/second"), number(row, "chargeup"),
                number(row, "chargedown"), number(row, "burst size"), number(row, "burst delay"), Math.round(number(row, "ammo")),
                number(row, "ammo/sec"), reloadSize <= 0 ? 1 : reloadSize, number(row, "proj speed"), number(row, "proj hitpoints"),
                new HashSet<>(VanillaWeaponData.listEntries(text(row, "hints"))), new HashSet<>(VanillaWeaponData.listEntries(text(row, "tags"))),
                barrels, missile, weaponFile.optBoolean("beamFireOnlyOnFullCharge"), weaponFile.optString("size"),
                weaponFile.optString("mountTypeOverride", weaponFile.optString("type")), flightSeconds > 0f ? flightSeconds
                : PaperRules.DEFAULT_MISSILE_FLIGHT_SECONDS, submunitions, GameContent.sourceOf(row), ScriptedWeapons.scripted(weaponFile, projectile));
    }

    private static JSONObject projectileFile(String projectileSpecId) throws IOException, JSONException {
        return projectileSpecId.isEmpty() ? null : GameContent.current().json(GameContent.current().file("weapons/proj/" + projectileSpecId + ".proj"));
    }

    private static Map<String, WingRow> wings() throws IOException {
        Map<String, WingRow> wingsById = new LinkedHashMap<>();
        for (Map<String, String> row : GameContent.current().csvRows(VanillaWeaponData.WING_DATA_PATH)) {
            String wingId = text(row, "id");
            if (!wingId.isEmpty() && !text(row, "variant").isEmpty()) {
                float range = number(row, "range");
                wingsById.putIfAbsent(wingId, new WingRow(wingId, text(row, "variant"), Math.max(1, Math.round(number(row, "num"))),
                        number(row, "refit"), range <= 0f ? DEFAULT_WING_RANGE : range, text(row, "role"),
                        Set.copyOf(VanillaWeaponData.listEntries(text(row, "tags")))));
            }
        }
        return wingsById;
    }

    private static Map<String, HullModRow> hullModRows() throws IOException {
        Map<String, HullModRow> hullModsById = new LinkedHashMap<>();
        for (Map<String, String> row : GameContent.current().csvRows(HULL_MODS_PATH)) {
            String hullModId = text(row, "id");
            if (!hullModId.isEmpty()) {
                hullModsById.putIfAbsent(hullModId, new HullModRow(hullModId, text(row, "script"), new int[]{
                        Math.round(number(row, "cost_frigate")), Math.round(number(row, "cost_dest")), Math.round(number(row, "cost_cruiser")),
                        Math.round(number(row, "cost_capital"))}, Set.copyOf(VanillaWeaponData.listEntries(text(row, "tags")))));
            }
        }
        return hullModsById;
    }

    private static Map<String, List<SkillEffectRow>> skills() throws IOException, JSONException {
        Map<String, List<SkillEffectRow>> effectsBySkill = new HashMap<>();
        for (Path skillFile : files(SKILLS_FOLDER, ".skill")) {
            JSONObject skill = VanillaWeaponData.readLenientJson(skillFile);
            List<SkillEffectRow> effects = new ArrayList<>();
            JSONArray groups = skill.optJSONArray("effectGroups");
            for (int groupIndex = 0; groups != null && groupIndex < groups.length(); groupIndex++) {
                JSONObject group = groups.getJSONObject(groupIndex);
                JSONArray groupEffects = group.optJSONArray("effects");
                for (int effectIndex = 0; groupEffects != null && effectIndex < groupEffects.length(); effectIndex++) {
                    JSONObject effect = groupEffects.getJSONObject(effectIndex);
                    effects.add(new SkillEffectRow(group.optInt("requiredSkillLevel", 0), effect.optString("type"), effect.optString("script")));
                }
            }
            effectsBySkill.put(skill.optString("id"), effects);
        }
        return effectsBySkill;
    }

    private static Map<String, String> weaponIdsBySlot(JSONObject variant) throws JSONException {
        Map<String, String> weaponIdsBySlot = new LinkedHashMap<>();
        JSONArray weaponGroups = variant.optJSONArray("weaponGroups");
        for (int groupIndex = 0; weaponGroups != null && groupIndex < weaponGroups.length(); groupIndex++) {
            weaponIdsBySlot.putAll(stringMap(weaponGroups.getJSONObject(groupIndex).optJSONObject("weapons")));
        }
        return weaponIdsBySlot;
    }

    private static Map<String, String> stringMap(JSONObject json) {
        Map<String, String> strings = new LinkedHashMap<>();
        if (json != null) {
            json.keys().forEachRemaining(key -> strings.put(String.valueOf(key), json.optString(String.valueOf(key))));
        }
        return strings;
    }

    private static List<Path> files(Path folder, String extension) throws IOException {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(path -> path.toString().endsWith(extension)).sorted().toList();
        }
    }

    private static String text(Map<String, String> row, String column) {
        return row.getOrDefault(column, "").trim();
    }

    private static float number(Map<String, String> row, String column) {
        String numberText = text(row, column);
        try {
            return numberText.isEmpty() ? 0f : Float.parseFloat(numberText);
        } catch (NumberFormatException e) {
            return 0f;
        }
    }
}
