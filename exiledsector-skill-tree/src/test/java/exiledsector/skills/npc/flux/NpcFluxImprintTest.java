package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.NpcFleetLeveller;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcFluxImprintTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void forgettingAShipsBalanceDropsOnlyItsImprint() {
        FleetMemberAPI rebuilt = TestMember.member("rebuilt").shipName("ISS Rebuilt").variant(TestVariant.create()).build();
        FleetMemberAPI kept = TestMember.member("kept").shipName("ISS Kept").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(rebuilt, kept);
        NpcFluxImprint imprint = new NpcFluxImprint(1.25f, NpcFluxCosts.UNCHANGED, 2);
        imprint.store(fleet.getMemoryWithoutUpdate(), NpcFleetLeveller.shipKey(fleet, rebuilt));
        imprint.store(fleet.getMemoryWithoutUpdate(), NpcFleetLeveller.shipKey(fleet, kept));

        NpcFluxBalance.forgetBalance(fleet, rebuilt);

        assertNull(NpcFluxImprint.stored(fleet.getMemoryWithoutUpdate(), NpcFleetLeveller.shipKey(fleet, rebuilt)));
        assertEquals(imprint, NpcFluxImprint.stored(fleet.getMemoryWithoutUpdate(), NpcFleetLeveller.shipKey(fleet, kept)));
    }
}
