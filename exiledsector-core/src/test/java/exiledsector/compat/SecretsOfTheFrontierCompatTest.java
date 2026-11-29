package exiledsector.compat;

import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.MockSector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecretsOfTheFrontierCompatTest {

    private MockSector mockSector;
    private final List<FleetMemberAPI> members = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mockSector = new MockSector();
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenAnswer(invocation -> new ArrayList<>(members));
        when(mockSector.playerFleet().getFleetData()).thenReturn(fleetData);
    }

    @AfterEach
    void tearDown() {
        mockSector.close();
    }

    private void addMember(boolean sierrasConcord, boolean inert) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.hasHullMod(SecretsOfTheFrontierCompat.SIERRAS_CONCORD_HULL_MOD_ID)).thenReturn(sierrasConcord);
        when(variant.hasTag(SecretsOfTheFrontierCompat.INERT_TAG)).thenReturn(inert);
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getVariant()).thenReturn(variant);
        members.add(member);
    }

    @Test
    void sierraIsInTheFleetWhileAShipCarriesHerConcordAndIsNotInert() {
        addMember(false, false);
        assertFalse(SecretsOfTheFrontierCompat.playerHasSierra());

        addMember(true, true);
        assertFalse(SecretsOfTheFrontierCompat.playerHasSierra());

        addMember(true, false);
        assertTrue(SecretsOfTheFrontierCompat.playerHasSierra());
    }

    @Test
    void kindredFallsBackUntilSecretsOfTheFrontierNamesThePlayer() {
        MemoryAPI memory = mock(MemoryAPI.class);
        when(mockSector.sector.getMemoryWithoutUpdate()).thenReturn(memory);
        assertEquals("captain", SecretsOfTheFrontierCompat.kindred(false, "captain"));

        when(memory.get(SecretsOfTheFrontierCompat.KINDRED_KEY)).thenReturn("starfarer");
        when(memory.get(SecretsOfTheFrontierCompat.CAPITALISED_KINDRED_KEY)).thenReturn("Starfarer");
        assertEquals("starfarer", SecretsOfTheFrontierCompat.kindred(false, "captain"));
        assertEquals("Starfarer", SecretsOfTheFrontierCompat.kindred(true, "Captain"));
    }
}
