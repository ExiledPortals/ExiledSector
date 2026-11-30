package exiledsector.skills;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResearchStationAccessTest {

    @Test
    void hullsThatAlreadyTakeSubsystemsGetTheStationFreeWithoutTheBlueprint() {
        assertEquals(ResearchStationAccess.QUALIFIED_HULL, ResearchStationAccess.of(true, false, false, false));
        assertTrue(ResearchStationAccess.QUALIFIED_HULL.isFree());
    }

    @Test
    void aQualifyingHullModOutranksAnIncompatibleHull() {
        assertEquals(ResearchStationAccess.QUALIFIED_HULL, ResearchStationAccess.of(true, true, true, true));
    }

    @Test
    void incompatibleHullsNeverGetTheStation() {
        ResearchStationAccess access = ResearchStationAccess.of(false, true, true, true);

        assertEquals(ResearchStationAccess.INCOMPATIBLE_HULL, access);
        assertFalse(access.isFree());
        assertFalse(access.allowsIntegration());
    }

    @Test
    void otherHullsNeedTheBlueprintEvenWhenAutomated() {
        ResearchStationAccess access = ResearchStationAccess.of(false, false, false, true);

        assertEquals(ResearchStationAccess.MISSING_BLUEPRINT, access);
        assertFalse(access.isFree());
        assertFalse(access.allowsIntegration());
    }

    @Test
    void withTheBlueprintAutomatedHullsGetItFreeAndCrewedHullsIntegrateIt() {
        assertEquals(ResearchStationAccess.AUTOMATED, ResearchStationAccess.of(false, false, true, true));
        assertTrue(ResearchStationAccess.AUTOMATED.isFree());
        assertEquals(ResearchStationAccess.INTEGRATION, ResearchStationAccess.of(false, false, true, false));
        assertTrue(ResearchStationAccess.INTEGRATION.allowsIntegration());
        assertFalse(ResearchStationAccess.INTEGRATION.isFree());
    }
}
