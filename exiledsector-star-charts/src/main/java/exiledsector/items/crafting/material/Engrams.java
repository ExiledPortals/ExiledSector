package exiledsector.items.crafting.material;

import com.fs.starfarer.api.campaign.SpecialItemSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.WeightedPick;
import exiledsector.i18n.Translation;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.items.ItemDataIntegrity;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.ModifierSources;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.i18n.StyledText;
import exiledsector.ui.inspect.CodexModifierTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class Engrams {

    public static final String PATH = ExiledSector.configPath("engrams.csv");
    static final String ID_COLUMN = "id";
    static final List<ModifierScope> TAKEN_SCOPES = List.of(ModifierScope.SECTION_ITEM, ModifierScope.WEAPON, ModifierScope.LPC);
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
        LOG.info(ExiledSector.LOG_PREFIX + "Corrupted dormant fleets can drop " + ENGRAMS.get().size() + " crafting item(s)");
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
                craftingItem.modifierIds().forEach((type, modifierId) -> ModifierSources.reserve(modifierId, craftingItem.itemId(),
                        type == ItemType.HULL_ITEM ? parts(craftingItem) : List.of()));
                registered.add(craftingItem);
            } catch (IllegalArgumentException e) {
                CraftingMaterialFamilies.unregister(craftingItem);
                csv.skipRow(id, e.getMessage());
            }
        });
        return List.copyOf(registered);
    }

    static Engram parse(CsvRows csv, JSONObject row, String id) {
        String hullModifierId = ModCsv.text(row, ModifierScope.SECTION_ITEM.id());
        if (!hullModifierId.isEmpty()) {
            Modifier hullModifier = ItemModifiers.get(hullModifierId);
            if (hullModifier == null || !hullModifier.slot().isAffix() || !ItemModifiers.scopes(hullModifierId).contains(ModifierScope.SECTION_ITEM)) {
                csv.skipRow(id, ModifierScope.SECTION_ITEM.id() + " modifier " + hullModifierId + " is not a hull item prefix or suffix in "
                        + ItemModifiers.dataPath());
                return null;
            }
        }
        Map<ItemType, String> modifierIds = modifierIds(row);
        if (modifierIds.isEmpty()) {
            csv.skipRow(id, "it grants no modifier to any item type");
            return null;
        }
        int minTier = ChartTiers.clamp(csv.integer(row, "min_tier", ChartTiers.LOWEST_TIER, id));
        Color color = csv.colour(row, "color", Engram.DEFAULT_COLOR, id);
        return new Engram(id, ModCsv.text(row, "name"), modifierIds, minTier, csv.number(row, "weight", 1f, id), color);
    }

    private static Map<ItemType, String> modifierIds(JSONObject row) {
        Map<ItemType, String> modifierIds = new EnumMap<>(ItemType.class);
        for (ModifierScope scope : TAKEN_SCOPES) {
            String modifierId = ModCsv.text(row, scope.id());
            if (!modifierId.isEmpty()) {
                modifierIds.put(scope.itemType(), modifierId);
            }
        }
        return modifierIds;
    }

    private static List<HullItemType> parts(Engram craftingItem) {
        return HullItemType.sections().stream().filter(craftingItem::appliesToSection).toList();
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

    static List<CodexModifierTable.Row> codexRows(HullItemType kind) {
        return ENGRAMS.get().stream().filter(craftingItem -> craftingItem.appliesToSection(kind))
                .map(craftingItem -> new CodexModifierTable.Row(craftingItem.modifierId(ItemType.HULL_ITEM),
                        StyledText.of(MaterialItems.displayName(craftingItem.itemId()))))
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
        integrity.forEachIdRow(rows, file, ID_COLUMN, (line, craftingItemId, row, firstUse) -> {
            Set<ModifierSlot> slots = EnumSet.noneOf(ModifierSlot.class);
            for (ModifierScope scope : TAKEN_SCOPES) {
                String modifierId = ModCsv.text(row, scope.id());
                if (!modifierId.isEmpty() && isChecked(scope)) {
                    ItemDataIntegrity.ModifierRow modifier = integrity.checkReservedModifier(file, line, craftingItemId, modifierId, Set.of(scope));
                    if (modifier != null && modifier.slot() != null) {
                        slots.add(modifier.slot());
                    }
                }
            }
            if (TAKEN_SCOPES.stream().allMatch(scope -> ModCsv.text(row, scope.id()).isEmpty())) {
                integrity.error(file, line, craftingItemId + " needs a modifier in at least one of "
                        + TAKEN_SCOPES.stream().map(ModifierScope::id).toList());
            }
            if (slots.size() > 1) {
                integrity.error(file, line, craftingItemId + " mixes prefixes and suffixes; every item type must get the same slot");
            }
        });
    }

    private static boolean isChecked(ModifierScope scope) {
        return scope == ModifierScope.SECTION_ITEM || ItemDataIntegrity.checksScope(scope);
    }
}
