package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;

final class ExpectPhasedStep implements HarnessStep {

    static final float DEFAULT_SECONDS = 2f;

    private final String shipSelector;
    private final boolean phased;
    private final float seconds;
    private int framesSampled;
    private int framesMatching;

    ExpectPhasedStep(String shipSelector, boolean phased, float seconds) {
        if (!(seconds > 0f)) {
            throw new IllegalArgumentException("expectPhased samples for more than 0 seconds, not " + seconds);
        }
        this.shipSelector = shipSelector;
        this.phased = phased;
        this.seconds = seconds;
    }

    @Override
    public String name() {
        return "expectPhased " + shipSelector + (phased ? " phased" : " not phased") + " for " + seconds + " s";
    }

    @Override
    public StepOutcome advance(StepContext context) {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("expectPhased only works in combat; run a simulate step first");
        }
        ShipAPI ship = CombatShips.find(engine, shipSelector);
        if (ship == null) {
            return framesSampled == 0 ? StepOutcome.running("no ship matches \"" + shipSelector + "\" yet")
                    : StepOutcome.failed("the ship matching \"" + shipSelector + "\" left the battle");
        }
        if (!engine.isPaused()) {
            framesSampled++;
            if (ship.isPhased() == phased) {
                framesMatching++;
            }
        }
        if (context.seconds() < seconds) {
            return StepOutcome.RUNNING;
        }
        String detail = CombatShips.describe(ship) + " was " + (phased ? "phased" : "not phased") + " on " + framesMatching + " of "
                + framesSampled + " frames";
        return framesSampled > 0 && framesMatching == framesSampled ? StepOutcome.passed(detail) : StepOutcome.failed(detail);
    }

    @Override
    public float timeoutSeconds() {
        return Math.max(DEFAULT_TIMEOUT_SECONDS, seconds + DEFAULT_TIMEOUT_SECONDS);
    }
}
