package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.StatBonus;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WeaponDroneStatsTest {

    @Test
    void mirroringCarriesProjectileSpeedAndSubsystemDamageSoRefractedShotsMatchTheOriginal() {
        MutableShipStatsAPI source = mock(MutableShipStatsAPI.class, Answers.RETURNS_DEEP_STUBS);
        MutableShipStatsAPI drone = mock(MutableShipStatsAPI.class, Answers.RETURNS_DEEP_STUBS);
        MutableStat sourceSpeed = new MutableStat(1f);
        MutableStat droneSpeed = new MutableStat(1f);
        MutableStat sourceEngines = new MutableStat(1f);
        MutableStat droneEngines = new MutableStat(1f);
        sourceSpeed.modifyPercent("node", 25f);
        sourceEngines.modifyMult("skill", 1.5f);
        when(source.getEnergyProjectileSpeedMult()).thenReturn(sourceSpeed);
        when(drone.getEnergyProjectileSpeedMult()).thenReturn(droneSpeed);
        when(source.getDamageToTargetEnginesMult()).thenReturn(sourceEngines);
        when(drone.getDamageToTargetEnginesMult()).thenReturn(droneEngines);

        WeaponDroneStats.mirror(source, drone);

        assertEquals(1.25f, droneSpeed.getModifiedValue(), 0.0001f);
        assertEquals(1.5f, droneEngines.getModifiedValue(), 0.0001f);
    }

    @Test
    void mirroringReplacesTheDronesModifiersWithTheFiringShipsCurrentOnes() {
        MutableShipStatsAPI source = mock(MutableShipStatsAPI.class, Answers.RETURNS_DEEP_STUBS);
        MutableShipStatsAPI drone = mock(MutableShipStatsAPI.class, Answers.RETURNS_DEEP_STUBS);
        MutableStat droneEnergyDamage = new MutableStat(1f);
        MutableStat sourceEnergyDamage = new MutableStat(1f);
        droneEnergyDamage.modifyMult("expired_system", 2f);
        sourceEnergyDamage.modifyMult("high_energy_focus", 1.5f);
        when(drone.getEnergyWeaponDamageMult()).thenReturn(droneEnergyDamage);
        when(source.getEnergyWeaponDamageMult()).thenReturn(sourceEnergyDamage);
        StatBonus droneBeamRange = new StatBonus();
        StatBonus sourceBeamRange = new StatBonus();
        sourceBeamRange.modifyPercent("advanced_optics", 20f);
        when(drone.getBeamWeaponRangeBonus()).thenReturn(droneBeamRange);
        when(source.getBeamWeaponRangeBonus()).thenReturn(sourceBeamRange);

        WeaponDroneStats.mirror(source, drone);

        assertEquals(1.5f, droneEnergyDamage.getModifiedValue(), 0.0001f);
        assertEquals(120f, droneBeamRange.computeEffective(100f), 0.0001f);
    }

    @Test
    void mirroringCarriesTheBeamHardFluxBonusSoSplitBeamsFromDronesKeepIt() {
        MutableShipStatsAPI source = mock(MutableShipStatsAPI.class, Answers.RETURNS_DEEP_STUBS);
        MutableShipStatsAPI drone = mock(MutableShipStatsAPI.class, Answers.RETURNS_DEEP_STUBS);
        String key = BeamHardFluxListener.HARD_FLUX_PERCENT_KEY;
        StatBonus sourceHardFlux = new StatBonus();
        StatBonus droneHardFlux = new StatBonus();
        sourceHardFlux.modifyFlat("exiledSector_skill_beam_1", 50f);
        droneHardFlux.modifyFlat("stale", 10f);
        when(source.getDynamic().getMod(key)).thenReturn(sourceHardFlux);
        when(drone.getDynamic().getMod(key)).thenReturn(droneHardFlux);

        WeaponDroneStats.mirror(source, drone);

        assertEquals(50f, droneHardFlux.getFlatBonus(), 0.0001f);
    }
}
