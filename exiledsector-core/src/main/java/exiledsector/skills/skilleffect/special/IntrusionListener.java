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
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class IntrusionListener extends ShipCombatListener implements AdvanceableListener, ShipDestructionWatch.Subscriber {

    static final String MAKESHIFT_SUITE_KEY = "exiledSector_makeshiftCyberwarfareSuite";
    static final String STRENGTH_PERCENT_KEY = "exiledSector_intrusionStrengthPercent";
    static final String HARD_FLUX_PERCENT_KEY = "exiledSector_intrusionHardFluxPercent";
    static final String CHAIN_TARGETS_KEY = "exiledSector_intrusionChainTargets";
    static final String TURN_TOWARD_SECONDS_KEY = "exiledSector_intrusionTurnTowardSeconds";
    static final String KILL_RESET_KEY = "exiledSector_intrusionKillReset";
    static final String COOLDOWN_PERCENT_KEY = "exiledSector_intrusionCooldownPercent";
    static final String RANGE_PERCENT_KEY = "exiledSector_intrusionRangePercent";
    static final List<String> SHIP_INTRUSION_MODIFIER_KEYS = List.of(STRENGTH_PERCENT_KEY, HARD_FLUX_PERCENT_KEY, CHAIN_TARGETS_KEY,
            TURN_TOWARD_SECONDS_KEY, KILL_RESET_KEY, COOLDOWN_PERCENT_KEY, RANGE_PERCENT_KEY);
    static final List<String> FIGHTER_OVERRIDE_MODIFIER_KEYS = List.of(KILL_RESET_KEY, RANGE_PERCENT_KEY);
    static final float CHAIN_RANGE_SHARE = 0.7f;
    static final float KILL_RESET_WINDOW_SECONDS = 5f;
    static final float TAKEOVER_CHECK_SECONDS = 1f;
    static final float TARGET_SEARCH_SECONDS = 0.25f;

    private final List<CyberwarfareCycle> cycles = new ArrayList<>(3);
    private final Map<ShipAPI, Float> hackedAt = new IdentityHashMap<>();
    private final Set<ShipAPI> bouncedOffIce = Collections.newSetFromMap(new IdentityHashMap<>());
    private final TickTimer takeoverCheck = TickTimer.dueOnFirstAdvance(TAKEOVER_CHECK_SECONDS);
    private final CyberwarfareTakeover takeover;

    IntrusionListener(ShipAPI ownerShip) {
        super(ownerShip);
        takeover = new CyberwarfareTakeover(ownerShip);
        if (magnitude(MAKESHIFT_SUITE_KEY) > 0f) {
            cycles.add(new CyberwarfareCycle(CyberwarfareAttack.MAKESHIFT_SUITE, ownerShip, magnitude(COOLDOWN_PERCENT_KEY)));
        }
        ShipDestructionWatch.subscribe(this);
    }

    public static void ensureOn(ShipAPI ship) {
        SkillEffectSupport.ensureListener(ship, IntrusionListener.class, IntrusionListener::new);
    }

    List<CyberwarfareCycle> cycles() {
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
        if (takeoverCheck.advance(amount)) {
            checkTakeover();
        }
        refreshOnSotfRequest();
        float scaledAmount = amount * engine.getTimeMult().getModifiedValue();
        for (CyberwarfareCycle cycle : cycles) {
            cycle.tickTargetSearch(amount);
            advanceCycle(engine, cycle, scaledAmount);
        }
    }

    private void checkTakeover() {
        cycles.removeIf(cycle -> takeover.handsBack(cycle.attack()));
        for (CyberwarfareAttack attack : takeover.takeOver(this::wantsToRun)) {
            cycles.add(new CyberwarfareCycle(attack, ownerShip, magnitude(COOLDOWN_PERCENT_KEY)));
        }
    }

    void refreshOnSotfRequest() {
        boolean runsSotfAttack = false;
        for (CyberwarfareCycle cycle : cycles) {
            runsSotfAttack |= CyberwarfareTakeover.SOTF_ATTACKS.contains(cycle.attack());
        }
        if (!runsSotfAttack || !CyberwarfareTakeover.consumeCooldownRefresh(ownerShip)) {
            return;
        }
        for (CyberwarfareCycle cycle : cycles) {
            if (CyberwarfareTakeover.SOTF_ATTACKS.contains(cycle.attack())) {
                cycle.makeReady();
            }
        }
    }

    boolean wantsToRun(CyberwarfareAttack attack) {
        if (runs(attack)) {
            return false;
        }
        boolean fighterOverride = attack == CyberwarfareAttack.FIGHTER_OVERRIDE;
        for (String key : fighterOverride ? FIGHTER_OVERRIDE_MODIFIER_KEYS : SHIP_INTRUSION_MODIFIER_KEYS) {
            if (magnitude(key) > 0f) {
                return true;
            }
        }
        if (fighterOverride) {
            return false;
        }
        List<PartDisableWatch.Reaction> reactions = ownerShip.getListeners(PartDisableWatch.Reaction.class);
        return reactions != null && !reactions.isEmpty();
    }

    private boolean runs(CyberwarfareAttack attack) {
        for (CyberwarfareCycle cycle : cycles) {
            if (cycle.attack() == attack) {
                return true;
            }
        }
        return false;
    }

    private void advanceCycle(CombatEngineAPI engine, CyberwarfareCycle cycle, float scaledAmount) {
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        if (!flux.isOverloaded()) {
            cycle.countDown(scaledAmount);
        }
        CyberwarfareAttack attack = cycle.attack();
        boolean playerShip = ownerShip == engine.getPlayerShip();
        float range = IntrusionHack.range(ownerShip, magnitude(RANGE_PERCENT_KEY));
        float cooldownReducedPercent = magnitude(COOLDOWN_PERCENT_KEY);
        ShipAPI playerTarget = playerShip ? ownerShip.getShipTarget() : null;
        CyberwarfareCycle.TargetState targetState = targetState(attack, playerTarget, range);
        if (playerShip) {
            cycle.showStatus(ownerShip, targetState);
        }
        if (attack.ringVisualKey() != null) {
            CyberwarfareTakeover.updateRing(ownerShip, attack, cycle.chargedShare(ownerShip, cooldownReducedPercent), cycle.ready(), playerShip);
        }
        if (attack == CyberwarfareAttack.SHIP_INTRUSION) {
            CyberwarfareTakeover.updateRangeCircle(ownerShip, range);
        }
        if (!cycle.ready() || ownerShip.isPhased() || flux.isOverloadedOrVenting()) {
            return;
        }
        ShipAPI target = null;
        if (playerShip) {
            target = targetState == CyberwarfareCycle.TargetState.NONE ? playerTarget : null;
        } else if (cycle.targetSearchDue()) {
            target = findTarget(attack, range);
            cycle.searchAgainIn(target == null ? TARGET_SEARCH_SECONDS : 0f);
        }
        if (target == null) {
            return;
        }
        if (attack.intrusion()) {
            intrude(attack, target, range, cycle.penetration(ownerShip));
        } else {
            FighterOverride.execute(ownerShip, target);
        }
        cycle.restart(ownerShip, cooldownReducedPercent);
    }

    private ShipAPI findTarget(CyberwarfareAttack attack, float range) {
        return attack.intrusion() ? IntrusionTargeting.findTarget(ownerShip, range, candidate -> canAttack(attack, candidate))
                : FighterOverride.findTarget(ownerShip, range);
    }

    private boolean canAttack(CyberwarfareAttack attack, ShipAPI target) {
        if (!attack.intrusion()) {
            return FighterOverride.isValidTarget(ownerShip, target);
        }
        return !bouncedOffIce.contains(target) && IntrusionTargeting.isValidTarget(ownerShip, target, attack.profile());
    }

    private CyberwarfareCycle.TargetState targetState(CyberwarfareAttack attack, ShipAPI playerTarget, float range) {
        if (playerTarget == null) {
            return CyberwarfareCycle.TargetState.NONE;
        }
        if (!canAttack(attack, playerTarget)) {
            return CyberwarfareCycle.TargetState.INVALID;
        }
        return Misc.getDistance(ownerShip.getLocation(), playerTarget.getLocation()) > range
                ? CyberwarfareCycle.TargetState.OUT_OF_RANGE : CyberwarfareCycle.TargetState.NONE;
    }

    private void intrude(CyberwarfareAttack attack, ShipAPI primaryTarget, float range, float penetration) {
        float strengthMult = 1f + magnitude(STRENGTH_PERCENT_KEY) / 100f;
        if (backlashedFrom(attack, primaryTarget, strengthMult, penetration)) {
            return;
        }
        int chainTargets = Math.round(magnitude(CHAIN_TARGETS_KEY));
        if (chainTargets <= 0) {
            return;
        }
        List<ShipAPI> candidates = CombatQueries.shipsWithin(primaryTarget.getLocation(), range * CHAIN_RANGE_SHARE,
                other -> other != primaryTarget && canAttack(attack, other));
        for (ShipAPI chained : new ArrayList<>(CombatQueries.nearestFirst(candidates, primaryTarget.getLocation(), chainTargets))) {
            if (backlashedFrom(attack, chained, strengthMult, penetration)) {
                return;
            }
        }
    }

    private boolean backlashedFrom(CyberwarfareAttack attack, ShipAPI target, float strengthMult, float penetration) {
        IntrusionHack.Outcome outcome = IntrusionHack.execute(ownerShip, target, attack.profile(), strengthMult, penetration);
        if (outcome == null) {
            return false;
        }
        if (outcome.blockedByIce()) {
            bouncedOffIce.add(target);
            return true;
        }
        addHackFlux(target);
        recordHack(target);
        float turnSeconds = magnitude(TURN_TOWARD_SECONDS_KEY);
        if (turnSeconds > 0f) {
            IntrusionTurnToward.start(target, ownerShip, turnSeconds);
        }
        if (outcome.disabledParts() > 0) {
            PartDisableWatch.reportDisabledBy(ownerShip, target);
        }
        return false;
    }

    private void addHackFlux(ShipAPI target) {
        float percent = magnitude(HARD_FLUX_PERCENT_KEY);
        FluxTrackerAPI targetFlux = target.getFluxTracker();
        FluxTrackerAPI ownFlux = ownerShip.getFluxTracker();
        if (percent > 0f && targetFlux != null && ownFlux != null) {
            targetFlux.increaseFlux(ownFlux.getMaxFlux() * percent / 100f, true);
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
                for (CyberwarfareCycle cycle : cycles) {
                    cycle.makeReady();
                }
            }
        }
    }
}
