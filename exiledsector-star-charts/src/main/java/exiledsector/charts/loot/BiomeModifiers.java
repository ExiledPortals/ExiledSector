package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.ModCsv;
import exiledsector.Seeds;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.data.WeightedPick;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemKind;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.GrantedModifiers;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.ModifierSources;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.ui.inspect.CodexModifierTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class BiomeModifiers {

    public static final String PATH = "data/config/exiledSector/biome_modifiers.csv";
    public static final String ID_COLUMN = "modifier";
    public static final String OWNER_PREFIX = "biome:";
    public static final String HEADER_KEY_PREFIX = "chart.biomeModifier.header.";
    static final float DROP_CHANCE = 0.3f;
    public static final float DEFAULT_WEIGHT = 1000f;
    public static final int MAX_PER_ITEM = 2;
    private static final long GRANT_SEED_SALT = 0x62696F6D65L;
    private static final Logger LOG = Logger.getLogger(BiomeModifiers.class);
    public static final CodexModifierTable CODEX_TABLE = new CodexModifierTable("chart.codex.biomeModifiers", BiomeModifiers::codexRows);

    private static final CsvTable<Biomes> BIOMES = new CsvTable<>(PATH, ID_COLUMN, LOG, Biomes.EMPTY, BiomeModifiers::parseTable);

    private record Key(String biomeId, ItemKind kind) {
    }

    private record Biomes(Map<Key, List<String>> modifiersByKey, Map<String, Float> weightsByModifier, Set<String> biomeIds) {
        static final Biomes EMPTY = new Biomes(Map.of(), Map.of(), Set.of());
    }

    private BiomeModifiers() {
    }

    public static void load() {
        ModCsv.load(ID_COLUMN, PATH, LOG, BiomeModifiers::register);
    }

    public static void register(JSONArray rows) throws JSONException {
        unregisterAll();
        BIOMES.register(rows);
        LOG.info("[ExiledSector] " + BIOMES.get().weightsByModifier().size() + " biome modifier(s) loaded for " + BIOMES.get().biomeIds().size() + " biome(s)");
    }

    private static Biomes parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<Key, List<String>> registered = new LinkedHashMap<>();
        Map<String, Float> weights = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (modifierId, row) -> {
            Key key = parse(csv, row, modifierId);
            if (key == null) {
                return;
            }
            float weight = csv.number(row, "weight", DEFAULT_WEIGHT, modifierId);
            if (!(weight > 0f)) {
                csv.skipRow(modifierId, "its weight is not above 0");
                return;
            }
            try {
                ModifierSources.reserve(modifierId, OWNER_PREFIX + key.biomeId(), Set.of(key.kind()), headerKey(key.biomeId()));
                registered.computeIfAbsent(key, unused -> new ArrayList<>()).add(modifierId);
                weights.put(modifierId, weight);
            } catch (IllegalArgumentException e) {
                csv.skipRow(modifierId, e.getMessage());
            }
        });
        Map<Key, List<String>> frozen = new LinkedHashMap<>();
        registered.forEach((key, modifierIds) -> frozen.put(key, List.copyOf(modifierIds)));
        Set<String> registeredBiomes = new LinkedHashSet<>();
        registered.keySet().forEach(key -> registeredBiomes.add(key.biomeId()));
        return new Biomes(Map.copyOf(frozen), Map.copyOf(weights), Set.copyOf(registeredBiomes));
    }

    private static Key parse(CsvRows csv, JSONObject row, String modifierId) {
        Modifier modifier = ItemModifiers.get(modifierId);
        if (modifier == null || modifier.slot() == ModifierSlot.IMPLICIT || !ItemModifiers.scopes(modifierId).contains(ModifierScope.HULL_ITEM)) {
            csv.skipRow(modifierId, "it is not a hull item prefix or suffix in " + ItemModifiers.dataPath());
            return null;
        }
        String biomeId = ModCsv.text(row, "biome");
        if (biomeId.isEmpty()) {
            csv.skipRow(modifierId, "it names no biome");
            return null;
        }
        ItemKind kind = ItemKind.byIdOrNull(ModCsv.text(row, "item"));
        if (kind == null || kind.type() != ItemType.HULL_ITEM) {
            csv.skipRow(modifierId, "\"" + ModCsv.text(row, "item") + "\" is not a hull item part");
            return null;
        }
        return new Key(biomeId, kind);
    }

    public static String headerKey(String biomeId) {
        return HEADER_KEY_PREFIX + biomeId;
    }

    public static void unregisterAll() {
        BIOMES.get().biomeIds().forEach(biomeId -> ModifierSources.release(OWNER_PREFIX + biomeId));
        BIOMES.clear();
    }

    public static List<String> modifiersFor(String biomeId, ItemKind kind) {
        return biomeId == null || kind == null ? List.of() : BIOMES.get().modifiersByKey().getOrDefault(new Key(biomeId, kind), List.of());
    }

    public static float weightOf(String modifierId) {
        return BIOMES.get().weightsByModifier().getOrDefault(modifierId, 0f);
    }

    public static String pick(List<String> modifierIds, Random random) {
        return WeightedPick.pick(modifierIds, BiomeModifiers::weightOf, random);
    }

    public static List<String> grantableFor(ItemDefinition definition, String biomeId) {
        return definition == null ? List.of() : modifiersFor(biomeId, definition.kind()).stream()
                .filter(modifierId -> GrantedModifiers.canGrant(definition, modifierId))
                .toList();
    }

    public static boolean hasModifiers(String biomeId) {
        return biomeId != null && BIOMES.get().biomeIds().contains(biomeId);
    }

    public static List<String> modifiersFor(ItemKind kind) {
        List<String> modifiers = new ArrayList<>();
        BIOMES.get().modifiersByKey().forEach((key, modifierIds) -> {
            if (key.kind() == kind) {
                modifiers.addAll(modifierIds);
            }
        });
        modifiers.sort(null);
        return modifiers;
    }

    static List<CodexModifierTable.Row> codexRows(ItemKind kind) {
        return BIOMES.get().modifiersByKey().entrySet().stream().filter(entry -> entry.getKey().kind() == kind)
                .sorted(Map.Entry.comparingByKey((left, right) -> left.biomeId().compareTo(right.biomeId())))
                .flatMap(entry -> entry.getValue().stream()
                        .map(modifierId -> new CodexModifierTable.Row(modifierId, Translation.styled(headerKey(entry.getKey().biomeId())))))
                .toList();
    }

    public static boolean isBiomeModifier(String modifierId) {
        return biomeOfModifier(modifierId) != null;
    }

    public static boolean hasRoomFor(List<RolledModifier> modifiers, String modifierId) {
        if (!isBiomeModifier(modifierId) || modifiers.stream().anyMatch(rolled -> rolled.modifierId().equals(modifierId))) {
            return true;
        }
        return modifiers.stream().filter(rolled -> isBiomeModifier(rolled.modifierId())).count() < MAX_PER_ITEM;
    }

    public static String biomeOf(Item item) {
        for (RolledModifier rolledModifier : item.explicits()) {
            String biomeId = biomeOfModifier(rolledModifier.modifierId());
            if (biomeId != null) {
                return biomeId;
            }
        }
        return null;
    }

    public static String biomeOfModifier(String modifierId) {
        String owner = ModifierSources.owner(modifierId);
        return owner != null && owner.startsWith(OWNER_PREFIX) ? owner.substring(OWNER_PREFIX.length()) : null;
    }

    public static ItemData onDrop(ItemData item, String biomeId) {
        if (modifiersOn(item, biomeId).isEmpty()) {
            return item;
        }
        Random random = Seeds.derived(item.seed(), GRANT_SEED_SALT);
        return random.nextFloat() < DROP_CHANCE ? grant(item, biomeId, random) : item;
    }

    public static ItemData grant(ItemData item, String biomeId, Random random) {
        String modifierId = pick(modifiersOn(item, biomeId), random);
        return modifierId == null ? item : GrantedModifiers.add(item, modifierId, AffixLayout.dropLimits(item.definition().type()), random);
    }

    private static List<String> modifiersOn(ItemData item, String biomeId) {
        return item == null ? List.of() : grantableFor(item.definition(), biomeId);
    }

    public static ItemData onDrop(SectorAPI sector, ItemData item, LocationAPI location) {
        if (BIOMES.get().weightsByModifier().isEmpty()) {
            return item;
        }
        ChartRun run = ChartRuns.liveIn(location);
        return run == null ? item : onDrop(item, AtlasRuntime.regionOf(sector, run.atlasNode()));
    }
}
