package exiledsector.items.custody;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

class DockedShipCustodyTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void aShipDockedInAnOwnedShipsModuleSlotCountsAsOwnedByThatShip() {
        ShipVariantAPI dockedVariant = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "docked-core").build();
        ShipVariantAPI carrierVariant = TestVariant.variant().module("MODULE", dockedVariant).module("PLATE", TestVariant.create()).build();
        FleetMemberAPI carrier = TestMember.member("carrier").variant(carrierVariant).build();
        FleetMemberAPI plain = TestMember.member("plain").build();
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(carrier, plain));

        Map<String, FleetMemberAPI> owned = SocketCustody.ownedShips();

        assertEquals(3, owned.size());
        assertSame(carrier, owned.get("docked-core"));
    }

    @Test
    void aDockedShipThatIsAlsoInTheFleetKeepsItsOwnMember() {
        ShipVariantAPI dockedVariant = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "core").build();
        ShipVariantAPI carrierVariant = TestVariant.variant().module("MODULE", dockedVariant).build();
        FleetMemberAPI carrier = TestMember.member("carrier").variant(carrierVariant).build();
        FleetMemberAPI core = TestMember.member("core").build();
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(carrier, core));

        Map<String, FleetMemberAPI> owned = SocketCustody.ownedShips();

        assertSame(core, owned.get("core"));
    }
}
