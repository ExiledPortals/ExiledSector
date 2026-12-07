package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.hypershunt.CoronalHypershunt;
import exiledsector.charts.atlas.AtlasAnomalies;
import exiledsector.charts.content.ChartBossType;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.loot.BiomeModifiers;
import exiledsector.charts.officer.reward.RewardGroup;
import exiledsector.charts.run.ChartRunActions.OpenResult;
import exiledsector.charts.tree.AtlasTreeData;
import exiledsector.charts.tree.AtlasTreeType;
import exiledsector.charts.tree.ShippedAtlasTree;
import exiledsector.charts.wormhole.StarChartOpening;
import exiledsector.charts.wormhole.WormholeOpenCheck;
import exiledsector.i18n.RealCatalogue;
import exiledsector.i18n.StyledText;
import exiledsector.items.UseVerdict;
import exiledsector.items.crafting.StarChartCrafting;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.crafting.material.StarChartCipher;
import exiledsector.skills.SkillTier;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StarChartStringDataTest {

    private static final String TREE_LINE_PREFIX = "atlasTree.line.";
    private static final String TREE_TYPE_PREFIX = "atlasTree.type.";
    private static final String UI_PREFIX = "chart.ui.";
    private static final String STAR_CHARTS_CATALOGUE = "data/strings/exiledSector/starCharts/";
    private static final List<String> LANGUAGES = List.of("en", "zh_CN");
    private static final List<String> PLURAL_FORMS = List.of("", ".one", ".other");

    private static Collection<AtlasTreeType> shippedTypes() throws Exception {
        return AtlasTreeData.parseTypes(ShippedAtlasTree.typesJson()).values();
    }

    private static Set<ChartModifier> treeLines() throws Exception {
        Set<ChartModifier> lines = new TreeSet<>();
        for (AtlasTreeType type : shippedTypes()) {
            type.effects().stream().map(ChartGenContext.AppliedEffect::effect).forEach(lines::add);
        }
        return lines;
    }

    private static String textOf(Map<String, String> catalogue, String key) {
        return catalogue.getOrDefault(key, catalogue.get(key + ".other"));
    }

    private static void require(Map<String, String> catalogue, String key, List<String> missing) {
        if (!catalogue.containsKey(key) && !catalogue.containsKey(key + ".other")) {
            missing.add(key);
        }
    }

    @Test
    void everyChartModifierDescribesItselfInEnglishAndChinese() {
        Map<String, String> english = RealCatalogue.entries("en");
        Map<String, String> chinese = RealCatalogue.entries("zh_CN");
        List<String> violations = new ArrayList<>();
        for (ChartModifier effect : ChartModifier.values()) {
            String key = effect.key();
            if (!english.containsKey(key) && !(english.containsKey(key + ".other") && english.containsKey(key + ".one"))) {
                violations.add(key + " has no English text");
            }
            if (!chinese.containsKey(key) && !chinese.containsKey(key + ".other")) {
                violations.add(key + " has no Chinese text");
            }
            StyledText description = effect.description(3f);
            if (description.plain().contains("3") == effect.isFlag() || description.plain().contains(key) || description.spans().isEmpty()) {
                violations.add(key + " reads " + description.toMarkup());
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyAtlasTypeButTheRootHasAChineseName() throws Exception {
        Map<String, String> chinese = RealCatalogue.entries("zh_CN");
        List<String> violations = new ArrayList<>();
        for (AtlasTreeType type : shippedTypes()) {
            if (type.tier() != SkillTier.ROOT && !chinese.containsKey(TREE_TYPE_PREFIX + type.id() + ".name")) {
                violations.add(type.id());
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyAtlasTreeLineHasHighlightedTreeTextInEnglishAndChinese() throws Exception {
        Map<String, String> english = RealCatalogue.entries("en");
        Map<String, String> chinese = RealCatalogue.entries("zh_CN");
        List<String> violations = new ArrayList<>();
        for (ChartModifier effect : treeLines()) {
            String lineKey = TREE_LINE_PREFIX + effect.name();
            String text = textOf(english, lineKey);
            if (text == null || !english.containsKey(lineKey) && !english.containsKey(lineKey + ".one")) {
                violations.add(lineKey + " has no English text");
                continue;
            }
            if (textOf(chinese, lineKey) == null) {
                violations.add(lineKey + " has no Chinese text");
            }
            if (!text.contains("<good>") && !text.contains("<bad>") && !text.contains("<hl>")) {
                violations.add(lineKey + " highlights nothing");
            }
            if (text.contains("{value}") == effect.isFlag()) {
                violations.add(lineKey + (effect.isFlag() ? " shows a value for a flag" : " hides its value"));
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyAtlasTreeLineTuningAChartAnomalySaysItChangesYourStarCharts() throws Exception {
        Map<String, String> english = RealCatalogue.entries("en");
        List<String> violations = new ArrayList<>();
        for (ChartModifier effect : treeLines()) {
            String text = textOf(english, TREE_LINE_PREFIX + effect.name());
            if (tunesAChartAnomaly(effect) && text != null && !text.toLowerCase(Locale.ROOT).contains("your star charts")) {
                violations.add(effect.name());
            }
        }

        assertEquals(List.of(), violations);
    }

    private static boolean tunesAChartAnomaly(ChartModifier effect) {
        String tuningKey = effect.anomalyTuningKey();
        return tuningKey != null && ChartAnomalies.byId(tuningKey.substring(0, Math.max(0, tuningKey.indexOf('.')))) != null;
    }

    @Test
    void everyLuckyLineTakesTheSharedLuckyReminderInsteadOfItsOwn() throws Exception {
        Set<ChartModifier> treeLines = treeLines();
        List<String> violations = new ArrayList<>();
        for (String language : LANGUAGES) {
            Map<String, String> catalogue = RealCatalogue.entries(language);
            for (String reminderKey : List.of("chart.lucky.reminder", "chart.lucky.reminder.twice")) {
                if (!catalogue.containsKey(reminderKey)) {
                    violations.add(language + " " + reminderKey + " is missing");
                }
            }
            for (ChartModifier effect : ChartModifier.values()) {
                if (!effect.makesLucky()) {
                    continue;
                }
                List<String> baseKeys = treeLines.contains(effect) ? List.of(effect.key(), TREE_LINE_PREFIX + effect.name()) : List.of(effect.key());
                for (String baseKey : baseKeys) {
                    List<String> texts = PLURAL_FORMS.stream().map(form -> catalogue.get(baseKey + form)).filter(text -> text != null).toList();
                    if (texts.isEmpty()) {
                        violations.add(language + " " + baseKey + " is missing");
                    } else if (texts.stream().anyMatch(text -> text.contains("<muted>"))) {
                        violations.add(language + " " + baseKey + " carries its own reminder");
                    }
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyAtlasTreeEffectsPanelStringIsInEnglishAndChinese() {
        List<String> missing = new ArrayList<>();
        for (String language : LANGUAGES) {
            Map<String, String> catalogue = RealCatalogue.entries(language);
            for (String key : List.of("title", "show", "hide", "everyChart", "hybrid", "none")) {
                if (!catalogue.containsKey("atlasTree.effects." + key)) {
                    missing.add(language + " atlasTree.effects." + key);
                }
            }
        }

        assertEquals(List.of(), missing);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "zh_CN"})
    void everyKeyTheStarChartsTabBuildsExists(String language) {
        Map<String, String> catalogue = RealCatalogue.entries(language);
        List<String> missing = new ArrayList<>();
        for (WormholeOpenCheck.Blocker blocker : WormholeOpenCheck.Blocker.values()) {
            if (!blocker.allowsOpening()) {
                require(catalogue, blocker.reasonKey(), missing);
            }
        }
        for (UseVerdict refusal : List.of(StarChartCrafting.NO_CHART, StarChartCrafting.NONE_OWNED, StarChartCrafting.MIRRORED, StarChartCrafting.CORRUPTED,
                StarChartCrafting.MAX_TIER, StarChartCrafting.NO_MODIFIERS, StarChartCrafting.FULL, StarChartCrafting.INHIBITOR_BLOCKS, StarChartCrafting.CANNOT_USE)) {
            require(catalogue, refusal.refusalKey(), missing);
        }
        for (AtlasAnomalies.InsertCheck check : AtlasAnomalies.InsertCheck.values()) {
            if (!check.allows()) {
                require(catalogue, check.refusalKey(), missing);
            }
        }
        for (String key : List.of("chart.intel.officerAttacks", "chart.intel.officerDefends", "chart.atlas.node.skirmish", "chart.atlas.skirmish.final",
                CoronalHypershunt.TOO_CLOSE_KEY, "catalyst.cell.on", "chart.atlas.focus.catalysts", "chart.atlas.confirm.catalyst")) {
            require(catalogue, key, missing);
        }
        for (OpenResult result : OpenResult.values()) {
            require(catalogue, new StarChartOpening.Outcome(result, null).messageKey(), missing);
        }
        for (String key : List.of("chart.ui.craftingItem.alsoStarCharts", "ui.craftingBench.confirm.useTitle", "ui.craftingBench.confirm.growTitle", "ui.craftingBench.confirm.growBody",
                "ui.craftingBench.confirm.skipHint", "ui.craftingBench.confirm.use", "ui.craftingBench.confirm.grow", "ui.craftingBench.confirm.cancel")) {
            require(catalogue, key, missing);
        }

        assertEquals(List.of(), missing);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "zh_CN"})
    void everyChartCraftingItemHasItsNameAndDescription(String language) {
        Map<String, String> catalogue = RealCatalogue.entries(language);
        List<String> missing = new ArrayList<>();
        for (StarChartCipher craftingItem : StarChartCipher.values()) {
            require(catalogue, "material." + craftingItem.itemId() + ".name", missing);
            require(catalogue, "material." + craftingItem.itemId() + ".description", missing);
        }
        for (Nanoswarm kernel : StarChartCipher.KERNELS_ON_CHARTS) {
            require(catalogue, "material." + kernel.itemId() + ".description", missing);
        }

        assertEquals(List.of(), missing);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "zh_CN"})
    void noChartCraftingItemOrDropTextHasAPercentSign(String language) {
        List<String> violations = new ArrayList<>();
        RealCatalogue.entries(language).forEach((key, text) -> {
            if ((key.startsWith("chart.craftingItem.") || key.startsWith("chart.drop.")) && text.contains("%")) {
                violations.add(key);
            }
        });

        assertEquals(List.of(), violations);
    }

    @Test
    void everyStarChartsTabStringIsTranslated() {
        Map<String, String> english = RealCatalogue.entries("en");
        Map<String, String> chinese = RealCatalogue.entries("zh_CN");
        List<String> missing = new ArrayList<>();
        for (String key : english.keySet()) {
            String otherForm = key.toLowerCase(Locale.ROOT).endsWith(".one") ? key.substring(0, key.length() - ".one".length()) + ".other" : key;
            if (key.startsWith(UI_PREFIX) && !chinese.containsKey(key) && !chinese.containsKey(otherForm)) {
                missing.add(key);
            }
        }

        assertEquals(List.of(), missing);
    }

    @Test
    void everyBossTypeHasAnObjectiveDescriptionInEveryCatalogue() throws Exception {
        List<String> missing = new ArrayList<>();
        for (String language : LANGUAGES) {
            String catalogue = Files.readString(ProjectFiles.gameFile(STAR_CHARTS_CATALOGUE + language + ".json"));
            for (ChartBossType type : ChartBossType.values()) {
                if (!catalogue.contains("\"chart.objective.boss." + type.key() + ".description\"")) {
                    missing.add(type + " in " + language);
                }
            }
        }

        assertEquals(List.of(), missing);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "zh_CN"})
    void everyBiomeWithModifiersHasAOneWordHeader(String language) throws Exception {
        Map<String, String> catalogue = RealCatalogue.entries(language);
        JSONArray rows = ProjectFiles.csvRows(BiomeModifiers.PATH);
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < rows.length(); index++) {
            String headerKey = BiomeModifiers.headerKey(rows.getJSONObject(index).getString("biome"));
            String header = catalogue.get(headerKey);
            String plainHeader = header == null ? "" : header.replaceAll("<[^>]+>", "");
            if (plainHeader.isBlank() || plainHeader.contains(" ")) {
                violations.add(headerKey + " = " + header);
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyRewardGroupHasItsLabelsAndInTextNamesInEnglishAndChinese() {
        List<String> missing = new ArrayList<>();
        for (String language : LANGUAGES) {
            Map<String, String> catalogue = RealCatalogue.entries(language);
            for (RewardGroup group : RewardGroup.values()) {
                for (String key : List.of(group.labelKey(), group.inTextKey(), group.pluralLabelKey(), group.pluralInTextKey())) {
                    if (!catalogue.containsKey(key)) {
                        missing.add(language + " " + key);
                    }
                }
            }
            if (!catalogue.containsKey("chart.officer.reward.groupCount")) {
                missing.add(language + " chart.officer.reward.groupCount");
            }
        }

        assertEquals(List.of(), missing);
    }

    @Test
    void rewardGroupLabelsAreTitleCaseWhileInTextNamesKeepOnlyProperNamesCapitalised() {
        Map<String, String> english = RealCatalogue.entries("en");
        List<String> violations = new ArrayList<>();
        for (RewardGroup group : RewardGroup.values()) {
            checkInTextMatchesLabel(group, english.get(group.labelKey()), english.get(group.inTextKey()), violations);
            checkInTextMatchesLabel(group, english.get(group.pluralLabelKey()), english.get(group.pluralInTextKey()), violations);
        }

        assertEquals(List.of(), violations);
    }

    private static void checkInTextMatchesLabel(RewardGroup group, String label, String inText, List<String> violations) {
        if (label == null || inText == null) {
            violations.add(group + " is missing a label or in-text name");
            return;
        }
        for (String word : label.split(" ")) {
            if (!Character.isUpperCase(word.charAt(0))) {
                violations.add(group + " label '" + label + "' is not title case");
            }
        }
        String expectedInText = group == RewardGroup.STAR_CHART ? label : label.toLowerCase(Locale.ROOT);
        if (!expectedInText.equals(inText)) {
            violations.add(group + " in-text name '" + inText + "' should be '" + expectedInText + "'");
        }
    }
}
