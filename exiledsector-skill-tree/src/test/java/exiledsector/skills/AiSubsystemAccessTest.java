package exiledsector.skills;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiSubsystemAccessTest {

    @Test
    void hullsThatAlreadyTakeSubsystemsGetTheIntegrationFreeWithoutTheBlueprint() {
        assertEquals(AiSubsystemAccess.QUALIFIED_HULL, AiSubsystemAccess.of(true, false, false, false));
        assertTrue(AiSubsystemAccess.QUALIFIED_HULL.isFree());
    }

    @Test
    void aQualifyingHullModOutranksAnIncompatibleHull() {
        assertEquals(AiSubsystemAccess.QUALIFIED_HULL, AiSubsystemAccess.of(true, true, true, true));
    }

    @Test
    void incompatibleHullsNeverGetTheIntegration() {
        AiSubsystemAccess access = AiSubsystemAccess.of(false, true, true, true);

        assertEquals(AiSubsystemAccess.INCOMPATIBLE_HULL, access);
        assertFalse(access.isFree());
        assertFalse(access.allowsIntegration());
    }

    @Test
    void otherHullsNeedTheBlueprintEvenWhenAutomated() {
        AiSubsystemAccess access = AiSubsystemAccess.of(false, false, false, true);

        assertEquals(AiSubsystemAccess.MISSING_BLUEPRINT, access);
        assertFalse(access.isFree());
        assertFalse(access.allowsIntegration());
    }

    @Test
    void withTheBlueprintAutomatedHullsGetItFreeAndCrewedHullsIntegrateIt() {
        assertEquals(AiSubsystemAccess.AUTOMATED, AiSubsystemAccess.of(false, false, true, true));
        assertTrue(AiSubsystemAccess.AUTOMATED.isFree());
        assertEquals(AiSubsystemAccess.INTEGRATION, AiSubsystemAccess.of(false, false, true, false));
        assertTrue(AiSubsystemAccess.INTEGRATION.allowsIntegration());
        assertFalse(AiSubsystemAccess.INTEGRATION.isFree());
    }
}
