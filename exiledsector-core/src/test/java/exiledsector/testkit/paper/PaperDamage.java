package exiledsector.testkit.paper;

public final class PaperDamage {

    private PaperDamage() {
    }

    static void apply(PaperCombatant shooter, PaperCombatant target, PaperHit hit) {
        if (target.destroyed || target.phased) {
            return;
        }
        PaperShip.Dealt dealt = shooter.ship.dealt();
        float sizeMult = dealt.toSize(target.ship.size());
        float damage = hit.damage() * sizeMult;
        float hitStrength = hit.hitStrength() * sizeMult;
        target.hitsTaken++;
        if (target.shieldCovers(shooter)) {
            hitShield(shooter, target, hit, damage);
        } else {
            hitArmour(shooter, target, hit, damage, hitStrength);
        }
    }

    private static void hitShield(PaperCombatant shooter, PaperCombatant target, PaperHit hit, float damage) {
        PaperShip.Taken taken = target.ship.taken();
        PaperShip.Shield shield = target.ship.shield();
        float shieldDamage = damage * taken.shieldPath().mult(hit.type(), hit.beam(), hit.missile()) * shooter.ship.dealt().toShields()
                * hit.type().shieldMult() * taken.shieldDamage();
        float fluxAdded = shieldDamage * shield.fluxPerDamage();
        target.shieldHits++;
        target.damageTakenThisStep += shieldDamage;
        shooter.tally.dealt(hit.type(), PaperSideTally.Layer.SHIELD, shieldDamage);
        boolean hardFlux = !hit.beam() || shooter.ship.dealt().beamsHardFlux();
        float excess = target.flux.addShieldHit(fluxAdded, hardFlux, shield.softFluxConversion());
        if (excess > 0f && !target.overloaded() && !target.venting) {
            target.startOverload(excess);
        }
    }

    private static void hitArmour(PaperCombatant shooter, PaperCombatant target, PaperHit hit, float damage, float fullHitStrength) {
        PaperShip.Taken taken = target.ship.taken();
        PaperShip.Structure structure = target.ship.structure();
        float pathMult = taken.hullPath().mult(hit.type(), hit.beam(), hit.missile());
        float armourMult = hit.type().armourMult() * taken.armourDamage()
                * (hit.type() == PaperDamageType.KINETIC ? taken.kineticArmourDamage() : 1f);
        float armourDamage = damage * pathMult * armourMult;
        float hitStrength = fullHitStrength * pathMult * armourMult * (hit.beam() ? PaperRules.BEAM_HIT_STRENGTH_MULT : 1f);
        if (hitStrength == 0f) {
            return;
        }
        PaperArmourGrid grid = target.armour;
        int column = grid.nextHitColumn();
        int row = grid.frontRow();
        float armour = structure.effectiveArmour().applyTo(grid.armourAround(column, row));
        armour = Math.max(0f, Math.max(armour, structure.armourRating() * structure.minArmourFraction()));
        hitStrength = Math.max(PaperRules.MIN_HIT_STRENGTH, shooter.ship.dealt().hitStrength().applyTo(hitStrength));
        float afterArmour = armourDamage * (1f - reduction(armour, hitStrength, structure.maxArmourReduction()));
        float overflow = grid.spread(column, row, afterArmour);
        float hullFactor = hit.type().hullMult() / armourMult * taken.hullDamage();
        float hullDamage = overflow * hullFactor * shooter.ship.dealt().toHull();
        shooter.tally.dealt(hit.type(), PaperSideTally.Layer.ARMOUR, afterArmour - overflow);
        shooter.tally.dealt(hit.type(), PaperSideTally.Layer.HULL, hullDamage);
        target.damageTakenThisStep += afterArmour - overflow + hullDamage;
        target.hull -= hullDamage;
    }

    public static float reduction(float armour, float hitStrength, float maxReduction) {
        return Math.min(armour / (armour + hitStrength), maxReduction);
    }
}
