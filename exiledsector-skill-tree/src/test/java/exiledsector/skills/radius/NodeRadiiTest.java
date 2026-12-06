package exiledsector.skills.radius;

import exiledsector.testkit.TestGame;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

class NodeRadiiTest {

    @RegisterExtension
    final TestGame game = new TestGame();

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
        when(game.settings().loadJSON(NodeRadii.DATA_PATH)).thenThrow(new JSONException("broken"));
        NodeRadii.load();

        for (RadiusSize size : RadiusSize.values()) {
            assertEquals(0f, NodeRadii.distance(size), size.name());
        }
    }
}
