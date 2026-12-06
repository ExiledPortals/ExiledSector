package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CosmicShuntListenerTest {

    private static final String MOD_ID = "exiledSector_cosmicShunt_gazer";

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private final FakeStardust stardust = new FakeStardust();
    private final ShipAPI ship = TestShip.ship("gazer")
            .dynamic(CosmicShuntListener.DISSIPATION_PER_MOTE_KEY, 4f).build();

    private CosmicShuntListener listener() {
        Random random = mock(Random.class);
        when(random.nextFloat()).thenReturn(0.99f);
        return new CosmicShuntListener(ship, stardust, random);
    }

    @Test
    void addsFluxDissipationForEachActiveMote() {
        stardust.give(ship, 30);

        listener().advance(0.1f);

        assertEquals(120f, ship.getMutableStats().getFluxDissipation().getFlatStatMod(MOD_ID).getValue(), 1e-4f);
    }

    @Test
    void removesTheDissipationWithoutASwarm() {
        listener().advance(0.1f);

        assertNull(ship.getMutableStats().getFluxDissipation().getFlatStatMod(MOD_ID));
    }
}
