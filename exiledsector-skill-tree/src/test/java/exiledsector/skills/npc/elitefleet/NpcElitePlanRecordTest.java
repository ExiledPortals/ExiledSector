package exiledsector.skills.npc.elitefleet;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.testkit.TestFleet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class NpcElitePlanRecordTest {

    private static final long SEED = -4_611_686_018_427_387_904L;

    @BeforeEach
    void setUp() throws Exception {
        TestElitePlans.loadSiegeAndRaiders();
    }

    @Test
    void thePlanAndSeedAreReadBackFromFleetMemory() {
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").build();

        NpcElitePlanRecord.write(fleet.getMemoryWithoutUpdate(), SEED, NpcElitePlans.byId("siege"));

        assertSame(NpcElitePlans.byId("siege"), NpcElitePlanRecord.planOf(fleet));
        assertEquals(SEED, NpcElitePlanRecord.seedOf(fleet.getMemoryWithoutUpdate()));
        assertEquals(Map.of("artillery", 3f), NpcElitePlanRecord.roleWeightsOf(fleet));
    }

    @Test
    void theStoredPlanSurvivesAReloadOfThePlanTable() throws Exception {
        CampaignFleetAPI fleet = TestFleet.fleet().faction("pirates").build();
        NpcElitePlanRecord.write(fleet.getMemoryWithoutUpdate(), SEED, NpcElitePlans.byId("raiders"));

        TestElitePlans.loadSiegeAndRaiders();

        assertEquals("raiders", NpcElitePlanRecord.planOf(fleet).id());
        assertEquals(SEED, NpcElitePlanRecord.seedOf(fleet.getMemoryWithoutUpdate()));
    }

    @Test
    void fleetsSavedWithARemovedPlanReadAsUnplanned() {
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").build();
        MemoryAPI removedPlan = new Memory();
        removedPlan.set(NpcElitePlanRecord.PLAN_MEMORY_KEY, "plan_since_removed");
        removedPlan.set(NpcElitePlanRecord.SEED_MEMORY_KEY, "not a seed");

        assertNull(NpcElitePlanRecord.planOf(fleet));
        assertNull(NpcElitePlanRecord.seedOf(fleet.getMemoryWithoutUpdate()));
        assertFalse(NpcElitePlanRecord.isRolled(fleet.getMemoryWithoutUpdate()));
        assertEquals(Map.of(), NpcElitePlanRecord.roleWeightsOf(fleet));
        assertNull(NpcElitePlanRecord.planOf(removedPlan));
        assertNull(NpcElitePlanRecord.seedOf(removedPlan));
        assertNull(NpcElitePlanRecord.planOf((CampaignFleetAPI) null));
    }
}
