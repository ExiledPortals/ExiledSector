package exiledsector.data;

import com.fs.starfarer.api.impl.campaign.ids.Tags;
import exiledsector.ProjectFiles;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.items.ItemData;
import exiledsector.items.RetiredItems;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModFilesDataTest {

    private static final String VERSION_FILE = "ExiledSector.version";
    private static final String SPEC_ID_BASELINE = "exiledsector-core/src/test/resources/shipped_spec_ids.csv";
    private static final String SPECIAL_ITEMS = "data/campaign/special_items.csv";
    private static final String COMMODITIES = "data/campaign/commodities.csv";
    private static final String WEAPONS = "data/weapons/weapon_data.csv";
    private static final String HULL_MODS = "data/hullmods/hull_mods.csv";
    private static final List<String> SPEC_FILES = List.of(SPECIAL_ITEMS, COMMODITIES, "data/campaign/abilities.csv",
            "data/campaign/industries.csv", "data/campaign/market_conditions.csv", HULL_MODS, "data/hulls/ship_data.csv", WEAPONS);
    private static final Set<String> SWEPT_FILES = Set.of(SPECIAL_ITEMS, COMMODITIES, WEAPONS);
    private static final String NODE_BLUEPRINT_LISTING_ID = "exiledSector_node_blueprint_listing";

    @Test
    void theVersionFileMatchesModInfo() throws Exception {
        JSONObject modInfo = ProjectFiles.readJson(ProjectFiles.gameFile("mod_info.json"));
        JSONObject versionFile = ProjectFiles.readJson(ProjectFiles.gameFile(VERSION_FILE));
        List<String> violations = new ArrayList<>();
        if (!versionString(modInfo.getJSONObject("version")).equals(versionString(versionFile.getJSONObject("modVersion")))) {
            violations.add("version " + versionString(versionFile.getJSONObject("modVersion")) + " is not mod_info's "
                    + versionString(modInfo.getJSONObject("version")));
        }
        if (!modInfo.getString("name").equals(versionFile.getString("modName"))) {
            violations.add("modName " + versionFile.getString("modName") + " is not mod_info's " + modInfo.getString("name"));
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theVersionFileAndDownloadPointAtThisRepositorysReleases() throws Exception {
        JSONObject versionFile = ProjectFiles.readJson(ProjectFiles.gameFile(VERSION_FILE));
        List<String> violations = new ArrayList<>();
        if (!versionFile.getString("masterVersionFile").endsWith("/main/" + VERSION_FILE)) {
            violations.add("masterVersionFile " + versionFile.getString("masterVersionFile"));
        }
        if (!versionFile.getString("directDownloadURL").endsWith("/releases/latest/download/ExiledSector.zip")) {
            violations.add("directDownloadURL " + versionFile.getString("directDownloadURL"));
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void versionCheckerIsPointedAtTheVersionFile() throws IOException {
        List<String> lines = Files.readAllLines(ProjectFiles.gameFile("data/config/version/version_files.csv"), StandardCharsets.UTF_8);
        List<String> violations = new ArrayList<>();
        if (!lines.equals(List.of("version file", VERSION_FILE))) {
            violations.add("version_files.csv lists " + lines);
        }
        if (!Files.exists(ProjectFiles.gameFile(VERSION_FILE))) {
            violations.add("no " + VERSION_FILE);
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyShippedIdKeepsARowSoOldSavesLoad() throws Exception {
        List<String> missing = new ArrayList<>(baselineLines());
        missing.removeAll(currentLines());

        assertEquals(List.of(), missing, "Saves may still hold these ids, so removing their rows stops those saves loading. "
                + "Restore each row and tag it " + RetiredItems.RETIRED_ID_TAG + " (and hide_in_codex) instead");
    }

    @Test
    void everyCurrentIdIsInTheShippedIdBaseline() throws Exception {
        List<String> unlisted = new ArrayList<>(currentLines());
        unlisted.removeAll(baselineLines());

        assertEquals(List.of(), unlisted, "Add these lines to " + SPEC_ID_BASELINE);
    }

    @Test
    void retiredRowsAreHiddenAndOnlyWhereTheLoadSweepRemovesThem() throws Exception {
        List<String> violations = new ArrayList<>();
        for (String file : SPEC_FILES) {
            JSONArray rows = ProjectFiles.csvRows(file);
            for (int index = 0; index < rows.length(); index++) {
                JSONObject row = rows.getJSONObject(index);
                Set<String> rowTags = tags(row);
                if (!rowTags.contains(RetiredItems.RETIRED_ID_TAG)) {
                    continue;
                }
                String id = row.optString("id");
                if (!SWEPT_FILES.contains(file)) {
                    violations.add(file + "," + id + " is retired where no load sweep removes it");
                }
                if (SPECIAL_ITEMS.equals(file) && !rowTags.contains(Tags.HIDE_IN_CODEX)) {
                    violations.add(file + "," + id + " is retired but shows in the codex");
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyCurrentSpecialItemExceptHullItemsHasAVanillaCodexEntry() throws Exception {
        Set<String> ownCodexIds = Set.of(ItemData.ITEM_ID, ItemData.LISTING_ITEM_ID, NODE_BLUEPRINT_LISTING_ID);
        List<String> violations = new ArrayList<>();
        JSONArray rows = ProjectFiles.csvRows(SPECIAL_ITEMS);
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String id = row.optString("id").trim();
            Set<String> rowTags = tags(row);
            boolean hidden = rowTags.contains(Tags.HIDE_IN_CODEX);
            boolean shouldHide = ownCodexIds.contains(id) || rowTags.contains(RetiredItems.RETIRED_ID_TAG);
            if (hidden != shouldHide) {
                violations.add(id + (hidden ? " is hidden from the codex" : " shows a vanilla codex entry"));
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theSkillTreeHullModShowsOnShipsButCannotBePickedBuiltInOrFoundInTheCodex() throws Exception {
        JSONArray rows = ProjectFiles.csvRows(HULL_MODS);
        JSONObject skillTreeHullMod = null;
        for (int index = 0; index < rows.length(); index++) {
            if (SkillTreeHullMod.ID.equals(rows.getJSONObject(index).optString("id").trim())) {
                skillTreeHullMod = rows.getJSONObject(index);
            }
        }
        List<String> violations = new ArrayList<>();
        if (skillTreeHullMod == null) {
            violations.add("no row for " + SkillTreeHullMod.ID);
        } else {
            Set<String> rowTags = tags(skillTreeHullMod);
            if (!"TRUE".equalsIgnoreCase(skillTreeHullMod.optString("hidden").trim())) {
                violations.add("not hidden");
            }
            if ("TRUE".equalsIgnoreCase(skillTreeHullMod.optString("hiddenEverywhere").trim())) {
                violations.add("hidden everywhere");
            }
            for (String tag : List.of(Tags.HULLMOD_NO_BUILD_IN, Tags.HIDE_IN_CODEX)) {
                if (!rowTags.contains(tag)) {
                    violations.add("not tagged " + tag);
                }
            }
            if (skillTreeHullMod.optString("sprite").isBlank()) {
                violations.add("no sprite");
            }
        }

        assertEquals(List.of(), violations);
    }

    private static String versionString(JSONObject version) throws JSONException {
        return version.getInt("major") + "." + version.getInt("minor") + "." + version.getInt("patch");
    }

    private static Set<String> currentLines() throws IOException, JSONException {
        Set<String> lines = new TreeSet<>();
        for (String file : SPEC_FILES) {
            JSONArray rows = ProjectFiles.csvRows(file);
            for (int index = 0; index < rows.length(); index++) {
                String id = rows.getJSONObject(index).optString("id", "").trim();
                if (!id.isEmpty() && !id.startsWith("#")) {
                    lines.add(file + "," + id);
                }
            }
        }
        return lines;
    }

    private static Set<String> baselineLines() throws IOException {
        List<String> lines = Files.readAllLines(ProjectFiles.gameFile(SPEC_ID_BASELINE), StandardCharsets.UTF_8);
        return lines.stream().skip(1).map(String::trim).filter(line -> !line.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static Set<String> tags(JSONObject row) {
        return Arrays.stream(row.optString("tags", "").split(",")).map(String::trim)
                .filter(tag -> !tag.isEmpty()).collect(Collectors.toSet());
    }
}
