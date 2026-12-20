package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class NpcCarrierArmamentTest {

    private static final Set<NpcWeaponFamily> BALLISTIC_FOCUS = Set.of(NpcWeaponFamily.BALLISTIC);

    @RegisterExtension
    final TestGame game = new TestGame();

    private static FleetMemberAPI destroyerWithBays(int fighterBays) {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec().hullSize(HullSize.DESTROYER).build();
        when(hullSpec.getFighterBays()).thenReturn(fighterBays);
        FleetMemberAPI member = TestMember.member().hullSpec(hullSpec).variant(TestVariant.of(hullSpec)).build();
        when(member.getNumFlightDecks()).thenReturn(fighterBays);
        return member;
    }

    @Test
    void aGunshipOnEscortDutyNeedsAHullFinisher() {
        assertTrue(NpcFluxBalance.armamentRulesOf(destroyerWithBays(0), BALLISTIC_FOCUS, "escort").needsDamageMix());
    }

    @Test
    void aCarrierLeavesHullFinishingToItsFighters() {
        assertFalse(NpcFluxBalance.armamentRulesOf(destroyerWithBays(2), BALLISTIC_FOCUS, "line").needsDamageMix());
    }
}
