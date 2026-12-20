package exiledsector.items.weapon;

import exiledsector.items.unlocked.UnlockedItemReforging;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStatPool;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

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
    void anImplicitRollsOnlyWhereThePoolRowSharingItsEffectCouldRoll() {
        Modifier tieredHardFlux = new Modifier("UW_BEAM_HARD_FLUX_T2", ModifierSlot.IMPLICIT,
                List.of(ModifierLine.range("UNLOCKED_WEAPON_BEAM_HARD_FLUX_PERCENT", 8f, 12f)));
        Modifier anyWeapon = new Modifier("UW_DAMAGE_IMPLICIT", ModifierSlot.IMPLICIT,
                List.of(ModifierLine.range("UNLOCKED_WEAPON_DAMAGE_PERCENT", 5f, 10f)));

        assertTrue(WeaponModifierPool.canRollImplicit(tieredHardFlux, UnlockedWeaponSpecs.baseSpec("tachyonlance")));
        assertFalse(WeaponModifierPool.canRollImplicit(tieredHardFlux, UnlockedWeaponSpecs.baseSpec("lightmortar")));
        assertTrue(WeaponModifierPool.canRollImplicit(anyWeapon, UnlockedWeaponSpecs.baseSpec("lightmortar")));
    }

    @Test
    void aRowNamingAnUnknownConditionStaysOutOfThePool() {
        assertEquals(List.of("UW_RANGE_FLAT"), ids(WeaponModifierPool.suffixes()));
    }

    @Test
    void aUniqueBecomingRareRollsFromItsBaseWeaponsPool() throws Exception {
        WeaponModifierPool.register(new JSONArray()
                .put(row("UW_DAMAGE", "prefix", "UNLOCKED_WEAPON_DAMAGE_PERCENT:5:10", "500", ""))
                .put(row("UW_RATE", "prefix", "UNLOCKED_WEAPON_RATE_OF_FIRE_PERCENT:4:6", "500", ""))
                .put(row("UW_FLUX", "suffix", "UNLOCKED_WEAPON_FLUX_COST_MULT:5:10", "500", ""))
                .put(row("UW_SPLIT", "suffix", "UNLOCKED_WEAPON_SPLIT_TARGETS_FLAT:1:1", "100000", "beam")));
        UnlockedWeaponDefinitions.register(new JSONArray().put(new JSONObject().put("id", "unique_lance").put("name", "Test Unique")
                .put("base_weapon", "tachyonlance").put("icon", "").put("description", "").put("lines", "UNLOCKED_WEAPON_DAMAGE_PERCENT:5:10")
                .put("source", "").put("rarity", "1")));
        ItemStore store = new ItemStore();
        UnlockedWeapon unique = (UnlockedWeapon) store.add(new ItemData("unique_lance", 1L));
        unique.bind("tachyonlance", "aaa");

        UnlockedWeapon became = (UnlockedWeapon) UnlockedItemReforging.becomeRare(store, unique, new Random(1L));

        assertTrue(became.explicits().stream().anyMatch(rolled -> rolled.modifierId().equals("UW_SPLIT")), became.explicits().toString());
    }

    @Test
    void theAdvancedSearchListsLinesWithConditionsUnderTheWeaponsChip() {
        List<String> weaponStats = ItemStatPool.stats(List.of(), List.of(ItemType.WEAPON));

        assertTrue(weaponStats.contains("UNLOCKED_WEAPON_BEAM_HARD_FLUX_PERCENT"), weaponStats.toString());
        assertTrue(weaponStats.contains("UNLOCKED_WEAPON_RANGE_FLAT"), weaponStats.toString());
    }

    @Test
    void aStoredWeaponRollsFromItsBaseWeaponsPool() {
        UnlockedWeapon onLance = UnlockedWeaponFixtures.weapon(new ItemStore(), "tachyonlance", "aaa");

        assertEquals(List.of("UW_DAMAGE", "UW_BEAM_HARD_FLUX"), ids(onLance.definition().prefixes()));
    }
}
