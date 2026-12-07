package exiledsector.compat;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EmergentThreatsSubsystemsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SettingsAPI settings;

    @BeforeEach
    void setUp() {
        settings = game.settings();
        hull("wolf", "displacer");
        hull("lampetia_jumped", EmergentThreatsSubsystems.FLEET_JUMP_SYSTEM_ID);
        hull("eagle", "maneuveringjets");
        wing("talon_wing", 1f);
        wing("borer_wing", 0f);
    }

    private void hull(String hullId, String systemId) {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec(hullId).shipSystemId(systemId).build();
        when(settings.getHullSpec(hullId)).thenReturn(hullSpec);
    }

    private void wing(String wingId, float minCrew) {
        ShipVariantAPI fighterVariant = TestVariant.of(TestHullSpec.hullSpec().minCrew(minCrew).build());
        FighterWingSpecAPI wing = mock(FighterWingSpecAPI.class);
        when(wing.getVariant()).thenReturn(fighterVariant);
        when(settings.getFighterWingSpec(wingId)).thenReturn(wing);
    }

    private static ShipVariantAPI carrier(List<String> wingIds, Set<String> hullMods) {
        return TestVariant.variant().wings(wingIds.toArray(String[]::new)).mods(hullMods.toArray(String[]::new)).build();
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
        game.memory().set(EmergentThreatsSubsystems.DRONE_TACTICS_FLAG, true);
        assertFalse(EmergentThreatsSubsystems.hasCrewedWing(carrier(crewed, integrated)));
        assertTrue(EmergentThreatsSubsystems.hasCrewedWing(carrier(crewed, Set.of())));
    }
}
