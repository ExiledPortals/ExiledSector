package exiledsector.testkit.paper;

import java.util.ArrayList;
import java.util.List;

final class TestPaperShips {

    static final PaperShip.ArmourShape MEDIUM_SHAPE = new PaperShip.ArmourShape(150f, 150f, 75f, 75f);

    private String name = "ship";
    private PaperHullSize size = PaperHullSize.CRUISER;
    private float deploymentPoints = 10f;
    private float hitpoints = 1000f;
    private float armourRating = 300f;
    private float fluxCapacity = 1000f;
    private float dissipation = 100f;
    private float hardDissipationWithShield;
    private PaperShip.Shield shield;
    private PaperShip.Phase phase;
    private PaperShip.Taken taken = PaperShip.Taken.NONE;
    private float speed = 50f;
    private final List<PaperWeapon> weapons = new ArrayList<>();
    private final List<PaperWing> wings = new ArrayList<>();

    static TestPaperShips ship(String name) {
        TestPaperShips builder = new TestPaperShips();
        builder.name = name;
        return builder;
    }

    TestPaperShips size(PaperHullSize hullSize) {
        size = hullSize;
        return this;
    }

    TestPaperShips points(float points) {
        deploymentPoints = points;
        return this;
    }

    TestPaperShips hull(float value) {
        hitpoints = value;
        return this;
    }

    TestPaperShips armour(float rating) {
        armourRating = rating;
        return this;
    }

    TestPaperShips flux(float capacity, float dissipationPerSecond) {
        fluxCapacity = capacity;
        dissipation = dissipationPerSecond;
        return this;
    }

    TestPaperShips hardDissipationWithShield(float share) {
        hardDissipationWithShield = share;
        return this;
    }

    TestPaperShips shield(float arc, float fluxPerDamage, float upkeep) {
        shield = new PaperShip.Shield(true, arc, fluxPerDamage, upkeep, 0f);
        return this;
    }

    TestPaperShips frontShield(float arc, float fluxPerDamage, float upkeep) {
        shield = new PaperShip.Shield(false, arc, fluxPerDamage, upkeep, 0f);
        return this;
    }

    TestPaperShips phase(float activationCost, float upkeepPerSecond) {
        phase = new PaperShip.Phase(activationCost, upkeepPerSecond, PaperRules.PHASE_COOLDOWN_SECONDS, PaperRules.PHASE_TIME_MULT);
        return this;
    }

    TestPaperShips taken(PaperShip.Taken damageTaken) {
        taken = damageTaken;
        return this;
    }

    TestPaperShips speed(float value) {
        speed = value;
        return this;
    }

    TestPaperShips weapon(PaperWeapon weapon) {
        weapons.add(weapon);
        return this;
    }

    TestPaperShips wing(PaperWing wing) {
        wings.add(wing);
        return this;
    }

    PaperShip build() {
        PaperShip.Structure structure = new PaperShip.Structure(hitpoints, armourRating, MEDIUM_SHAPE, PaperBonus.NONE, PaperRules.MIN_ARMOUR_FRACTION,
                PaperRules.MAX_ARMOUR_DAMAGE_REDUCTION);
        PaperShip.Flux fluxSpec = new PaperShip.Flux(fluxCapacity, dissipation, hardDissipationWithShield, 1f, PaperBonus.NONE);
        return new PaperShip(name, name, size, deploymentPoints, structure, taken, PaperShip.Dealt.NONE, fluxSpec, shield, phase,
                new PaperShip.Mobility(speed, 0f, 0f), List.copyOf(weapons), List.copyOf(wings));
    }

    static PaperWeapon gun(PaperDamageType type, float damage, float refireDelay, float flux, float range) {
        PaperWeapon.Projectile firing = new PaperWeapon.Projectile(damage, 1, 1, 0f, 0f, refireDelay, flux);
        return new PaperWeapon("gun", PaperWeaponType.BALLISTIC, type, PaperAim.SHIPS, firing, range, PaperWeapon.Ammo.UNLIMITED, 1f, null,
                PaperWeapon.Critical.NONE, false);
    }

    static PaperWeapon withAmmo(PaperWeapon weapon, PaperWeapon.Ammo ammo) {
        return new PaperWeapon(weapon.id(), weapon.type(), weapon.damageType(), weapon.aim(), weapon.firing(), weapon.range(), ammo, weapon.rofMult(),
                weapon.missile(), weapon.critical(), weapon.firesWhenInefficient());
    }

    static PaperWeapon withRof(PaperWeapon weapon, float rofMult) {
        return new PaperWeapon(weapon.id(), weapon.type(), weapon.damageType(), weapon.aim(), weapon.firing(), weapon.range(), weapon.ammo(), rofMult,
                weapon.missile(), weapon.critical(), weapon.firesWhenInefficient());
    }

    static PaperWeapon aimed(PaperWeapon weapon, PaperAim aim) {
        return new PaperWeapon(weapon.id(), weapon.type(), weapon.damageType(), aim, weapon.firing(), weapon.range(), weapon.ammo(), weapon.rofMult(),
                weapon.missile(), weapon.critical(), weapon.firesWhenInefficient());
    }

    static PaperWeapon beam(float damagePerSecond, float fluxPerSecond, float range) {
        return new PaperWeapon("beam", PaperWeaponType.ENERGY, PaperDamageType.ENERGY, PaperAim.SHIPS, new PaperWeapon.Beam(damagePerSecond, fluxPerSecond),
                range, PaperWeapon.Ammo.UNLIMITED, 1f, null, PaperWeapon.Critical.NONE, false);
    }

    static PaperWeapon missileLauncher(float damage, float hitpoints, float speed, float range, int ammo) {
        return missileLauncher(damage, new PaperWeapon.Missile(hitpoints, speed, 2f * range / speed, 1), range, ammo);
    }

    static PaperWeapon missileLauncher(float damage, PaperWeapon.Missile missile, float range, int ammo) {
        PaperWeapon.Projectile firing = new PaperWeapon.Projectile(damage, 1, 1, 0f, 0f, 1f, 0f);
        return new PaperWeapon("missile", PaperWeaponType.MISSILE, PaperDamageType.HIGH_EXPLOSIVE, PaperAim.SHIPS, firing, range,
                new PaperWeapon.Ammo(ammo, 0f, 1), 1f, missile, PaperWeapon.Critical.NONE, false);
    }
}
