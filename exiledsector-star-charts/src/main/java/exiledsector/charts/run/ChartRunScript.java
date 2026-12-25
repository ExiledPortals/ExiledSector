package exiledsector.charts.run;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.characters.AbilityPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Abilities;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.i18n.Translation;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.content.ChartStations;
import exiledsector.charts.effect.ChartPlayerModifiers;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.objective.ChartObjectives;
import exiledsector.charts.run.cleanup.ChartLoadSweep;
import exiledsector.charts.run.cleanup.ChartRunCloser;
import exiledsector.compat.DiyPlanetsCompat;
import exiledsector.compat.FirstFailureLog;
import exiledsector.combat.TickTimer;
import org.apache.log4j.Logger;

public class ChartRunScript implements EveryFrameScript {

    static final float OBJECTIVE_CHECK_SECONDS = 1f;
    static final long CLOSE_BUDGET_NANOS = 2_000_000L;
    static final float CLOSE_RETRY_SECONDS = 5f;

    private final FirstFailureLog failures = FirstFailureLog.errors(Logger.getLogger(ChartRunScript.class));
    private String cachedRunId;
    private StarSystemAPI cachedSystem;
    private boolean closeArmed;
    private final TickTimer objectiveCheckTimer = new TickTimer(OBJECTIVE_CHECK_SECONDS);
    private final TickTimer closeRetryTimer = new TickTimer(CLOSE_RETRY_SECONDS);
    private boolean effectsApplied;
    private transient ChartGenContext appliedContext;
    private transient Boolean stationModeInside;
    private transient ChartRunCloser.Closing closing;
    private String sensorSourceText;
    private boolean transverseJumpSwapped;

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return true;
    }

    @Override
    public void advance(float amount) {
        ChartLoadSweep.closeLeftForNowSystemOnceLeft(Global.getSector());
        ChartRun run = ChartRuns.currentOrNull();
        if (run == null) {
            if (hasEffectsToLift()) {
                liftRunEffects(PlayerFleet.orNull());
            }
            if (transverseJumpSwapped) {
                restoreTransverseJump(PlayerFleet.orNull());
            }
            forget();
            return;
        }
        try {
            SectorAPI sector = Global.getSector();
            watch(sector, run, amount);
            checkObjective(sector, run, systemFor(sector, run), amount);
        } catch (RuntimeException | LinkageError e) {
            failures.report(ExiledSector.LOG_PREFIX + "The Star Chart watchdog failed; the run will be checked again next frame", e);
        }
    }

    void checkObjective(SectorAPI sector, ChartRun run, StarSystemAPI system, float amount) {
        if (!objectiveCheckTimer.advance(amount)) {
            return;
        }
        if (run.runState() == ChartRunState.INSIDE && !run.isObjectiveComplete() && run.hasBoss()) {
            ChartObjectives.reconcile(sector);
        }
        if (run.runState() == ChartRunState.INSIDE) {
            ChartObjectives.reconcileTwinBosses(sector);
        }
        if (run.runState().isLive() && system != null) {
            ChartAnomalies.checkRun(sector, new AnomalyRun(run, system));
            DiyPlanetsCompat.keepBarQuestsOut(system);
            if (stationModeInside != null) {
                ChartStations.matchStationModeTo(system, stationModeInside);
            }
        }
    }

    private void matchStationModes(StarSystemAPI system, boolean inside) {
        if (system != null && !Boolean.valueOf(inside).equals(stationModeInside)) {
            ChartStations.matchStationModeTo(system, inside);
            stationModeInside = inside;
        }
    }

    void watch(SectorAPI sector, ChartRun run, float amount) {
        CampaignFleetAPI playerFleet = sector.getPlayerFleet();
        if (playerFleet == null || playerFleet.getContainingLocation() == null) {
            return;
        }
        StarSystemAPI system = systemFor(sector, run);
        boolean inTransition = playerFleet.isInHyperspaceTransition();
        boolean inside = system != null && playerFleet.getContainingLocation() == system;
        matchStationModes(system, inside);
        if (inside) {
            transverseJumpSwapped |= ChartTransverseJump.install(playerFleet);
            blockEscapeAbilities(playerFleet);
        } else {
            restoreTransverseJump(playerFleet);
        }
        applyRunEffects(playerFleet, run, inside && run.runState().keepsRunEffects());
        if (run.runState() == ChartRunState.CLOSED) {
            ChartRuns.delete(run.runId());
            forget();
            return;
        }
        if (system == null && run.runState().isLive() && !inTransition) {
            run.beginClosing();
        }
        if (inTransition) {
            closeArmed = false;
            return;
        }
        switch (run.runState()) {
            case OPEN -> {
                if (inside) {
                    ChartEntryFuel.charge(run, playerFleet);
                    if (run.recordArrival()) {
                        ChartRunCloser.removeOuterWormhole(sector, run);
                    }
                }
            }
            case INSIDE -> {
                if (inside) {
                    run.cancelReturn();
                } else if (run.recordLeftSystem() == ChartRunState.OPEN) {
                    ChartRunCloser.clearPlayerTargetAndCourse(new ChartRunCloser.CloseTarget(sector, run.runId(), system));
                    if (sector.getEntityById(run.outerWormholeId()) == null) {
                        run.beginClosing();
                    }
                }
            }
            case CLOSING -> closeWhenClear(sector, run, inside, amount);
            default -> {
            }
        }
    }

    private void closeWhenClear(SectorAPI sector, ChartRun run, boolean inside, float amount) {
        if (inside || sector.getCampaignUI() != null && !CampaignScreen.isClear(sector.getCampaignUI())) {
            closeArmed = false;
            return;
        }
        if (closing == null) {
            if (!readyToClose(run, amount)) {
                return;
            }
            ChartObjectives.reconcileBeforeClosing(sector, run);
            closing = ChartRunCloser.beginClosing(sector, run);
        }
        if (closing.advance(System::nanoTime, CLOSE_BUDGET_NANOS)) {
            forget();
        }
    }

    private boolean readyToClose(ChartRun run, float amount) {
        if (!run.failedCloseSteps().isEmpty()) {
            return closeRetryTimer.advance(amount);
        }
        if (!closeArmed) {
            closeArmed = true;
            return false;
        }
        closeArmed = false;
        return true;
    }

    private StarSystemAPI systemFor(SectorAPI sector, ChartRun run) {
        if (!run.runId().equals(cachedRunId)) {
            cachedRunId = run.runId();
            cachedSystem = run.system(sector);
            closeArmed = false;
            stationModeInside = null;
            closing = null;
        }
        return cachedSystem;
    }

    void applyRunEffects(CampaignFleetAPI playerFleet, ChartRun run, boolean inside) {
        if (inside) {
            ChartGenContext runContext = ChartRunEffects.contextOf(run);
            if (runContext != appliedContext || !effectsApplied) {
                ChartRunEffects.apply(playerFleet, runContext, sensorSource());
                appliedContext = runContext;
                effectsApplied = true;
            }
        } else if (hasEffectsToLift()) {
            liftRunEffects(playerFleet);
        }
    }

    private boolean hasEffectsToLift() {
        return effectsApplied || ChartPlayerModifiers.isActive();
    }

    private void liftRunEffects(CampaignFleetAPI playerFleet) {
        ChartRunEffects.lift(playerFleet);
        appliedContext = null;
        effectsApplied = false;
    }

    private String sensorSource() {
        if (sensorSourceText == null) {
            sensorSourceText = Translation.gameText("chart.modifier.sensorSource");
        }
        return sensorSourceText;
    }

    private void forget() {
        cachedRunId = null;
        cachedSystem = null;
        closeArmed = false;
        stationModeInside = null;
        closing = null;
    }

    private void restoreTransverseJump(CampaignFleetAPI playerFleet) {
        if (transverseJumpSwapped && ChartTransverseJump.restoreWhenIdle(playerFleet)) {
            transverseJumpSwapped = false;
        }
    }

    static void blockEscapeAbilities(CampaignFleetAPI playerFleet) {
        boolean chartJump = ChartTransverseJump.isInstalled(playerFleet);
        for (String abilityId : ChartBlockedAbilities.abilityIds()) {
            if (chartJump && Abilities.TRANSVERSE_JUMP.equals(abilityId)) {
                continue;
            }
            try {
                block(playerFleet.getAbility(abilityId));
            } catch (RuntimeException | LinkageError e) {
                ChartBlockedAbilities.reportBlockFailure(abilityId, e);
            }
        }
    }

    private static void block(AbilityPlugin ability) {
        if (ability == null) {
            return;
        }
        if (ability.isActiveOrInProgress()) {
            ability.deactivate();
        }
        ability.forceDisable();
    }
}
