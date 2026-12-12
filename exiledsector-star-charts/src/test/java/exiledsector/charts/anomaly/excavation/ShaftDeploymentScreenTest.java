package exiledsector.charts.anomaly.excavation;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShaftDeploymentScreenTest {

    private final FleetMemberAPI frigate = TestMember.of(HullSize.FRIGATE);
    private final FleetMemberAPI destroyer = TestMember.of(HullSize.DESTROYER);
    private final FleetMemberAPI cruiser = TestMember.of(HullSize.CRUISER);
    private final FleetMemberAPI capital = TestMember.of(HullSize.CAPITAL_SHIP);

    @Test
    void theOpenDeploymentScreenStopsOfferingHullsTooLargeForTheShaft() throws Throwable {
        FakeCombatState state = new FakeCombatState(true, new FakeDialog(new FakeGrid(frigate, cruiser, destroyer, capital), new FakeGrid(capital)));

        assertEquals(3, ShaftDeploymentScreen.holdBack(state, ExcavationRules.MAX_SHIP_SIZE));
        assertEquals(List.of(frigate, destroyer), state.a0.b1.getMembers());
        assertEquals(List.of(), state.a0.b2.getMembers());
        assertEquals(0, ShaftDeploymentScreen.holdBack(state, ExcavationRules.MAX_SHIP_SIZE));
    }

    @Test
    void wideBoresLeaveCruisersOnTheScreen() throws Throwable {
        FakeCombatState state = new FakeCombatState(true, new FakeDialog(new FakeGrid(frigate, cruiser, capital), new FakeGrid()));

        assertEquals(1, ShaftDeploymentScreen.holdBack(state, ExcavationRules.WIDENED_SHIP_SIZE));
        assertEquals(List.of(frigate, cruiser), state.a0.b1.getMembers());
    }

    @Test
    void nothingChangesWhileTheDeploymentScreenIsClosed() throws Throwable {
        FakeCombatState state = new FakeCombatState(false, new FakeDialog(new FakeGrid(frigate, capital), new FakeGrid()));

        assertEquals(0, ShaftDeploymentScreen.holdBack(state, ExcavationRules.MAX_SHIP_SIZE));
        assertEquals(List.of(frigate, capital), state.a0.b1.getMembers());
    }

    public static final class FakeCombatState {
        private final boolean showing;
        private final FakeDialog a0;

        FakeCombatState(boolean showing, FakeDialog dialog) {
            this.showing = showing;
            this.a0 = dialog;
        }

        public boolean isShowingDeploymentDialog() {
            return showing;
        }
    }

    public static final class FakeDialog {
        private final FakeGrid b1;
        private final FakeGrid b2;

        FakeDialog(FakeGrid reserves, FakeGrid deployed) {
            this.b1 = reserves;
            this.b2 = deployed;
        }

        public FleetMemberAPI createSimFleetMember(String variantId) {
            return null;
        }
    }

    public static final class FakeGrid {
        private final List<FleetMemberAPI> members;

        FakeGrid(FleetMemberAPI... members) {
            this.members = new ArrayList<>(List.of(members));
        }

        public List<FleetMemberAPI> getMembers() {
            return members;
        }

        public void removeIconFor(FleetMemberAPI member) {
            members.remove(member);
        }
    }
}
