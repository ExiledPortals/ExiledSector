package exiledsector.testkit.paper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class PaperBattle {

    private static final int FIRST = 0;
    private static final int SECOND = 1;
    private static final float HIGH_FLUX_LEVEL = 0.9f;
    private static final float DOCKING_DISTANCE = 50f;
    private static final float FULL_HARD_FLUX_SLOWDOWN_LEVEL = 0.5f;
    private static final float PHASED_MIN_SPEED_SHARE = 0.33f;
    private static final float BEAM_TICK_TOLERANCE = 1e-4f;
    private static final float VENT_BLOCKING_COOLDOWN_SECONDS = 2f;
    private static final float MIN_CLOSING_SPEED = 1f;

    private final PaperTactics tactics;
    private final List<PaperCombatant> combatants = new ArrayList<>();
    private final List<PaperMissile> missiles = new ArrayList<>();
    private final PaperSideTally[] tallies = {new PaperSideTally(), new PaperSideTally()};
    private final float[] edges = new float[2];
    private float elapsed;

    private PaperBattle(PaperTactics tactics) {
        this.tactics = tactics;
    }

    public static PaperBattleResult fight(List<PaperShip> firstFleet, List<PaperShip> secondFleet) {
        return fight(firstFleet, secondFleet, PaperTactics.DEFAULT);
    }

    public static PaperBattleResult fight(List<PaperShip> firstFleet, List<PaperShip> secondFleet, PaperTactics tactics) {
        PaperBattle battle = new PaperBattle(tactics);
        battle.deploy(firstFleet, secondFleet);
        boolean decided = battle.run();
        battle.countDamagedSurvivors();
        return new PaperBattleResult(battle.tallies[FIRST], battle.tallies[SECOND], battle.elapsed, !decided);
    }

    private void deploy(List<PaperShip> firstFleet, List<PaperShip> secondFleet) {
        float opening = 0f;
        for (List<PaperShip> fleet : List.of(firstFleet, secondFleet)) {
            for (PaperShip ship : fleet) {
                opening = Math.max(opening, PaperCombatant.threatRangeOf(ship));
            }
        }
        opening += tactics.openingMargin();
        edges[FIRST] = -tactics.retreatDepth();
        edges[SECOND] = opening + tactics.retreatDepth();
        deploySide(firstFleet, FIRST, 0f);
        deploySide(secondFleet, SECOND, opening);
    }

    private void deploySide(List<PaperShip> fleet, int side, float x) {
        float centreSlot = (fleet.size() - 1) / 2f;
        for (int slot = 0; slot < fleet.size(); slot++) {
            PaperShip ship = fleet.get(slot);
            PaperCombatant combatant = new PaperCombatant(ship, side, null, null, tallies[side], tactics);
            combatant.x = x;
            combatant.lateral = (slot - centreSlot) * tactics.formationSpacing();
            tallies[side].deployed(ship.deploymentPoints());
            combatants.add(combatant);
            for (PaperWing wing : ship.wings()) {
                PaperWingState wingState = new PaperWingState(wing, combatant);
                combatant.wings.add(wingState);
                for (int index = 0; index < wing.fighters(); index++) {
                    launch(wingState);
                }
            }
        }
    }

    private void launch(PaperWingState wingState) {
        PaperCombatant carrier = wingState.carrier;
        PaperCombatant fighter = new PaperCombatant(wingState.wing.fighter(), carrier.side, carrier, wingState, carrier.tally, tactics);
        fighter.x = carrier.x;
        wingState.fighters.add(fighter);
        combatants.add(fighter);
    }

    private boolean run() {
        float step = tactics.stepSeconds();
        while (elapsed < tactics.timeLimitSeconds()) {
            if (shipsOf(FIRST).isEmpty() || shipsOf(SECOND).isEmpty()) {
                return true;
            }
            assignTargets();
            move(step);
            assessThreats();
            decideStates();
            fire(step);
            advanceMissiles(step);
            advanceFlux(step);
            advanceWings(step);
            recordHistory();
            removeDestroyed();
            elapsed += step;
        }
        return shipsOf(FIRST).isEmpty() || shipsOf(SECOND).isEmpty();
    }

    private List<PaperCombatant> shipsOf(int side) {
        List<PaperCombatant> ships = new ArrayList<>();
        for (PaperCombatant combatant : combatants) {
            if (combatant.side == side && !combatant.fighter() && combatant.alive()) {
                ships.add(combatant);
            }
        }
        return ships;
    }

    private void assignTargets() {
        for (PaperCombatant combatant : combatants) {
            if (combatant.fighter() && combatant.carrierAlive()) {
                combatant.target = combatant.carrier.target;
            } else {
                combatant.target = nearestEnemyShip(combatant, Float.MAX_VALUE);
            }
        }
    }

    private PaperCombatant nearestEnemyShip(PaperCombatant from, float range) {
        return nearestEnemyShip(from.side, from.x, range);
    }

    private PaperCombatant nearestEnemyShip(int side, float x, float range) {
        PaperCombatant nearest = null;
        float nearestDistance = Float.MAX_VALUE;
        for (PaperCombatant other : combatants) {
            if (other.side != side && !other.fighter() && other.alive()) {
                float distance = Math.abs(other.x - x);
                if (distance <= range && distance < nearestDistance) {
                    nearest = other;
                    nearestDistance = distance;
                }
            }
        }
        return nearest;
    }

    private void assessThreats() {
        for (PaperCombatant combatant : combatants) {
            combatant.threatened = false;
            combatant.shieldHits = 0;
            combatant.hitsTaken = 0;
            combatant.damageTakenThisStep = 0f;
            combatant.firedAtShip = false;
        }
        for (PaperCombatant attacker : combatants) {
            if (attacker.threatRange <= 0f || attacker.returning) {
                continue;
            }
            for (PaperCombatant defender : combatants) {
                if (defender.side != attacker.side && !defender.threatened && attacker.distanceTo(defender) <= attacker.threatRange
                        && (!attacker.fighter() || attacker.target == defender)) {
                    defender.threatened = true;
                }
            }
        }
        for (PaperMissile missile : missiles) {
            missile.target.threatened = true;
        }
    }

    private void decideStates() {
        float step = tactics.stepSeconds();
        for (PaperCombatant combatant : combatants) {
            if (combatant.ship.phase() != null) {
                decidePhase(combatant);
            }
            if (!combatant.fighter()) {
                decideBackOff(combatant, step);
                decideVent(combatant);
            }
            combatant.shieldUp = combatant.ship.shield() != null && combatant.threatened && !combatant.overloaded() && !combatant.venting
                    && !combatant.phased && !combatant.flux.atMax() && !dropsShieldsToBleed(combatant, step);
        }
    }

    private boolean dropsShieldsToBleed(PaperCombatant combatant, float step) {
        if (combatant.fighter() || combatant.ship.phase() != null) {
            return false;
        }
        boolean hardFluxNotFalling = combatant.hardFluxLevel() > PaperRules.SHIELD_DROP_MIN_HARD_FLUX_LEVEL
                && combatant.hardFluxLevels.changePerSample() / step > -PaperRules.SHIELD_DROP_HARD_FLUX_FALL_PER_SECOND;
        boolean fluxToShed = hardFluxNotFalling || !combatant.shieldUp && combatant.flux.level() > PaperRules.SHIELD_DROP_MIN_FLUX_LEVEL;
        boolean pullingAway = combatant.backingOffSeconds >= PaperRules.SHIELD_DROP_BACK_OFF_SHARE * PaperRules.AI_HISTORY_SECONDS
                || combatant.enemyDistances.changePerSample() / step > PaperRules.SHIELD_DROP_OPENING_SPEED;
        float tolerableDamagePerSecond = combatant.hull
                * (PaperRules.SHIELD_DROP_DAMAGE_SHARE + combatant.armour.armourFraction() * PaperRules.SHIELD_DROP_ARMOURED_DAMAGE_SHARE);
        boolean unharmed = !combatant.hitLastStep && !missileInbound(combatant)
                && combatant.damageTaken.sum() / PaperRules.AI_HISTORY_SECONDS <= tolerableDamagePerSecond;
        return fluxToShed && pullingAway && unharmed;
    }

    private boolean missileInbound(PaperCombatant combatant) {
        for (PaperMissile missile : missiles) {
            if (!missile.gone && missile.target == combatant) {
                return true;
            }
        }
        return false;
    }

    private void decidePhase(PaperCombatant combatant) {
        boolean weaponReady = weaponReadyToFire(combatant);
        if (combatant.phased) {
            if (!combatant.threatened || weaponReady) {
                combatant.phased = false;
                combatant.phaseCooldownLeft = combatant.ship.phase().cooldownSeconds();
            }
        } else if (combatant.phaseCooldownLeft <= 0f && combatant.threatened && !weaponReady && !combatant.overloaded() && !combatant.venting
                && combatant.flux.tryHard(combatant.ship.phase().activationCost())) {
            combatant.phased = true;
            combatant.shieldUp = false;
        }
    }

    private boolean weaponReadyToFire(PaperCombatant combatant) {
        for (PaperWeaponState weaponState : combatant.weapons) {
            PaperWeapon weapon = weaponState.weapon;
            if (weapon.aim().ships() && weaponState.stage == PaperWeaponState.Stage.READY && weaponState.hasAmmoFor(roundsPerShot(weapon))
                    && combatant.target != null && combatant.distanceTo(combatant.target) <= weapon.range() && !holdsFire(combatant, weapon, combatant.target)) {
                return true;
            }
        }
        return false;
    }

    private static void decideBackOff(PaperCombatant combatant, float step) {
        combatant.highFluxSeconds = combatant.flux.level() > PaperRules.BACK_OFF_FLUX_LEVEL ? combatant.highFluxSeconds + step : 0f;
        combatant.backingOff = combatant.highFluxSeconds > PaperRules.BACK_OFF_AFTER_SECONDS
                && combatant.hardFluxLevel() > PaperRules.BACK_OFF_HARD_FLUX_LEVEL;
        combatant.nonEssentialOff = combatant.backingOff;
        combatant.backingOffSeconds = combatant.backingOff ? combatant.backingOffSeconds + step : 0f;
    }

    private void decideVent(PaperCombatant combatant) {
        if (combatant.venting || combatant.overloaded() || combatant.ventRate() <= 0f || combatant.flux.level() <= PaperRules.VENT_MIN_FLUX_LEVEL
                || weaponBlocksVent(combatant)) {
            return;
        }
        float safeSeconds = secondsUntilInDanger(combatant);
        boolean safeForTheVent = safeSeconds > combatant.secondsToVent()
                && (combatant.ship.size() != PaperHullSize.FRIGATE || safeSeconds > PaperRules.FRIGATE_VENT_SAFE_SECONDS);
        if (!safeForTheVent) {
            return;
        }
        if (combatant.phased) {
            boolean phaseVent = combatant.hardFluxLevel() > PaperRules.PHASE_VENT_HARD_FLUX_LEVEL
                    && combatant.backingOffSeconds >= PaperRules.SHIELD_DROP_BACK_OFF_SHARE * PaperRules.AI_HISTORY_SECONDS;
            if (!phaseVent) {
                return;
            }
            combatant.phased = false;
            combatant.phaseCooldownLeft = combatant.ship.phase().cooldownSeconds();
        }
        combatant.venting = true;
        combatant.shieldUp = false;
        combatant.disabledSeconds = 0f;
    }

    private static boolean weaponBlocksVent(PaperCombatant combatant) {
        for (PaperWeaponState weaponState : combatant.weapons) {
            if (weaponState.stage == PaperWeaponState.Stage.BURST || weaponState.stage == PaperWeaponState.Stage.ACTIVE) {
                return true;
            }
            boolean firing = weaponState.stage != PaperWeaponState.Stage.READY
                    && (weaponState.stage != PaperWeaponState.Stage.COOLDOWN || weaponState.stageLeft < VENT_BLOCKING_COOLDOWN_SECONDS);
            if (firing && combatant.highFluxSeconds <= PaperRules.BACK_OFF_AFTER_SECONDS) {
                return true;
            }
        }
        return false;
    }

    private float secondsUntilInDanger(PaperCombatant combatant) {
        if (missileInbound(combatant)) {
            return 0f;
        }
        float soonest = Float.MAX_VALUE;
        for (PaperCombatant other : combatants) {
            if (other.side == combatant.side || !other.alive() || other.threatRange <= 0f) {
                continue;
            }
            float gap = combatant.distanceTo(other) - other.threatRange;
            if (gap <= 0f) {
                return 0f;
            }
            soonest = Math.min(soonest, gap / Math.max(MIN_CLOSING_SPEED, speedOf(other)));
        }
        return soonest;
    }

    private void move(float step) {
        for (PaperCombatant combatant : combatants) {
            if (combatant.fighter()) {
                moveFighter(combatant, step);
            } else {
                moveShip(combatant, step);
            }
        }
    }

    private float speedOf(PaperCombatant combatant) {
        float speed = combatant.ship.mobility().speed();
        if (!combatant.fighter() && combatant.zeroFluxSeconds > PaperRules.ZERO_FLUX_BOOST_DELAY_SECONDS) {
            speed += combatant.ship.mobility().zeroFluxBoost();
        }
        if (combatant.phased) {
            float hardLevel = combatant.flux.capacity() <= 0f ? 0f : combatant.flux.hard() / combatant.flux.capacity();
            float slowdown = Math.min(1f, hardLevel / FULL_HARD_FLUX_SLOWDOWN_LEVEL);
            speed *= (PHASED_MIN_SPEED_SHARE + (1f - PHASED_MIN_SPEED_SHARE) * (1f - slowdown)) * combatant.timeMult();
        }
        return speed;
    }

    private void moveShip(PaperCombatant combatant, float step) {
        PaperCombatant nearest = combatant.target;
        if (nearest == null) {
            return;
        }
        float wanted = combatant.backingOff ? backOffDistance(combatant) : combatant.engagementRange;
        float distance = combatant.distanceTo(nearest);
        float towardEnemy = Math.signum(nearest.x - combatant.x);
        if (towardEnemy == 0f) {
            towardEnemy = combatant.side == FIRST ? 1f : -1f;
        }
        float travel = speedOf(combatant) * step;
        if (distance > wanted) {
            combatant.x += towardEnemy * Math.min(travel, distance - wanted);
        } else if (distance < wanted) {
            combatant.x -= towardEnemy * Math.min(travel, wanted - distance);
            combatant.x = combatant.side == FIRST ? Math.max(edges[FIRST], combatant.x) : Math.min(edges[SECOND], combatant.x);
        }
    }

    private float backOffDistance(PaperCombatant combatant) {
        float reach = 0f;
        for (PaperCombatant other : combatants) {
            if (other.side != combatant.side && !other.fighter() && other.alive()) {
                reach = Math.max(reach, other.threatRange);
            }
        }
        return reach + tactics.backOffMargin();
    }

    private void moveFighter(PaperCombatant fighter, float step) {
        PaperCombatant carrier = fighter.carrier;
        float travel = speedOf(fighter) * step;
        if (!fighter.carrierAlive()) {
            fighter.returning = false;
            if (fighter.target != null) {
                approach(fighter, fighter.target.x, travel, fighter.engagementRange);
            }
            return;
        }
        if (fighter.returning) {
            approach(fighter, carrier.x, travel, 0f);
            if (fighter.distanceTo(carrier) <= DOCKING_DISTANCE) {
                fighter.rearmLeft -= step;
                if (fighter.rearmLeft <= 0f) {
                    fighter.weapons.forEach(PaperWeaponState::refill);
                    fighter.returning = false;
                }
            }
            return;
        }
        if (fighter.weapons.stream().anyMatch(PaperWeaponState::outOfAmmoForGood)
                && fighter.weapons.stream().filter(state -> state.weapon.ammo().limited() && !state.weapon.ammo().regenerates())
                .allMatch(PaperWeaponState::outOfAmmoForGood)) {
            fighter.returning = true;
            fighter.rearmLeft = PaperRules.FIGHTER_REARM_SECONDS;
            return;
        }
        PaperCombatant target = fighter.target;
        if (target == null || carrier.distanceTo(target) > fighter.wing.wing.range()) {
            approach(fighter, carrier.x, travel, 0f);
            return;
        }
        approach(fighter, target.x, travel, fighter.engagementRange);
    }

    private static void approach(PaperCombatant mover, float destination, float travel, float stopShort) {
        float gap = Math.abs(destination - mover.x) - stopShort;
        if (gap > 0f) {
            mover.x += Math.signum(destination - mover.x) * Math.min(travel, gap);
        }
    }

    private void fire(float step) {
        for (PaperCombatant combatant : firingOrder()) {
            for (PaperWeaponState weaponState : combatant.weapons) {
                advanceWeapon(combatant, weaponState, step);
            }
            if (combatant.firedAtShip && !combatant.threatened && !combatant.fighter()) {
                combatant.tally.rangeEdge(step);
            }
        }
    }

    private List<PaperCombatant> firingOrder() {
        List<List<PaperCombatant>> bySide = List.of(new ArrayList<>(), new ArrayList<>());
        for (PaperCombatant combatant : combatants) {
            if (combatant.alive()) {
                bySide.get(combatant.side).add(combatant);
            }
        }
        List<PaperCombatant> order = new ArrayList<>();
        int longest = Math.max(bySide.get(FIRST).size(), bySide.get(SECOND).size());
        for (int index = 0; index < longest; index++) {
            for (List<PaperCombatant> side : bySide) {
                if (index < side.size()) {
                    order.add(side.get(index));
                }
            }
        }
        return order;
    }

    private void advanceWeapon(PaperCombatant combatant, PaperWeaponState weaponState, float step) {
        weaponState.regenerate(step * combatant.timeMult());
        if (weaponState.weapon.firing() instanceof PaperWeapon.Beam beam) {
            fireBeam(combatant, weaponState, beam, step);
            return;
        }
        float time = combatant.weaponsFrozen() ? 0f : step * combatant.timeMult();
        while (true) {
            if (weaponState.stage == PaperWeaponState.Stage.READY) {
                if (!combatant.canFire() || !startBurst(combatant, weaponState)) {
                    return;
                }
                continue;
            }
            if (weaponState.stage == PaperWeaponState.Stage.ACTIVE) {
                float activeTime = Math.min(time, weaponState.stageLeft);
                tickBurstBeam(combatant, weaponState, activeTime);
                weaponState.stageLeft -= activeTime;
                time -= activeTime;
                if (weaponState.stageLeft > 0f) {
                    return;
                }
                deliverBurstBeamTick(combatant, weaponState, weaponState.beamClock);
                weaponState.beamClock = 0f;
                finishStage(combatant, weaponState);
                continue;
            }
            float scale = weaponState.timeScale();
            float needed = scale <= 0f ? Float.MAX_VALUE : weaponState.stageLeft / scale;
            if (needed > time) {
                weaponState.stageLeft -= time * scale;
                return;
            }
            time -= needed;
            weaponState.stageLeft = 0f;
            finishStage(combatant, weaponState);
        }
    }

    private boolean startBurst(PaperCombatant combatant, PaperWeaponState weaponState) {
        PaperWeapon weapon = weaponState.weapon;
        Object target = chooseTarget(combatant, weapon);
        if (target == null || holdsFire(combatant, weapon, target) || !weaponState.hasAmmoFor(roundsPerShot(weapon))) {
            return false;
        }
        if (weapon.firing() instanceof PaperWeapon.Projectile projectile) {
            if (!combatant.flux.trySoft(projectile.fluxPerBurst())) {
                return false;
            }
            weaponState.shotsLeft = projectile.burstSize();
            weaponState.stage = PaperWeaponState.Stage.CHARGING;
            weaponState.stageLeft = projectile.chargeTime();
            return true;
        }
        PaperWeapon.BurstBeam burstBeam = (PaperWeapon.BurstBeam) weapon.firing();
        if (!combatant.flux.trySoft(burstBeam.fluxPerBurst())) {
            return false;
        }
        weaponState.spend(1);
        weaponState.stage = PaperWeaponState.Stage.ACTIVE;
        weaponState.stageLeft = burstBeam.activeSeconds();
        weaponState.beamClock = 0f;
        weaponState.activeElapsed = 0f;
        return true;
    }

    private void tickBurstBeam(PaperCombatant combatant, PaperWeaponState weaponState, float seconds) {
        weaponState.beamClock += seconds;
        while (weaponState.beamClock >= PaperRules.BEAM_TICK_SECONDS - BEAM_TICK_TOLERANCE) {
            weaponState.beamClock = Math.max(0f, weaponState.beamClock - PaperRules.BEAM_TICK_SECONDS);
            deliverBurstBeamTick(combatant, weaponState, PaperRules.BEAM_TICK_SECONDS);
        }
    }

    private void deliverBurstBeamTick(PaperCombatant combatant, PaperWeaponState weaponState, float seconds) {
        if (seconds <= 0f) {
            return;
        }
        PaperWeapon.BurstBeam burstBeam = (PaperWeapon.BurstBeam) weaponState.weapon.firing();
        float intensity = burstBeam.intensityAt(weaponState.activeElapsed + seconds / 2f);
        weaponState.activeElapsed += seconds;
        if (intensity <= 0f || !combatant.canFire()) {
            return;
        }
        Object target = chooseTarget(combatant, weaponState.weapon);
        if (target != null) {
            float damagePerSecond = burstBeam.damagePerSecond() * intensity;
            deliver(combatant, weaponState.weapon, target, damagePerSecond * seconds, damagePerSecond);
        }
    }

    private void finishStage(PaperCombatant combatant, PaperWeaponState weaponState) {
        switch (weaponState.stage) {
            case CHARGING, BURST -> fireShot(combatant, weaponState);
            case ACTIVE -> {
                weaponState.stage = PaperWeaponState.Stage.COOLDOWN;
                weaponState.stageLeft = ((PaperWeapon.BurstBeam) weaponState.weapon.firing()).cooldown();
            }
            default -> weaponState.stage = PaperWeaponState.Stage.READY;
        }
    }

    private void fireShot(PaperCombatant combatant, PaperWeaponState weaponState) {
        PaperWeapon weapon = weaponState.weapon;
        PaperWeapon.Projectile projectile = (PaperWeapon.Projectile) weapon.firing();
        int rounds = projectile.projectilesPerShot();
        boolean fires = combatant.canFire() && weaponState.hasAmmoFor(rounds);
        if (fires) {
            weaponState.spend(rounds);
            Object target = chooseTarget(combatant, weapon);
            for (int round = 0; round < rounds && target != null; round++) {
                deliver(combatant, weapon, target, projectile.damagePerProjectile(), projectile.damagePerProjectile());
            }
            weaponState.shotsLeft--;
        }
        if (fires && weaponState.shotsLeft > 0) {
            weaponState.stage = PaperWeaponState.Stage.BURST;
            weaponState.stageLeft = projectile.burstDelay();
        } else {
            weaponState.stage = PaperWeaponState.Stage.COOLDOWN;
            weaponState.stageLeft = Math.max(projectile.refireDelay(), PaperRules.MIN_REFIRE_DELAY);
        }
    }

    private void fireBeam(PaperCombatant combatant, PaperWeaponState weaponState, PaperWeapon.Beam beam, float step) {
        PaperWeapon weapon = weaponState.weapon;
        Object target = combatant.canFire() ? chooseTarget(combatant, weapon) : null;
        if (target == null || holdsFire(combatant, weapon, target)) {
            weaponState.beamClock = 0f;
            return;
        }
        weaponState.beamClock += step * combatant.timeMult();
        while (weaponState.beamClock >= PaperRules.BEAM_TICK_SECONDS - BEAM_TICK_TOLERANCE) {
            weaponState.beamClock = Math.max(0f, weaponState.beamClock - PaperRules.BEAM_TICK_SECONDS);
            Object tickTarget = chooseTarget(combatant, weapon);
            if (tickTarget == null || !combatant.flux.trySoft(beam.fluxPerSecond() * PaperRules.BEAM_TICK_SECONDS)) {
                weaponState.beamClock = 0f;
                return;
            }
            deliver(combatant, weapon, tickTarget, beam.damagePerSecond() * PaperRules.BEAM_TICK_SECONDS, beam.damagePerSecond());
        }
    }

    private static boolean holdsFire(PaperCombatant combatant, PaperWeapon weapon, Object target) {
        float cost = weapon.fluxPerShot();
        if (cost <= 0f || weapon.aim().pointDefense()) {
            return false;
        }
        float capacity = combatant.flux.capacity();
        float margin = PaperRules.FIRE_FLUX_MARGIN;
        if (cost + margin > capacity && cost <= capacity) {
            margin = (capacity - cost) / 2f;
        }
        if (cost + margin > capacity - combatant.flux.current()) {
            return true;
        }
        if (combatant.target == null && combatant.flux.level() >= PaperRules.NO_TARGET_AUTOFIRE_FLUX_LEVEL) {
            return true;
        }
        if (combatant.nonEssentialOff && weapon.fluxPerSecond() >= combatant.ship.flux().dissipation() * PaperRules.ESSENTIAL_FLUX_SHARE_OF_DISSIPATION) {
            return true;
        }
        return target instanceof PaperCombatant victim && inefficientAgainst(combatant, weapon, victim);
    }

    private static boolean inefficientAgainst(PaperCombatant shooter, PaperWeapon weapon, PaperCombatant victim) {
        PaperShip.Shield shield = victim.ship.shield();
        if (weapon.firesWhenInefficient() || shield == null || !victim.shieldUp) {
            return false;
        }
        float victimFluxPerDamage = shield.fluxPerDamage() * victim.ship.taken().shieldDamage() * weapon.damageType().shieldMult();
        float fluxLevel = shooter.flux.level();
        return victimFluxPerDamage < PaperRules.INEFFICIENT_FLUX_RATIO * weapon.fluxPerDamage()
                && victim.flux.level() - PaperRules.INEFFICIENT_TARGET_FLUX_LEAD < fluxLevel && fluxLevel > PaperRules.INEFFICIENT_HOLD_FLUX_LEVEL
                && shooter.hardFluxLevel() + PaperRules.INEFFICIENT_SOFT_FLUX_MARGIN < fluxLevel;
    }

    private static int roundsPerShot(PaperWeapon weapon) {
        return weapon.firing() instanceof PaperWeapon.Projectile projectile ? projectile.projectilesPerShot() : 1;
    }

    private Object chooseTarget(PaperCombatant combatant, PaperWeapon weapon) {
        PaperAim aim = weapon.aim();
        if (aim.missiles()) {
            PaperMissile missile = missiles.stream().filter(candidate -> !candidate.gone && candidate.target.side == combatant.side
                    && Math.abs(candidate.x - combatant.x) <= weapon.range()).min(Comparator.comparingDouble(PaperMissile::distanceToTarget)).orElse(null);
            if (missile != null) {
                return missile;
            }
        }
        if (aim.fighters()) {
            PaperCombatant fighter = null;
            for (PaperCombatant candidate : combatants) {
                if (candidate.side != combatant.side && candidate.fighter() && candidate.alive() && combatant.distanceTo(candidate) <= weapon.range()
                        && (fighter == null || candidate.hull < fighter.hull)) {
                    fighter = candidate;
                }
            }
            if (fighter != null) {
                return fighter;
            }
        }
        if (!aim.ships()) {
            return null;
        }
        PaperCombatant target = combatant.target;
        if (target != null && target.alive() && combatant.distanceTo(target) <= weapon.range()) {
            return target;
        }
        return combatant.fighter() ? null : nearestEnemyShip(combatant, weapon.range());
    }

    private void deliver(PaperCombatant shooter, PaperWeapon weapon, Object target, float damage, float hitStrength) {
        float critical = weapon.critical().expectedDamageMult();
        if (target instanceof PaperMissile missile) {
            missile.hitpoints -= damage * critical * shooter.ship.dealt().toMissiles();
            if (missile.hitpoints <= 0f && !missile.gone) {
                missile.gone = true;
                if (weapon.aim().pointDefense()) {
                    shooter.tally.pointDefenseKill();
                }
            }
            return;
        }
        PaperCombatant victim = (PaperCombatant) target;
        if (!victim.fighter()) {
            shooter.firedAtShip = true;
        }
        if (weapon.guided()) {
            int submunitions = Math.max(1, weapon.missile().submunitions());
            PaperHit hit = new PaperHit(weapon.damageType(), damage * critical / submunitions, hitStrength / submunitions, false, true);
            missiles.add(new PaperMissile(shooter, weapon, hit, victim));
            return;
        }
        boolean wasAlive = victim.alive();
        PaperDamage.apply(shooter, victim, new PaperHit(weapon.damageType(), damage * critical, hitStrength, weapon.beam(), false));
        if (wasAlive && victim.fighter() && victim.hull <= 0f && weapon.aim().pointDefense()) {
            shooter.tally.pointDefenseKill();
        }
    }

    private void advanceMissiles(float step) {
        for (PaperMissile missile : new ArrayList<>(missiles)) {
            if (missile.gone) {
                continue;
            }
            missile.flightLeft -= step;
            if (missile.flightLeft <= 0f) {
                missile.gone = true;
                continue;
            }
            if (!missile.target.alive()) {
                PaperCombatant retarget = nearestEnemyShip(missile.shooter.side, missile.x, missile.reachLeft());
                if (retarget == null) {
                    missile.gone = true;
                    continue;
                }
                missile.target = retarget;
            }
            float travel = missile.weapon.missile().speed() * step;
            if (missile.distanceToTarget() <= travel) {
                missile.x = missile.target.x;
                if (missile.target.phased) {
                    continue;
                }
                missile.gone = true;
                for (int submunition = 0; submunition < Math.max(1, missile.weapon.missile().submunitions()); submunition++) {
                    PaperDamage.apply(missile.shooter, missile.target, missile.hit);
                }
            } else {
                missile.x += Math.signum(missile.target.x - missile.x) * travel;
            }
        }
        missiles.removeIf(missile -> missile.gone);
    }

    private void advanceFlux(float step) {
        for (PaperCombatant combatant : combatants) {
            if (!combatant.alive()) {
                continue;
            }
            float shipStep = step * combatant.timeMult();
            PaperShip.Flux fluxSpec = combatant.ship.flux();
            boolean disabled = combatant.overloaded() || combatant.venting;
            if (disabled) {
                combatant.disabledSeconds += step;
            }
            if (combatant.overloaded()) {
                combatant.flux.dissipate(fluxSpec.dissipation() * PaperRules.OVERLOAD_DISSIPATION_MULT * step, false, 0f, true);
                combatant.overloadLeft -= step;
            } else if (combatant.venting) {
                combatant.flux.vent(combatant.ventRate() * step);
                combatant.venting = combatant.flux.current() > 0f;
            } else {
                payUpkeep(combatant, shipStep);
                combatant.flux.dissipate(fluxSpec.dissipation() * shipStep, combatant.shieldUp, fluxSpec.hardDissipationWithShield(), !combatant.phased);
            }
            boolean atZeroFlux = combatant.flux.level() <= combatant.ship.mobility().zeroFluxLevel();
            combatant.zeroFluxSeconds = !disabled && atZeroFlux ? combatant.zeroFluxSeconds + step : 0f;
            if (!combatant.phased && combatant.phaseCooldownLeft > 0f) {
                combatant.phaseCooldownLeft -= step;
            }
            if (!combatant.fighter() && combatant.flux.level() >= HIGH_FLUX_LEVEL) {
                combatant.tally.highFlux(step);
            }
        }
    }

    static void payUpkeep(PaperCombatant combatant, float shipStep) {
        PaperShip.Shield shield = combatant.ship.shield();
        float unhitShare = Math.max(0f, 1f - combatant.shieldHits * PaperRules.FRAME_SECONDS / shipStep);
        if (combatant.shieldUp && shield != null && !combatant.flux.trySoft(shield.upkeepPerSecond() * shipStep * unhitShare)) {
            combatant.shieldUp = false;
        }
        PaperShip.Phase phase = combatant.ship.phase();
        if (combatant.phased && phase != null && !combatant.flux.tryHard(phase.upkeepPerSecond() * shipStep)) {
            combatant.phased = false;
            combatant.phaseCooldownLeft = phase.cooldownSeconds();
        }
    }

    private void advanceWings(float step) {
        for (PaperCombatant carrier : new ArrayList<>(combatants)) {
            if (carrier.fighter() || carrier.wings.isEmpty() || !carrier.alive()) {
                continue;
            }
            float sharedRate = sharedReplacementRate(carrier);
            boolean baysWorking = !carrier.overloaded() && !carrier.venting;
            for (PaperWingState wingState : carrier.wings) {
                wingState.fighters.removeIf(fighter -> !fighter.alive());
                if (wingState.advanceReplacement(step, sharedRate, baysWorking)) {
                    launch(wingState);
                }
            }
        }
    }

    private static float sharedReplacementRate(PaperCombatant carrier) {
        float total = 0f;
        for (PaperWingState wingState : carrier.wings) {
            total += wingState.replacementRate;
        }
        return Math.max(PaperRules.MIN_FIGHTER_REPLACEMENT_RATE, total / carrier.wings.size());
    }

    private void recordHistory() {
        for (PaperCombatant combatant : combatants) {
            if (combatant.fighter() || !combatant.alive()) {
                continue;
            }
            combatant.hitLastStep = combatant.hitsTaken > 0;
            combatant.hardFluxLevels.add(combatant.hardFluxLevel());
            PaperCombatant nearest = nearestEnemyShip(combatant, Float.MAX_VALUE);
            combatant.enemyDistances.add(nearest == null ? 0f : combatant.distanceTo(nearest));
            combatant.damageTaken.add(combatant.damageTakenThisStep);
        }
    }

    private void removeDestroyed() {
        for (PaperCombatant combatant : combatants) {
            if (combatant.alive() && combatant.hull <= 0f) {
                combatant.destroyed = true;
                if (!combatant.fighter()) {
                    combatant.tally.lost(combatant.ship.deploymentPoints(), true);
                }
            }
        }
        combatants.removeIf(combatant -> !combatant.alive());
    }

    private void countDamagedSurvivors() {
        for (PaperCombatant combatant : combatants) {
            if (combatant.alive() && !combatant.fighter()) {
                float hullLost = 1f - Math.max(0f, combatant.hull) / combatant.ship.structure().hitpoints();
                combatant.tally.lost(combatant.ship.deploymentPoints() * hullLost, false);
            }
        }
    }
}
