package exiledsector.items.weapon;

import exiledsector.i18n.Translation;
import exiledsector.testkit.TestWeaponSpec;
import exiledsector.ui.inspect.CodexModifierTable;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class WeaponModifierCodexTest {

    private static JSONObject row(String modifierId, String affix, String lines, String requires) throws Exception {
        return new JSONObject().put("id", modifierId).put("affix", affix).put("scopes", "unlocked_weapon").put("lines", lines)
                .put("name", "").put("tags", "").put("weight", "100").put("requires", requires);
    }

    @BeforeEach
    void register() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        UnlockedWeapons.EFFECTS.register();
        UnlockedWeapons.POOL.register(new JSONArray()
                .put(row("UW_DAMAGE", "prefix", "UNLOCKED_WEAPON_DAMAGE_PERCENT:5:10", ""))
                .put(row("UW_BEAM_HARD_FLUX", "prefix", "UNLOCKED_WEAPON_BEAM_HARD_FLUX_PERCENT:5:10", "beam"))
                .put(row("UW_RANGE_FLAT", "suffix", "UNLOCKED_WEAPON_RANGE_FLAT:40-60/80-120/120-180", "not beam; small")));
    }

    @Test
    void thePageListsEveryPoolLineWithItsRequirements() {
        List<CodexModifierTable.Row> rows = UnlockedWeapons.CODEX_PAGE.rows().get();

        assertEquals(List.of("UW_DAMAGE", "UW_BEAM_HARD_FLUX", "UW_RANGE_FLAT"), rows.stream().map(CodexModifierTable.Row::modifierId).toList());
        assertEquals("Any weapon", rows.get(0).source().plain());
        assertEquals("Beam", rows.get(1).source().plain());
        assertEquals("Not beam, small", rows.get(2).source().plain());
    }

    @Test
    void everyConditionHasItsOwnName() {
        List<String> names = Arrays.stream(WeaponCondition.values())
                .map(condition -> Translation.text("unlockedWeapon.condition." + condition.name())).toList();

        names.forEach(name -> assertFalse(name.startsWith("unlockedWeapon."), name));
        assertEquals(names.size(), names.stream().distinct().count());
        assertNotEquals(names.get(0), Translation.text("unlockedWeapon.condition.any"));
    }
}
