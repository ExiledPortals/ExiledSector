package exiledsector.items.crafting.material;

import exiledsector.ProjectFiles;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArachnophobiaModeTest {

    private static final String SPIDER_ICON = "graphics/exiledSector/items/crafting/tuning_nanoswarm.png";

    @AfterEach
    void restoreDefault() {
        ArachnophobiaMode.setEnabledForTests(ArachnophobiaMode.DEFAULT_ENABLED);
    }

    @Test
    void offByDefault() {
        assertFalse(ArachnophobiaMode.DEFAULT_ENABLED);
    }

    @Test
    void keepsSpidersWhileOff() {
        ArachnophobiaMode.setEnabledForTests(false);

        assertEquals(SPIDER_ICON, ArachnophobiaMode.iconPath(Nanoswarm.TUNING.itemId(), SPIDER_ICON));
    }

    @Test
    void swapsNanoswarmsToTheirOldIconsWhileOn() {
        ArachnophobiaMode.setEnabledForTests(true);

        assertEquals(ArachnophobiaMode.ICON_FOLDER + "tuning_nanoswarm.png", ArachnophobiaMode.iconPath(Nanoswarm.TUNING.itemId(), SPIDER_ICON));
    }

    @Test
    void leavesOtherCraftingItemsAlone() {
        ArachnophobiaMode.setEnabledForTests(true);
        String inhibitorIcon = "graphics/exiledSector/items/crafting/prefix_inhibitor.png";

        assertEquals(inhibitorIcon, ArachnophobiaMode.iconPath(CraftingInhibitor.PREFIX.itemId(), inhibitorIcon));
    }

    @Test
    void everyNanoswarmHasAnOldIcon() throws Exception {
        ArachnophobiaMode.setEnabledForTests(true);
        Map<String, String> iconsByItemId = new HashMap<>();
        JSONArray rows = csvRows("data/campaign/special_items.csv");
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            iconsByItemId.put(row.optString("id", "").trim(), row.optString("plugin params", "").trim());
        }
        for (Nanoswarm nanoswarm : Nanoswarm.values()) {
            String spiderIcon = iconsByItemId.get(nanoswarm.itemId());
            assertNotNull(spiderIcon, nanoswarm.name());
            String oldIcon = ArachnophobiaMode.iconPath(nanoswarm.itemId(), spiderIcon);
            assertTrue(Files.isRegularFile(ProjectFiles.projectRoot().resolve(oldIcon)), nanoswarm.name() + " needs " + oldIcon);
        }
    }
}
