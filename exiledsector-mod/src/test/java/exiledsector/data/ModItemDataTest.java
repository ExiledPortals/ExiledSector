package exiledsector.data;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.charts.effect.ChartEffects;
import exiledsector.charts.loot.BiomeModifiers;
import exiledsector.i18n.StyledText;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemDataIntegrity.Severity;
import exiledsector.items.ItemDataIntegrity.Violation;
import exiledsector.items.ItemDataIntegrity;
import exiledsector.items.ItemDataRules;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemEffects;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemUnlock;
import exiledsector.items.TestItemRows;
import exiledsector.items.TestItems;
import exiledsector.items.crafting.ItemCraftingCosts;
import exiledsector.items.crafting.material.StarChartCipher;
import exiledsector.items.hull.SectionItem;
import exiledsector.items.lpc.UnlockedLpcs;
import exiledsector.items.modifier.ItemImplicits;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierParts;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.ShippedModifierParts;
import exiledsector.items.modifier.TestImplicits;
import exiledsector.items.name.ItemNames;
import exiledsector.items.name.TestItemNames;
import exiledsector.items.starchart.StarChartDefinitions;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.items.starchart.StarChartItems;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.items.weapon.UnlockedWeapons;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.skilleffect.EffectAliases;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class ModItemDataTest {

    private static final List<String> MODIFIER_FILES = List.of(ItemModifiers.dataPath(), StarChartItems.MODIFIERS_PATH);
    private static final List<String> DEFINITION_FILES = List.of(SubroutineDefinitions.dataPath(), SectionItem.definitionsPath());
    private static final String MODIFIER_ID_ALIASES_PATH = ExiledSector.configPath("modifier_id_aliases.csv");
    private static final String ATLAS_REGIONS_PATH = ExiledSector.configPath("atlas_regions.csv");
    private static final Pattern ROLL_RANGE = Pattern.compile(" \\(([^()]+)-([^()]+)\\)");
    private static final long NAME_SEED = 1L;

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
    void everyModifierFileHasATagsColumn() throws Exception {
        List<String> violations = new ArrayList<>();
        for (String path : MODIFIER_FILES) {
            JSONArray rows = csvRows(path);
            for (int index = 0; index < rows.length(); index++) {
                if (!rows.getJSONObject(index).has(ItemModifiers.TAGS_COLUMN)) {
                    violations.add(path + " row " + (index + ItemDataIntegrity.FIRST_DATA_LINE));
                }
            }
        }

        assertEquals(List.of(), violations);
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
        for (ItemDefinition definition : ItemDefinitions.sectionItems()) {
            if (definition.pool().isEmpty()) {
                violations.add(definition.id() + " has no pool");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everySubroutineHasAKindAndOnlyUniqueSubroutinesListFixedLines() throws Exception {
        ItemFixtures.registerShippedItems();
        List<String> violations = new ArrayList<>();
        for (ItemDefinition definition : ItemDefinitions.ofHullItemType(HullItemType.SUBROUTINE)) {
            if (SubroutineKind.of(definition) == null) {
                violations.add(definition.id() + " has no subroutine kind");
            }
            if (!definition.prefixes().isEmpty() || !definition.suffixes().isEmpty()) {
                violations.add(definition.id() + " rolls prefixes or suffixes");
            }
            if (SubroutineKind.isUnique(definition) == definition.uniqueModifiers().isEmpty()) {
                violations.add(definition.id() + " lists fixed lines only if it is a unique subroutine");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyUnlockColumnNamesAKnownUnlock() throws Exception {
        List<String> violations = new ArrayList<>();
        for (String path : DEFINITION_FILES) {
            JSONArray rows = csvRows(path);
            for (int index = 0; rows != null && index < rows.length(); index++) {
                JSONObject row = rows.getJSONObject(index);
                String unlock = row.optString("unlock", "").trim();
                if (!unlock.isEmpty() && ItemUnlock.byId(unlock) == null) {
                    violations.add(row.getString("id") + " in " + path + " has the unknown unlock " + unlock);
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyFixedLineShowsARangeExactlyWhenItCanVaryAndNeverRepeatsOneNumber() throws Exception {
        ItemFixtures.registerShippedItems();
        List<String> violations = new ArrayList<>();
        for (ItemDefinition definition : ItemDefinitions.all()) {
            for (PoolEntry entry : definition.pool()) {
                for (ModifierLine line : entry.modifier().lines()) {
                    RolledLine rolled = new RolledLine(line.effectName(), line.boundFarthestFromZero());
                    if (line.isScaled() || rolled.effect(ItemEffects.SKILL_EFFECTS) == null) {
                        continue;
                    }
                    StyledText shown = rolled.description(ItemEffects.SKILL_EFFECTS, line);
                    Matcher range = ROLL_RANGE.matcher(shown.plain());
                    boolean hasRange = range.find();
                    if (hasRange && range.group(1).equals(range.group(2))) {
                        violations.add(definition.id() + " " + line.effectName() + ": " + shown.plain());
                    }
                    if (hasRange != line.canVary()) {
                        violations.add(definition.id() + " " + line.effectName() + " range shown " + hasRange + ": " + shown.plain());
                    }
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyHullItemModifierCanAppearOnAtLeastOnePart() throws Exception {
        ShippedModifierParts.load();
        List<String> violations = new ArrayList<>();
        JSONArray rows = csvRows(ItemModifiers.dataPath());
        for (int index = 0; index < rows.length(); index++) {
            String modifierId = rows.getJSONObject(index).getString("id");
            if (ItemModifiers.scopes(modifierId).contains(ModifierScope.SECTION_ITEM) && !ModifierParts.index().partsByModifier().containsKey(modifierId)) {
                violations.add(modifierId + " has no pool, unique, implicit, corruption pool or source giving it a part");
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

    @Test
    void everyBiomeModifierRowNamesAnAtlasRegionAndAHullItemPartOnce() throws Exception {
        Set<String> regionIds = columnOf(csvRows(ATLAS_REGIONS_PATH), "id");
        Set<String> seenRows = new HashSet<>();
        List<String> violations = new ArrayList<>();
        JSONArray rows = csvRows(BiomeModifiers.PATH);
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String biomeId = row.getString("biome");
            HullItemType kind = HullItemType.byIdOrNull(row.getString("item"));
            if (!regionIds.contains(biomeId)) {
                violations.add(row + " names no atlas region");
            }
            if (kind == null || !kind.isSection()) {
                violations.add(row + " names no hull item part");
            }
            if (!seenRows.add(row.getString(BiomeModifiers.ID_COLUMN) + "|" + biomeId + "|" + row.getString("item"))) {
                violations.add(row + " repeats an earlier row");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyHullSocketTypeHasImplicitsThatRollARangeAndSubroutinesHaveNone() throws Exception {
        TestCsv.load("alias", EffectAliases.dataPath(), csvRows(EffectAliases.dataPath()), EffectAliases::load);
        ItemModifiers.register(csvRows(ItemModifiers.dataPath()));
        TestItemRows.register(csvRows(SubroutineDefinitions.dataPath()), csvRows(SectionItem.definitionsPath()));
        TestImplicits.loadSections(csvRows(ItemImplicits.dataPath()));
        List<String> violations = new ArrayList<>();
        for (HullItemType kind : HullItemType.sections()) {
            List<Modifier> implicits = ItemImplicits.forType(kind);
            if (implicits.isEmpty()) {
                violations.add(kind.id() + " has no implicits");
            }
            for (Modifier implicit : implicits) {
                if (implicit.line().scalesWithHullSize() || !implicit.line().canVary()) {
                    violations.add(kind.id() + " implicit " + implicit.id() + " should roll a range that does not scale with hull size");
                }
            }
        }
        if (!ItemImplicits.forType(HullItemType.SUBROUTINE).isEmpty()) {
            violations.add("subroutines have implicits");
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyCommonHullItemHasRareNameWordsAndANameForEveryPoolModifier() throws Exception {
        ItemModifiers.register(csvRows(ItemModifiers.dataPath()));
        TestItemRows.register(csvRows(SubroutineDefinitions.dataPath()), csvRows(SectionItem.definitionsPath()));
        JSONObject words = ProjectFiles.readJson(ProjectFiles.gameFile(ItemNames.namesPath()));
        ItemNames.registerWords(words);
        List<String> violations = new ArrayList<>();
        for (ItemDefinition definition : ItemDefinitions.sectionItems()) {
            if (definition.unique()) {
                continue;
            }
            if (!words.has(definition.id())) {
                violations.add(definition.id() + " has no rare name words");
            }
            for (PoolEntry entry : definition.pool()) {
                if (!TestItemNames.hasName(definition, entry.modifier().id(), entry.slot())) {
                    violations.add(definition.id() + " " + entry.modifier().id() + " has no name");
                }
                List<RolledModifier> explicits = TestItems.explicits(definition, List.of(new RolledLine(entry.effectName(), 1f),
                        new RolledLine(entry.effectName(), 1f)));
                String title = ItemNames.render(definition, explicits, ItemNames.freeze(definition, NAME_SEED, explicits)).title();
                if (title.contains("  ")) {
                    violations.add(definition.id() + " " + entry.modifier().id() + " renders \"" + title + "\"");
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theCraftingCostTableKeepsTheStarChartCipherDefaults() throws Exception {
        List<Integer> defaultCosts = Arrays.stream(StarChartCipher.values()).map(StarChartCipher::feedstockCost).toList();

        TestCsv.load("item", ItemCraftingCosts.dataPath(), csvRows(ItemCraftingCosts.dataPath()), ItemCraftingCosts::load);

        assertEquals(defaultCosts, Arrays.stream(StarChartCipher.values()).map(StarChartCipher::feedstockCost).toList());
    }

    private static List<Violation> loadTimeViolations() throws Exception {
        RealSkillData.load();
        ChartEffects.register();
        UnlockedWeapons.EFFECTS.register();
        UnlockedLpcs.EFFECTS.register();
        try (TestGame game = TestGame.open()) {
            when(game.settings().getMergedSpreadsheetDataForMod(anyString(), anyString(), anyString()))
                    .thenAnswer(call -> csvRows(call.getArgument(1, String.class)));
            return loadTimeViolationsOfServedFiles();
        }
    }

    private static List<Violation> loadTimeViolationsOfServedFiles() throws Exception {
        List<ItemDataRules> rules = ExiledSector.domains().stream().flatMap(domain -> domain.itemDataRules().stream())
                .sorted(Comparator.comparing(ItemDataRules::scope)).toList();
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
        for (String path : List.of(SubroutineDefinitions.dataPath(), SectionItem.definitionsPath(), StarChartDefinitions.DATA_PATH)) {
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
