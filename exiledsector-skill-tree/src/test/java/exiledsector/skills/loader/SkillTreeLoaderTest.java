package exiledsector.skills.loader;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.testkit.TestGame;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SkillTreeLoaderTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static final Map<String, SkillType> SKILL_TYPES = Map.of(
            "capacitors", new SkillType.Builder("capacitors", "Capacitors", "graphics/hullmods/flux_coil_adjunct.png", SkillTier.SMALL)
                    .effects(List.of())
                    .build(),
            "bare", new SkillType.Builder("bare", "Bare", "graphics/icons/skills/combat.png", SkillTier.SMALL)
                    .effects(List.of())
                    .build(),
            "gate", new SkillType.Builder("gate", "Gate", "graphics/icons/skills/combat.png", SkillTier.WORMHOLE)
                    .effects(List.of())
                    .build()
    );

    @Test
    void nodesWithAnUnknownTypeOrMissingFieldsAreSkippedAndTheRestStillLoad() throws Exception {
        JSONObject root = new JSONObject("{ \"nodes\": ["
                + "{\"id\": \"a\", \"type\": \"bare\"},"
                + "{\"id\": \"mystery\", \"type\": \"does_not_exist\"},"
                + "{\"type\": \"bare\"},"
                + "\"not_an_object\","
                + "{\"id\": \"b\", \"type\": \"capacitors\"}"
                + "] }");

        List<SkillNode> nodes = SkillTreeLoader.parseNodes(root, SKILL_TYPES);

        assertEquals(List.of("a", "b"), nodes.stream().map(SkillNode::getId).toList());
    }

    @Test
    void loadAllParsesEverySectionFromASingleRoot() throws Exception {
        JSONObject root = new JSONObject("{"
                + "\"nodes\": [ {\"id\": \"bare_node\", \"type\": \"bare\"} ],"
                + "\"connectorCurves\": [ {\"a\": \"a\", \"b\": \"b\", \"controlX\": 1, \"controlY\": 2} ],"
                + "\"hiddenConnectors\": [ {\"a\": \"a\", \"b\": \"b\"} ],"
                + "\"decorations\": [ {\"kind\": \"image\", \"id\": \"img\", \"x\": 0, \"y\": 0, \"width\": 10, \"height\": 10, \"imagePath\": \"a.png\"},"
                + " {\"kind\": \"ringBelt\", \"id\": \"belt\", \"x\": 0, \"y\": 0, \"innerRadius\": 10, \"outerRadius\": 20, \"ringArtPath\": \"a.png\"},"
                + " {\"kind\": \"star\", \"id\": \"star\", \"x\": 0, \"y\": 0, \"radius\": 100} ]"
                + "}");
        when(game.settings().loadJSON(anyString())).thenReturn(root);

        SkillTreeLoader.ParsedTree parsed = SkillTreeLoader.loadAll(SKILL_TYPES);

        assertEquals(1, parsed.nodes.size());
        assertEquals(1, parsed.connectorCurves.size());
        assertEquals(1, parsed.hiddenConnectors.size());
        assertEquals(1, parsed.decorations.images().size());
        assertEquals(1, parsed.decorations.ringBelts().size());
        assertEquals(1, parsed.decorations.stars().size());
        verify(game.settings(), times(1)).loadJSON(anyString());
    }
}
