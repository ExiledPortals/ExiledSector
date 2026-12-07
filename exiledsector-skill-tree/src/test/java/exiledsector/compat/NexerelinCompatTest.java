package exiledsector.compat;

import exerelin.campaign.SectorManager;
import exerelin.utilities.NexConfig;
import exerelin.utilities.NexFactionConfig;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class NexerelinCompatTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() {
        game.enableMods(NexerelinCompat.MOD_ID);
    }

    @AfterEach
    void tearDown() {
        SectorManager.LIVE_FACTION_IDS.clear();
        NexConfig.CONFIGS_BY_FACTION.clear();
    }

    private static void configure(String factionId, boolean playable) {
        NexFactionConfig config = new NexFactionConfig();
        config.playableFaction = playable;
        NexConfig.CONFIGS_BY_FACTION.put(factionId, config);
    }

    @Test
    void onlyAPlayableFactionNexerelinNoLongerHasAliveCountsAsEliminated() {
        configure("hegemony", true);
        configure("tritachyon", true);
        configure("remnant", false);
        SectorManager.LIVE_FACTION_IDS.add("tritachyon");

        assertTrue(NexerelinCompat.isEliminated("hegemony"));
        assertFalse(NexerelinCompat.isEliminated("tritachyon"));
        assertFalse(NexerelinCompat.isEliminated("remnant"));
        assertFalse(NexerelinCompat.isEliminated("rat_abyssals"));
        assertFalse(NexerelinCompat.isEliminated(null));
    }

    @Test
    void nothingIsEliminatedWithoutNexerelin() {
        configure("hegemony", true);
        when(game.modManager().isModEnabled(NexerelinCompat.MOD_ID)).thenReturn(false);

        assertFalse(NexerelinCompat.isEliminated("hegemony"));
    }

    @Test
    void theFactionLookupResolvesAgainstNexerelinsApi() {
        assertEquals(List.of(), NexerelinCompat.missingFeatures().stream().filter(feature -> feature.contains("isFactionAlive")).toList());
    }
}
