package exiledsector.skills.npc.fleet;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.elitefleet.TestElitePlans;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcEliteFleetListenerTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private CampaignFleetAPI fleet;

    @BeforeEach
    void setUp() throws Exception {
        TestElitePlans.loadSiegeAndRaiders(game.settings());
        fleet = TestElitePlans.spawnedFleet(game, "hegemony", TestElitePlans.PATROL_LARGE, "fleet_1");
        LocationAPI location = mock(LocationAPI.class);
        when(fleet.getContainingLocation()).thenReturn(location);
    }

    @Test
    void aSpawnedFleetRollsOnTheNextFrameSoItsCreatorCanFinishSettingItUp() {
        NpcEliteFleetListener listener = new NpcEliteFleetListener();

        listener.reportFleetSpawned(fleet);
        assertFalse(NpcElitePlanRecord.isRolled(fleet.getMemoryWithoutUpdate()));
        listener.advance(0f);

        assertTrue(NpcElitePlanRecord.isRolled(fleet.getMemoryWithoutUpdate()));
    }

    @Test
    void aFleetDespawnedBeforeTheNextFrameIsLeftAlone() {
        NpcEliteFleetListener listener = new NpcEliteFleetListener();
        when(fleet.isAlive()).thenReturn(false);

        listener.reportFleetSpawned(fleet);
        listener.advance(0f);

        assertFalse(NpcElitePlanRecord.isRolled(fleet.getMemoryWithoutUpdate()));
    }

    @Test
    void noPlansRollWhileNpcTreesAreOff() {
        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, false);
        NpcTreeConfig.reloadSettings();
        NpcEliteFleetListener listener = new NpcEliteFleetListener();

        listener.reportFleetSpawned(fleet);
        listener.advance(0f);

        assertFalse(NpcElitePlanRecord.isRolled(fleet.getMemoryWithoutUpdate()));
    }
}
