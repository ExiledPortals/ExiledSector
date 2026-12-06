package exiledsector.skills.unlock;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HiddenNodeDisplayConfigTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void defaultsToNotShowingHiddenNodesWhenNoSettingIsConfigured() {
        assertFalse(HiddenNodeDisplayConfig.showHiddenNodesByDefault());
    }

    @Test
    void usesTheConfiguredLunaLibSettingWhenPresent() {
        game.luna().set("exiledSector_showHiddenNodesByDefault", true);

        assertTrue(HiddenNodeDisplayConfig.showHiddenNodesByDefault());
    }
}
