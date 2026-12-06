package exiledsector.tools;

import exiledsector.ProjectFiles;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.skills.unlock.BlueprintCategory;
import exiledsector.skills.unlock.UnlockConditionType;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorVocabularyTest {

    private static final String UPDATE_PROPERTY = "exiledsector.updateGolden";

    @Test
    void theCommittedManifestMatchesTheJavaRegistries() throws IOException {
        String expected = EditorVocabulary.generate();
        Path manifest = ProjectFiles.projectRoot().resolve(EditorVocabulary.FILE);
        if (Boolean.getBoolean(UPDATE_PROPERTY)) {
            Files.writeString(manifest, expected, StandardCharsets.UTF_8);
        }
        String regenerate = " - regenerate it with: mvn -q test -Dtest=" + EditorVocabularyTest.class.getSimpleName() + " -D" + UPDATE_PROPERTY
                + "=true";
        assertTrue(Files.isRegularFile(manifest), "Missing " + manifest + regenerate);
        String committed = Files.readString(manifest, StandardCharsets.UTF_8).replace("\r\n", "\n");
        assertEquals(expected, committed, EditorVocabulary.FILE + " is out of date with the effect, tag and item registries" + regenerate);
    }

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

    @Test
    void noTagBelongsToMoreThanOneGroup() throws JSONException {
        JSONObject tags = new JSONObject(EditorVocabulary.generate()).getJSONObject("tags");
        List<String> vocabulary = new ArrayList<>();
        for (String group : new String[]{"theme", "volume", "requirement", "gate", "rule"}) {
            JSONArray groupTags = tags.getJSONArray(group);
            for (int i = 0; i < groupTags.length(); i++) {
                vocabulary.add(groupTags.getString(i));
            }
        }

        assertEquals(vocabulary.size(), new HashSet<>(vocabulary).size());
    }

    @Test
    void theManifestSendsEveryThemeTagWithItsParentAndScopes() throws JSONException {
        JSONArray themeTags = new JSONObject(EditorVocabulary.generate()).getJSONArray("themeTags");

        assertEquals(ThemeTags.ids().size(), themeTags.length());
        for (int i = 0; i < themeTags.length(); i++) {
            JSONObject themeTag = themeTags.getJSONObject(i);
            String tag = themeTag.getString("id");
            assertEquals(ThemeTags.parent(tag), themeTag.isNull("parent") ? null : themeTag.getString("parent"), tag);
            JSONArray scopes = themeTag.getJSONArray("scopes");
            assertEquals(ThemeTags.scopes(tag).size(), scopes.length(), tag);
            for (int j = 0; j < scopes.length(); j++) {
                assertTrue(ThemeTags.allows(tag, ThemeTagScope.byId(scopes.getString(j))), tag);
            }
        }
    }

    @Test
    void enumValuesUseTheCamelCaseTheSkillTypeLoaderReads() {
        assertEquals("characterStat", EditorVocabulary.camelCase(UnlockConditionType.CHARACTER_STAT.name()));
        assertEquals("minShipLevel", EditorVocabulary.camelCase(UnlockConditionType.MIN_SHIP_LEVEL.name()));
        assertEquals("hullmod", EditorVocabulary.camelCase(BlueprintCategory.HULLMOD.name()));
    }

    @Test
    void theEditorLoadsTheManifestThroughTheServer() throws IOException {
        Path root = ProjectFiles.projectRoot();
        String server = Files.readString(root.resolve("tools/editor/server/routes/data.ts"), StandardCharsets.UTF_8);
        String editor = Files.readString(root.resolve("tools/editor/src/api/vocabulary.ts"), StandardCharsets.UTF_8);
        assertTrue(server.contains("'" + EditorVocabulary.FILE.getFileName() + "'"), "the editor server no longer serves " + EditorVocabulary.FILE);
        assertTrue(server.contains("'/api/vocabulary'"), "the editor server no longer serves /api/vocabulary");
        assertTrue(editor.contains("'/api/vocabulary'"), "the editor no longer loads /api/vocabulary");
    }
}
