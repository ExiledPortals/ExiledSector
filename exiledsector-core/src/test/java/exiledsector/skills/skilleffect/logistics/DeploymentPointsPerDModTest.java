package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeploymentPointsPerDModTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private MutableShipStatsAPI statsWithDMods(int count) {
        String[] dModIds = IntStream.range(0, count).mapToObj(i -> "dmod_" + i).toArray(String[]::new);
        game.dMods(dModIds);
        return TestShip.ship().variant(TestVariant.variant().mods(dModIds).build()).build().getMutableStats();
    }

    @Test
    void deploymentPointsDropForEachDModUpToFive() {
        MutableShipStatsAPI fewDMods = statsWithDMods(2);
        MutableShipStatsAPI manyDMods = statsWithDMods(7);

        LogisticsSkillEffect.DEPLOYMENT_POINTS_PERCENT_PER_DMOD.apply(fewDMods, "mod_id", -2f);
        LogisticsSkillEffect.DEPLOYMENT_POINTS_PERCENT_PER_DMOD.apply(manyDMods, "mod_id", -2f);

        assertEquals(96f, fewDMods.getDynamic().getMod(Stats.DEPLOYMENT_POINTS_MOD).computeEffective(100f), 0.001f);
        assertEquals(90f, manyDMods.getDynamic().getMod(Stats.DEPLOYMENT_POINTS_MOD).computeEffective(100f), 0.001f);
        assertTrue(LogisticsSkillEffect.DEPLOYMENT_POINTS_PERCENT_PER_DMOD.lowerIsBetter());
    }
}
