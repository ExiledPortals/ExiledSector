package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.tags.TagVocabulary;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillTypeDataTest {

    private static Map<String, JSONObject> typesById;
    private static List<JSONObject> treeNodes;

    @BeforeAll
    static void loadTypesAndTree() throws Exception {
        typesById = new TreeMap<>();
        JSONArray types = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(RealSkillData.TYPES_FILE)).getJSONArray("skillTypes");
        for (int index = 0; index < types.length(); index++) {
            typesById.put(types.getJSONObject(index).getString("id"), types.getJSONObject(index));
        }
        treeNodes = new ArrayList<>();
        JSONArray nodes = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(RealSkillData.TREE_FILE)).getJSONArray("nodes");
        for (int index = 0; index < nodes.length(); index++) {
            treeNodes.add(nodes.getJSONObject(index));
        }
        RealSkillData.load();
    }

    private static Set<String> tags(JSONObject entry) throws Exception {
        Set<String> tags = new LinkedHashSet<>();
        JSONArray array = entry.optJSONArray("tags");
        for (int index = 0; array != null && index < array.length(); index++) {
            tags.add(array.getString(index));
        }
        return tags;
    }

    @Test
    void everySkillTypeAndNodeTagIsInTheTagVocabulary() throws Exception {
        List<String> vocabulary = TagVocabulary.load();
        List<String> violations = new ArrayList<>();
        for (JSONObject type : typesById.values()) {
            tags(type).stream().filter(tag -> !vocabulary.contains(tag)).forEach(tag -> violations.add("type " + type.optString("id") + ": " + tag));
        }
        for (JSONObject node : treeNodes) {
            tags(node).stream().filter(tag -> !vocabulary.contains(tag)).forEach(tag -> violations.add("node " + node.optString("id") + ": " + tag));
        }
        assertEquals(List.of(), violations);
    }
}
