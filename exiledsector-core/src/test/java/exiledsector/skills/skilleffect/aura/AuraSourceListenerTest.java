package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class AuraSourceListenerTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static ShipAPI auraShip() {
        return TestShip.ship().dynamic(SharedStat.FLUX_CAPACITY.magnitudeKey(), 10f).build();
    }

    private static List<SharedStatAuraListener> fieldSources(CombatEngineAPI engine) {
        return engine.getCustomData().values().stream().filter(SharedStatAuraField.class::isInstance).map(SharedStatAuraField.class::cast)
                .findFirst().orElseThrow().sources;
    }

    @Test
    void anAuraBuiltBeforeCombatWasLiveJoinsItsFieldAndVisualsOnItsFirstCombatFrame() {
        ShipAPI ship = auraShip();
        SharedStatAuraListener listener = new SharedStatAuraListener(ship);
        CombatEngineAPI engine = game.engine();

        listener.advance(0.1f);
        listener.advance(0.1f);

        assertEquals(List.of(listener), fieldSources(engine));
        assertInstanceOf(AuraVisuals.class, engine.getCustomData().get(AuraVisuals.CUSTOM_DATA_KEY));
    }

    @Test
    void anAuraBuiltInLiveCombatJoinsItsFieldOnlyOnce() {
        CombatEngineAPI engine = game.engine();
        ShipAPI ship = auraShip();
        SharedStatAuraListener listener = new SharedStatAuraListener(ship);

        listener.advance(0.1f);

        assertEquals(List.of(listener), fieldSources(engine));
    }
}
