package exiledsector.compat;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import indevo.industries.courierport.listeners.Shipment;
import indevo.industries.orbitalworks.data.OrbitalWorksSlotJob;
import indevo.industries.orbitalworks.scripts.OrbitalWorksSlotManager;
import indevo.industries.ratsettlement.facility.EngineeringAnnex;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IndustrialEvolutionHeldShipsTest {

    @Test
    void shipsOnCourierShipmentsInRelicLatticeWorksAndInTheAnnexQueueAreHeld() {
        FleetMemberAPI shipped = mock(FleetMemberAPI.class);
        FleetMemberAPI latticed = mock(FleetMemberAPI.class);
        FleetMemberAPI queued = mock(FleetMemberAPI.class);
        OrbitalWorksSlotManager relicLattice = new OrbitalWorksSlotManager();
        relicLattice.start(new OrbitalWorksSlotJob(latticed));

        List<FleetMemberAPI> held = IndustrialEvolutionHeldShips.heldShips(List.of(new Shipment(cargoHolding(shipped)), relicLattice,
                new EngineeringAnnex(cargoHolding(queued)), new Object()));

        assertEquals(List.of(shipped, latticed, queued), held);
    }

    @Test
    void aShipmentOrAnnexWithoutCargoHoldsNothing() {
        assertTrue(IndustrialEvolutionHeldShips.heldShips(List.of(new Shipment(null), new EngineeringAnnex(mock(CargoAPI.class)))).isEmpty());
    }

    @Test
    void everyFieldItReadsIsReachable() {
        assertTrue(IndustrialEvolutionHeldShips.missingFeatures().isEmpty());
    }

    private static CargoAPI cargoHolding(FleetMemberAPI member) {
        FleetDataAPI mothballed = mock(FleetDataAPI.class);
        when(mothballed.getMembersListCopy()).thenReturn(List.of(member));
        CargoAPI cargo = mock(CargoAPI.class);
        when(cargo.getMothballedShips()).thenReturn(mothballed);
        return cargo;
    }
}
