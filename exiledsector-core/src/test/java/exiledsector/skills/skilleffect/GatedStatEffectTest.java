package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GatedStatEffectTest {

    private static MutableShipStatsAPI captainedBy(PersonAPI captain) {
        return TestMember.member().captain(captain).build().getStats();
    }

    private static PersonAPI person(boolean isDefault) {
        PersonAPI person = mock(PersonAPI.class);
        when(person.isDefault()).thenReturn(isDefault);
        return person;
    }

    private static MutableShipStatsAPI hull(TestHullSpec hullSpec) {
        return TestShip.ship().variant(TestVariant.of(hullSpec.build())).build().getMutableStats();
    }

    @Test
    void aShipHasNoCaptainWithoutAnOfficerOrWithTheDefaultOne() {
        assertTrue(ShipCaptain.absent(captainedBy(null)));
        assertTrue(ShipCaptain.absent(captainedBy(person(true))));
        assertFalse(ShipCaptain.absent(captainedBy(person(false))));
        assertTrue(ShipCaptain.absent(TestStats.create()));
    }

    @Test
    void theLiveShipsCaptainWinsOverTheFleetMembers() {
        MutableShipStatsAPI stats = captainedBy(person(true));
        ShipAPI ship = mock(ShipAPI.class);
        PersonAPI officer = person(false);
        when(stats.getEntity()).thenReturn(ship);
        when(ship.getCaptain()).thenReturn(officer);

        assertFalse(ShipCaptain.absent(stats));
    }

    @Test
    void captainlessEffectsApplyOnlyWithoutACaptain() {
        FleetMemberAPI member = TestMember.member().captain(person(false)).build();
        MutableShipStatsAPI stats = member.getStats();

        ShieldSkillEffect.SHIELD_DAMAGE_TAKEN_WITHOUT_CAPTAIN_MULT.apply(stats, "mod_id", -15f);
        assertEquals(1f, stats.getShieldDamageTakenMult().getModifiedValue(), 0.001f);

        when(member.getCaptain()).thenReturn(null);
        ShieldSkillEffect.SHIELD_DAMAGE_TAKEN_WITHOUT_CAPTAIN_MULT.apply(stats, "mod_id", -15f);
        assertEquals(0.85f, stats.getShieldDamageTakenMult().getModifiedValue(), 0.001f);
    }

    @Test
    void phaseCloakEffectsSkipPhaseHulls() {
        MutableShipStatsAPI phaseHull = hull(TestHullSpec.hullSpec().phase());
        DefenseSkillEffect.DAMAGE_TAKEN_WITHOUT_PHASE_CLOAK_MULT.apply(phaseHull, "mod_id", -10f);
        assertEquals(1f, phaseHull.getShieldDamageTakenMult().getModifiedValue(), 0.001f);

        MutableShipStatsAPI plainHull = hull(TestHullSpec.hullSpec());
        DefenseSkillEffect.DAMAGE_TAKEN_WITHOUT_PHASE_CLOAK_MULT.apply(plainHull, "mod_id", -10f);
        assertEquals(0.9f, plainHull.getShieldDamageTakenMult().getModifiedValue(), 0.001f);
    }

    @Test
    void describesTheConditionAfterTheStat() {
        assertEquals("15% less damage taken by shields while this ship has no captain.",
                ShieldSkillEffect.SHIELD_DAMAGE_TAKEN_WITHOUT_CAPTAIN_MULT.description(-15f).plain());
        assertEquals("10% less damage taken if this ship has no phase cloak.",
                DefenseSkillEffect.DAMAGE_TAKEN_WITHOUT_PHASE_CLOAK_MULT.description(-10f).plain());
    }
}
