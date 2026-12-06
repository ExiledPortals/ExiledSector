package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RepairDroneRendererTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    @Test
    void aDeadCoordinatorsDronesFadeOutInsteadOfVanishing() {
        ShipAPI coordinatorShip = TestShip.create();
        RepairCoordinatorField field = new RepairCoordinatorField();
        RepairDroneRenderer renderer = new RepairDroneRenderer(field);
        RepairCoordinatorListener coordinator = new RepairCoordinatorListener(coordinatorShip);
        field.sources.add(coordinator);
        renderer.advance(0.1f);
        assertEquals(1, renderer.swarmCount());

        field.sources.remove(coordinator);
        renderer.advance(RepairDroneRenderer.ORPHAN_FADE_SECONDS / 2f);
        assertEquals(1, renderer.swarmCount());

        renderer.advance(RepairDroneRenderer.ORPHAN_FADE_SECONDS);
        assertEquals(0, renderer.swarmCount());
    }
}
