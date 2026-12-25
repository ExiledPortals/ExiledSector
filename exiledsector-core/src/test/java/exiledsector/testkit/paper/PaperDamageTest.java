package exiledsector.testkit.paper;

import org.junit.jupiter.api.Test;

import static exiledsector.testkit.paper.TestPaperShips.ship;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperDamageTest {

    private static final float TOLERANCE = 0.01f;
    private static final int FIRST_HIT_COLUMN = new PaperArmourGrid(300f, TestPaperShips.MEDIUM_SHAPE).nextHitColumn();

    private static PaperCombatant combatant(PaperShip paperShip) {
        return new PaperCombatant(paperShip, 0, null, null, new PaperSideTally(), PaperTactics.DEFAULT);
    }

    private static PaperCombatant shooter() {
        return combatant(ship("shooter").build());
    }

    @Test
    void armourOfAFullPatternEqualsTheRating() {
        PaperArmourGrid grid = new PaperArmourGrid(300f, TestPaperShips.MEDIUM_SHAPE);

        assertEquals(20f, grid.maxCellArmour(), TOLERANCE);
        assertEquals(14, grid.columns());
        assertEquals(14, grid.rows());
        assertEquals(300f, grid.armourAround(5, 5), TOLERANCE);
    }

    @Test
    void cellSizeFollowsTheSpriteHeightWithinItsBounds() {
        PaperArmourGrid smallSprite = new PaperArmourGrid(100f, new PaperShip.ArmourShape(30f, 30f, 15f, 15f));
        PaperArmourGrid largeSprite = new PaperArmourGrid(100f, new PaperShip.ArmourShape(600f, 600f, 300f, 300f));

        assertEquals(2 * (1 + 2), smallSprite.rows());
        assertEquals(2 * (10 + 2), largeSprite.rows());
    }

    @Test
    void highExplosiveDoublesBothDamageAndHitStrengthAgainstArmour() {
        PaperCombatant target = combatant(ship("target").build());

        PaperDamage.apply(shooter(), target, new PaperHit(PaperDamageType.HIGH_EXPLOSIVE, 100f, 100f, false, false));

        float afterArmour = 200f * (1f - 300f / 500f);
        assertEquals(1000f, target.hull, TOLERANCE);
        assertEquals(20f - afterArmour / 15f, target.armour.cell(FIRST_HIT_COLUMN, target.armour.frontRow()), TOLERANCE);
        assertEquals(20f - afterArmour / 30f, target.armour.cell(FIRST_HIT_COLUMN + 2, target.armour.frontRow()), TOLERANCE);
    }

    @Test
    void strippedArmourStillCountsItsMinimumFractionAndHullTakesTheTypeShare() {
        PaperCombatant target = combatant(ship("target").armour(300f).build());
        stripArmour(target);

        PaperDamage.apply(shooter(), target, new PaperHit(PaperDamageType.HIGH_EXPLOSIVE, 100f, 100f, false, false));

        float minimumArmour = 300f * PaperRules.MIN_ARMOUR_FRACTION;
        float afterArmour = 200f * (1f - minimumArmour / (minimumArmour + 200f));
        assertEquals(1000f - afterArmour / 2f, target.hull, TOLERANCE);
    }

    @Test
    void armourReductionIsCappedAtItsMaximum() {
        PaperCombatant target = combatant(ship("target").build());

        PaperDamage.apply(shooter(), target, new PaperHit(PaperDamageType.FRAGMENTATION, 10f, 10f, false, false));

        float afterArmour = 2.5f * (1f - PaperRules.MAX_ARMOUR_DAMAGE_REDUCTION);
        assertEquals(20f - afterArmour / 15f, target.armour.cell(FIRST_HIT_COLUMN, target.armour.frontRow()), 0.0001f);
    }

    @Test
    void beamsHitArmourAtHalfTheirHitStrength() {
        PaperCombatant target = combatant(ship("target").armour(600f).build());

        PaperDamage.apply(shooter(), target, new PaperHit(PaperDamageType.ENERGY, 100f, 1000f, true, false));

        float afterArmour = 100f * (1f - 600f / 1100f);
        assertEquals(40f - afterArmour / 15f, target.armour.cell(FIRST_HIT_COLUMN, target.armour.frontRow()), TOLERANCE);
    }

    @Test
    void kineticHitsOnShieldsAddHardFluxAtTwiceTheDamage() {
        PaperCombatant target = combatant(ship("target").shield(360f, 0.8f, 0f).build());
        target.shieldUp = true;

        PaperDamage.apply(shooter(), target, new PaperHit(PaperDamageType.KINETIC, 100f, 100f, false, false));

        assertEquals(160f, target.flux.current(), TOLERANCE);
        assertEquals(160f, target.flux.hard(), TOLERANCE);
        assertEquals(1000f, target.hull, TOLERANCE);
    }

    @Test
    void beamHitsOnShieldsAddSoftFlux() {
        PaperCombatant target = combatant(ship("target").shield(360f, 1f, 0f).build());
        target.shieldUp = true;

        PaperDamage.apply(shooter(), target, new PaperHit(PaperDamageType.ENERGY, 50f, 50f, true, false));

        assertEquals(50f, target.flux.current(), TOLERANCE);
        assertEquals(0f, target.flux.hard(), TOLERANCE);
    }

    @Test
    void frontShieldsBlockOnlyAttackersInsideTheirArcAroundTheFacing() {
        PaperCombatant target = combatant(ship("target").armour(0f).frontShield(90f, 1f, 0f).build());
        target.shieldUp = true;
        target.target = shooterAt(1000f, 0f);

        PaperDamage.apply(shooterAt(1000f, 0f), target, new PaperHit(PaperDamageType.ENERGY, 100f, 100f, false, false));
        PaperDamage.apply(shooterAt(1000f, 1500f), target, new PaperHit(PaperDamageType.ENERGY, 100f, 100f, false, false));

        assertEquals(100f, target.flux.current(), TOLERANCE);
        assertTrue(target.hull < 1000f);
    }

    @Test
    void omniShieldsBlockAttackersFromEveryBearing() {
        PaperCombatant target = combatant(ship("target").armour(0f).shield(90f, 1f, 0f).build());
        target.shieldUp = true;
        target.target = shooterAt(1000f, 0f);

        PaperDamage.apply(shooterAt(-1000f, 1500f), target, new PaperHit(PaperDamageType.ENERGY, 100f, 100f, false, false));

        assertEquals(100f, target.flux.current(), TOLERANCE);
        assertEquals(1000f, target.hull, TOLERANCE);
    }

    private static PaperCombatant shooterAt(float x, float lateral) {
        PaperCombatant shooter = shooter();
        shooter.x = x;
        shooter.lateral = lateral;
        return shooter;
    }

    @Test
    void overflowingTheShieldOverloadsForTheBaseTimePlusTheExcess() {
        PaperCombatant target = combatant(ship("target").size(PaperHullSize.FRIGATE).shield(360f, 1f, 0f).build());
        target.shieldUp = true;
        target.flux.trySoft(950f);

        PaperDamage.apply(shooter(), target, new PaperHit(PaperDamageType.KINETIC, 100f, 100f, false, false));

        assertEquals(4f + 150f / 25f, target.overloadLeft, TOLERANCE);
        assertEquals(1, target.tally.overloads());
    }

    @Test
    void overloadsFromLargeExcessStopAtTheirCap() {
        PaperCombatant target = combatant(ship("target").size(PaperHullSize.FRIGATE).shield(360f, 1f, 0f).build());
        target.shieldUp = true;

        PaperDamage.apply(shooter(), target, new PaperHit(PaperDamageType.KINETIC, 2000f, 2000f, false, false));

        assertEquals(PaperRules.MAX_OVERLOAD_BASE_SECONDS, target.overloadLeft, TOLERANCE);
    }

    @Test
    void phasedShipsTakeNoDamage() {
        PaperCombatant target = combatant(ship("target").phase(100f, 10f).build());
        target.phased = true;

        PaperDamage.apply(shooter(), target, new PaperHit(PaperDamageType.HIGH_EXPLOSIVE, 5000f, 5000f, false, false));

        assertEquals(1000f, target.hull, TOLERANCE);
    }

    @Test
    void hullDamageTakenScalesWhatPassesTheArmour() {
        PaperShip.Taken halfHull = new PaperShip.Taken(1f, 1f, 1f, 0.5f, PaperShip.SourceTaken.NONE, PaperShip.SourceTaken.NONE);
        PaperCombatant target = combatant(ship("target").armour(0f).taken(halfHull).build());

        PaperDamage.apply(shooter(), target, new PaperHit(PaperDamageType.ENERGY, 100f, 100f, false, false));

        float patternArmour = 9f * PaperRules.MIN_CELL_ARMOUR + 12f * PaperRules.MIN_CELL_ARMOUR / 2f;
        float afterArmour = 100f * (1f - patternArmour / (patternArmour + 100f));
        float absorbedByCells = 21f * PaperRules.MIN_CELL_ARMOUR;
        assertEquals(1000f - (afterArmour - absorbedByCells) * 0.5f, target.hull, TOLERANCE);
    }

    private static void stripArmour(PaperCombatant target) {
        PaperArmourGrid grid = target.armour;
        for (int column = 0; column < grid.columns(); column++) {
            for (int row = 0; row < grid.rows(); row++) {
                grid.spread(column, row, 1_000_000f);
            }
        }
    }
    @Test
    void armourHitsFavourTheMiddleColumns() {
        PaperArmourGrid grid = new PaperArmourGrid(300f, TestPaperShips.MEDIUM_SHAPE);
        int[] hitsByColumn = new int[grid.columns()];
        for (int hit = 0; hit < 1000; hit++) {
            hitsByColumn[grid.nextHitColumn()]++;
        }
        int middle = grid.columns() / 2;
        int edge = PaperRules.GRID_MARGIN_CELLS;

        assertTrue(hitsByColumn[middle] > 2 * hitsByColumn[edge], () -> "middle " + hitsByColumn[middle] + ", edge " + hitsByColumn[edge]);
        assertEquals(0, hitsByColumn[0]);
    }
}
