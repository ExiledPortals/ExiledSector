package exiledsector.items.blueprint;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

import static exiledsector.ProjectFiles.gameFile;
import static exiledsector.ProjectFiles.readJson;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NodeBlueprintIconsTest {

    private static final String SQUARE_ICON_CATEGORY = "exiledSector_node_blueprints";

    @Test
    void everySquareIconBelongsToANodeBlueprintAndExists() throws Exception {
        JSONObject squareIcons = readJson(gameFile("data/config/settings.json")).getJSONObject("graphics")
                .getJSONObject(SQUARE_ICON_CATEGORY);
        Set<String> nodeBlueprintIds = nodeBlueprintIds();
        assertFalse(squareIcons.length() == 0);
        Iterator<?> keys = squareIcons.keys();
        while (keys.hasNext()) {
            String blueprintId = (String) keys.next();
            assertTrue(nodeBlueprintIds.contains(blueprintId), blueprintId + " is not a node blueprint");
            String iconPath = squareIcons.getString(blueprintId);
            assertTrue(Files.isRegularFile(gameFile(iconPath)), iconPath + " is missing");
        }
    }

    private static Set<String> nodeBlueprintIds() throws Exception {
        JSONArray skillTypes = readJson(gameFile("data/skilltrees/skill_types.json")).getJSONArray("skillTypes");
        Set<String> blueprintIds = new HashSet<>();
        for (int typeIndex = 0; typeIndex < skillTypes.length(); typeIndex++) {
            JSONArray conditions = skillTypes.getJSONObject(typeIndex).optJSONArray("unlockConditions");
            for (int conditionIndex = 0; conditions != null && conditionIndex < conditions.length(); conditionIndex++) {
                JSONObject condition = conditions.getJSONObject(conditionIndex);
                if ("blueprint".equals(condition.optString("type")) && "node".equals(condition.optString("category"))) {
                    blueprintIds.add(condition.getString("id"));
                }
            }
        }
        return blueprintIds;
    }
}
