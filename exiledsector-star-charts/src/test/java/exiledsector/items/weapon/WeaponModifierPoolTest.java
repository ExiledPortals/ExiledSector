package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeaponModifierPoolTest {

    private static JSONObject row(String modifierId, String affix, String lines, String weight, String requires) throws Exception {
        return new JSONObject().put("id", modifierId).put("affix", affix).put("scopes", "unlocked_weapon").put("lines", lines)
                .put("name", "").put("tags", "").put("weight", weight).put("requires", requires);
    }

    private static List<String> ids(List<PoolEntry> pool) {
        return pool.stream().map(entry -> entry.modifier().id()).toList();
    }

    @BeforeEach
    void register() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("tachyonlance").type(WeaponType.ENERGY).beam().build(),
                TestWeaponSpec.weapon("lightmortar").build());
        UnlockedWeaponEffects.register();
        WeaponModifierPool.register(new JSONArray()
                .put(row("UW_DAMAGE", "prefix", "UNLOCKED_WEAPON_DAMAGE_PERCENT:5:10", "500", ""))
                .put(row("UW_BEAM_HARD_FLUX", "prefix", "UNLOCKED_WEAPON_BEAM_HARD_FLUX_PERCENT:5:10", "250", "beam"))
                .put(row("UW_RANGE_FLAT", "suffix", "UNLOCKED_WEAPON_RANGE_FLAT:40-60/80-120/120-180", "750", "not beam"))
                .put(row("UW_BROKEN", "suffix", "UNLOCKED_WEAPON_HULL_DAMAGE_PERCENT:5:10", "250", "laser")));
        UnlockedWeaponDefinitions.register(new JSONArray());
    }

    @Test
    void theRegisteredDefinitionsHoldOnlyLinesWithoutConditions() {
        ItemDefinition common = ItemDefinitions.get(UnlockedWeaponDefinitions.COMMON_ID);

        assertEquals(List.of("UW_DAMAGE"), ids(common.prefixes()));
        assertEquals(List.of(), ids(common.suffixes()));
        assertEquals(500f, common.prefixes().get(0).weight());
    }

    @Test
    void aBaseWeaponAddsTheLinesWhoseConditionsItMeets() {
        ItemDefinition common = ItemDefinitions.get(UnlockedWeaponDefinitions.COMMON_ID);
        ItemDefinition onLance = WeaponModifierPool.forBaseWeapon(common, "tachyonlance");
        ItemDefinition onMortar = WeaponModifierPool.forBaseWeapon(common, "lightmortar");

        assertEquals(List.of("UW_DAMAGE", "UW_BEAM_HARD_FLUX"), ids(onLance.prefixes()));
        assertEquals(List.of(), ids(onLance.suffixes()));
        assertEquals(List.of("UW_DAMAGE"), ids(onMortar.prefixes()));
        assertEquals(List.of("UW_RANGE_FLAT"), ids(onMortar.suffixes()));
        assertEquals(List.of("UW_DAMAGE"), ids(WeaponModifierPool.forBaseWeapon(common, null).prefixes()));
    }

    @Test
    void canRollChecksTheModifiersConditionsAgainstTheBaseWeapon() {
        assertTrue(WeaponModifierPool.canRoll(ItemModifiers.get("UW_BEAM_HARD_FLUX"), UnlockedWeaponSpecs.baseSpec("tachyonlance")));
        assertFalse(WeaponModifierPool.canRoll(ItemModifiers.get("UW_BEAM_HARD_FLUX"), UnlockedWeaponSpecs.baseSpec("lightmortar")));
        assertFalse(WeaponModifierPool.canRoll(ItemModifiers.get("UW_BEAM_HARD_FLUX"), null));
        assertTrue(WeaponModifierPool.canRoll(ItemModifiers.get("UW_DAMAGE"), null));
    }

    @Test
    void aRowNamingAnUnknownConditionStaysOutOfThePool() {
        assertEquals(List.of("UW_RANGE_FLAT"), ids(WeaponModifierPool.suffixes()));
    }

    @Test
    void aStoredWeaponRollsFromItsBaseWeaponsPool() {
        UnlockedWeapon onLance = UnlockedWeaponFixtures.weapon(new ItemStore(), "tachyonlance", "aaa");

        assertEquals(List.of("UW_DAMAGE", "UW_BEAM_HARD_FLUX"), ids(onLance.definition().prefixes()));
    }
}
