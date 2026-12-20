package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

final class RecordBattleStep implements HarnessStep {

    static final float DEFAULT_COMBAT_SECONDS = 900f;
    static final String PLAYER_SIDE_WON = "playerSide";
    static final String ENEMY_SIDE_WON = "enemySide";
    static final String DRAW = "draw";
    static final String NO_WINNER = "none";

    private final String dataName;
    private final float combatSeconds;
    private DamageTally damageTally;
    private BattleTally battleTally;
    private float startElapsed;

    RecordBattleStep(String dataName, float combatSeconds) {
        if (combatSeconds <= 0f) {
            throw new IllegalArgumentException("recordBattle needs seconds above 0, not " + combatSeconds);
        }
        this.dataName = dataName;
        this.combatSeconds = combatSeconds;
    }

    @Override
    public String name() {
        return "recordBattle " + dataName + " until one side is gone or " + combatSeconds + " combat s";
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            if (damageTally != null) {
                damageTally.stop();
            }
            return StepOutcome.failed("recordBattle only works in combat; run a simulate step first");
        }
        if (damageTally == null) {
            damageTally = new DamageTally();
            battleTally = new BattleTally();
            startElapsed = engine.getTotalElapsedTime(false);
        }
        damageTally.watch(engine);
        battleTally.watch(engine);
        float elapsed = engine.getTotalElapsedTime(false) - startElapsed;
        String winner = context.firstFrame() ? null : winner(battleTally);
        if (elapsed < combatSeconds && winner == null) {
            return StepOutcome.RUNNING;
        }
        damageTally.stop();
        JSONObject battle = toJson(engine, elapsed, winner == null ? NO_WINNER : winner);
        context.results().addData(dataName, battle);
        return StepOutcome.passed(String.format(Locale.ROOT, "%s after %.1f combat s at x%.1f; player side lost %.0f DP, enemy side lost %.0f DP",
                winner == null ? "no side gone" : winner + " won", elapsed, engine.getTimeMult().getModifiedValue(),
                battle.getJSONObject("playerSide").getDouble("deploymentPointsLost"), battle.getJSONObject("enemySide").getDouble("deploymentPointsLost")));
    }

    static String winner(BattleTally battleTally) {
        boolean playerSideGone = battleTally.fightingShips(CombatShips.PLAYER_SIDE) == 0;
        boolean enemySideGone = battleTally.fightingShips(CombatShips.ENEMY_SIDE) == 0;
        if (playerSideGone && enemySideGone) {
            return DRAW;
        }
        if (playerSideGone) {
            return ENEMY_SIDE_WON;
        }
        return enemySideGone ? PLAYER_SIDE_WON : null;
    }

    private JSONObject toJson(CombatEngineAPI engine, float elapsed, String winner) throws JSONException {
        return new JSONObject().put("combatSeconds", elapsed).put("timeMult", engine.getTimeMult().getModifiedValue())
                .put("stepsPerFrame", SpeedStep.stepsPerFrame()).put("winner", winner)
                .put("secondsToFinish", NO_WINNER.equals(winner) ? JSONObject.NULL : elapsed)
                .put("playerSide", battleTally.sideJson(CombatShips.PLAYER_SIDE, elapsed, damageTally))
                .put("enemySide", battleTally.sideJson(CombatShips.ENEMY_SIDE, elapsed, damageTally));
    }

    @Override
    public float timeoutSeconds() {
        return Math.max(DEFAULT_TIMEOUT_SECONDS, combatSeconds * 2f + DEFAULT_TIMEOUT_SECONDS);
    }
}
