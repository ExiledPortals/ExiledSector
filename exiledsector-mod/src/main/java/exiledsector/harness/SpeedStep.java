package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;

import java.util.Locale;

final class SpeedStep implements HarnessStep {

    static final String TIME_SOURCE = "exiledSector_harness";
    static final String STEPS_PER_FRAME_SETTING = "combatStepsPerFrame";

    enum Mode {
        TIME,
        STEPS;

        static Mode parse(String modeName) {
            if (modeName == null || modeName.isBlank()) {
                return TIME;
            }
            try {
                return valueOf(modeName.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("speed mode must be time or steps, not " + modeName, e);
            }
        }
    }

    private static Float originalStepsPerFrame;

    private final float speedMult;
    private final Mode mode;

    SpeedStep(float speedMult) {
        this(speedMult, Mode.TIME);
    }

    SpeedStep(float speedMult, Mode mode) {
        if (speedMult <= 0f) {
            throw new IllegalArgumentException("speed needs a mult above 0, not " + speedMult);
        }
        if (mode == Mode.STEPS && (speedMult < 1f || speedMult != Math.round(speedMult))) {
            throw new IllegalArgumentException("speed in steps mode needs a whole mult of at least 1, not " + speedMult);
        }
        this.speedMult = speedMult;
        this.mode = mode;
    }

    @Override
    public String name() {
        return "speed x" + speedMult + (mode == Mode.STEPS ? " in engine steps per frame" : "");
    }

    @Override
    public StepOutcome advance(StepContext context) {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("speed only works in combat; run a simulate step first");
        }
        if (mode == Mode.STEPS) {
            engine.getTimeMult().unmodify(TIME_SOURCE);
            setStepsPerFrame(Math.round(speedMult));
            return StepOutcome.passed("combat runs " + Math.round(speedMult) + " engine steps per frame at time mult "
                    + engine.getTimeMult().getModifiedValue());
        }
        restoreStepsPerFrame();
        if (speedMult == 1f) {
            engine.getTimeMult().unmodify(TIME_SOURCE);
        } else {
            engine.getTimeMult().modifyMult(TIME_SOURCE, speedMult);
        }
        return StepOutcome.passed("combat time runs at x" + engine.getTimeMult().getModifiedValue());
    }

    static void resetSpeed(CombatEngineAPI engine) {
        engine.getTimeMult().unmodify(TIME_SOURCE);
        restoreStepsPerFrame();
    }

    static float stepsPerFrame() {
        return Global.getSettings().getFloat(STEPS_PER_FRAME_SETTING);
    }

    private static void setStepsPerFrame(int stepsPerFrame) {
        if (originalStepsPerFrame == null) {
            originalStepsPerFrame = Global.getSettings().getFloat(STEPS_PER_FRAME_SETTING);
        }
        Global.getSettings().setFloat(STEPS_PER_FRAME_SETTING, (float) stepsPerFrame);
    }

    private static void restoreStepsPerFrame() {
        if (originalStepsPerFrame != null) {
            Global.getSettings().setFloat(STEPS_PER_FRAME_SETTING, originalStepsPerFrame);
            originalStepsPerFrame = null;
        }
    }
}
