package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import org.json.JSONObject;

import java.util.Locale;

final class RecordDamageStep implements HarnessStep {

    static final float DEFAULT_COMBAT_SECONDS = 20f;

    enum EndCondition {
        TIME_ONLY(""),
        NO_ENEMIES(" or until no enemies are left"),
        ONE_SIDE_LEFT(" or until one side has no ships left");

        private final String described;

        EndCondition(String described) {
            this.described = described;
        }

        static EndCondition parse(JSONObject step) {
            if (step.optBoolean("untilOneSideLeft", false)) {
                return ONE_SIDE_LEFT;
            }
            return step.optBoolean("untilNoEnemies", false) ? NO_ENEMIES : TIME_ONLY;
        }

        String sideGone(CombatEngineAPI engine) {
            if (this != TIME_ONLY && !CombatShips.anyEnemyFighting(engine)) {
                return "no enemies left";
            }
            if (this == ONE_SIDE_LEFT && !CombatShips.anyPlayerSideFighting(engine)) {
                return "no player-side ships left";
            }
            return null;
        }
    }

    private final String dataName;
    private final float combatSeconds;
    private final EndCondition endCondition;
    private final float minEnemyDamage;
    private DamageTally tally;
    private float startElapsed;

    RecordDamageStep(String dataName, float combatSeconds, EndCondition endCondition, float minEnemyDamage) {
        this.dataName = dataName;
        this.combatSeconds = combatSeconds;
        this.endCondition = endCondition;
        this.minEnemyDamage = minEnemyDamage;
    }

    @Override
    public String name() {
        return "recordDamage " + dataName + " for " + combatSeconds + " combat s" + endCondition.described;
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            if (tally != null) {
                tally.stop();
            }
            return StepOutcome.failed("recordDamage only works in combat; run a simulate step first");
        }
        if (tally == null) {
            tally = new DamageTally();
            startElapsed = engine.getTotalElapsedTime(false);
        }
        tally.watch(engine);
        float elapsed = engine.getTotalElapsedTime(false) - startElapsed;
        String sideGone = context.firstFrame() ? null : endCondition.sideGone(engine);
        if (elapsed < combatSeconds && sideGone == null) {
            return StepOutcome.RUNNING;
        }
        tally.stop();
        context.results().addData(dataName, tally.toJson(elapsed));
        String detail = String.format(Locale.ROOT, "%.0f damage to the enemy side and %.0f to the player side over %.1f combat s%s",
                tally.enemySideTotal(), tally.playerSideTotal(), elapsed, sideGone == null ? "" : ", " + sideGone);
        if (tally.enemySideTotal() < minEnemyDamage) {
            return StepOutcome.failed(detail + ", below the expected " + minEnemyDamage);
        }
        return StepOutcome.passed(detail);
    }

    @Override
    public float timeoutSeconds() {
        return Math.max(DEFAULT_TIMEOUT_SECONDS, combatSeconds * 2f + DEFAULT_TIMEOUT_SECONDS);
    }
}
