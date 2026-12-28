package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcElitePlanLeanTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final WeaponSpecAPI pulseLaser = TestWeaponSpec.weapon("plan_pulse").type(WeaponType.ENERGY).build();
    private final WeaponSpecAPI strikeTorpedo = TestWeaponSpec.weapon("plan_torpedo").type(WeaponType.MISSILE).hints(AIHints.STRIKE).build();
    private final WeaponSpecAPI autocannon = TestWeaponSpec.weapon("plan_autocannon").type(WeaponType.BALLISTIC).build();

    @BeforeEach
    void setUp() {
        game.weapons(pulseLaser, strikeTorpedo, autocannon);
    }

    private static NpcElitePlan planLeaningOn(Map<String, Float> weaponBias) {
        return new NpcElitePlan("plan", Map.of(), Map.of(), null, Map.of(), Map.of(), weaponBias, Map.of(), Map.of(), null);
    }

    @Test
    void aPlanFavoursWeaponsCarryingItsStrongestWeaponTags() {
        NpcElitePlanLean lean = NpcElitePlanLean.of(planLeaningOn(Map.of("energy", 2f, "strike", 2f, "ballistic", 1f)));

        assertEquals(Set.of("energy", "strike"), lean.leanedTags());
        assertEquals(NpcElitePlanLean.FAVOURED, lean.preferenceFor(pulseLaser));
        assertEquals(NpcElitePlanLean.FAVOURED, lean.preferenceFor(strikeTorpedo));
        assertEquals(NpcPaletteBias.NEUTRAL, lean.preferenceFor(autocannon));
    }

    @Test
    void noPlanOrAPlanWithoutAWeaponLeanAddsNoBias() {
        assertNull(NpcElitePlanLean.of(null));
        assertNull(NpcElitePlanLean.of(planLeaningOn(Map.of())));
    }
}
