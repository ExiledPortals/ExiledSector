package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.data.EnumKeys;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import exiledsector.testkit.TestWingSpec;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class VanillaWeaponData {

    public static final Path GAME_DATA_FOLDER = Path.of("E:/Dev/Starsector Installs/Starsector-0.98.5a-RC10/starsector-core/data");
    private static final Path WEAPON_DATA_FILE = GAME_DATA_FOLDER.resolve("weapons/weapon_data.csv");
    private static final Path WING_DATA_FILE = GAME_DATA_FOLDER.resolve("hulls/wing_data.csv");
    private static final Path VARIANTS_FOLDER = GAME_DATA_FOLDER.resolve("variants");
    public static final String WEAPON_DATA_PATH = "weapons/weapon_data.csv";
    public static final String WING_DATA_PATH = "hulls/wing_data.csv";
    public static final String FACTIONS_PATH = "world/factions";
    public static final String VARIANTS_PATH = "variants";
    private static final String SHIP_DATA_PATH = "hulls/ship_data.csv";
    private static final String TURRET_MOUNT = "TURRET";
    private static final String BUILT_IN_SLOT_TYPE = "BUILT_IN";
    private static final float BEAM_CHARGE_DAMAGE_SHARE = 0.333f;
    private static final int LONGEST_COUNTED_BURST = 100;
    private static final String LINKED_BARREL_MODE = "LINKED";
    private static final String MIRV_BEHAVIOR = "MIRV";

    private final Map<String, WeaponSpecAPI> specsById;
    private final Map<String, Map<String, String>> weaponIdsBySlotByVariant;
    private final Map<String, String> variantIdByWing;
    private final Map<String, Map<String, String>> wingRowsById;
    private final Map<String, String> hullIdByVariant;
    private final Map<String, Float> minCrewByHull;

    private VanillaWeaponData(Map<String, WeaponSpecAPI> specsById, Map<String, Map<String, String>> weaponIdsBySlotByVariant,
                              Map<String, String> variantIdByWing, Map<String, Map<String, String>> wingRowsById, Map<String, String> hullIdByVariant,
                              Map<String, Float> minCrewByHull) {
        this.specsById = specsById;
        this.weaponIdsBySlotByVariant = weaponIdsBySlotByVariant;
        this.variantIdByWing = variantIdByWing;
        this.wingRowsById = wingRowsById;
        this.hullIdByVariant = hullIdByVariant;
        this.minCrewByHull = minCrewByHull;
    }

    public static boolean available() {
        return Files.isRegularFile(WEAPON_DATA_FILE) && Files.isRegularFile(WING_DATA_FILE) && Files.isDirectory(VARIANTS_FOLDER);
    }

    public static VanillaWeaponData load() throws IOException, JSONException {
        GameContent content = GameContent.current();
        Map<String, WeaponSpecAPI> specsById = new LinkedHashMap<>();
        for (Map<String, String> row : content.csvRows(WEAPON_DATA_PATH)) {
            String weaponId = text(row, "id");
            JSONObject weaponFile = content.json(content.file(weaponFilePath(weaponId)));
            if (weaponFile == null) {
                if (!GameContent.VANILLA_SOURCE_ID.equals(GameContent.sourceOf(row))) {
                    content.skip(GameContent.sourceOf(row), "weapon " + weaponId, "no readable .wpn file");
                }
                continue;
            }
            try {
                specsById.putIfAbsent(weaponId, spec(row, weaponFile));
            } catch (RuntimeException e) {
                content.skip(GameContent.sourceOf(row), "weapon " + weaponId, e.getClass().getSimpleName());
            }
        }
        Map<String, String> variantIdByWing = new LinkedHashMap<>();
        Map<String, Map<String, String>> wingRowsById = new LinkedHashMap<>();
        for (Map<String, String> row : content.csvRows(WING_DATA_PATH)) {
            if (!text(row, "id").isEmpty() && !text(row, "variant").isEmpty()) {
                variantIdByWing.put(text(row, "id"), text(row, "variant"));
                wingRowsById.put(text(row, "id"), row);
            }
        }
        Map<String, Float> minCrewByHull = new HashMap<>();
        for (Map<String, String> row : content.csvRows(SHIP_DATA_PATH)) {
            if (!text(row, "id").isEmpty()) {
                minCrewByHull.putIfAbsent(text(row, "id"), number(row, "min crew"));
            }
        }
        Map<String, String> hullIdByVariant = new HashMap<>();
        return new VanillaWeaponData(specsById, weaponsOfEveryVariant(hullIdByVariant), variantIdByWing, wingRowsById, hullIdByVariant, minCrewByHull);
    }

    public static String weaponFilePath(String weaponId) {
        return "weapons/" + weaponId + ".wpn";
    }

    public List<WeaponSpecAPI> specs() {
        return new ArrayList<>(specsById.values());
    }

    public Map<String, Set<String>> knownWeaponIdsByFaction() throws IOException, JSONException {
        Map<String, Set<String>> knownWeaponIdsByFaction = new TreeMap<>();
        for (JSONObject faction : GameContent.current().factions()) {
            JSONObject knownWeapons = faction.optJSONObject("knownWeapons");
            if (knownWeapons == null) {
                continue;
            }
            Set<String> blueprintTags = new HashSet<>(strings(knownWeapons.optJSONArray("tags")));
            Set<String> known = new TreeSet<>(strings(knownWeapons.optJSONArray("weapons")));
            specsById.values().stream().filter(spec -> !Collections.disjoint(spec.getTags(), blueprintTags))
                    .forEach(spec -> known.add(spec.getWeaponId()));
            known.retainAll(specsById.keySet());
            knownWeaponIdsByFaction.computeIfAbsent(faction.optString("id"), factionId -> new TreeSet<>()).addAll(known);
        }
        return knownWeaponIdsByFaction;
    }

    public Map<String, Set<String>> knownWingIdsByFaction() throws IOException, JSONException {
        Map<String, Set<String>> knownWingIdsByFaction = new TreeMap<>();
        for (JSONObject faction : GameContent.current().factions()) {
            JSONObject knownFighters = faction.optJSONObject("knownFighters");
            if (knownFighters == null) {
                continue;
            }
            Set<String> blueprintTags = new HashSet<>(strings(knownFighters.optJSONArray("tags")));
            Set<String> known = new TreeSet<>(strings(knownFighters.optJSONArray("fighters")));
            wingRowsById.forEach((wingId, row) -> {
                if (!Collections.disjoint(listEntries(text(row, "tags")), blueprintTags)) {
                    known.add(wingId);
                }
            });
            known.retainAll(wingRowsById.keySet());
            knownWingIdsByFaction.computeIfAbsent(faction.optString("id"), factionId -> new TreeSet<>()).addAll(known);
        }
        return knownWingIdsByFaction;
    }

    public static List<String> strings(JSONArray array) throws JSONException {
        List<String> strings = new ArrayList<>();
        for (int index = 0; array != null && index < array.length(); index++) {
            strings.add(array.optString(index));
        }
        return strings;
    }

    public void install(TestGame game) {
        game.weapons(specsById.values().toArray(WeaponSpecAPI[]::new));
        Map<String, ShipVariantAPI> variantsById = new HashMap<>();
        ShipHullSpecAPI shipHull = TestHullSpec.of(HullSize.CRUISER);
        Map<String, ShipHullSpecAPI> fighterHullsById = new HashMap<>();
        weaponIdsBySlotByVariant.forEach((variantId, weaponIdsBySlot) -> {
            boolean wingVariant = variantIdByWing.containsValue(variantId);
            ShipHullSpecAPI hullSpec = wingVariant ? fighterHullsById.computeIfAbsent(hullIdByVariant.getOrDefault(variantId, variantId), this::fighterHull)
                    : shipHull;
            TestVariant variant = TestVariant.variant().hullVariantId(variantId).hullSpec(hullSpec);
            weaponIdsBySlot.forEach((slotId, weaponId) -> {
                WeaponSpecAPI spec = specsById.get(weaponId);
                if (spec != null) {
                    variant.weapon(slotId, spec);
                }
            });
            variantsById.put(variantId, variant.build());
        });
        variantIdByWing.forEach((wingId, variantId) -> {
            ShipVariantAPI wingVariant = variantsById.get(variantId);
            if (wingVariant != null) {
                game.fighterWings(wingSpec(wingRowsById.get(wingId), wingVariant));
                game.variants(wingVariant);
            }
        });
        variantsById.keySet().removeAll(variantIdByWing.values());
        game.variants(variantsById.values().toArray(ShipVariantAPI[]::new));
    }

    private ShipHullSpecAPI fighterHull(String hullId) {
        return TestHullSpec.hullSpec(hullId).hullSize(HullSize.FIGHTER).minCrew(minCrewByHull.getOrDefault(hullId, 0f)).build();
    }

    private static FighterWingSpecAPI wingSpec(Map<String, String> row, ShipVariantAPI wingVariant) {
        return TestWingSpec.wing(text(row, "id"))
                .role(EnumKeys.parse(WingRole.class, text(row, "role")))
                .opCost(number(row, "op cost"))
                .tier(Math.round(number(row, "tier")))
                .rarity(text(row, "rarity").isEmpty() ? 1f : number(row, "rarity"))
                .tags(listEntries(text(row, "tags")).toArray(String[]::new))
                .fighters(Math.max(1, Math.round(number(row, "num"))))
                .refitTime(number(row, "refit"))
                .range(number(row, "range"))
                .fleetPoints(Math.round(number(row, "fleet pts")))
                .fighterVariant(wingVariant)
                .build();
    }

    public static Map<String, List<NpcFitFactSurvey.FittedWeapon>> mountedWeaponsByVariant(Set<String> variantIds) throws IOException, JSONException {
        Map<String, List<NpcFitFactSurvey.FittedWeapon>> mountedWeaponsByVariant = new LinkedHashMap<>();
        for (Path variantFile : variantFiles()) {
            JSONObject variant = GameContent.current().json(variantFile);
            String variantId = variant == null ? "" : variant.optString("variantId");
            if (variantIds.contains(variantId) && !mountedWeaponsByVariant.containsKey(variantId)) {
                mountedWeaponsByVariant.put(variantId, mountedWeapons(variant));
            }
        }
        return mountedWeaponsByVariant;
    }

    private static List<NpcFitFactSurvey.FittedWeapon> mountedWeapons(JSONObject variant) throws IOException, JSONException {
        JSONObject hull = readLenientJson(GAME_DATA_FOLDER.resolve("hulls").resolve(variant.getString("hullId") + ".ship"));
        Map<String, JSONObject> slotsById = new HashMap<>();
        JSONArray weaponSlots = hull.optJSONArray("weaponSlots");
        for (int slotIndex = 0; weaponSlots != null && slotIndex < weaponSlots.length(); slotIndex++) {
            JSONObject slot = weaponSlots.getJSONObject(slotIndex);
            slotsById.put(slot.optString("id"), slot);
        }
        Map<String, String> weaponIdsBySlot = new LinkedHashMap<>(weaponIdsBySlot(variant));
        JSONObject builtInWeapons = hull.optJSONObject("builtInWeapons");
        Iterator<?> builtInSlotIds = builtInWeapons == null ? List.of().iterator() : builtInWeapons.keys();
        while (builtInSlotIds.hasNext()) {
            String slotId = String.valueOf(builtInSlotIds.next());
            weaponIdsBySlot.putIfAbsent(slotId, builtInWeapons.getString(slotId));
        }
        List<NpcFitFactSurvey.FittedWeapon> mountedWeapons = new ArrayList<>();
        weaponIdsBySlot.forEach((slotId, weaponId) -> {
            JSONObject slot = slotsById.get(slotId);
            boolean smallTurret = slot != null && TURRET_MOUNT.equals(slot.optString("mount")) && WeaponSize.SMALL.name().equals(slot.optString("size"));
            boolean builtIn = builtInWeapons != null && builtInWeapons.has(slotId) || slot != null && BUILT_IN_SLOT_TYPE.equals(slot.optString("type"));
            mountedWeapons.add(new NpcFitFactSurvey.FittedWeapon(weaponId, smallTurret, builtIn));
        });
        return mountedWeapons;
    }

    private static List<Path> variantFiles() {
        return GameContent.current().files(VARIANTS_PATH, ".variant", true);
    }

    private static Map<String, String> weaponIdsBySlot(JSONObject variant) throws JSONException {
        Map<String, String> weaponIdsBySlot = new LinkedHashMap<>();
        JSONArray weaponGroups = variant.optJSONArray("weaponGroups");
        for (int groupIndex = 0; weaponGroups != null && groupIndex < weaponGroups.length(); groupIndex++) {
            JSONObject weapons = weaponGroups.getJSONObject(groupIndex).optJSONObject("weapons");
            Iterator<?> slotIds = weapons == null ? List.of().iterator() : weapons.keys();
            while (slotIds.hasNext()) {
                String slotId = String.valueOf(slotIds.next());
                weaponIdsBySlot.put(slotId, weapons.optString(slotId));
            }
        }
        return weaponIdsBySlot;
    }

    private static Map<String, Map<String, String>> weaponsOfEveryVariant(Map<String, String> hullIdByVariant) throws IOException, JSONException {
        Map<String, Map<String, String>> weaponIdsBySlotByVariant = new LinkedHashMap<>();
        for (Path variantFile : variantFiles()) {
            JSONObject variant = GameContent.current().json(variantFile);
            if (variant == null) {
                continue;
            }
            hullIdByVariant.putIfAbsent(variant.optString("variantId"), variant.optString("hullId"));
            try {
                weaponIdsBySlotByVariant.putIfAbsent(variant.optString("variantId"), weaponIdsBySlot(variant));
            } catch (JSONException e) {
                GameContent.current().skip(GameContent.current().modOf(variantFile), variantFile.getFileName().toString(), "odd weapon groups");
            }
        }
        return weaponIdsBySlotByVariant;
    }

    private static WeaponSpecAPI spec(Map<String, String> row, JSONObject weaponFile) throws IOException, JSONException {
        boolean beam = "beam".equalsIgnoreCase(weaponFile.optString("specClass"));
        TestWeaponSpec spec = TestWeaponSpec.weapon(text(row, "id"))
                .name(text(row, "name"))
                .tier(text(row, "tier").isEmpty() ? 1 : Math.round(number(row, "tier")))
                .rarity(text(row, "rarity").isEmpty() ? 1f : number(row, "rarity"))
                .manufacturer(text(row, "tech/manufacturer").isEmpty() ? "Common" : text(row, "tech/manufacturer"))
                .size(EnumKeys.parseOr(WeaponSize.class, weaponFile.optString("size"), WeaponSize.SMALL))
                .type(EnumKeys.parseOr(WeaponType.class, weaponFile.optString("type"), WeaponType.BALLISTIC))
                .damageType(EnumKeys.parseOr(DamageType.class, text(row, "type"), DamageType.OTHER))
                .hints(hints(text(row, "hints")))
                .tags(listEntries(text(row, "tags")).toArray(String[]::new))
                .range(number(row, "range"))
                .turnRate(number(row, "turn rate"))
                .ammo(Math.round(number(row, "ammo")), number(row, "ammo/sec"))
                .projectileSpeed(number(row, "proj speed"))
                .spreadBuildup(number(row, "spread/shot"))
                .ordnancePoints(number(row, "OPs"));
        if (beam) {
            spec.beam();
            deriveBeamStats(spec, row, weaponFile);
        } else {
            deriveProjectileStats(spec, row, weaponFile);
        }
        return spec.build();
    }

    private static void deriveBeamStats(TestWeaponSpec spec, Map<String, String> row, JSONObject weaponFile) {
        float damagePerSecond = number(row, "damage/second");
        float fluxPerSecond = number(row, "energy/second");
        float empPerSecond = number(row, "emp");
        float chargeUp = number(row, "chargeup");
        float chargeDown = number(row, "chargedown");
        float burstDuration = number(row, "burst size");
        float burstCooldown = number(row, "burst delay");
        if (burstDuration <= 0f) {
            spec.dps(damagePerSecond).emp(0f, empPerSecond).fluxPerDamage(fluxPerSecond / damagePerSecond);
            return;
        }
        float damagingChargeUp = weaponFile.optBoolean("beamFireOnlyOnFullCharge") ? 0f : chargeUp;
        float cycle = chargeUp + chargeDown + burstDuration + burstCooldown;
        float burstDamage = damagePerSecond * ((damagingChargeUp + chargeDown) * BEAM_CHARGE_DAMAGE_SHARE + burstDuration);
        float empPerBurst = empPerSecond * ((chargeUp + chargeDown) * BEAM_CHARGE_DAMAGE_SHARE + burstDuration);
        float ammoPerSecond = number(row, "ammo/sec");
        float dps = burstDamage / cycle;
        spec.dps(dps).burst(burstDamage, chargeUp + chargeDown + burstDuration).emp(0f, empPerBurst / cycle).rateOfFire(1f / cycle)
                .fluxPerDamage(fluxPerSecond * (chargeUp + burstDuration) / burstDamage)
                .sustainedDps(number(row, "ammo") > 0f && ammoPerSecond > 0f ? burstDamage * ammoPerSecond : dps);
    }

    private static void deriveProjectileStats(TestWeaponSpec spec, Map<String, String> row, JSONObject weaponFile)
            throws IOException, JSONException {
        JSONObject projectileFile = projectileFile(weaponFile.optString("projectileSpecId"));
        JSONObject behavior = projectileFile == null ? null : projectileFile.optJSONObject("behaviorSpec");
        boolean mirv = behavior != null && MIRV_BEHAVIOR.equals(behavior.optString("behavior"));
        float damagePerProjectile = mirv ? (float) behavior.optDouble("damage", 0d) * behavior.optInt("numShots", 1) : number(row, "damage/shot");
        float empPerProjectile = mirv ? 0f : number(row, "emp");
        if (mirv) {
            spec.mirv((float) behavior.optDouble("damage", 0d), behavior.optInt("numShots", 1));
        } else if (projectileFile != null && "missile".equalsIgnoreCase(projectileFile.optString("specClass"))) {
            spec.missile(damagePerProjectile);
        } else {
            spec.projectile(damagePerProjectile);
        }
        float barrels = barrelsFiringTogether(weaponFile);
        float damagePerShot = damagePerProjectile * barrels;
        float empPerShot = empPerProjectile * barrels;
        int burstSize = Math.round(number(row, "burst size"));
        burstSize = burstSize <= 0 ? 1 : burstSize;
        float chargeTime = number(row, "chargeup");
        float refireDelay = number(row, "chargedown");
        float burstDelay = number(row, "burst delay");
        float fluxPerBurst = chargeTime * number(row, "energy/second") + number(row, "energy/shot") * burstSize * barrels;
        float cycle = chargeTime + refireDelay + burstDelay * (burstSize - 1);
        float dps = damagePerShot * burstSize / cycle;
        spec.damagePerShot(damagePerShot).dps(dps).emp(empPerShot, dps * empPerShot / damagePerShot).rateOfFire(burstSize / cycle)
                .fluxPerDamage(fluxPerBurst / Math.max(1f, damagePerShot * burstSize));
        if (burstSize > 1 && burstDelay < refireDelay && burstSize <= LONGEST_COUNTED_BURST) {
            spec.burst(burstSize * damagePerShot, chargeTime + burstDelay * (burstSize - 1));
        }
        float ammoPerSecond = number(row, "ammo/sec");
        if (number(row, "ammo") > 0f && ammoPerSecond > 0f) {
            spec.sustainedDps(damagePerShot / (barrels / ammoPerSecond));
        }
    }

    private static JSONObject projectileFile(String projectileSpecId) throws IOException, JSONException {
        return projectileSpecId.isEmpty() ? null : GameContent.current().json(GameContent.current().file("weapons/proj/" + projectileSpecId + ".proj"));
    }

    private static float barrelsFiringTogether(JSONObject weaponFile) {
        if (!LINKED_BARREL_MODE.equalsIgnoreCase(weaponFile.optString("barrelMode"))) {
            return 1f;
        }
        JSONArray turretOffsets = weaponFile.optJSONArray("turretOffsets");
        return turretOffsets == null ? 1f : Math.max(1f, turretOffsets.length() / 2f);
    }

    private static AIHints[] hints(String hintsText) {
        List<AIHints> hints = new ArrayList<>();
        for (String hintText : listEntries(hintsText)) {
            AIHints hint = EnumKeys.parse(AIHints.class, hintText);
            if (hint != null) {
                hints.add(hint);
            }
        }
        return hints.toArray(AIHints[]::new);
    }

    public static List<String> listEntries(String listText) {
        List<String> entries = new ArrayList<>();
        for (String entry : listText.split(",")) {
            if (!entry.isBlank()) {
                entries.add(entry.trim());
            }
        }
        return entries;
    }

    private static String text(Map<String, String> row, String column) {
        return row.getOrDefault(column, "").trim();
    }

    private static float number(Map<String, String> row, String column) {
        String numberText = text(row, column);
        if (numberText.isEmpty()) {
            return 0f;
        }
        try {
            return Float.parseFloat(numberText);
        } catch (NumberFormatException e) {
            return 0f;
        }
    }

    public static List<Map<String, String>> csvRows(Path csvFile) throws IOException {
        List<List<String>> records = csvRecords(Files.readString(csvFile, StandardCharsets.UTF_8));
        List<Map<String, String>> rows = new ArrayList<>();
        List<String> header = records.isEmpty() ? List.of() : records.get(0);
        for (List<String> fields : records.subList(Math.min(1, records.size()), records.size())) {
            Map<String, String> row = new HashMap<>();
            for (int column = 0; column < header.size() && column < fields.size(); column++) {
                row.put(header.get(column), fields.get(column));
            }
            rows.add(row);
        }
        return rows;
    }

    private static List<List<String>> csvRecords(String csv) {
        List<List<String>> records = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < csv.length(); index++) {
            char character = csv.charAt(index);
            if (quoted) {
                if (character == '"' && index + 1 < csv.length() && csv.charAt(index + 1) == '"') {
                    field.append(character);
                    index++;
                } else if (character == '"') {
                    quoted = false;
                } else {
                    field.append(character);
                }
            } else if (character == '"') {
                quoted = true;
            } else if (character == ',') {
                fields.add(field.toString());
                field.setLength(0);
            } else if (character == '\n') {
                fields.add(field.toString());
                field.setLength(0);
                records.add(fields);
                fields = new ArrayList<>();
            } else if (character != '\r') {
                field.append(character);
            }
        }
        if (field.length() > 0 || !fields.isEmpty()) {
            fields.add(field.toString());
            records.add(fields);
        }
        return records;
    }

    public static JSONObject readLenientJson(Path file) throws IOException, JSONException {
        StringBuilder withoutComments = new StringBuilder();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            withoutComments.append(withoutComment(line)).append('\n');
        }
        return new JSONObject(withoutComments.toString());
    }

    private static String withoutComment(String line) {
        boolean inString = false;
        for (int index = 0; index < line.length(); index++) {
            char character = line.charAt(index);
            if (character == '"') {
                inString = !inString;
            } else if (character == '#' && !inString) {
                return line.substring(0, index);
            }
        }
        return line;
    }
}
