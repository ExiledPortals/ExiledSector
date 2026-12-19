package exiledsector.skills.skilleffect;

import exiledsector.TestCsv;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffectAliasesTest {

    private static JSONObject row(String alias, String effect) throws Exception {
        return new JSONObject().put("alias", alias).put("effect", effect);
    }

    private static void load(JSONArray rows) {
        TestCsv.load("alias", EffectAliases.dataPath(), rows, EffectAliases::load);
    }

    @Test
    void anAliasResolvesToItsCurrentEffect() throws Exception {
        load(new JSONArray().put(row("OLD_HULL_MULT", "HULL_MULT")));

        assertSame(SkillEffect.byName("HULL_MULT"), SkillEffect.byName("OLD_HULL_MULT"));
    }

    @Test
    void anAliasWithNoEffectIsRetired() throws Exception {
        load(new JSONArray().put(row("OLD_RETIRED_EFFECT", "")));

        assertTrue(EffectAliases.isRetired("OLD_RETIRED_EFFECT"));
        assertNull(EffectAliases.currentName("OLD_RETIRED_EFFECT"));
        assertFalse(EffectAliases.isRetired("HULL_MULT"));
    }

    @Test
    void anAliasToANameThatIsNotAnEffectIsSkipped() throws Exception {
        load(new JSONArray().put(row("OLD_THING", "NOT_AN_EFFECT")));

        assertNull(EffectAliases.currentName("OLD_THING"));
        assertThrows(IllegalArgumentException.class, () -> SkillEffect.byName("OLD_THING"));
    }

    @Test
    void anAliasThatIsStillAnEffectOfItsOwnIsSkipped() throws Exception {
        load(new JSONArray().put(row("ARMOR_PERCENT", "HULL_MULT")));

        assertEquals("ARMOR_PERCENT", SkillEffect.byName("ARMOR_PERCENT").name());
        assertNull(EffectAliases.currentName("ARMOR_PERCENT"));
    }

    @Test
    void blankRowsAndAMissingFileLeaveNoAliases() throws Exception {
        assertDoesNotThrow(() -> load(null));
        load(new JSONArray().put(row("", "HULL_MULT")).put(row("OLD", "")));

        assertNull(EffectAliases.currentName(""));
        assertNull(EffectAliases.currentName("OLD"));
    }
}
