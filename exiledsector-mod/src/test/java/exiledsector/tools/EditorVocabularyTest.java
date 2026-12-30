package exiledsector.tools;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorVocabularyTest {

    @Test
    void theManifestIsValidJsonWithEveryListTheEditorReads() throws JSONException {
        JSONObject manifest = new JSONObject(EditorVocabulary.generate());
        for (String key : new String[]{"effects", "tiers", "unlockConditionTypes", "parameterlessUnlockConditionTypes", "blueprintCategories",
                "itemTypes", "itemKinds", "subroutineKinds", "modifierScopes", "doctrineBehaviours", "radiusSizes", "doctrineInfestations", "uniqueSourceKinds", "itemUnlocks", "chartTierRange", "chartEffects", "chartAnomalies", "chartSystemTypes"}) {
            assertTrue(manifest.getJSONArray(key).length() > 0, key);
        }
        JSONObject tags = manifest.getJSONObject("tags");
        for (String group : new String[]{"theme", "volume", "requirement", "gate", "rule"}) {
            assertTrue(tags.getJSONArray(group).length() > 0, group);
        }
        JSONArray effects = manifest.getJSONArray("effects");
        assertTrue(effects.getJSONObject(0).has("name"));
    }
}
