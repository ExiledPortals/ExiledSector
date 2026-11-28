package exiledsector.items.crafting.material;

import com.fs.starfarer.api.campaign.SpecialItemSpecAPI;
import exiledsector.ModCsv;
import exiledsector.data.WeightedPick;
import exiledsector.i18n.Translation;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.items.ItemDataIntegrity;
import exiledsector.items.ItemKind;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.ModifierSources;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.i18n.StyledText;
import exiledsector.ui.inspect.CodexModifierTable;
import exiledsector.ui.util.ColorUtil;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;

public final class Engrams {

    public static final String PATH = "data/config/exiledSector/engrams.csv";
    static final String ID_COLUMN = "id";
    static final Set<ModifierScope> TAKEN_SCOPES = Set.of(ModifierScope.HULL_ITEM);
    private static final Logger LOG = Logger.getLogger(Engrams.class);
    public static final CodexModifierTable CODEX_TABLE = new CodexModifierTable("chart.codex.engramModifiers", Engrams::codexRows);
    private static final CsvTable<List<Engram>> ENGRAMS = new CsvTable<>(PATH, ID_COLUMN, LOG, List.of(), Engrams::parseTable);

    private Engrams() {
    }

    public static void load() {
        ModCsv.load(ID_COLUMN, PATH, LOG, Engrams::register);
    }

    public static List<String> register(JSONArray rows) throws JSONException {
        unregisterAll();
        List<String> problems = ENGRAMS.register(rows);
        LOG.info("[ExiledSector] Corrupted dormant fleets can drop " + ENGRAMS.get().size() + " crafting item(s)");
        return problems;
    }

    private static List<Engram> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        List<Engram> registered = new ArrayList<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (id, row) -> {
            Engram craftingItem = parse(csv, row, id);
            if (craftingItem == null) {
                return;
            }
            try {
                CraftingMaterialFamilies.register(craftingItem);
                ModifierSources.reserve(craftingItem.modifierId(), craftingItem.itemId(), parts(craftingItem));
                registered.add(craftingItem);
            } catch (IllegalArgumentException e) {
                CraftingMaterialFamilies.unregister(craftingItem);
                csv.skipRow(id, e.getMessage());
            }
        });
        return List.copyOf(registered);
    }

    static Engram parse(CsvRows csv, JSONObject row, String id) {
        String modifierId = ModCsv.text(row, "modifier");
        Modifier modifier = ItemModifiers.get(modifierId);
        if (modifier == null || modifier.slot() == ModifierSlot.IMPLICIT) {
            csv.skipRow(id, "modifier " + modifierId + " is not a prefix or suffix in " + ItemModifiers.dataPath());
            return null;
        }
        Set<ItemType> itemTypes = EnumSet.noneOf(ItemType.class);
        for (ModifierScope scope : takenScopes(row, entry -> csv.problem(id, "item_types", entry))) {
            if (ItemModifiers.scopes(modifierId).contains(scope)) {
                itemTypes.add(scope.itemType());
            } else {
                csv.problem(id, "item_types", scope.id());
            }
        }
        if (itemTypes.isEmpty()) {
            csv.skipRow(id, "no item type takes " + modifierId);
            return null;
        }
        int minTier = ChartTiers.clamp(csv.integer(row, "min_tier", ChartTiers.LOWEST_TIER, id));
        Color color = ColorUtil.parseHexColor(ModCsv.text(row, "color"), Engram.DEFAULT_COLOR, LOG, id + " color in " + PATH);
        return new Engram(id, ModCsv.text(row, "name"), modifierId, itemTypes, minTier, csv.number(row, "weight", 1f, id), color);
    }

    private static List<ItemKind> parts(Engram craftingItem) {
        return Arrays.stream(ItemKind.values()).filter(kind -> craftingItem.appliesTo(kind.type())).toList();
    }

    public static void unregisterAll() {
        for (Engram craftingItem : ENGRAMS.get()) {
            CraftingMaterialFamilies.unregister(craftingItem);
            ModifierSources.release(craftingItem.itemId());
        }
        ENGRAMS.clear();
    }

    public static List<Engram> all() {
        return ENGRAMS.get();
    }

    static List<CodexModifierTable.Row> codexRows(ItemKind kind) {
        return ENGRAMS.get().stream().filter(craftingItem -> craftingItem.appliesTo(kind.type()))
                .map(craftingItem -> new CodexModifierTable.Row(craftingItem.modifierId(), StyledText.of(MaterialItems.displayName(craftingItem.itemId()))))
                .toList();
    }

    public static Engram pick(int tier, Random random) {
        List<Engram> dropping = ENGRAMS.get().stream().filter(craftingItem -> craftingItem.dropsAt(tier)).toList();
        return dropping.isEmpty() ? null : WeightedPick.pick(dropping, Engram::weight, random);
    }

    public static void localise() {
        for (Engram craftingItem : ENGRAMS.get()) {
            SpecialItemSpecAPI spec = MaterialItems.spec(craftingItem.itemId());
            if (spec != null) {
                String englishName = craftingItem.englishName().isEmpty() ? spec.getName() : craftingItem.englishName();
                spec.setName(Translation.data("material." + craftingItem.itemId() + ".name", englishName));
                spec.setDesc(craftingItem.description().plain());
            }
        }
    }

    public static void checkData(ItemDataIntegrity integrity) throws IOException, JSONException {
        checkRows(integrity, ModCsv.rows(ID_COLUMN, PATH), PATH);
    }

    static void checkRows(ItemDataIntegrity integrity, JSONArray rows, String file) throws JSONException {
        ModCsv.forEach(rows, (index, row) -> {
            int line = index + ItemDataIntegrity.FIRST_DATA_LINE;
            String craftingItemId = ModCsv.text(row, ID_COLUMN);
            if (craftingItemId.isEmpty()) {
                integrity.error(file, line, "the row has no id");
                return;
            }
            Set<ModifierScope> scopes = takenScopes(row,
                    entry -> integrity.error(file, line, craftingItemId + " lists item type \"" + entry + "\"; expected hull_item"));
            if (scopes.isEmpty()) {
                integrity.error(file, line, craftingItemId + " needs at least one item type in item_types");
            }
            integrity.checkReservedModifier(file, line, craftingItemId, ModCsv.text(row, "modifier"), scopes);
        });
    }

    private static Set<ModifierScope> takenScopes(JSONObject row, Consumer<String> unexpectedEntry) {
        Set<ModifierScope> scopes = EnumSet.noneOf(ModifierScope.class);
        for (String entry : CsvRows.entries(ModCsv.text(row, "item_types"))) {
            ModifierScope scope = ModifierScope.byIdOrNull(entry.trim());
            if (scope == null || !TAKEN_SCOPES.contains(scope)) {
                unexpectedEntry.accept(entry.trim());
            } else {
                scopes.add(scope);
            }
        }
        return scopes;
    }

    public static void resetForTests() {
        unregisterAll();
    }
}
