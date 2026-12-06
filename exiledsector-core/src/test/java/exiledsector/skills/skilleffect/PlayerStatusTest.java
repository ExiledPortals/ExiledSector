package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class PlayerStatusTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    @Test
    void theTextIsRebuiltOnlyWhenAShownValueChanges() {
        ShipAPI playerShip = mock(ShipAPI.class);
        game.combat().playerShip(playerShip);
        PlayerStatus status = new PlayerStatus("status", "icon", "title");
        List<String> builtTexts = new ArrayList<>();

        status.showIfPlayer(playerShip, false, 3f, () -> record(builtTexts, "3"));
        status.showIfPlayer(playerShip, false, 3f, () -> record(builtTexts, "3 again"));
        status.showIfPlayer(playerShip, false, 2f, () -> record(builtTexts, "2"));
        status.showIfPlayer(playerShip, false, 2f, 5f, () -> record(builtTexts, "2 and 5"));
        status.showIfPlayer(playerShip, false, 2f, 5f, () -> record(builtTexts, "2 and 5 again"));

        assertEquals(List.of("3", "2", "2 and 5"), builtTexts);
    }

    @Test
    void aChangedValueStillRebuildsTheTextOnceTheShipBecomesThePlayers() {
        ShipAPI ship = mock(ShipAPI.class);
        PlayerStatus status = new PlayerStatus("status", "icon", "title");
        List<String> builtTexts = new ArrayList<>();
        game.combat().playerShip(ship);
        status.showIfPlayer(ship, false, 1f, () -> record(builtTexts, "1"));

        game.combat().playerShip(mock(ShipAPI.class));
        status.showIfPlayer(ship, false, 2f, () -> record(builtTexts, "2 unseen"));

        game.combat().playerShip(ship);
        status.showIfPlayer(ship, false, 2f, () -> record(builtTexts, "2"));

        assertEquals(List.of("1", "2"), builtTexts);
    }

    private static String record(List<String> builtTexts, String text) {
        builtTexts.add(text);
        return text;
    }
}
