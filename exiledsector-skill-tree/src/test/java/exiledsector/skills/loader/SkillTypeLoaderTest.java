package exiledsector.skills.loader;

import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.SkillType;
import exiledsector.testkit.TestGame;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillTypeLoaderTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void parsesAllFieldsIncludingEffectsList() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ {"
                + "\"id\": \"hull\","
                + "\"name\": \"Reinforced Hull\","
                + "\"icon\": \"graphics/hullmods/reinforced_bulkheads.png\","
                + "\"effects\": [ { \"effect\": \"HULL_PERCENT\", \"magnitude\": 10 }, { \"effect\": \"ARMOR_PERCENT\", \"magnitude\": 15 } ]"
                + "} ] }");

        Map<String, SkillType> types = SkillTypeLoader.parseSkillTypes(root);

        SkillType hull = types.get("hull");
        assertEquals("Reinforced Hull", hull.getDisplayName());
        assertEquals("graphics/hullmods/reinforced_bulkheads.png", hull.getIconPath());
        assertEquals(2, hull.getEffects().size());
        assertEquals(DefenseSkillEffect.HULL_PERCENT, hull.getEffects().get(0).effect());
        assertEquals(10f, hull.getEffects().get(0).magnitude());
        assertEquals(DefenseSkillEffect.ARMOR_PERCENT, hull.getEffects().get(1).effect());
    }

    @Test
    void typesWithABadFieldAreSkippedAndTheRestStillLoad() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": ["
                + "{\"id\": \"good_a\", \"name\": \"Good A\", \"icon\": \"a.png\"},"
                + "{\"id\": \"bad_effect\", \"name\": \"Bad\", \"icon\": \"a.png\","
                + " \"effects\": [ { \"effect\": \"NOT_AN_EFFECT\", \"magnitude\": 1 } ]},"
                + "{\"id\": \"bad_tier\", \"name\": \"Bad\", \"icon\": \"a.png\", \"tier\": \"ENORMOUS\"},"
                + "{\"id\": \"bad_unlock\", \"name\": \"Bad\", \"icon\": \"a.png\","
                + " \"unlockConditions\": [ { \"type\": \"teleport\" } ]},"
                + "{\"id\": \"no_name\", \"icon\": \"a.png\"},"
                + "\"not_an_object\","
                + "{\"id\": \"good_b\", \"name\": \"Good B\", \"icon\": \"a.png\"}"
                + "] }");

        assertEquals(List.of("good_a", "good_b"), List.copyOf(SkillTypeLoader.parseSkillTypes(root).keySet()));
    }
}
