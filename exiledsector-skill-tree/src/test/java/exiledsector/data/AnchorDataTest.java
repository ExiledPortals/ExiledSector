package exiledsector.data;

import org.json.JSONArray;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AnchorDataTest {

    private static final String ANCHOR_SALVAGE_PATH = "data/config/exiledSector/anchor_salvage.csv";
    private static final String ITEM_SALVAGE_PATH = "data/config/exiledSector/item_salvage.csv";
    private static final String SITE_COLUMN = "site";

    private static Set<String> sitesIn(String path) throws Exception {
        JSONArray rows = csvRows(path);
        Set<String> sites = new TreeSet<>();
        for (int index = 0; index < rows.length(); index++) {
            String site = rows.getJSONObject(index).optString(SITE_COLUMN).trim();
            if (!site.isEmpty()) {
                sites.add(site);
            }
        }
        return sites;
    }

    @Test
    void everyAnchorSalvageSiteIsAnItemSalvageSite() throws Exception {
        Set<String> salvageSites = sitesIn(ITEM_SALVAGE_PATH);
        Set<String> anchorSites = sitesIn(ANCHOR_SALVAGE_PATH);
        List<String> violations = new ArrayList<>();
        if (anchorSites.isEmpty()) {
            violations.add(ANCHOR_SALVAGE_PATH + " lists no sites");
        }
        anchorSites.stream().filter(site -> !salvageSites.contains(site)).forEach(site -> violations.add(site + " is not in " + ITEM_SALVAGE_PATH));
        assertEquals(List.of(), violations);
    }
}
