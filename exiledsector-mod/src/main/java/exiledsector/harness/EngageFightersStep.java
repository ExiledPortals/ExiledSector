package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;

final class EngageFightersStep implements HarnessStep {

    private final String shipSelector;

    EngageFightersStep(String shipSelector) {
        this.shipSelector = shipSelector;
    }

    @Override
    public String name() {
        return "engageFighters " + shipSelector;
    }

    @Override
    public StepOutcome advance(StepContext context) {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("engageFighters only works in combat; run a simulate step first");
        }
        ShipAPI carrier = CombatShips.find(engine, shipSelector);
        if (carrier == null) {
            return StepOutcome.failed("no ship in combat matches \"" + shipSelector + "\"");
        }
        if (!carrier.hasListenerOfClass(HoldEngage.class)) {
            carrier.addListener(new HoldEngage(carrier));
        }
        return StepOutcome.passed(CombatShips.describe(carrier) + " keeps its fighters engaged for the rest of the combat");
    }

    static final class HoldEngage implements AdvanceableListener {

        private final ShipAPI carrier;

        HoldEngage(ShipAPI carrier) {
            this.carrier = carrier;
        }

        @Override
        public void advance(float amount) {
            carrier.setPullBackFighters(false);
        }
    }
}
