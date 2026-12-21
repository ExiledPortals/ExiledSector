package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcFluxMeterTest {

    private static final float DISSIPATION_PER_VENT = 10f;
    private static final float FLUX_PER_CAPACITOR = 200f;
    private static final float TOLERANCE = 0.0001f;
    private static final String TREE_MOD = "tree";
    private static final String GAME_VENTS_MOD_ID = "flux_vents";

    private static WeaponSpecAPI weapon(String weaponId, WeaponType type, boolean beam) {
        TestWeaponSpec spec = TestWeaponSpec.weapon(weaponId).type(type).dps(100f).fluxPerDamage(1f);
        return (beam ? spec.beam() : spec).build();
    }

    @Test
    void ventsReplaceTheVentModTheStatsAlreadyCarry() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getFluxDissipation().setBaseValue(100f);
        stats.getFluxDissipation().modifyFlat(GAME_VENTS_MOD_ID, 5 * DISSIPATION_PER_VENT);
        NpcFluxMeter meter = new NpcFluxMeter(stats.getFluxDissipation(), DISSIPATION_PER_VENT, 1f, NpcFluxCosts.UNCHANGED);

        assertEquals(100f, meter.dissipationWith(0), TOLERANCE);
        assertEquals(130f, meter.dissipationWith(3), TOLERANCE);
        assertEquals(150f, stats.getFluxDissipation().getModifiedValue(), TOLERANCE);
    }

    @Test
    void capacitorsReplaceTheCapacitorModTheStatsAlreadyCarry() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getFluxCapacity().setBaseValue(2000f);
        stats.getFluxCapacity().modifyFlat(NpcFluxMeter.CAPACITORS_MOD_ID, 5 * FLUX_PER_CAPACITOR);
        NpcFluxMeter meter = new NpcFluxMeter(stats.getFluxDissipation(), DISSIPATION_PER_VENT, 1f, NpcFluxCosts.UNCHANGED, stats.getFluxCapacity(),
                FLUX_PER_CAPACITOR);

        assertEquals(2000f, meter.capacityWith(0), TOLERANCE);
        assertEquals(2600f, meter.capacityWith(3), TOLERANCE);
        assertEquals(3000f, stats.getFluxCapacity().getModifiedValue(), TOLERANCE);
    }

    @Test
    void theTreesDissipationMultiplierScalesTheVentedDissipation() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getFluxDissipation().setBaseValue(100f);
        NpcFluxMeter meter = new NpcFluxMeter(stats.getFluxDissipation(), DISSIPATION_PER_VENT, 1.2f, NpcFluxCosts.UNCHANGED);

        assertEquals(156f, meter.dissipationWith(3), TOLERANCE);
    }

    @Test
    void costMultipliersFollowTheWeaponTypeAndBeamStats() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getBallisticWeaponFluxCostMod().modifyMult("test", 0.5f);
        stats.getEnergyWeaponFluxCostMod().modifyPercent("test", -20f);
        stats.getMissileWeaponFluxCostMod().modifyFlat("test", 0.5f);
        stats.getBeamWeaponFluxCostMult().modifyMult("test", 0.75f);
        NpcFluxCosts costs = NpcFluxCosts.of(stats);

        assertEquals(0.5f, costs.multiplierFor(weapon("gun", WeaponType.BALLISTIC, false)), TOLERANCE);
        assertEquals(0.8f, costs.multiplierFor(weapon("blaster", WeaponType.ENERGY, false)), TOLERANCE);
        assertEquals(0.6f, costs.multiplierFor(weapon("beam", WeaponType.ENERGY, true)), TOLERANCE);
        assertEquals(1.5f, costs.multiplierFor(weapon("missile", WeaponType.MISSILE, false)), TOLERANCE);
        assertEquals(1f, costs.multiplierFor(weapon("other", WeaponType.UNIVERSAL, false)), TOLERANCE);
    }

    @Test
    void theMeterMultipliesFluxByTheShipsCostMultiplierAndSkipsPointDefense() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getBallisticWeaponFluxCostMod().modifyMult("test", 0.5f);
        NpcFluxMeter meter = new NpcFluxMeter(stats.getFluxDissipation(), DISSIPATION_PER_VENT, 1f, NpcFluxCosts.of(stats));
        WeaponSpecAPI pointDefense = TestWeaponSpec.weapon("pd").type(WeaponType.ENERGY).hints(AIHints.PD).dps(100f).fluxPerDamage(1f).build();

        assertEquals(50f, meter.fluxPerSecond(weapon("gun", WeaponType.BALLISTIC, false)), TOLERANCE);
        assertEquals(0f, meter.fluxPerSecond(pointDefense), TOLERANCE);
    }

    @Test
    void anImprintIsTheTreesChangeOverTheTreelessStatsAndSurvivesStorage() {
        MutableShipStatsAPI before = TestStats.create();
        before.getFluxDissipation().setBaseValue(200f);
        NpcFluxBaseline baseline = new NpcFluxBaseline(before.getFluxDissipation().createCopy(), before.getFluxCapacity().createCopy(),
                NpcFluxCosts.of(before), new NpcFluxBand(1.2f), "line", Set.of(), List.of(), false, false);
        MutableShipStatsAPI after = TestStats.create();
        after.getFluxDissipation().setBaseValue(200f);
        after.getFluxDissipation().modifyMult(TREE_MOD, 1.25f);
        after.getEnergyWeaponFluxCostMod().modifyMult(TREE_MOD, 0.9f);

        NpcFluxImprint imprint = NpcFluxImprint.between(baseline, after);

        assertEquals(1.25f, imprint.dissipationMult(), TOLERANCE);
        assertEquals(0.9f, imprint.costMults().energy(), TOLERANCE);
        assertEquals(1f, imprint.costMults().ballistic(), TOLERANCE);
        assertEquals(imprint, NpcFluxImprint.decode(imprint.encode()));
    }
}
