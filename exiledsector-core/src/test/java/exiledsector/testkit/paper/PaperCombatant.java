package exiledsector.testkit.paper;

import java.util.ArrayList;
import java.util.List;

final class PaperCombatant {

    private static final float GOLDEN_ANGLE_DEGREES = 137.50776f;
    private static final float HALF_TURN_DEGREES = 180f;
    private static final float FULL_TURN_DEGREES = 360f;

    final PaperShip ship;
    final int side;
    final PaperCombatant carrier;
    final PaperWingState wing;
    final PaperArmourGrid armour;
    final PaperFlux flux;
    final List<PaperWeaponState> weapons = new ArrayList<>();
    final List<PaperWingState> wings = new ArrayList<>();
    final float engagementRange;
    final float threatRange;
    final PaperSideTally tally;
    final PaperHistory hardFluxLevels;
    final PaperHistory enemyDistances;
    final PaperHistory damageTaken;
    float x;
    float lateral;
    float attackBearing;
    int fightersLaunched;
    float hull;
    boolean shieldUp;
    int shieldHits;
    int hitsTaken;
    float damageTakenThisStep;
    boolean hitLastStep;
    float highFluxSeconds;
    float backingOffSeconds;
    float zeroFluxSeconds;
    boolean nonEssentialOff;
    boolean venting;
    boolean phased;
    boolean backingOff;
    boolean returning;
    boolean threatened;
    boolean destroyed;
    boolean firedAtShip;
    float overloadLeft;
    float disabledSeconds;
    float phaseCooldownLeft;
    float rearmLeft;
    PaperCombatant target;

    PaperCombatant(PaperShip ship, int side, PaperCombatant carrier, PaperWingState wing, PaperSideTally tally, PaperTactics tactics) {
        this.ship = ship;
        this.side = side;
        this.carrier = carrier;
        this.wing = wing;
        this.tally = tally;
        this.armour = new PaperArmourGrid(ship.structure().armourRating(), ship.structure().armourShape());
        this.flux = new PaperFlux(ship.flux().capacity());
        this.hull = ship.structure().hitpoints();
        for (PaperWeapon weapon : ship.weapons()) {
            weapons.add(new PaperWeaponState(weapon));
        }
        this.threatRange = threatRangeOf(ship);
        this.engagementRange = engagementRangeOf(ship, tactics);
        int historyLength = Math.round(PaperRules.AI_HISTORY_SECONDS / tactics.stepSeconds()) + 1;
        this.hardFluxLevels = new PaperHistory(historyLength);
        this.enemyDistances = new PaperHistory(historyLength);
        this.damageTaken = new PaperHistory(historyLength);
        if (carrier != null) {
            lateral = carrier.lateral;
            attackBearing = (carrier.fightersLaunched++ * GOLDEN_ANGLE_DEGREES) % FULL_TURN_DEGREES - HALF_TURN_DEGREES;
        }
    }

    static float threatRangeOf(PaperShip ship) {
        float range = 0f;
        for (PaperWeapon weapon : ship.weapons()) {
            if (weapon.aim().ships()) {
                range = Math.max(range, weapon.range());
            }
        }
        return range;
    }

    static float engagementRangeOf(PaperShip ship, PaperTactics tactics) {
        List<PaperWeapon> shipWeapons = ship.weapons().stream().filter(weapon -> weapon.aim().ships()).toList();
        float gunDps = 0f;
        for (PaperWeapon weapon : shipWeapons) {
            gunDps += weapon.nominalDps();
        }
        float gunRange = 0f;
        if (ship.fighter()) {
            gunRange = shipWeapons.stream().map(PaperWeapon::range).min(Float::compare).orElse(0f);
        } else if (gunDps > 0f) {
            List<PaperWeapon> longestFirst = new ArrayList<>(shipWeapons);
            longestFirst.sort((first, second) -> Float.compare(second.range(), first.range()));
            float reached = 0f;
            for (PaperWeapon weapon : longestFirst) {
                reached += weapon.nominalDps();
                gunRange = weapon.range();
                if (reached >= tactics.engagementDpsShare() * gunDps) {
                    break;
                }
            }
        }
        float wingDps = 0f;
        for (PaperWing wing : ship.wings()) {
            wingDps += wing.fighters() * wing.fighter().nominalDps();
        }
        return wingDps > gunDps ? Math.max(gunRange, tactics.carrierStandoff()) : gunRange;
    }

    boolean fighter() {
        return ship.fighter();
    }

    boolean alive() {
        return !destroyed;
    }

    boolean overloaded() {
        return overloadLeft > 0f;
    }

    boolean weaponsFrozen() {
        return (overloaded() || venting) && disabledSeconds < PaperRules.WEAPON_FREEZE_SECONDS;
    }

    boolean canFire() {
        return !destroyed && !overloaded() && !venting && !phased && !returning;
    }

    boolean carrierAlive() {
        return carrier != null && carrier.alive();
    }

    float hardFluxLevel() {
        return flux.capacity() <= 0f ? 0f : flux.hard() / flux.capacity();
    }

    float ventRate() {
        return ship.flux().dissipation() * PaperRules.VENT_DISSIPATION_MULT * ship.flux().ventRateMult();
    }

    float secondsToVent() {
        float dissipation = Math.max(1f, ship.flux().dissipation());
        return Math.min(flux.current() / ventRate(), flux.current() / dissipation);
    }

    boolean shieldCovers(PaperCombatant attacker) {
        PaperShip.Shield shield = ship.shield();
        return shieldUp && shield != null && (shield.omni() || Math.abs(bearingOf(attacker)) <= shield.arc() / 2f);
    }

    float bearingOf(PaperCombatant attacker) {
        if (attacker.fighter()) {
            return attacker.attackBearing;
        }
        if (attacker.x == x && attacker.lateral == lateral) {
            return 0f;
        }
        double facing = target != null && target.alive() ? Math.atan2(target.lateral - lateral, target.x - x) : side == 0 ? 0d : Math.PI;
        double towardAttacker = Math.atan2(attacker.lateral - lateral, attacker.x - x);
        double bearing = Math.toDegrees(towardAttacker - facing);
        while (bearing > HALF_TURN_DEGREES) {
            bearing -= FULL_TURN_DEGREES;
        }
        while (bearing <= -HALF_TURN_DEGREES) {
            bearing += FULL_TURN_DEGREES;
        }
        return (float) bearing;
    }

    float timeMult() {
        return phased ? ship.phase().timeMult() : 1f;
    }

    float distanceTo(PaperCombatant other) {
        return Math.abs(x - other.x);
    }

    void startOverload(float excessFlux) {
        float baseSeconds = ship.size().baseOverloadSeconds();
        if (excessFlux > 0f) {
            baseSeconds = Math.min(baseSeconds + excessFlux / PaperRules.OVERLOAD_EXCESS_FLUX_PER_SECOND, PaperRules.MAX_OVERLOAD_BASE_SECONDS);
        }
        overloadLeft = ship.flux().overloadTime().applyTo(baseSeconds);
        disabledSeconds = 0f;
        shieldUp = false;
        venting = false;
        tally.overloaded();
    }
}
