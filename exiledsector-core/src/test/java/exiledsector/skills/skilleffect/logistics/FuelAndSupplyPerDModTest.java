package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FuelAndSupplyPerDModTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private MutableShipStatsAPI statsWithDMods(int count) {
        String[] dModIds = IntStream.range(0, count).mapToObj(i -> "dmod_" + i).toArray(String[]::new);
        game.dMods(dModIds);
        return TestShip.ship().variant(TestVariant.variant().mods(dModIds).build()).build().getMutableStats();
    }

    @Test
    void fuelUseAndMaintenanceBothDropForEachDModUpToFive() {
        MutableShipStatsAPI stats = statsWithDMods(6);
        stats.getSuppliesPerMonth().setBaseValue(10f);

        LogisticsSkillEffect.FUEL_AND_SUPPLY_USE_MULT_PER_DMOD.apply(stats, "mod_id", -3f);

        float expectedMult = (float) Math.pow(0.97, 5);
        assertEquals(100f * expectedMult, stats.getFuelUseMod().computeEffective(100f), 0.001f);
        assertEquals(10f * expectedMult, stats.getSuppliesPerMonth().getModifiedValue(), 0.001f);
        assertTrue(LogisticsSkillEffect.FUEL_AND_SUPPLY_USE_MULT_PER_DMOD.lowerIsBetter());
    }
}
