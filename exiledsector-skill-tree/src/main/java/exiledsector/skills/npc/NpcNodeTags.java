package exiledsector.skills.npc;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.skills.SkillType;
import exiledsector.skills.tags.ShipProfile;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;

public final class NpcNodeTags {

    static final String DATA_PATH = "data/config/exiledSector/npc_node_tags.csv";
    public static final List<String> VOCABULARY = List.of(
            "close_range", "long_range", "burst", "sustained_fire", "flux_pressure", "anti_fighter", "tank");
    static final float MAX_WEIGHT = 1f;
    private static final String TYPE_COLUMN = "type";
    private static final String TAGS_COLUMN = "tags";
    private static final String NEVER_COLUMN = "never";
    private static final String FIRST_COLUMN = "first";
    private static final String ALWAYS_NEVER = "true";
    private static final String DEFAULT_WEIGHT = "1";
    private static final Logger LOG = Logger.getLogger(NpcNodeTags.class);
    private static final AtomicReference<Loaded> LOADED = new AtomicReference<>(Loaded.EMPTY);

    private record Loaded(Map<String, Map<String, Float>> tagsByType, Set<String> neverTakenTypeIds,
                          Map<String, Set<NpcRoleFact>> neverTakenFactsByType, Map<String, Set<NpcRoleFact>> firstFactsByType) {
        static final Loaded EMPTY = new Loaded(Map.of(), Set.of(), Map.of(), Map.of());
    }

    private NpcNodeTags() {
    }

    public static void load() {
        ModCsv.load(TYPE_COLUMN, DATA_PATH, LOG, NpcNodeTags::register);
    }

    public static void register(JSONArray rows) throws JSONException {
        Map<String, Map<String, Float>> tagsByType = new HashMap<>();
        Set<String> neverTakenTypeIds = new HashSet<>();
        Map<String, Set<NpcRoleFact>> neverTakenFactsByType = new HashMap<>();
        Map<String, Set<NpcRoleFact>> firstFactsByType = new HashMap<>();
        ModCsv.forEach(rows, (index, row) -> {
            String typeId = ModCsv.text(row, TYPE_COLUMN);
            if (typeId.isEmpty()) {
                return;
            }
            Map<String, Float> tags = parseTags(typeId, ModCsv.text(row, TAGS_COLUMN));
            if (!tags.isEmpty()) {
                tagsByType.put(typeId, Collections.unmodifiableMap(new TreeMap<>(tags)));
            }
            String neverText = ModCsv.text(row, NEVER_COLUMN);
            if (ALWAYS_NEVER.equalsIgnoreCase(neverText)) {
                neverTakenTypeIds.add(typeId);
            } else {
                Set<NpcRoleFact> facts = parseFacts(typeId, NEVER_COLUMN, neverText);
                if (!facts.isEmpty()) {
                    neverTakenFactsByType.put(typeId, Set.copyOf(facts));
                }
            }
            Set<NpcRoleFact> firstFacts = parseFacts(typeId, FIRST_COLUMN, ModCsv.text(row, FIRST_COLUMN));
            if (!firstFacts.isEmpty()) {
                firstFactsByType.put(typeId, Set.copyOf(firstFacts));
            }
        });
        LOADED.set(new Loaded(Map.copyOf(tagsByType), Set.copyOf(neverTakenTypeIds), Map.copyOf(neverTakenFactsByType),
                Map.copyOf(firstFactsByType)));
    }

    public static void clear() {
        LOADED.set(Loaded.EMPTY);
    }

    public static Map<String, Float> of(SkillType type) {
        return type == null ? Map.of() : LOADED.get().tagsByType().getOrDefault(type.getId(), Map.of());
    }

    public static boolean neverTaken(SkillType type) {
        return type != null && LOADED.get().neverTakenTypeIds().contains(type.getId());
    }

    static boolean neverTakenBy(SkillType type, ShipProfile profile, NpcWeaponShare weaponShare) {
        if (type == null) {
            return false;
        }
        if (neverTaken(type)) {
            return true;
        }
        return anyHolds(LOADED.get().neverTakenFactsByType().getOrDefault(type.getId(), Set.of()), profile, weaponShare);
    }

    static boolean takenFirstBy(SkillType type, ShipProfile profile, NpcWeaponShare weaponShare) {
        return type != null && anyHolds(LOADED.get().firstFactsByType().getOrDefault(type.getId(), Set.of()), profile, weaponShare);
    }

    private static boolean anyHolds(Set<NpcRoleFact> facts, ShipProfile profile, NpcWeaponShare weaponShare) {
        for (NpcRoleFact fact : facts) {
            if (fact.valueFor(profile, weaponShare) > 0f) {
                return true;
            }
        }
        return false;
    }

    static Set<String> typeIds() {
        Set<String> typeIds = new HashSet<>(LOADED.get().tagsByType().keySet());
        typeIds.addAll(LOADED.get().neverTakenTypeIds());
        typeIds.addAll(LOADED.get().neverTakenFactsByType().keySet());
        typeIds.addAll(LOADED.get().firstFactsByType().keySet());
        return typeIds;
    }

    static boolean isNpcTag(String tag) {
        return VOCABULARY.contains(tag);
    }

    static Map<String, Float> parseTags(String typeId, String tagsText) {
        Map<String, Float> weightByTag = new LinkedHashMap<>();
        for (String entry : CsvRows.entries(tagsText)) {
            String[] parts = entry.split(CsvRows.WEIGHT_SEPARATOR);
            String tag = parts[0].trim();
            float weight = parts.length == 2 ? CsvRows.numberOrNaN(parts[1].trim()) : CsvRows.numberOrNaN(DEFAULT_WEIGHT);
            if (!isNpcTag(tag) || parts.length > 2 || Float.isNaN(weight) || weight == 0f || Math.abs(weight) > MAX_WEIGHT) {
                LOG.warn("Ignoring NPC tag '" + entry.trim() + "' for " + typeId + " in " + DATA_PATH
                        + ": expected tag or tag:weight with a tag from " + VOCABULARY + " and a weight from -1 to 1 other than 0");
                continue;
            }
            weightByTag.put(tag, weight);
        }
        return weightByTag;
    }

    static Set<NpcRoleFact> parseFacts(String typeId, String column, String factsText) {
        Set<NpcRoleFact> facts = new HashSet<>();
        for (String entry : CsvRows.entries(factsText)) {
            NpcRoleFact fact = NpcRoleFact.byId(entry.trim());
            if (fact == null) {
                LOG.warn("Ignoring " + column + " '" + entry.trim() + "' for " + typeId + " in " + DATA_PATH
                        + ": expected ship facts from " + List.of(NpcRoleFact.values()).stream().map(NpcRoleFact::id).toList());
                continue;
            }
            facts.add(fact);
        }
        return facts;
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

    static boolean opposed(SkillType first, SkillType second) {
        return !Collections.disjoint(positiveTags(first), opposingTags(second)) || !Collections.disjoint(opposingTags(first), positiveTags(second));
    }
}
