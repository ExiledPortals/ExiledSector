package exiledsector.skills.npc.scoring;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvRows.WeightedEntry;
import exiledsector.data.CsvTable;
import exiledsector.data.EnumKeys;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class NpcNodeTags {

    public static final String DATA_PATH = ExiledSector.configPath("npc_node_tags.csv");
    public static final List<String> VOCABULARY = List.of(
            "close_range", "long_range", "burst", "sustained_fire", "flux_pressure", "anti_fighter", "tank");
    public static final List<Float> POWER_SCALE = List.of(0.6f, 1f, 1.6f);
    public static final List<String> LAYER_VOCABULARY = List.of("shield", "armour", "phase");
    public static final float NORMAL_POWER = 1f;
    static final float MAX_WEIGHT = 1f;
    private static final String TYPE_COLUMN = "type";
    private static final String TAGS_COLUMN = "tags";
    private static final String NEVER_COLUMN = "never";
    private static final String FIRST_COLUMN = "first";
    private static final String REQUIRES_COLUMN = "requires";
    private static final String POWER_COLUMN = "power";
    private static final String LAYERS_COLUMN = "layers";
    private static final String ALWAYS_NEVER = "true";
    private static final String ALL_OF_SEPARATOR = "\\+";
    private static final float DEFAULT_WEIGHT = 1f;
    private static final Logger LOG = Logger.getLogger(NpcNodeTags.class);
    private static final CsvTable<Loaded> LOADED = new CsvTable<>(DATA_PATH, TYPE_COLUMN, LOG, Loaded.EMPTY, (csv, rows) -> parseTable(rows));

    private record Loaded(Map<String, Map<String, Float>> tagsByType, Set<String> neverTakenTypeIds,
                          Map<String, List<Set<NpcRoleFact>>> neverTakenFactsByType, Map<String, List<Set<NpcRoleFact>>> firstFactsByType,
                          Map<String, Set<String>> requiredAxisIdsByType, Map<String, Float> powerByType, Map<String, Set<String>> layersByType) {
        static final Loaded EMPTY = new Loaded(Map.of(), Set.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
    }

    private NpcNodeTags() {
    }

    public static void load() {
        LOADED.load();
    }

    private static Loaded parseTable(JSONArray rows) throws JSONException {
        Map<String, Map<String, Float>> tagsByType = new HashMap<>();
        Set<String> neverTakenTypeIds = new HashSet<>();
        Map<String, List<Set<NpcRoleFact>>> neverTakenFactsByType = new HashMap<>();
        Map<String, List<Set<NpcRoleFact>>> firstFactsByType = new HashMap<>();
        Map<String, Set<String>> requiredAxisIdsByType = new HashMap<>();
        Map<String, Float> powerByType = new HashMap<>();
        Map<String, Set<String>> layersByType = new HashMap<>();
        CsvRows.forEachIdRow(rows, TYPE_COLUMN, (typeId, row) -> {
            Map<String, Float> tags = parseTags(typeId, ModCsv.text(row, TAGS_COLUMN));
            if (!tags.isEmpty()) {
                tagsByType.put(typeId, Collections.unmodifiableMap(new TreeMap<>(tags)));
            }
            String neverText = ModCsv.text(row, NEVER_COLUMN);
            if (ALWAYS_NEVER.equalsIgnoreCase(neverText)) {
                neverTakenTypeIds.add(typeId);
            } else {
                List<Set<NpcRoleFact>> factAlternatives = parseFacts(typeId, NEVER_COLUMN, neverText);
                if (!factAlternatives.isEmpty()) {
                    neverTakenFactsByType.put(typeId, factAlternatives);
                }
            }
            List<Set<NpcRoleFact>> firstFactAlternatives = parseFacts(typeId, FIRST_COLUMN, ModCsv.text(row, FIRST_COLUMN));
            if (!firstFactAlternatives.isEmpty()) {
                firstFactsByType.put(typeId, firstFactAlternatives);
            }
            Set<String> requiredAxisIds = new TreeSet<>();
            CsvRows.entries(ModCsv.text(row, REQUIRES_COLUMN)).forEach(entry -> requiredAxisIds.add(entry.trim()));
            if (!requiredAxisIds.isEmpty()) {
                requiredAxisIdsByType.put(typeId, Collections.unmodifiableSet(requiredAxisIds));
            }
            Float power = parsePower(typeId, ModCsv.text(row, POWER_COLUMN));
            if (power != null) {
                powerByType.put(typeId, power);
            }
            Set<String> layers = parseLayers(typeId, ModCsv.text(row, LAYERS_COLUMN));
            if (!layers.isEmpty()) {
                layersByType.put(typeId, layers);
            }
        });
        return new Loaded(Map.copyOf(tagsByType), Set.copyOf(neverTakenTypeIds), Map.copyOf(neverTakenFactsByType),
                Map.copyOf(firstFactsByType), Map.copyOf(requiredAxisIdsByType), Map.copyOf(powerByType), Map.copyOf(layersByType));
    }

    static Set<String> parseLayers(String typeId, String layersText) {
        Set<String> layers = new TreeSet<>();
        for (String layer : layersText.isEmpty() ? new String[0] : layersText.split(ALL_OF_SEPARATOR)) {
            String trimmed = layer.trim();
            if (LAYER_VOCABULARY.contains(trimmed)) {
                layers.add(trimmed);
            } else {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring layer '" + trimmed + "' for " + typeId + " in " + DATA_PATH + ": expected layers from " + LAYER_VOCABULARY
                        + " joined by +");
            }
        }
        return Collections.unmodifiableSet(layers);
    }

    public static Float parsePower(String typeId, String powerText) {
        if (powerText.isEmpty()) {
            return null;
        }
        try {
            float power = Float.parseFloat(powerText);
            if (onPowerScale(power)) {
                return power;
            }
        } catch (NumberFormatException e) {
            LOG.debug(ExiledSector.LOG_PREFIX + "Unreadable power '" + powerText + "' for " + typeId, e);
        }
        LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring power '" + powerText + "' for " + typeId + " in " + DATA_PATH + ": expected one of " + POWER_SCALE);
        return null;
    }

    public static boolean onPowerScale(float power) {
        return POWER_SCALE.contains(power);
    }

    public static float powerOf(SkillType type) {
        return type == null ? NORMAL_POWER : LOADED.get().powerByType().getOrDefault(type.getId(), NORMAL_POWER);
    }

    public static Map<String, Float> of(SkillType type) {
        return type == null ? Map.of() : LOADED.get().tagsByType().getOrDefault(type.getId(), Map.of());
    }

    public static boolean neverTaken(SkillType type) {
        return type != null && LOADED.get().neverTakenTypeIds().contains(type.getId());
    }

    public static boolean neverTakenBy(SkillType type, ShipProfile profile, NpcWeaponShare weaponShare) {
        if (type == null) {
            return false;
        }
        if (neverTaken(type)) {
            return true;
        }
        return anyHolds(LOADED.get().neverTakenFactsByType().getOrDefault(type.getId(), List.of()), profile, weaponShare);
    }

    public static boolean takenFirstBy(SkillType type, ShipProfile profile, NpcWeaponShare weaponShare) {
        return type != null && anyHolds(LOADED.get().firstFactsByType().getOrDefault(type.getId(), List.of()), profile, weaponShare);
    }

    public static Set<String> layersOf(SkillType type) {
        return type == null ? Set.of() : LOADED.get().layersByType().getOrDefault(type.getId(), Set.of());
    }

    public static Set<String> requiredAxisIds(SkillType type) {
        return type == null ? Set.of() : LOADED.get().requiredAxisIdsByType().getOrDefault(type.getId(), Set.of());
    }

    private static boolean anyHolds(List<Set<NpcRoleFact>> factAlternatives, ShipProfile profile, NpcWeaponShare weaponShare) {
        for (Set<NpcRoleFact> allOfFacts : factAlternatives) {
            if (allHold(allOfFacts, profile, weaponShare)) {
                return true;
            }
        }
        return false;
    }

    private static boolean allHold(Set<NpcRoleFact> facts, ShipProfile profile, NpcWeaponShare weaponShare) {
        for (NpcRoleFact fact : facts) {
            if (fact.valueFor(profile, weaponShare) <= 0f) {
                return false;
            }
        }
        return true;
    }

    static boolean isNpcTag(String tag) {
        return VOCABULARY.contains(tag);
    }

    public static Map<String, Float> parseTags(String typeId, String tagsText) {
        Map<String, Float> weightByTag = new LinkedHashMap<>();
        for (WeightedEntry entry : CsvRows.weightedEntries(tagsText, DEFAULT_WEIGHT)) {
            float weight = entry.weight();
            if (!isNpcTag(entry.key()) || Float.isNaN(weight) || weight == 0f || Math.abs(weight) > MAX_WEIGHT) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring NPC tag '" + entry.text() + "' for " + typeId + " in " + DATA_PATH
                        + ": expected tag or tag:weight with a tag from " + VOCABULARY + " and a weight from -1 to 1 other than 0");
                continue;
            }
            weightByTag.put(entry.key(), weight);
        }
        return weightByTag;
    }

    public static List<Set<NpcRoleFact>> parseFacts(String typeId, String column, String factsText) {
        List<Set<NpcRoleFact>> factAlternatives = new ArrayList<>();
        for (String entry : CsvRows.entries(factsText)) {
            Set<NpcRoleFact> allOfFacts = parseAllOf(entry);
            if (allOfFacts.isEmpty()) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring " + column + " '" + entry + "' for " + typeId + " in " + DATA_PATH
                        + ": expected ship facts joined by + from " + EnumKeys.keys(NpcRoleFact.class));
                continue;
            }
            factAlternatives.add(allOfFacts);
        }
        return List.copyOf(factAlternatives);
    }

    private static Set<NpcRoleFact> parseAllOf(String entry) {
        Set<NpcRoleFact> facts = EnumSet.noneOf(NpcRoleFact.class);
        for (String factId : entry.split(ALL_OF_SEPARATOR)) {
            NpcRoleFact fact = NpcRoleFact.byId(factId.trim());
            if (fact == null) {
                return Set.of();
            }
            facts.add(fact);
        }
        return Collections.unmodifiableSet(facts);
    }

    static Set<String> positiveTags(SkillType type) {
        Set<String> tags = new TreeSet<>();
        of(type).forEach((tag, weight) -> {
            if (weight > 0f) {
                tags.add(tag);
            }
        });
        return tags;
    }

    static Set<String> opposingTags(SkillType type) {
        Set<String> tags = new TreeSet<>();
        of(type).forEach((tag, weight) -> {
            if (weight <= -MAX_WEIGHT) {
                tags.add(tag);
            }
        });
        return tags;
    }

    public static boolean opposed(SkillType first, SkillType second) {
        return !Collections.disjoint(positiveTags(first), opposingTags(second)) || !Collections.disjoint(opposingTags(first), positiveTags(second));
    }
}
