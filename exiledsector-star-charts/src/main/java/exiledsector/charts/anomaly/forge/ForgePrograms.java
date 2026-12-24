package exiledsector.charts.anomaly.forge;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.charts.table.BuiltInTable;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.items.Item;
import exiledsector.items.crafting.ForgeOperation;
import exiledsector.items.modifier.ModifierScope;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ForgePrograms {

    public static final String PATH = ExiledSector.configPath("chart_forge_programs.csv");
    static final String ID_COLUMN = "id";
    private static final Logger LOG = Logger.getLogger(ForgePrograms.class);
    private static final CsvTable<Map<String, Program>> PROGRAMS = new CsvTable<>(PATH, ID_COLUMN, LOG, Map.of(), ForgePrograms::parseTable);

    private static final Set<ModifierScope> FORGEABLE_SCOPES = Set.of(ModifierScope.SECTION_ITEM, ModifierScope.SUBROUTINE, ModifierScope.STAR_CHART,
            ModifierScope.WEAPON, ModifierScope.LPC);

    public record Program(String id, ForgeOperation operation, Set<ModifierScope> itemScopes, int feedstock, int infusedFeedstockEach) {

        public Program {
            itemScopes = itemScopes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(itemScopes));
        }

        public boolean takes(ModifierScope scope) {
            return itemScopes.contains(scope);
        }

        public boolean takes(Item item) {
            return itemScopes.stream().anyMatch(scope -> scope.covers(item.definition()));
        }
    }

    private ForgePrograms() {
    }

    public static void load() {
        ModCsv.load(ID_COLUMN, PATH, LOG, ForgePrograms::register);
    }

    public static List<String> register(JSONArray rows) throws JSONException {
        List<String> problems = PROGRAMS.register(rows);
        LOG.info(ExiledSector.LOG_PREFIX + "The Derelict Forge knows " + PROGRAMS.get().size() + " program(s)");
        return problems;
    }

    private static Map<String, Program> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        return Collections.unmodifiableMap(BuiltInTable.rows(rows, csv, "forge program", id -> ForgeOperation.byIdOrNull(id) != null, ForgePrograms::parse));
    }

    private static Program parse(CsvRows csv, JSONObject row, String id) {
        Set<ModifierScope> itemScopes = EnumSet.noneOf(ModifierScope.class);
        for (String typeId : CsvRows.entries(ModCsv.text(row, "item_types"))) {
            ModifierScope scope = ModifierScope.byIdOrNull(typeId);
            if (!FORGEABLE_SCOPES.contains(scope)) {
                csv.problem(id, "item_types", typeId);
            } else {
                itemScopes.add(scope);
            }
        }
        if (itemScopes.isEmpty()) {
            csv.skipRow(id, "no item type it can forge");
            return null;
        }
        return new Program(id, ForgeOperation.byIdOrNull(id), itemScopes, Math.max(0, csv.integer(row, "feedstock", 0, id)),
                Math.max(0, csv.integer(row, "infused_feedstock_each", 0, id)));
    }

    public static Program byId(String id) {
        return id == null ? null : PROGRAMS.get().get(id);
    }

    public static Program of(ForgeOperation operation) {
        return operation == null ? null : byId(operation.id());
    }
}
