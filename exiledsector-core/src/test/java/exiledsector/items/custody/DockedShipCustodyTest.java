package exiledsector.items.custody;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class DockedShipCustodyTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void aShipDockedInAnOwnedShipsModuleSlotCountsAsOwnedByThatShip() {
        ShipVariantAPI dockedVariant = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "docked-core").build();
        ShipVariantAPI carrierVariant = TestVariant.variant().module("MODULE", dockedVariant).module("PLATE", TestVariant.create()).build();
        FleetMemberAPI carrier = TestMember.member().variant(carrierVariant).build();
        FleetMemberAPI plain = TestMember.create();
        Map<String, FleetMemberAPI> owned = new LinkedHashMap<>(Map.of("carrier", carrier, "plain", plain));

        SocketCustody.addDockedShips(owned);

        assertEquals(3, owned.size());
        assertSame(carrier, owned.get("docked-core"));
    }

    @Test
    void aDockedShipThatIsAlsoInTheFleetKeepsItsOwnMember() {
        ShipVariantAPI dockedVariant = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "core").build();
        ShipVariantAPI carrierVariant = TestVariant.variant().module("MODULE", dockedVariant).build();
        FleetMemberAPI carrier = TestMember.member().variant(carrierVariant).build();
        FleetMemberAPI core = TestMember.create();
        Map<String, FleetMemberAPI> owned = new LinkedHashMap<>(Map.of("carrier", carrier, "core", core));

        SocketCustody.addDockedShips(owned);

        assertSame(core, owned.get("core"));
    }
}
