package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.util.Misc;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.PartDisableWatch;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.ShipDestructionWatch;
import exiledsector.skills.skilleffect.ShipDestructionWatch.DestroyedShip;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.TickTimer;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class IntrusionListener extends ShipCombatListener implements AdvanceableListener, ShipDestructionWatch.Subscriber {

    static final String ARRAYS_KEY = "exiledSector_intrusionArrays";
    static final String STRENGTH_PERCENT_KEY = "exiledSector_intrusionStrengthPercent";
    static final String HARD_FLUX_PERCENT_KEY = "exiledSector_intrusionHardFluxPercent";
    static final String CHAIN_TARGETS_KEY = "exiledSector_intrusionChainTargets";
    static final String TURN_TOWARD_SECONDS_KEY = "exiledSector_intrusionTurnTowardSeconds";
    static final String KILL_RESET_KEY = "exiledSector_intrusionKillReset";
    static final float CHAIN_RANGE = 800f;
    static final float KILL_RESET_WINDOW_SECONDS = 10f;
    static final float TAKEOVER_CHECK_SECONDS = 1f;
    static final float TARGET_SEARCH_SECONDS = 0.25f;

    private final List<IntrusionCycle> cycles = new ArrayList<>(2);
    private final Map<ShipAPI, Float> hackedAt = new IdentityHashMap<>();
    private final TickTimer takeoverCheck = TickTimer.dueOnFirstAdvance(TAKEOVER_CHECK_SECONDS);
    private boolean sawShipHackScript;
    private float secondsUntilTargetSearch;

    IntrusionListener(ShipAPI ownerShip) {
        super(ownerShip);
        if (magnitude(ARRAYS_KEY) > 0f) {
            cycles.add(IntrusionCycle.intrusionArrays(ownerShip));
        }
        ShipDestructionWatch.subscribe(this);
    }

    public static void ensureOn(ShipAPI ship) {
        SkillEffectSupport.ensureListener(ship, IntrusionListener.class, IntrusionListener::new);
    }

    List<IntrusionCycle> cycles() {
        return cycles;
    }

    @Override
    public ShipAPI watchingShip() {
        return ownerShip;
    }

    @Override
    public void advance(float amount) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || Global.getCurrentState() != GameState.COMBAT || !ownerShip.isAlive() || ownerShip.isFighter()
                || ownerShip.isStationModule()) {
            return;
        }
        checkTakeover(amount);
        secondsUntilTargetSearch = Math.max(0f, secondsUntilTargetSearch - amount);
        float scaledAmount = amount * engine.getTimeMult().getModifiedValue();
        for (IntrusionCycle cycle : cycles) {
            advanceCycle(engine, cycle, scaledAmount);
        }
    }

    private void checkTakeover(float amount) {
        if (!takeoverCheck.advance(amount)) {
            return;
        }
        IntrusionCycle cyberwarfareCycle = cyberwarfareCycle();
        if (!CyberwarfareTakeover.hasShipHackScript(ownerShip)) {
            sawShipHackScript = false;
            if (cyberwarfareCycle != null && !CyberwarfareTakeover.captainHasCyberwarfare(ownerShip)) {
                cycles.remove(cyberwarfareCycle);
            }
            return;
        }
        if (cyberwarfareCycle == null && !changesHacks()) {
            return;
        }
        if (cyberwarfareCycle == null && !sawShipHackScript && !CyberwarfareTakeover.ringVisualCreated(ownerShip)) {
            sawShipHackScript = true;
            return;
        }
        CyberwarfareTakeover.removeShipHackScript(ownerShip);
        sawShipHackScript = false;
        if (cyberwarfareCycle == null) {
            cycles.add(IntrusionCycle.cyberwarfareProtocols(ownerShip));
        }
    }

    private IntrusionCycle cyberwarfareCycle() {
        for (IntrusionCycle cycle : cycles) {
            if (cycle.cyberwarfare()) {
                return cycle;
            }
        }
        return null;
    }

    boolean changesHacks() {
        if (magnitude(STRENGTH_PERCENT_KEY) > 0f || magnitude(HARD_FLUX_PERCENT_KEY) > 0f || magnitude(CHAIN_TARGETS_KEY) > 0f
                || magnitude(TURN_TOWARD_SECONDS_KEY) > 0f || magnitude(KILL_RESET_KEY) > 0f) {
            return true;
        }
        List<PartDisableWatch.Reaction> reactions = ownerShip.getListeners(PartDisableWatch.Reaction.class);
        return reactions != null && !reactions.isEmpty();
    }

    private void advanceCycle(CombatEngineAPI engine, IntrusionCycle cycle, float scaledAmount) {
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        if (!flux.isOverloaded()) {
            cycle.countDown(scaledAmount);
        }
        boolean playerShip = ownerShip == engine.getPlayerShip();
        float range = IntrusionHack.range(ownerShip);
        ShipAPI playerTarget = playerShip ? ownerShip.getShipTarget() : null;
        IntrusionCycle.TargetState targetState = targetState(playerTarget, range);
        if (playerShip) {
            cycle.showStatus(engine, targetState);
        }
        if (cycle.cyberwarfare()) {
            CyberwarfareTakeover.updateRing(ownerShip, cycle.chargedShare(ownerShip), cycle.ready(), playerShip);
        }
        if (!cycle.ready() || ownerShip.isPhased() || flux.isOverloadedOrVenting()) {
            return;
        }
        ShipAPI target;
        if (playerShip) {
            target = playerTarget != null && targetState == IntrusionCycle.TargetState.NONE ? playerTarget : null;
        } else if (secondsUntilTargetSearch <= 0f) {
            target = IntrusionHack.findTarget(ownerShip, range);
            secondsUntilTargetSearch = target == null ? TARGET_SEARCH_SECONDS : 0f;
        } else {
            target = null;
        }
        if (target != null) {
            hack(cycle, target);
            cycle.restart(ownerShip);
        }
    }

    private IntrusionCycle.TargetState targetState(ShipAPI playerTarget, float range) {
        if (playerTarget == null) {
            return IntrusionCycle.TargetState.NONE;
        }
        if (!IntrusionHack.isValidTarget(ownerShip, playerTarget)) {
            return IntrusionCycle.TargetState.INVALID;
        }
        return Misc.getDistance(ownerShip.getLocation(), playerTarget.getLocation()) > range
                ? IntrusionCycle.TargetState.OUT_OF_RANGE : IntrusionCycle.TargetState.NONE;
    }

    private void hack(IntrusionCycle cycle, ShipAPI primaryTarget) {
        float strengthMult = 1f + magnitude(STRENGTH_PERCENT_KEY) / 100f;
        float penetration = cycle.penetration(ownerShip);
        hackOne(cycle, primaryTarget, strengthMult, penetration);
        int chainTargets = Math.round(magnitude(CHAIN_TARGETS_KEY));
        if (chainTargets <= 0) {
            return;
        }
        List<ShipAPI> candidates = CombatQueries.shipsWithin(primaryTarget.getLocation(), CHAIN_RANGE,
                other -> other != primaryTarget && IntrusionHack.isValidTarget(ownerShip, other));
        for (ShipAPI chained : new ArrayList<>(CombatQueries.nearestFirst(candidates, primaryTarget.getLocation(), chainTargets))) {
            hackOne(cycle, chained, strengthMult, penetration);
        }
    }

    private void hackOne(IntrusionCycle cycle, ShipAPI target, float strengthMult, float penetration) {
        IntrusionHack.Outcome outcome = IntrusionHack.execute(ownerShip, target, cycle.profile(), strengthMult, penetration);
        if (outcome == null) {
            return;
        }
        addHackFlux();
        if (outcome.blockedByIce()) {
            return;
        }
        recordHack(target);
        float turnSeconds = magnitude(TURN_TOWARD_SECONDS_KEY);
        if (turnSeconds > 0f) {
            IntrusionTurnToward.start(target, ownerShip, turnSeconds);
        }
        if (outcome.disabledParts() > 0) {
            PartDisableWatch.reportDisabledBy(ownerShip, target);
        }
    }

    private void addHackFlux() {
        float percent = magnitude(HARD_FLUX_PERCENT_KEY);
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        if (percent > 0f && flux != null) {
            flux.increaseFlux(flux.getMaxFlux() * percent / 100f, true);
        }
    }

    private void recordHack(ShipAPI target) {
        float now = Global.getCombatEngine().getTotalElapsedTime(false);
        hackedAt.values().removeIf(hackTime -> now - hackTime > KILL_RESET_WINDOW_SECONDS);
        hackedAt.put(target, now);
    }

    @Override
    public void onShipsDestroyed(List<DestroyedShip> destroyedShips) {
        if (magnitude(KILL_RESET_KEY) <= 0f || hackedAt.isEmpty()) {
            return;
        }
        float now = Global.getCombatEngine().getTotalElapsedTime(false);
        for (DestroyedShip destroyed : destroyedShips) {
            Float hackTime = hackedAt.remove(destroyed.wreck());
            if (hackTime != null && now - hackTime <= KILL_RESET_WINDOW_SECONDS) {
                for (IntrusionCycle cycle : cycles) {
                    cycle.makeReady();
                }
            }
        }
    }
}
