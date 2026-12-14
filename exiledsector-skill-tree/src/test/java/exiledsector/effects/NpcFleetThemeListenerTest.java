package exiledsector.effects;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.theme.NpcFleetThemeRecord;
import exiledsector.skills.npc.theme.TestFleetThemes;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFleetThemeListenerTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private CampaignFleetAPI fleet;

    @BeforeEach
    void setUp() throws Exception {
        TestFleetThemes.loadSiegeAndRaiders(game.settings());
        fleet = TestFleetThemes.spawnedFleet(game, "hegemony", TestFleetThemes.PATROL_LARGE, "fleet_1");
        LocationAPI location = mock(LocationAPI.class);
        when(fleet.getContainingLocation()).thenReturn(location);
    }

    @Test
    void aSpawnedFleetRollsOnTheNextFrameSoItsCreatorCanFinishSettingItUp() {
        NpcFleetThemeListener listener = new NpcFleetThemeListener();

        listener.reportFleetSpawned(fleet);
        assertFalse(NpcFleetThemeRecord.isRolled(fleet.getMemoryWithoutUpdate()));
        listener.advance(0f);

        assertTrue(NpcFleetThemeRecord.isRolled(fleet.getMemoryWithoutUpdate()));
    }

    @Test
    void aFleetDespawnedBeforeTheNextFrameIsLeftAlone() {
        NpcFleetThemeListener listener = new NpcFleetThemeListener();
        when(fleet.isAlive()).thenReturn(false);

        listener.reportFleetSpawned(fleet);
        listener.advance(0f);

        assertFalse(NpcFleetThemeRecord.isRolled(fleet.getMemoryWithoutUpdate()));
    }

    @Test
    void noThemesRollWhileNpcTreesAreOff() {
        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, false);
        NpcTreeConfig.reloadSettings();
        NpcFleetThemeListener listener = new NpcFleetThemeListener();

        listener.reportFleetSpawned(fleet);
        listener.advance(0f);

        assertFalse(NpcFleetThemeRecord.isRolled(fleet.getMemoryWithoutUpdate()));
    }
}
