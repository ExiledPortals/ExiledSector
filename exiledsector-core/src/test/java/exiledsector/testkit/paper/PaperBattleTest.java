package exiledsector.testkit.paper;

import java.util.List;

import org.junit.jupiter.api.Test;

import static exiledsector.testkit.paper.TestPaperShips.gun;
import static exiledsector.testkit.paper.TestPaperShips.ship;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperBattleTest {

    private static PaperShip brawler(String name, float damagePerShot) {
        return ship(name).hull(1000f).armour(100f).flux(1000f, 100f).speed(100f)
                .weapon(gun(PaperDamageType.ENERGY, damagePerShot, 0.5f, 50f, 600f)).build();
    }

    private static PaperShip shieldedTarget() {
        return ship("target").armour(0f).flux(1_000_000f, 0f).shield(360f, 1f, 0f).speed(0f).build();
    }

    @Test
    void projectileWeaponsDealTheirNominalDamageOverTime() {
        PaperShip shooter = ship("shooter").speed(1000f).weapon(gun(PaperDamageType.ENERGY, 100f, 1f, 0f, 1000f)).build();

        PaperBattleResult result = PaperBattle.fight(List.of(shooter), List.of(shieldedTarget()), PaperTactics.DEFAULT.withTimeLimit(100f));

        assertEquals(100f * 99.4f, result.first().damage(PaperSideTally.Layer.SHIELD), 100f);
        assertTrue(result.timedOut());
    }

    @Test
    void rateOfFireShortensTheRealCycle() {
        PaperShip shooter = ship("shooter").speed(1000f).weapon(TestPaperShips.withRof(gun(PaperDamageType.ENERGY, 100f, 1f, 0f, 1000f), 2f)).build();

        PaperBattleResult result = PaperBattle.fight(List.of(shooter), List.of(shieldedTarget()), PaperTactics.DEFAULT.withTimeLimit(100f));

        assertEquals(200f * 99.4f, result.first().damage(PaperSideTally.Layer.SHIELD), 200f);
    }

    @Test
    void beamsDealTheirDamagePerSecondContinuously() {
        PaperShip shooter = ship("shooter").speed(1000f).weapon(TestPaperShips.beam(100f, 0f, 1000f)).build();

        PaperBattleResult result = PaperBattle.fight(List.of(shooter), List.of(shieldedTarget()), PaperTactics.DEFAULT.withTimeLimit(100f));

        assertEquals(100f * 99.4f, result.first().damage(PaperSideTally.Layer.SHIELD), 100f);
    }

    @Test
    void pointDefenseShootsDownIncomingMissiles() {
        PaperShip launcher = ship("launcher").speed(1000f).weapon(TestPaperShips.missileLauncher(500f, 100f, 100f, 1000f, 1)).build();
        PaperWeapon pointDefense = TestPaperShips.aimed(gun(PaperDamageType.FRAGMENTATION, 50f, 0.25f, 0f, 500f), PaperAim.POINT_DEFENSE_ONLY);
        PaperShip defended = ship("defended").speed(0f).weapon(pointDefense).build();
        PaperShip undefended = ship("undefended").speed(0f).build();

        PaperBattleResult defendedResult = PaperBattle.fight(List.of(launcher), List.of(defended), PaperTactics.DEFAULT.withTimeLimit(30f));
        PaperBattleResult undefendedResult = PaperBattle.fight(List.of(launcher), List.of(undefended), PaperTactics.DEFAULT.withTimeLimit(30f));

        assertEquals(1, defendedResult.second().pointDefenseKills());
        assertEquals(0f, defendedResult.first().totalDamage());
        assertTrue(undefendedResult.first().totalDamage() > 0f);
    }

    @Test
    void phaseShipsAvoidDamageUntilTheirFluxRunsOut() {
        PaperShip shooter = ship("shooter").speed(1000f).weapon(gun(PaperDamageType.ENERGY, 100f, 1f, 0f, 1000f)).build();
        PaperShip phaseShip = ship("phase").speed(0f).phase(100f, 10f).build();

        PaperBattleResult shortFight = PaperBattle.fight(List.of(shooter), List.of(phaseShip), PaperTactics.DEFAULT.withTimeLimit(20f));
        PaperBattleResult longFight = PaperBattle.fight(List.of(shooter), List.of(phaseShip), PaperTactics.DEFAULT.withTimeLimit(60f));

        assertEquals(0f, shortFight.first().totalDamage());
        assertTrue(longFight.first().totalDamage() > 0f);
    }

    @Test
    void mirroredFleetsTrade() {
        List<PaperShip> fleet = List.of(brawler("a", 50f), brawler("b", 50f), brawler("c", 50f));

        PaperBattleResult result = PaperBattle.fight(fleet, fleet);

        assertEquals(PaperBattleResult.EVEN_SCORE, result.firstScore(), 0.05f);
    }

    @Test
    void theLargerFleetWins() {
        PaperBattleResult result = PaperBattle.fight(List.of(brawler("a", 50f), brawler("b", 50f), brawler("c", 50f)),
                List.of(brawler("d", 50f), brawler("e", 50f)));

        assertTrue(result.firstScore() > PaperBattleResult.EVEN_SCORE);
        assertFalse(result.timedOut());
    }

    @Test
    void battlesAreDeterministic() {
        List<PaperShip> first = List.of(brawler("a", 50f), brawler("b", 60f));
        List<PaperShip> second = List.of(brawler("c", 55f), brawler("d", 55f));

        PaperBattleResult once = PaperBattle.fight(first, second);
        PaperBattleResult again = PaperBattle.fight(first, second);

        assertEquals(once.firstScore(), again.firstScore());
        assertEquals(once.seconds(), again.seconds());
    }

    @Test
    void fleetsScaleByRepeatingTheirShips() {
        List<PaperShip> fleet = List.of(brawler("a", 50f), ship("b").points(5f).build());

        List<PaperShip> scaled = PaperFleets.scaledTo(fleet, 30f);

        assertEquals(30f, PaperFleets.deploymentPoints(scaled));
        assertEquals("a#2", scaled.get(2).name());
    }

    @Test
    void mirroredFleetsBreakEvenAtEqualPoints() {
        List<PaperShip> fleet = List.of(brawler("a", 50f), brawler("b", 50f), brawler("c", 50f), brawler("d", 50f));

        PaperPowerSearch.BreakEven breakEven = PaperPowerSearch.breakEven(fleet, fleet, PaperTactics.DEFAULT);

        assertEquals(1f, breakEven.pointRatio(), 0.2f);
    }

    @Test
    void weakerShipsNeedMorePointsToBreakEven() {
        List<PaperShip> strong = List.of(brawler("a", 80f), brawler("b", 80f), brawler("c", 80f), brawler("d", 80f));
        List<PaperShip> weak = List.of(brawler("e", 50f), brawler("f", 50f), brawler("g", 50f), brawler("h", 50f));

        PaperPowerSearch.BreakEven breakEven = PaperPowerSearch.breakEven(weak, strong, PaperTactics.DEFAULT);

        assertTrue(breakEven.pointRatio() > 1.2f, () -> "ratio " + breakEven.pointRatio());
    }
    @Test
    void burstBeamsTickTheirWholeBurstDamage() {
        PaperWeapon.BurstBeam firing = new PaperWeapon.BurstBeam(100f, 0.3f, 1f, 0.3f, 1.4f, false, 0f);
        PaperWeapon burstBeam = new PaperWeapon("burst_beam", PaperWeaponType.ENERGY, PaperDamageType.ENERGY, PaperAim.SHIPS, firing, 1000f,
                PaperWeapon.Ammo.UNLIMITED, 1f, null, PaperWeapon.Critical.NONE, false);
        PaperShip shooter = ship("shooter").speed(1000f).weapon(burstBeam).build();

        PaperBattleResult result = PaperBattle.fight(List.of(shooter), List.of(shieldedTarget()), PaperTactics.DEFAULT.withTimeLimit(100f));

        assertEquals(burstBeam.nominalDps() * 99.4f, result.first().damage(PaperSideTally.Layer.SHIELD), firing.damagePerBurst());
    }

    @Test
    void submunitionsHitArmourOneByOne() {
        PaperShip oneWarhead = ship("one").speed(1000f).weapon(TestPaperShips.missileLauncher(600f, new PaperWeapon.Missile(100f, 500f, 10f, 1),
                1000f, 1)).build();
        PaperShip sixWarheads = ship("six").speed(1000f).weapon(TestPaperShips.missileLauncher(600f, new PaperWeapon.Missile(100f, 500f, 10f, 6),
                1000f, 1)).build();
        PaperShip armoured = ship("armoured").armour(300f).hull(100_000f).speed(0f).build();

        float oneHullDamage = PaperBattle.fight(List.of(oneWarhead), List.of(armoured), PaperTactics.DEFAULT.withTimeLimit(30f)).first()
                .damage(PaperSideTally.Layer.HULL);
        float sixHullDamage = PaperBattle.fight(List.of(sixWarheads), List.of(armoured), PaperTactics.DEFAULT.withTimeLimit(30f)).first()
                .damage(PaperSideTally.Layer.HULL);

        assertTrue(sixHullDamage < oneHullDamage, () -> "six " + sixHullDamage + ", one " + oneHullDamage);
    }

    @Test
    void missilesFallShortWhenTheirFlightTimeRunsOut() {
        PaperShip shortFlight = ship("short").speed(0f).weapon(TestPaperShips.missileLauncher(500f, new PaperWeapon.Missile(100f, 100f, 1f, 1),
                1000f, 1)).build();
        PaperShip target = ship("target").speed(100f).build();

        PaperBattleResult result = PaperBattle.fight(List.of(shortFlight), List.of(target), PaperTactics.DEFAULT.withTimeLimit(60f));

        assertEquals(0f, result.first().totalDamage());
    }

    @Test
    void shieldUpkeepIsWaivedOnlyForTheFramesTheShieldIsHit() {
        PaperCombatant shielded = new PaperCombatant(ship("shielded").flux(1000f, 0f).shield(360f, 1f, 100f).build(), 0, null, null,
                new PaperSideTally(), PaperTactics.DEFAULT);
        shielded.shieldUp = true;
        shielded.shieldHits = 3;

        PaperBattle.payUpkeep(shielded, 0.2f);

        assertEquals(100f * (0.2f - 3f * PaperRules.FRAME_SECONDS), shielded.flux.current(), 0.01f);
    }
}
