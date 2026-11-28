package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatEngineExtension;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Random;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CosmicShuntListenerTest {

    private static final String MOD_ID = "exiledSector_cosmicShunt_gazer";

    @RegisterExtension
    final CombatEngineExtension combat = new CombatEngineExtension();
    private final FakeStardust stardust = new FakeStardust();
    private final ShipAPI ship = CombatTestShips.shipWithDeepStats().id("gazer").alive()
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

        verify(ship.getMutableStats().getFluxDissipation()).modifyFlat(MOD_ID, 120f);
    }

    @Test
    void removesTheDissipationWithoutASwarm() {
        listener().advance(0.1f);

        verify(ship.getMutableStats().getFluxDissipation()).unmodifyFlat(MOD_ID);
    }
}
