package exiledsector.data;

import com.fs.starfarer.api.impl.campaign.ids.Entities;
import exiledsector.ExiledSector;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.compat.SalvageSiteCompat;
import exiledsector.items.crafting.material.StarChartCipher;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.drop.SalvageSiteDrops;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ModItemDropDataTest {

    private static final String SALVAGE_SITES_PATH = ExiledSector.configPath("item_salvage.csv");
    private static final String COMPAT_SALVAGE_FOLDER = ExiledSector.configPath("compat/salvage");
    private static final String SITE_COLUMN = "site";
    private static final String CHANCES_COLUMN = "chances";
    private static final List<String> UNIQUE_CHANCE_COLUMNS = List.of("hullItemUniqueChance", "subroutineUniqueChance");
    private static final List<String> SITE_NAMES_WITHOUT_UNIQUES = List.of("derelict", "probe", "cache");
    private static final String WRECK_SITE = "wreck";

    @Test
    void everySalvageSiteRowLoadsWithChancesFromZeroToOne() throws Exception {
        JSONArray rows = csvRows(SALVAGE_SITES_PATH);
        SalvageSiteDrops.register(rows);
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String site = row.getString(SITE_COLUMN);
            if (!SalvageSiteDrops.hasRule(site)) {
                violations.add(site + " does not load");
            }
            List<String> chances = new ArrayList<>(List.of(row.getString(CHANCES_COLUMN).split(";")));
            for (String column : UNIQUE_CHANCE_COLUMNS) {
                chances.add(row.optString(column, "0"));
            }
            for (String chance : chances) {
                if (!isChance(chance)) {
                    violations.add(site + " has the chance \"" + chance + "\"");
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void noDerelictProbeCacheOrWreckSiteDropsUniques() throws Exception {
        JSONArray rows = csvRows(SALVAGE_SITES_PATH);
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String site = row.getString(SITE_COLUMN);
            boolean plainSite = site.equals(WRECK_SITE) || SITE_NAMES_WITHOUT_UNIQUES.stream().anyMatch(site::contains);
            for (String column : UNIQUE_CHANCE_COLUMNS) {
                if (plainSite && isChance(row.optString(column, "0")) && Float.parseFloat(row.optString(column, "0")) > 0f) {
                    violations.add(site + " drops uniques through " + column);
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theSalvageTableListsSharedDebrisFieldsLikeAWreck() throws Exception {
        SalvageSiteDrops.register(csvRows(SALVAGE_SITES_PATH));

        assertEquals(List.of(), SalvageSiteDrops.hasRule(Entities.DEBRIS_FIELD_SHARED) ? List.of() : List.of(Entities.DEBRIS_FIELD_SHARED));
    }

    @Test
    void everyCompatSalvageFileBelongsToAListedModAndNamesOnlySitesOutsideTheVanillaTable() throws Exception {
        Path folder = ProjectFiles.gameFile(COMPAT_SALVAGE_FOLDER);
        Set<String> files = new TreeSet<>();
        try (Stream<Path> listing = Files.list(folder)) {
            listing.forEach(path -> files.add(path.getFileName().toString()));
        }
        Set<String> expectedFiles = new TreeSet<>();
        SalvageSiteCompat.SOURCES.forEach(source -> expectedFiles.add(source.modId() + ".csv"));
        Set<String> vanillaSites = sitesOf(csvRows(SALVAGE_SITES_PATH));
        List<String> violations = new ArrayList<>();
        if (!expectedFiles.equals(files)) {
            violations.add(COMPAT_SALVAGE_FOLDER + " holds " + files + " but the compat sources are " + expectedFiles);
        }
        for (String file : files) {
            JSONArray rows = ProjectFiles.csvRows(folder.resolve(file));
            if (rows == null || rows.length() == 0) {
                violations.add(file + " has no rows");
                continue;
            }
            for (int index = 0; index < rows.length(); index++) {
                JSONObject row = rows.getJSONObject(index);
                String site = row.getString(SITE_COLUMN);
                if (vanillaSites.contains(site)) {
                    violations.add(site + " in " + file + " is a vanilla site");
                }
                if (!isChance(row.getString(CHANCES_COLUMN).split(";")[0])) {
                    violations.add(site + " in " + file + " has no readable chance");
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyStarChartCipherDropsOnlyInsideCharts() throws Exception {
        TestCsv.load("item", CraftingDrops.DATA_PATH, csvRows(CraftingDrops.DATA_PATH), CraftingDrops::load);
        List<String> violations = new ArrayList<>();
        for (StarChartCipher cipher : StarChartCipher.values()) {
            if (CraftingDrops.weight(cipher.itemId()) <= 0f || !CraftingDrops.chartOnly(cipher.itemId())) {
                violations.add(cipher.name() + " should drop, and only inside charts");
            }
        }

        assertEquals(List.of(), violations);
    }

    private static boolean isChance(String text) {
        try {
            float chance = Float.parseFloat(text.trim());
            return chance >= 0f && chance <= 1f;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static Set<String> sitesOf(JSONArray rows) throws JSONException {
        Set<String> sites = new HashSet<>();
        for (int index = 0; index < rows.length(); index++) {
            sites.add(rows.getJSONObject(index).getString(SITE_COLUMN));
        }
        return sites;
    }
}
