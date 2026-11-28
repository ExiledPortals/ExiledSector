package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class PlayerStatusTest {

    @Test
    void theTextIsRebuiltOnlyWhenAShownValueChanges() {
        ShipAPI playerShip = mock(ShipAPI.class);
        CombatEngineAPI engine = mock(CombatEngineAPI.class);
        when(engine.getPlayerShip()).thenReturn(playerShip);
        PlayerStatus status = new PlayerStatus("status", "icon", "title");
        List<String> builtTexts = new ArrayList<>();
        try (MockedStatic<Global> global = mockStatic(Global.class)) {
            global.when(Global::getCombatEngine).thenReturn(engine);

            status.showIfPlayer(playerShip, false, 3f, () -> record(builtTexts, "3"));
            status.showIfPlayer(playerShip, false, 3f, () -> record(builtTexts, "3 again"));
            status.showIfPlayer(playerShip, false, 2f, () -> record(builtTexts, "2"));
            status.showIfPlayer(playerShip, false, 2f, 5f, () -> record(builtTexts, "2 and 5"));
            status.showIfPlayer(playerShip, false, 2f, 5f, () -> record(builtTexts, "2 and 5 again"));
        }

        assertEquals(List.of("3", "2", "2 and 5"), builtTexts);
    }

    @Test
    void aChangedValueStillRebuildsTheTextOnceTheShipBecomesThePlayers() {
        ShipAPI ship = mock(ShipAPI.class);
        CombatEngineAPI engine = mock(CombatEngineAPI.class);
        PlayerStatus status = new PlayerStatus("status", "icon", "title");
        List<String> builtTexts = new ArrayList<>();
        try (MockedStatic<Global> global = mockStatic(Global.class)) {
            global.when(Global::getCombatEngine).thenReturn(engine);
            when(engine.getPlayerShip()).thenReturn(ship);
            status.showIfPlayer(ship, false, 1f, () -> record(builtTexts, "1"));

            when(engine.getPlayerShip()).thenReturn(mock(ShipAPI.class));
            status.showIfPlayer(ship, false, 2f, () -> record(builtTexts, "2 unseen"));

            when(engine.getPlayerShip()).thenReturn(ship);
            status.showIfPlayer(ship, false, 2f, () -> record(builtTexts, "2"));
        }

        assertEquals(List.of("1", "2"), builtTexts);
    }

    private static String record(List<String> builtTexts, String text) {
        builtTexts.add(text);
        return text;
    }
}
