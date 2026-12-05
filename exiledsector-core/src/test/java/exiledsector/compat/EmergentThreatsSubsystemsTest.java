package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EmergentThreatsSubsystemsTest {

    private SettingsAPI settings;
    private MemoryAPI sectorMemory;
    private MockedStatic<Global> global;

    @BeforeEach
    void setUp() {
        settings = mock(SettingsAPI.class);
        sectorMemory = mock(MemoryAPI.class);
        SectorAPI sector = mock(SectorAPI.class);
        when(sector.getMemoryWithoutUpdate()).thenReturn(sectorMemory);
        global = Mockito.mockStatic(Global.class);
        global.when(Global::getSettings).thenReturn(settings);
        global.when(Global::getSector).thenReturn(sector);
        hull("wolf", "displacer");
        hull("lampetia_jumped", EmergentThreatsSubsystems.FLEET_JUMP_SYSTEM_ID);
        hull("eagle", "maneuveringjets");
        wing("talon_wing", 1f);
        wing("borer_wing", 0f);
    }

    @AfterEach
    void tearDown() {
        global.close();
    }

    private void hull(String hullId, String systemId) {
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getShipSystemId()).thenReturn(systemId);
        when(hullSpec.getTags()).thenReturn(Set.of());
        when(settings.getHullSpec(hullId)).thenReturn(hullSpec);
    }

    private void wing(String wingId, float minCrew) {
        ShipHullSpecAPI fighterHull = mock(ShipHullSpecAPI.class);
        when(fighterHull.getMinCrew()).thenReturn(minCrew);
        ShipVariantAPI fighterVariant = mock(ShipVariantAPI.class);
        when(fighterVariant.getHullSpec()).thenReturn(fighterHull);
        FighterWingSpecAPI wing = mock(FighterWingSpecAPI.class);
        when(wing.getVariant()).thenReturn(fighterVariant);
        when(settings.getFighterWingSpec(wingId)).thenReturn(wing);
    }

    private static ShipVariantAPI carrier(List<String> wingIds, Set<String> hullMods) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getNonBuiltInWings()).thenReturn(wingIds);
        when(variant.hasHullMod(Mockito.anyString())).thenAnswer(call -> hullMods.contains(call.<String>getArgument(0)));
        return variant;
    }

    @Test
    void theGravityDriveFitsPhaseSkimmerHullsAndTheHullsEmergentThreatsSwapsItself() {
        assertTrue(EmergentThreatsSubsystems.takesGravityDrive("wolf", id -> false));
        assertTrue(EmergentThreatsSubsystems.takesGravityDrive("lampetia_jumped", id -> false));
        assertTrue(EmergentThreatsSubsystems.takesGravityDrive("eagle", "ix_converted_hull"::equals));
        assertFalse(EmergentThreatsSubsystems.takesGravityDrive("eagle", id -> false));
        assertFalse(EmergentThreatsSubsystems.takesGravityDrive(null, id -> false));
    }

    @Test
    void onlyNonBuiltInWingsWithCrewCountAsCrewed() {
        assertTrue(EmergentThreatsSubsystems.hasCrewedWing(carrier(List.of("borer_wing", "talon_wing"), Set.of())));
        assertFalse(EmergentThreatsSubsystems.hasCrewedWing(carrier(List.of("borer_wing"), Set.of())));
        assertFalse(EmergentThreatsSubsystems.hasCrewedWing(carrier(List.of("missing_wing"), Set.of())));
        assertFalse(EmergentThreatsSubsystems.hasCrewedWing(null));
    }

    @Test
    void remoteBaysAndDroneTacticsAllowCrewedWings() {
        List<String> crewed = List.of("talon_wing");
        assertFalse(EmergentThreatsSubsystems.hasCrewedWing(carrier(crewed, Set.of("rat_autonomous_bays"))));
        Set<String> integrated = Set.of("vice_ai_subsystem_integration");
        assertTrue(EmergentThreatsSubsystems.hasCrewedWing(carrier(crewed, integrated)));
        when(sectorMemory.is(EmergentThreatsSubsystems.DRONE_TACTICS_FLAG, true)).thenReturn(true);
        assertFalse(EmergentThreatsSubsystems.hasCrewedWing(carrier(crewed, integrated)));
        assertTrue(EmergentThreatsSubsystems.hasCrewedWing(carrier(crewed, Set.of())));
    }
}
