package exiledsector.harness;

import com.fs.starfarer.api.Global;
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
    private ObjectiveTally objectiveTally;
    private FrameTally frameTally;
    private JSONObject campaignBattle;
    private float startElapsed;
    private float elapsed;
    private float timeMult = 1f;
    private Float firstContactSeconds;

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
            if (battleTally == null) {
                return StepOutcome.failed("recordBattle only works in combat; run a simulate or campaignBattle step first");
            }
            return finish(context, winner(battleTally), true);
        }
        long stepStartNanos = System.nanoTime();
        HarnessBattle harnessBattle = HarnessBattle.open();
        if (damageTally == null) {
            frameTally = FrameTally.start(stepStartNanos);
            damageTally = new DamageTally();
            battleTally = new BattleTally();
            objectiveTally = new ObjectiveTally();
            startElapsed = engine.getTotalElapsedTime(false);
            campaignBattle = harnessBattle == null ? null : harnessBattle.toJson();
        }
        if (harnessBattle != null) {
            harnessBattle.sidelineDeployedPlayerShip(engine);
        }
        damageTally.watch(engine);
        battleTally.watch(engine);
        objectiveTally.watch(engine);
        elapsed = engine.getTotalElapsedTime(false) - startElapsed;
        timeMult = engine.getTimeMult().getModifiedValue();
        if (firstContactSeconds == null && damageTally.playerSideTotal() + damageTally.enemySideTotal() > 0f) {
            firstContactSeconds = elapsed;
        }
        frameTally.sampleIfDue(engine, elapsed, stepStartNanos);
        String winner = context.firstFrame() ? null : winner(battleTally);
        frameTally.engineStepped(System.nanoTime() - stepStartNanos);
        if (elapsed < combatSeconds && winner == null) {
            return StepOutcome.RUNNING;
        }
        return finish(context, winner, false);
    }

    private StepOutcome finish(StepContext context, String winner, boolean endedByGame) throws JSONException {
        damageTally.stop();
        frameTally.stop();
        battleTally.settleRetreats();
        JSONObject battle = toJson(winner == null ? NO_WINNER : winner, winner == null && !endedByGame, endedByGame);
        context.results().addData(dataName, battle);
        JSONObject playerSide = battle.getJSONObject("playerSide");
        JSONObject enemySide = battle.getJSONObject("enemySide");
        return StepOutcome.passed(String.format(Locale.ROOT, "%s after %.1f combat s at x%.1f%s; player side lost %.0f DP and retreated %.0f DP with %d ships in reserve, "
                        + "enemy side lost %.0f DP and retreated %.0f DP with %d ships in reserve",
                winner == null ? "no side gone" : winner + " won", elapsed, timeMult, endedByGame ? " when the game ended the combat" : "",
                playerSide.getDouble("deploymentPointsLost"), playerSide.getDouble("deploymentPointsRetreated"), playerSide.getInt("shipsInReserve"),
                enemySide.getDouble("deploymentPointsLost"), enemySide.getDouble("deploymentPointsRetreated"), enemySide.getInt("shipsInReserve")));
    }

    static String winner(BattleTally battleTally) {
        boolean playerSideGone = battleTally.sideOut(CombatShips.PLAYER_SIDE);
        boolean enemySideGone = battleTally.sideOut(CombatShips.ENEMY_SIDE);
        if (playerSideGone && enemySideGone) {
            return DRAW;
        }
        if (playerSideGone) {
            return ENEMY_SIDE_WON;
        }
        return enemySideGone ? PLAYER_SIDE_WON : null;
    }

    private JSONObject toJson(String winner, boolean timeLimitReached, boolean endedByGame) throws JSONException {
        JSONObject battle = new JSONObject().put("combatSeconds", elapsed).put("timeMult", timeMult)
                .put("stepsPerFrame", SpeedStep.stepsPerFrame()).put("winner", winner)
                .put("secondsToFinish", NO_WINNER.equals(winner) ? JSONObject.NULL : elapsed)
                .put("timeLimitReached", timeLimitReached).put("endedByGame", endedByGame).put("realBattle", battleTally.realBattle())
                .put("firstContactSeconds", firstContactSeconds == null ? JSONObject.NULL : firstContactSeconds)
                .put("battleSize", Global.getSettings().getBattleSize()).put("objectives", objectiveTally.toJson(elapsed))
                .put("frames", frameTally.toJson(elapsed, System.nanoTime()))
                .put("playerSide", battleTally.sideJson(CombatShips.PLAYER_SIDE, elapsed, damageTally))
                .put("enemySide", battleTally.sideJson(CombatShips.ENEMY_SIDE, elapsed, damageTally));
        return campaignBattle == null ? battle : battle.put("campaignBattle", campaignBattle);
    }

    @Override
    public float timeoutSeconds() {
        return Math.max(DEFAULT_TIMEOUT_SECONDS, combatSeconds * 2f + DEFAULT_TIMEOUT_SECONDS);
    }
}
