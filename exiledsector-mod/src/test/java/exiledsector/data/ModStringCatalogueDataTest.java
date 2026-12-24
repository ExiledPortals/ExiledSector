package exiledsector.data;

import exiledsector.ExiledSector;
import exiledsector.ExiledSectorModPlugin;
import exiledsector.ProjectFiles;
import exiledsector.i18n.CatalogueLint;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.RealCatalogue;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.npc.build.RealSkillData;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModStringCatalogueDataTest {

    private static final Path UNTRANSLATED_REPORT_DIRECTORY = Path.of("target/i18n");
    private static final Set<String> REPORTED_LOCALES = Set.of(LocaleChain.SIMPLIFIED_CHINESE);
    private static final String HULL_MODS_FILE = "data/hullmods/hull_mods.csv";
    private static final String ATLAS_TREE_TYPES_FILE = "data/skilltrees/atlas_tree_types.json";
    private static final List<String> ITEM_DEFINITION_FILES = List.of("data/config/exiledSector/subroutines.csv", "data/config/exiledSector/hull_items.csv",
            "data/config/exiledSector/star_charts.csv", "data/config/exiledSector/wormhole_anchors.csv", "data/config/exiledSector/unique_weapons.csv",
            "data/config/exiledSector/unique_lpcs.csv");
    private static final List<String> ITEM_MODIFIER_FILES = List.of("data/config/exiledSector/item_modifiers.csv",
            "data/config/exiledSector/star_chart_modifiers.csv");
    private static final String ITEM_NAMES_FILE = "data/config/exiledSector/item_names.json";
    private static final String STAR_CHART_NAMES_FILE = "data/config/exiledSector/star_chart_names.json";
    private static final List<String> NAME_WORD_LISTS = List.of("first", "second", "models");

    @Test
    void everyCatalogueFileIsStructurallySound() throws Exception {
        Map<String, String> english = RealCatalogue.entries(LocaleChain.ENGLISH);
        Map<String, String> dataSources = dataSources();
        List<String> violations = new ArrayList<>(CatalogueLint.englishProblems(english));
        for (String locale : localesOnDisk()) {
            for (Path file : RealCatalogue.files(locale)) {
                String content = Files.readString(file, StandardCharsets.UTF_8);
                violations.addAll(CatalogueLint.rawFileProblems(ProjectFiles.projectRoot().relativize(file).toString(), content));
            }
            if (!locale.equals(LocaleChain.ENGLISH)) {
                violations.addAll(CatalogueLint.translationProblems(locale, english, RealCatalogue.entries(locale), dataSources));
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void writesAReportOfUntranslatedStringsForEachLanguage() throws Exception {
        Map<String, String> english = RealCatalogue.entries(LocaleChain.ENGLISH);
        Map<String, String> dataSources = dataSources();
        Set<String> locales = new TreeSet<>(REPORTED_LOCALES);
        locales.addAll(localesOnDisk());
        locales.remove(LocaleChain.ENGLISH);
        Path reports = ProjectFiles.projectRoot().resolve(UNTRANSLATED_REPORT_DIRECTORY);
        Files.createDirectories(reports);
        List<String> unwritten = new ArrayList<>();
        for (String locale : locales) {
            Set<String> missing = CatalogueLint.missing(english, RealCatalogue.entries(locale), dataSources);
            Path report = reports.resolve("missing-" + locale + ".txt");
            Files.writeString(report, missing.isEmpty() ? "" : String.join("\n", missing) + "\n", StandardCharsets.UTF_8);
            if (!Files.isRegularFile(report)) {
                unwritten.add(report.toString());
            }
        }
        assertEquals(List.of(), unwritten);
    }

    private static Map<String, String> dataSources() throws IOException, JSONException {
        Path root = ProjectFiles.projectRoot();
        Map<String, String> sources = new LinkedHashMap<>();
        JSONArray types = ProjectFiles.readJson(root.resolve(RealSkillData.TYPES_FILE)).getJSONArray("skillTypes");
        for (int index = 0; index < types.length(); index++) {
            JSONObject type = types.getJSONObject(index);
            String keyPrefix = "skillType." + type.getString("id") + ".";
            sources.put(keyPrefix + "name", type.getString("name"));
            putIfPresent(sources, keyPrefix + "flavour", type.optString("flavour", ""));
            putIfPresent(sources, keyPrefix + "flavourAutomated", type.optString("flavourAutomated", ""));
            putEffectText(sources, keyPrefix + "effectText.", type.optJSONArray("effectText"));
            JSONObject integrated = type.optJSONObject("integrated");
            if (integrated != null) {
                putEffectText(sources, keyPrefix + "integrated.effectText.", integrated.optJSONArray("effectText"));
            }
        }
        JSONArray atlasTypes = ProjectFiles.readJson(root.resolve(ATLAS_TREE_TYPES_FILE)).getJSONArray("skillTypes");
        for (int index = 0; index < atlasTypes.length(); index++) {
            JSONObject type = atlasTypes.getJSONObject(index);
            String keyPrefix = "atlasTree.type." + type.getString("id") + ".";
            sources.put(keyPrefix + "name", type.getString("name"));
            putIfPresent(sources, keyPrefix + "flavour", type.optString("flavour", ""));
        }
        for (String definitionFile : ITEM_DEFINITION_FILES) {
            JSONArray items = ProjectFiles.csvRows(definitionFile);
            for (int index = 0; items != null && index < items.length(); index++) {
                JSONObject item = items.getJSONObject(index);
                sources.put("socketable." + item.getString("id") + ".name", item.getString("name"));
                putIfPresent(sources, "socketable." + item.getString("id") + ".description", item.optString("description", ""));
            }
        }
        for (String modifierFile : ITEM_MODIFIER_FILES) {
            JSONArray modifiers = ProjectFiles.csvRows(modifierFile);
            for (int index = 0; index < modifiers.length(); index++) {
                JSONObject modifier = modifiers.getJSONObject(index);
                putIfPresent(sources, "socketable.modifier." + modifier.getString("id"), modifier.optString("name", ""));
            }
        }
        JSONObject nameWords = ProjectFiles.readJson(root.resolve(ITEM_NAMES_FILE));
        for (Iterator<?> grades = nameWords.keys(); grades.hasNext(); ) {
            putNameWords(sources, nameWords.getJSONObject(String.valueOf(grades.next())));
        }
        putNameWords(sources, ProjectFiles.readJson(root.resolve(STAR_CHART_NAMES_FILE)));
        JSONArray hullMods = ProjectFiles.csvRows(HULL_MODS_FILE);
        for (int index = 0; index < hullMods.length(); index++) {
            JSONObject hullMod = hullMods.getJSONObject(index);
            String id = hullMod.optString("id");
            if (ExiledSectorModPlugin.LOCALISED_HULLMODS.contains(id) || SkillTreeDomain.LOCALISED_HULLMODS.contains(id)) {
                sources.put("hullmod." + id + ".name", hullMod.getString("name"));
                sources.put("hullmod." + id + ".description", hullMod.getString("desc"));
            }
        }
        return sources;
    }

    private static void putIfPresent(Map<String, String> sources, String key, String text) {
        if (!text.isEmpty()) {
            sources.put(key, text);
        }
    }

    private static void putEffectText(Map<String, String> sources, String keyPrefix, JSONArray effectText) throws JSONException {
        for (int line = 0; effectText != null && line < effectText.length(); line++) {
            sources.put(keyPrefix + line, effectText.getString(line));
        }
    }

    private static void putNameWords(Map<String, String> sources, JSONObject words) throws JSONException {
        for (String list : NAME_WORD_LISTS) {
            JSONArray entries = words.optJSONArray(list);
            for (int index = 0; entries != null && index < entries.length(); index++) {
                sources.put("socketable.nameWord." + entries.getString(index), entries.getString(index));
            }
        }
    }

    private static Set<String> localesOnDisk() throws IOException {
        Set<String> locales = new TreeSet<>();
        for (String directory : ExiledSector.stringsDirectories()) {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(ProjectFiles.gameFile(directory), "*.json")) {
                for (Path file : files) {
                    locales.add(file.getFileName().toString().replaceFirst("\\.json$", ""));
                }
            }
        }
        return locales;
    }
}
