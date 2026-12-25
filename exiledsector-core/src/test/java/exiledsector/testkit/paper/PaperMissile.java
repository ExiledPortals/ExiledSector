package exiledsector.testkit.paper;

final class PaperMissile {

    final PaperCombatant shooter;
    final PaperWeapon weapon;
    final PaperHit hit;
    PaperCombatant target;
    float x;
    float hitpoints;
    float flightLeft;
    boolean gone;

    PaperMissile(PaperCombatant shooter, PaperWeapon weapon, PaperHit hit, PaperCombatant target) {
        this.shooter = shooter;
        this.weapon = weapon;
        this.hit = hit;
        this.target = target;
        this.x = shooter.x;
        this.hitpoints = weapon.missile().hitpoints();
        this.flightLeft = weapon.missile().flightSeconds();
    }

    float reachLeft() {
        return flightLeft * weapon.missile().speed();
    }

    float distanceToTarget() {
        return Math.abs(target.x - x);
    }
}
