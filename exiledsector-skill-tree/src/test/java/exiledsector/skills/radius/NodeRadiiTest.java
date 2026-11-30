package exiledsector.skills.radius;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import exiledsector.ProjectFiles;
import exiledsector.skills.ClearedSkillTreeExtension;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.build.RealSkillData;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(ClearedSkillTreeExtension.class)
class NodeRadiiTest {

    @AfterEach
    void tearDown() {
        NodeRadii.reset();
    }

    @Test
    void registerReadsEverySizeFromData() throws Exception {
        NodeRadii.register(new JSONObject("{ \"large\": 4, \"extra_large\": 5.5 }"));

        assertEquals(4f, NodeRadii.distance(RadiusSize.LARGE));
        assertEquals(5.5f, NodeRadii.distance(RadiusSize.EXTRA_LARGE));
    }

    @Test
    void sizesThatShrinkFromLargeToExtraLargeAreRejected() throws Exception {
        JSONObject shrinkingSizes = new JSONObject("{ \"large\": 4, \"extra_large\": 3 }");
        assertThrows(JSONException.class, () -> NodeRadii.register(shrinkingSizes));
    }

    @Test
    void aMissingSizeIsRejected() throws Exception {
        JSONObject missingExtraLarge = new JSONObject("{ \"large\": 4 }");
        assertThrows(JSONException.class, () -> NodeRadii.register(missingExtraLarge));
    }

    @Test
    void aFileThatFailsToLoadLeavesEveryRadiusEmpty() throws Exception {
        NodeRadii.register(new JSONObject("{ \"large\": 3, \"extra_large\": 4 }"));
        SettingsAPI settings = mock(SettingsAPI.class);
        when(settings.loadJSON(NodeRadii.DATA_PATH)).thenThrow(new JSONException("broken"));
        try (MockedStatic<Global> global = Mockito.mockStatic(Global.class)) {
            global.when(Global::getSettings).thenReturn(settings);
            NodeRadii.load();
        }

        for (RadiusSize size : RadiusSize.values()) {
            assertEquals(0f, NodeRadii.distance(size), size.name());
        }
    }

    @Test
    void theShippedRadiiAreNestedAndEachSizeReachesFurtherOnTheRealTree() throws Exception {
        NodeRadii.register(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(NodeRadii.DATA_PATH)));
        RealSkillData.load();
        NodeRadiusCache cache = SkillTree.radii();

        int largeTotal = 0;
        int extraLargeTotal = 0;
        List<String> notNested = new ArrayList<>();
        for (SkillNode node : SkillTree.getAllNodes().values()) {
            Set<String> large = cache.nodeIdsWithin(node.getId(), RadiusSize.LARGE);
            Set<String> extraLarge = cache.nodeIdsWithin(node.getId(), RadiusSize.EXTRA_LARGE);
            if (!extraLarge.containsAll(large)) {
                notNested.add(node.getId());
            }
            largeTotal += large.size();
            extraLargeTotal += extraLarge.size();
        }

        assertTrue(notNested.isEmpty(), "Radii not nested around: " + notNested);
        assertTrue(largeTotal > 0);
        assertTrue(extraLargeTotal > largeTotal);
    }

    @Test
    void noRealNodeCarriedByTheExoshipIsACentreOrInsideAnyRadius() throws Exception {
        NodeRadii.register(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(NodeRadii.DATA_PATH)));
        RealSkillData.load();
        NodeRadiusCache cache = SkillTree.radii();

        List<String> excluded = SkillTree.getAllNodes().values().stream().filter(NodeRadiusCache::isExcluded).map(SkillNode::getId).toList();
        assertFalse(excluded.isEmpty());
        for (SkillNode node : SkillTree.getAllNodes().values()) {
            for (RadiusSize size : RadiusSize.values()) {
                Set<String> nodeIdsWithin = cache.nodeIdsWithin(node.getId(), size);
                for (String excludedId : excluded) {
                    assertFalse(nodeIdsWithin.contains(excludedId), excludedId + " inside " + node.getId());
                }
            }
        }
        for (String excludedId : excluded) {
            assertFalse(cache.isCentre(excludedId), excludedId);
        }
    }
}
