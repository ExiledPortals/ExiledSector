package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LpcModifierPoolTest {

    private static JSONObject row(String modifierId, String affix, String lines, String requires) throws Exception {
        return new JSONObject().put("id", modifierId).put("affix", affix).put("scopes", "unlocked_lpc").put("lines", lines)
                .put("name", "").put("tags", "strikecraft").put("weight", "500").put("requires", requires);
    }

    private static List<String> ids(List<PoolEntry> pool) {
        return pool.stream().map(entry -> entry.modifier().id()).toList();
    }

    @BeforeEach
    void register() throws Exception {
        FakeWingSpec bomber = FakeWingSpec.wing("piranha_wing", WingRole.BOMBER).withVariant(TestVariant.variant()
                .hullSpec(TestHullSpec.hullSpec("piranha").shieldType(ShieldType.NONE).build()).build());
        FakeWingSpec interceptor = FakeWingSpec.wing("spark_wing", WingRole.INTERCEPTOR).withVariant(TestVariant.variant()
                .hullSpec(TestHullSpec.hullSpec("spark").shieldType(ShieldType.FRONT).build())
                .weapon("WS0", TestWeaponSpec.weapon("ioncannon").type(WeaponType.ENERGY).build()).build());
        FakeWingSpec assault = FakeWingSpec.wing("warthog_wing", WingRole.ASSAULT);
        UnlockedLpcFixtures.install(bomber, interceptor, assault);
        UnlockedLpcEffects.register();
        LpcModifierPool.register(new JSONArray()
                .put(row("UL_DAMAGE", "prefix", "UNLOCKED_LPC_WEAPON_DAMAGE_PERCENT:5:10", ""))
                .put(row("UL_PD", "prefix", "UNLOCKED_LPC_MISSILE_AND_FIGHTER_DAMAGE_PERCENT:7:12", "not bomber"))
                .put(row("UL_RIFT", "prefix", "UNLOCKED_LPC_RIFT_STRIKE_CHANCE_PERCENT:10:10", "energy"))
                .put(row("UL_SNARE", "suffix", "UNLOCKED_LPC_SNARE_TOP_SPEED_MULT:5:10", "bomber"))
                .put(row("UL_SHIELD", "suffix", "UNLOCKED_LPC_SHIELD_DAMAGE_TAKEN_MULT:5:10", "shields"))
                .put(row("UL_FIGHTER", "suffix", "UNLOCKED_LPC_ARMOR_FLAT:40:80", "fighter")));
        UnlockedLpcDefinitions.register(new JSONArray());
    }

    @Test
    void eachWingGetsTheLinesWhoseConditionsItsRoleShieldsAndWeaponsMeet() {
        ItemDefinition common = ItemDefinitions.get(UnlockedLpcDefinitions.COMMON_ID);

        assertEquals(List.of("UL_DAMAGE"), ids(common.prefixes()));
        assertEquals(List.of("UL_DAMAGE"), ids(LpcModifierPool.forBaseWing(common, "piranha_wing").prefixes()));
        assertEquals(List.of("UL_SNARE"), ids(LpcModifierPool.forBaseWing(common, "piranha_wing").suffixes()));
        assertEquals(List.of("UL_DAMAGE", "UL_PD", "UL_RIFT"), ids(LpcModifierPool.forBaseWing(common, "spark_wing").prefixes()));
        assertEquals(List.of("UL_SHIELD"), ids(LpcModifierPool.forBaseWing(common, "spark_wing").suffixes()));
        assertEquals(List.of("UL_FIGHTER"), ids(LpcModifierPool.forBaseWing(common, "warthog_wing").suffixes()));
    }

    @Test
    void canRollChecksTheBaseWing() {
        assertTrue(LpcModifierPool.canRoll(ItemModifiers.get("UL_SNARE"), UnlockedLpcSpecs.baseSpec("piranha_wing")));
        assertFalse(LpcModifierPool.canRoll(ItemModifiers.get("UL_SNARE"), UnlockedLpcSpecs.baseSpec("spark_wing")));
        assertTrue(LpcModifierPool.canRoll(ItemModifiers.get("UL_DAMAGE"), null));
    }

    @Test
    void anUnknownWingConditionIsRefused() {
        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class, () -> WingCondition.parse("drone"));
        assertTrue(refused.getMessage().contains("not a wing condition"), refused.getMessage());
    }
}
