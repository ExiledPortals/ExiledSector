package exiledsector.skills.npc.level;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcTreeConfigTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void fallsBackToTheDefaultsWhenNothingIsConfigured() {
        assertTrue(NpcTreeConfig.isEnabled());
        assertTrue(NpcTreeConfig.levelsOfficeredShips());
        assertTrue(NpcTreeConfig.levelsFlagship());
        assertEquals(NpcTreeConfig.DEFAULT_OTHER_SHIP_CHANCE_PERCENT / 100f, NpcTreeConfig.otherShipChance(), 0.0001f);
        assertTrue(NpcTreeConfig.levelsStations());
    }

    @Test
    void usesTheConfiguredSettings() {
        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, false)
                .set(NpcTreeConfig.OFFICERED_SHIPS_FIELD_ID, false)
                .set(NpcTreeConfig.FLAGSHIP_FIELD_ID, false)
                .set(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, 75)
                .set(NpcTreeConfig.STATIONS_FIELD_ID, false);
        NpcTreeConfig.reloadSettings();

        assertFalse(NpcTreeConfig.isEnabled());
        assertFalse(NpcTreeConfig.levelsOfficeredShips());
        assertFalse(NpcTreeConfig.levelsFlagship());
        assertEquals(0.75f, NpcTreeConfig.otherShipChance(), 0.0001f);
        assertFalse(NpcTreeConfig.levelsStations());
    }

    @Test
    void theNpcTreesSwitchIsReadOnceAndOnlyChangesWhenTheSettingsReload() {
        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, false);
        assertTrue(NpcTreeConfig.isEnabled());

        NpcTreeConfig.reloadSettings();
        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, true);

        assertFalse(NpcTreeConfig.isEnabled());
        NpcTreeConfig.reloadSettings();
        assertTrue(NpcTreeConfig.isEnabled());
    }

    @Test
    void theOtherShipChanceIsClampedToAValidProbability() {
        game.luna().set(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, 250);
        assertEquals(1f, NpcTreeConfig.otherShipChance(), 0.0001f);

        game.luna().set(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, -10);
        assertEquals(0f, NpcTreeConfig.otherShipChance(), 0.0001f);
    }
}
