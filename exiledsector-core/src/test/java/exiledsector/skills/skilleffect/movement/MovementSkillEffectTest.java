package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

class MovementSkillEffectTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private MutableShipStatsAPI dModdedStats(int count) {
        String[] dModIds = IntStream.range(0, count).mapToObj(i -> "dmod_" + i).toArray(String[]::new);
        game.dMods(dModIds);
        return TestShip.ship().variant(TestVariant.variant().mods(dModIds).build()).build().getMutableStats();
    }

    @Test
    void perDModTopSpeedCompoundsAndStopsCountingAtFiveDMods() {
        MutableShipStatsAPI stats = dModdedStats(7);
        MutableStat maxSpeed = stats.getMaxSpeed();
        maxSpeed.setBaseValue(100f);

        MovementSkillEffect.TOP_SPEED_MULT_PER_DMOD.apply(stats, "mod_id", 2f);

        assertEquals(100f * (float) Math.pow(1.02, 5), maxSpeed.getModifiedValue(), 0.001f);
    }

    private static float[] giveMass(ShipAPI ship, float buildMass) {
        float[] mass = {buildMass};
        when(ship.getMass()).thenAnswer(call -> mass[0]);
        doAnswer(call -> mass[0] = call.<Float>getArgument(0)).when(ship).setMass(anyFloat());
        return mass;
    }

    @Test
    void shipMassScalesTheBuildMassWithoutCompoundingOnReapply() {
        ShipAPI ship = TestShip.create();
        float[] mass = giveMass(ship, 1000f);
        MovementSkillEffect.SHIP_MASS_PERCENT.apply(ship.getMutableStats(), "a", 30f);
        MovementSkillEffect.SHIP_MASS_PERCENT.apply(ship.getMutableStats(), "b", 20f);

        MovementSkillEffect.SHIP_MASS_PERCENT.applyAfterShipCreation(ship, "a", 30f);
        MovementSkillEffect.SHIP_MASS_PERCENT.applyAfterShipCreation(ship, "b", 20f);

        assertEquals(1500f, mass[0], 0.001f);
    }

    @Test
    void shipMassNeverDropsBelowATenthOfTheBuildMass() {
        ShipAPI ship = TestShip.create();
        float[] mass = giveMass(ship, 1000f);
        MovementSkillEffect.SHIP_MASS_PERCENT.apply(ship.getMutableStats(), "a", -150f);

        MovementSkillEffect.SHIP_MASS_PERCENT.applyAfterShipCreation(ship, "a", -150f);

        assertEquals(100f, mass[0], 0.001f);
    }
}
