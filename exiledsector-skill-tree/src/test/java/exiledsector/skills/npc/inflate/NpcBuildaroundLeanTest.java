package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.weapon.NpcWeaponRules;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcBuildaroundLeanTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void weaponsAMinimumRuleWantsRiseWeaponsAMaximumRuleCapsFallAndLeanTagsAddTheirWeight() {
        WeaponSpecAPI beam = TestWeaponSpec.weapon("lean_beam").type(WeaponType.ENERGY).beam().damageType(DamageType.ENERGY)
                .range(1000f).ordnancePoints(10f).build();
        WeaponSpecAPI torpedo = TestWeaponSpec.weapon("lean_torpedo").type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE)
                .missile(1500f).range(1000f).ordnancePoints(5f).build();
        WeaponSpecAPI autocannon = TestWeaponSpec.weapon("lean_autocannon").type(WeaponType.BALLISTIC).damageType(DamageType.KINETIC)
                .range(700f).ordnancePoints(10f).build();
        game.weapons(beam, torpedo, autocannon);
        NpcBuildaroundLean lean = new NpcBuildaroundLean(new NpcWeaponRules(List.of(NpcWeaponRule.parse("beam>=0.5"),
                NpcWeaponRule.parse("missile<=0.2"))), Map.of("ballistic", 1.5f));

        assertEquals(NpcPaletteBias.NEUTRAL + NpcBuildaroundLean.WANTED, lean.preferenceFor(beam));
        assertEquals(NpcPaletteBias.NEUTRAL + NpcBuildaroundLean.CAPPED, lean.preferenceFor(torpedo));
        assertEquals(NpcPaletteBias.NEUTRAL + 3, lean.preferenceFor(autocannon));
    }
}
