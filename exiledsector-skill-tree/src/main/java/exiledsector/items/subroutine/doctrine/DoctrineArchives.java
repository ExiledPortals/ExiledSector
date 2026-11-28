package exiledsector.items.subroutine.doctrine;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemIdAliases;
import exiledsector.items.drop.FactionFleetDrops;
import exiledsector.items.drop.ItemQuantity;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.NpcFactionVolumes;
import exiledsector.skills.radius.RadiusSize;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class DoctrineArchives {

    public static final String DATA_PATH = "data/config/exiledSector/doctrine_archives.csv";
    public static final String ID_COLUMN = "id";
    public static final String BEHAVIOUR_COLUMN = "behaviour";
    static final String RADIUS_COLUMN = "radius";
    static final String FACTION_COLUMN = "faction";
    public static final String NOTABLES_COLUMN = "notables";
    public static final String KEYSTONES_COLUMN = "keystones";
    public static final String SMALL_NODES_COLUMN = "small_nodes";
    public static final String MODIFIERS_COLUMN = "modifiers";
    static final String MIN_LINES_COLUMN = "min_lines";
    static final String MAX_LINES_COLUMN = "max_lines";
    public static final String INFESTATION_COLUMN = "infestation";
    public static final String DROP_FACTIONS_COLUMN = "drop_factions";
    public static final String DROP_CHANCE_COLUMN = "drop_chance";
    public static final String GUARANTEED_DROP_COLUMN = "guaranteed_drop";
    static final String DROP_SOURCE_GROUP = "doctrine_archive";
    static final int DEFAULT_LINES = 1;
    private static final float[] BOSS_CHANCE_BY_TIER = {
            0.010f, 0.013f, 0.017f, 0.020f, 0.023f, 0.027f, 0.030f, 0.033f, 0.037f, 0.040f, 0.045f, 0.050f, 0.060f, 0.070f, 0.070f, 0.080f};
    private static final String ENTRY_SEPARATOR = ";";
    private static final Pattern WHOLE_NUMBER = Pattern.compile("\\d{1,4}");
    private static final Logger LOG = Logger.getLogger(DoctrineArchives.class);
    private static final CsvTable<Map<String, DoctrineArchive>> BY_ID = new CsvTable<>(DATA_PATH, ID_COLUMN, LOG, Map.of(),
            (csv, rows) -> parseTable(rows));
    private static final AtomicInteger GENERATION = new AtomicInteger();

    private DoctrineArchives() {
    }

    public static void load() {
        ModCsv.load(ID_COLUMN, DATA_PATH, LOG, DoctrineArchives::register);
    }

    public static void register(JSONArray rows) throws JSONException {
        BY_ID.register(rows);
        FactionFleetDrops.register(DROP_SOURCE_GROUP, fleetDrops(BY_ID.get().values()));
        GENERATION.incrementAndGet();
    }

    private static Map<String, DoctrineArchive> parseTable(JSONArray rows) throws JSONException {
        Map<String, DoctrineArchive> loaded = new LinkedHashMap<>();
        CsvRows.forEachRow(rows, DATA_PATH, LOG, (index, row) -> {
            DoctrineArchive archive = parse(row);
            if (loaded.putIfAbsent(archive.definitionId(), archive) != null) {
                throw new IllegalArgumentException(archive.definitionId() + " is listed more than once");
            }
        });
        for (ItemDefinition definition : SubroutineKind.DOCTRINE.definitions()) {
            if (!loaded.containsKey(definition.id())) {
                LOG.error(definition.id() + " is a " + SubroutineKind.DOCTRINE.id() + " subroutine with no row in " + DATA_PATH
                        + ", so it rewrites nothing");
            }
        }
        return Collections.unmodifiableMap(loaded);
    }

    private static Map<String, FactionFleetDrops.Source> fleetDrops(Collection<DoctrineArchive> archives) {
        Map<String, FactionFleetDrops.Source> fleetDrops = new LinkedHashMap<>();
        for (DoctrineArchive archive : archives) {
            if (archive.fleetDrop() != null) {
                fleetDrops.put(archive.definitionId(), archive.fleetDrop());
            }
        }
        return fleetDrops;
    }

    static DoctrineArchive parse(JSONObject row) {
        String definitionId = ModCsv.text(row, ID_COLUMN);
        if (definitionId.isEmpty()) {
            throw new IllegalArgumentException("a row has no id");
        }
        ItemDefinition definition = ItemDefinitions.get(definitionId);
        if (definition == null || SubroutineKind.of(definition) != SubroutineKind.DOCTRINE) {
            throw new IllegalArgumentException(definitionId + " is not a " + SubroutineKind.DOCTRINE.id() + " subroutine in "
                    + SubroutineDefinitions.dataPath());
        }
        List<String> problems = problems(definitionId, row);
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException(problems.get(0));
        }
        DoctrineBehaviour behaviour = DoctrineBehaviour.byIdOrNull(ModCsv.text(row, BEHAVIOUR_COLUMN));
        RadiusSize radiusSize = RadiusSize.byDataKeyOrNull(ModCsv.text(row, RADIUS_COLUMN));
        String factionText = ModCsv.text(row, FACTION_COLUMN);
        String factionId = factionText.isEmpty() ? null : factionText;
        String modifiersText = ModCsv.text(row, MODIFIERS_COLUMN);
        int minLines = lineCount(ModCsv.text(row, MIN_LINES_COLUMN));
        int maxLines = lineCount(ModCsv.text(row, MAX_LINES_COLUMN));
        DoctrineInfestation infestation = DoctrineInfestation.byDataKeyOrNull(ModCsv.text(row, INFESTATION_COLUMN));
        FactionFleetDrops.Source fleetDrop = fleetDrop(row);
        if (behaviour == DoctrineBehaviour.REWRITE) {
            return new DoctrineArchive(definitionId, behaviour, radiusSize, typeIds(ModCsv.text(row, NOTABLES_COLUMN)),
                    typeIds(ModCsv.text(row, KEYSTONES_COLUMN)), typeIds(ModCsv.text(row, SMALL_NODES_COLUMN)), List.of(), minLines, maxLines,
                    factionId, infestation, fleetDrop);
        }
        List<PoolEntry> modifierPool = modifierPool(definitionId, modifiersText);
        if (modifierPool.isEmpty()) {
            throw new IllegalArgumentException(definitionId + " augments nodes but lists no modifiers");
        }
        return new DoctrineArchive(definitionId, behaviour, radiusSize, List.of(), List.of(), List.of(), modifierPool, minLines, maxLines,
                factionId, infestation, fleetDrop);
    }

    private static FactionFleetDrops.Source fleetDrop(JSONObject row) {
        Set<String> dropFactionIds = new LinkedHashSet<>(CsvRows.entries(ModCsv.text(row, DROP_FACTIONS_COLUMN)));
        if (dropFactionIds.isEmpty()) {
            return null;
        }
        float chance = CsvRows.numberOrNaN(ModCsv.text(row, DROP_CHANCE_COLUMN));
        return FactionFleetDrops.Source.forVolume(null, dropFactionIds, Float.isNaN(chance) ? 0f : chance,
                Boolean.parseBoolean(ModCsv.text(row, GUARANTEED_DROP_COLUMN)));
    }

    public static List<String> problems(String definitionId, JSONObject row) {
        List<String> problems = new ArrayList<>();
        String behaviourText = ModCsv.text(row, BEHAVIOUR_COLUMN);
        DoctrineBehaviour behaviour = DoctrineBehaviour.byIdOrNull(behaviourText);
        if (behaviour == null) {
            problems.add(definitionId + " has behaviour \"" + behaviourText + "\"; expected one of " + DoctrineBehaviour.ids());
        }
        String radiusText = ModCsv.text(row, RADIUS_COLUMN);
        if (RadiusSize.byDataKeyOrNull(radiusText) == null) {
            problems.add(definitionId + " has radius \"" + radiusText + "\"; expected one of " + RadiusSize.dataKeys());
        }
        Integer minLines = lineCount(ModCsv.text(row, MIN_LINES_COLUMN));
        Integer maxLines = lineCount(ModCsv.text(row, MAX_LINES_COLUMN));
        if (minLines == null || maxLines == null || minLines < 1 || maxLines < minLines) {
            problems.add(definitionId + " needs min_lines of 1 or more and max_lines of at least min_lines");
        }
        String infestationText = ModCsv.text(row, INFESTATION_COLUMN);
        if (!infestationText.isEmpty() && DoctrineInfestation.byDataKeyOrNull(infestationText) == null) {
            problems.add(definitionId + " has infestation \"" + infestationText + "\"; expected blank or one of " + DoctrineInfestation.dataKeys());
        }
        problems.addAll(dropProblems(definitionId, row));
        boolean listsTypes = !typeIds(ModCsv.text(row, NOTABLES_COLUMN)).isEmpty() || !typeIds(ModCsv.text(row, KEYSTONES_COLUMN)).isEmpty()
                || !typeIds(ModCsv.text(row, SMALL_NODES_COLUMN)).isEmpty();
        if (behaviour == DoctrineBehaviour.REWRITE) {
            if (!listsTypes) {
                problems.add(definitionId + " rewrites nodes but lists no replacement notables, keystones or small nodes");
            }
            if (!ModCsv.text(row, MODIFIERS_COLUMN).isEmpty()) {
                problems.add(definitionId + " rewrites nodes, so it lists no modifiers");
            }
        } else if (behaviour == DoctrineBehaviour.AUGMENT && listsTypes) {
            problems.add(definitionId + " augments nodes, so it lists no replacement nodes");
        }
        return problems;
    }

    private static List<String> dropProblems(String definitionId, JSONObject row) {
        List<String> problems = new ArrayList<>();
        boolean dropsFromFleets = !CsvRows.entries(ModCsv.text(row, DROP_FACTIONS_COLUMN)).isEmpty();
        String chanceText = ModCsv.text(row, DROP_CHANCE_COLUMN);
        String guaranteedText = ModCsv.text(row, GUARANTEED_DROP_COLUMN);
        if (!CsvRows.isValidChance(chanceText)) {
            problems.add(definitionId + " has the drop chance \"" + chanceText + "\"; expected a number of 0 or more");
        }
        if (!guaranteedText.isEmpty() && !"true".equalsIgnoreCase(guaranteedText) && !"false".equalsIgnoreCase(guaranteedText)) {
            problems.add(definitionId + " has the guaranteed drop \"" + guaranteedText + "\"; expected true, false or blank");
        }
        if (!dropsFromFleets && (!chanceText.isEmpty() || "true".equalsIgnoreCase(guaranteedText))) {
            problems.add(definitionId + " sets a fleet drop but lists no drop factions");
        }
        return problems;
    }

    public static List<String> typeIds(String poolText) {
        List<String> typeIds = new ArrayList<>();
        for (String entryText : poolText.split(ENTRY_SEPARATOR)) {
            String trimmed = entryText.trim();
            if (!trimmed.isEmpty() && !typeIds.contains(trimmed)) {
                typeIds.add(trimmed);
            }
        }
        return typeIds;
    }

    static Integer lineCount(String lineCountText) {
        if (lineCountText.isEmpty()) {
            return DEFAULT_LINES;
        }
        return WHOLE_NUMBER.matcher(lineCountText).matches() ? Integer.valueOf(lineCountText) : null;
    }

    private static List<PoolEntry> modifierPool(String definitionId, String modifiersText) {
        List<PoolEntry> pool = new ArrayList<>();
        for (String entryText : modifiersText.split(ENTRY_SEPARATOR)) {
            String trimmed = entryText.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (!ItemModifiers.isReference(trimmed)) {
                throw new IllegalArgumentException(definitionId + " lists \"" + trimmed + "\" inline; reference a modifier as @ID or @ID:weight");
            }
            try {
                pool.add(PoolEntry.parse(trimmed, ModifierSlot.PREFIX, ModifierScope.DOCTRINE));
            } catch (IllegalArgumentException e) {
                LOG.error("Skipping modifier " + trimmed + " of " + definitionId + " in " + DATA_PATH + ": " + e.getMessage());
            }
        }
        return pool;
    }

    public static DoctrineArchive get(String definitionId) {
        return definitionId == null ? null : BY_ID.get().get(ItemIdAliases.currentId(definitionId));
    }

    public static Collection<DoctrineArchive> all() {
        return BY_ID.get().values();
    }

    public static boolean rewritesIntoIntegrable(SkillTier tier) {
        for (DoctrineArchive archive : all()) {
            if (!archive.rewritesNodes()) {
                continue;
            }
            for (String typeId : archive.replacementPool(tier)) {
                SkillType replacement = SkillTree.getType(typeId);
                if (replacement != null && replacement.isIntegrable()) {
                    return true;
                }
            }
        }
        return false;
    }

    public static ItemData rollForBoss(int chartTier, String bossFactionId, ItemQuantity quantity, Random random,
                                         Predicate<ItemDefinition> allowed) {
        float chance = Math.min(1f, bossChance(chartTier) * quantity.mult());
        if (!(random.nextFloat() < chance)) {
            return null;
        }
        ItemDefinition definition = pickFor(bossFactionId, random, allowed);
        return definition == null ? null : ItemData.rolled(definition, random.nextLong());
    }

    static float bossChance(int chartTier) {
        int index = Math.max(0, Math.min(BOSS_CHANCE_BY_TIER.length, chartTier) - 1);
        return BOSS_CHANCE_BY_TIER[index];
    }

    static ItemDefinition pickFor(String factionId, Random random, Predicate<ItemDefinition> allowed) {
        List<ItemDefinition> candidates = new ArrayList<>();
        List<ItemDefinition> factionMatches = new ArrayList<>();
        for (DoctrineArchive archive : all()) {
            ItemDefinition definition = ItemDefinitions.get(archive.definitionId());
            if (definition == null || !allowed.test(definition)) {
                continue;
            }
            if (sameFaction(archive.factionId(), factionId)) {
                factionMatches.add(definition);
            }
            if (!archive.infested()) {
                candidates.add(definition);
            }
        }
        List<ItemDefinition> pool = factionMatches.isEmpty() ? candidates : factionMatches;
        return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
    }

    private static boolean sameFaction(String archiveFactionId, String factionId) {
        if (archiveFactionId == null || factionId == null) {
            return false;
        }
        String volume = NpcFactionVolumes.volumeFor(factionId);
        return archiveFactionId.equals(factionId) || (volume != null && volume.equals(NpcFactionVolumes.volumeFor(archiveFactionId)));
    }

    public static int generation() {
        return GENERATION.get();
    }

    public static boolean infested(String definitionId) {
        DoctrineArchive archive = get(definitionId);
        return archive != null && archive.infested();
    }

    public static void clear() {
        FactionFleetDrops.clear(DROP_SOURCE_GROUP);
        BY_ID.clear();
        GENERATION.incrementAndGet();
    }
}
