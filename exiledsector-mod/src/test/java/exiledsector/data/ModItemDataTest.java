package exiledsector.data;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.charts.effect.ChartEffects;
import exiledsector.items.ItemDataIntegrity;
import exiledsector.items.ItemDataIntegrity.Severity;
import exiledsector.items.ItemDataIntegrity.Violation;
import exiledsector.items.ItemDataRules;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemType;
import exiledsector.items.hull.HullItem;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.starchart.StarChartDefinitions;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class ModItemDataTest {
    private static final List<String> DEFINITION_FILES = List.of(SubroutineDefinitions.dataPath(), HullItem.definitionsPath());
    private static final String MODIFIER_ID_ALIASES_PATH = ExiledSector.configPath("modifier_id_aliases.csv");

    @Test
    void theShippedItemDataPassesTheLoadTimeIntegrityCheckWithoutErrors() throws Exception {
        List<Violation> errors = loadTimeViolations().stream().filter(violation -> violation.severity() == Severity.ERROR).toList();

        assertEquals(List.of(), errors);
    }

    @Test
    void theShippedItemDataPassesTheLoadTimeIntegrityCheckWithoutWarnings() throws Exception {
        List<Violation> warnings = loadTimeViolations().stream().filter(violation -> violation.severity() == Severity.WARNING).toList();

        assertEquals(List.of(), warnings);
    }

    @Test
    void everyShippedDefinitionRowLoadsAndEveryHullItemHasAPool() throws Exception {
        ItemFixtures.registerShippedItems();
        List<String> violations = new ArrayList<>();
        for (String path : DEFINITION_FILES) {
            JSONArray rows = csvRows(path);
            for (int index = 0; index < rows.length(); index++) {
                String definitionId = rows.getJSONObject(index).getString("id");
                if (ItemDefinitions.get(definitionId) == null) {
                    violations.add(definitionId + " in " + path + " does not load");
                }
            }
        }
        for (ItemDefinition definition : ItemDefinitions.ofType(ItemType.HULL_ITEM)) {
            if (definition.pool().isEmpty()) {
                violations.add(definition.id() + " has no pool");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyModifierIdAliasRenamesAGoneIdToACurrentOne() throws Exception {
        Set<String> modifierIds = columnOf(csvRows(ItemModifiers.dataPath()), "id");
        List<String> violations = new ArrayList<>();
        JSONArray aliases = csvRows(MODIFIER_ID_ALIASES_PATH);
        for (int index = 0; index < aliases.length(); index++) {
            JSONObject alias = aliases.getJSONObject(index);
            if (modifierIds.contains(alias.getString("alias").trim())) {
                violations.add(alias.getString("alias") + " is still a current modifier id");
            }
            if (!modifierIds.contains(alias.getString("id").trim())) {
                violations.add(alias.getString("id") + " is not a modifier id");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyItemIdAliasPointsAtALoadedDefinitionAndNoAliasIsStillADefinition() throws Exception {
        ItemFixtures.loadShippedItemIdAliases();
        ItemFixtures.registerShippedItems();
        StarChartFixtures.registerShipped();
        Set<String> definitionIds = new HashSet<>();
        ItemDefinitions.all().forEach(definition -> definitionIds.add(definition.id()));
        List<String> violations = new ArrayList<>();
        JSONArray aliases = csvRows(ItemFixtures.ITEM_ID_ALIASES_PATH);
        for (int index = 0; index < aliases.length(); index++) {
            String alias = aliases.getJSONObject(index).getString("alias");
            String currentId = aliases.getJSONObject(index).getString("id");
            ItemDefinition resolved = ItemDefinitions.get(alias);
            if (!definitionIds.contains(currentId) || resolved == null || !currentId.equals(resolved.id())) {
                violations.add(alias + " should resolve to the definition " + currentId);
            }
            if (definitionIds.contains(alias)) {
                violations.add(alias + " is still a definition id");
            }
        }

        assertEquals(List.of(), violations);
    }

    private static List<Violation> loadTimeViolations() throws Exception {
        RealSkillData.load();
        ChartEffects.register();
        try (TestGame game = TestGame.open()) {
            when(game.settings().getMergedSpreadsheetDataForMod(anyString(), anyString(), anyString()))
                    .thenAnswer(call -> csvRows(call.getArgument(1, String.class)));
            return loadTimeViolationsOfServedFiles();
        }
    }

    private static List<Violation> loadTimeViolationsOfServedFiles() throws Exception {
        List<ItemDataRules> rules = ExiledSector.domains().stream().flatMap(domain -> domain.itemDataRules().stream())
                .sorted(Comparator.comparing(ItemDataRules::type)).toList();
        ItemDataIntegrity integrity = new ItemDataIntegrity();
        integrity.checkModifiers(ModCsv.rows("id", ItemModifiers.dataPath()), ItemModifiers.dataPath());
        for (ItemDataRules rule : rules) {
            rule.checkModifierFiles(integrity);
        }
        for (ItemDataRules rule : rules) {
            rule.checkItemFiles(integrity);
        }
        List<Violation> violations = new ArrayList<>(integrity.finish());
        Set<String> definitionIds = new TreeSet<>();
        for (String path : List.of(SubroutineDefinitions.dataPath(), HullItem.definitionsPath(), StarChartDefinitions.DATA_PATH)) {
            definitionIds.addAll(columnOf(csvRows(path), "id"));
        }
        for (ItemDataRules rule : rules) {
            violations.addAll(rule.checkSeparately(definitionIds));
        }
        return violations;
    }

    private static Set<String> columnOf(JSONArray rows, String column) throws JSONException {
        Set<String> values = new HashSet<>();
        for (int index = 0; rows != null && index < rows.length(); index++) {
            values.add(rows.getJSONObject(index).optString(column).trim());
        }
        return values;
    }
}
