package exiledsector.charts.effect;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChartPlayerModifiersTest {

    private CampaignFleetAPI playerFleet;
    private FleetMemberAPI playerMember;

    @BeforeEach
    void setUp() {
        playerFleet = mock(CampaignFleetAPI.class);
        when(playerFleet.isPlayerFleet()).thenReturn(true);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(playerFleet.getFleetData()).thenReturn(fleetData);
        when(fleetData.getFleet()).thenReturn(playerFleet);
        playerMember = mock(FleetMemberAPI.class);
        when(playerMember.getFleetData()).thenReturn(fleetData);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(playerMember));
    }

    @AfterEach
    void tearDown() {
        ChartPlayerModifiers.clear(null);
    }

    @Test
    void rollsOfOneStatAddUpIntoOneClampedMultiplier() {
        ChartGenContext context = ChartGenContext.of(List.of(
                new AppliedEffect(ChartModifier.CHART_TOP_SPEED_PERCENT, -10f),
                new AppliedEffect(ChartModifier.CHART_TOP_SPEED_PERCENT, -15f),
                new AppliedEffect(ChartModifier.CHART_KINETIC_DAMAGE_TAKEN_PERCENT, 20f),
                new AppliedEffect(ChartModifier.CHART_SHIELD_ARC_PERCENT, -500f)));

        Map<ChartFleetStat, Float> mults = context.fleetStatMults();

        assertEquals(0.75f, mults.get(ChartFleetStat.TOP_SPEED), 0.0001f);
        assertEquals(1.2f, mults.get(ChartFleetStat.KINETIC_DAMAGE_TAKEN), 0.0001f);
        assertEquals(ChartFleetStat.MIN_MULT, mults.get(ChartFleetStat.SHIELD_ARC), 0.0001f);
        assertEquals(3, mults.size());
        assertTrue(ChartGenContext.none().fleetStatMults().isEmpty());
    }

    @Test
    void theDescriptionShowsTheSizeOfAPenaltyWithoutItsSign() {
        String description = ChartModifier.CHART_TOP_SPEED_PERCENT.description(-15f).plain();
        assertTrue(description.contains("15%"));
        assertFalse(description.contains("-15"));
    }

    @Test
    void settingTheConditionsMarksThePlayerFleetForAStatUpdateOnlyWhenTheyChange() {
        Map<ChartFleetStat, Float> mults = Map.of(ChartFleetStat.TOP_SPEED, 0.8f);

        assertTrue(ChartPlayerModifiers.set(mults, playerFleet));
        assertFalse(ChartPlayerModifiers.set(mults, playerFleet));
        assertFalse(ChartPlayerModifiers.set(Map.of(ChartFleetStat.TOP_SPEED, 0.8f), playerFleet));
        verify(playerMember, times(1)).setStatUpdateNeeded(true);

        assertTrue(ChartPlayerModifiers.clear(playerFleet));
        assertFalse(ChartPlayerModifiers.isActive());
        verify(playerMember, times(2)).setStatUpdateNeeded(true);
    }

    @Test
    void onlyShipsAndFightersOfThePlayerFleetAreAffected() {
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.TOP_SPEED, 0.8f, ChartFleetStat.MISSILE_WEAPON_RANGE, 0.9f,
                ChartFleetStat.ENERGY_DAMAGE_TAKEN, 1.25f, ChartFleetStat.MISSILE_AMMO, 0.7f), playerFleet);
        ShipStats playerShip = new ShipStats(playerMember);
        FleetMemberAPI otherMember = mock(FleetMemberAPI.class);
        ShipStats otherShip = new ShipStats(otherMember);

        ChartPlayerModifiers.applyToShip(playerShip.stats);
        ChartPlayerModifiers.applyToShip(otherShip.stats);

        assertEquals(0.8f, playerShip.maxSpeed.getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertEquals(0.9f, playerShip.missileRange.getMultBonus(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertEquals(0.7f, playerShip.missileAmmo.getMultBonus(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertEquals(1.25f, playerShip.energyTaken.getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertEquals(1.25f, playerShip.energyShieldTaken.getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertNull(otherShip.maxSpeed.getMultStatMod(ChartPlayerModifiers.MOD_ID));

        ShipAPI carrier = mock(ShipAPI.class);
        when(carrier.getMutableStats()).thenReturn(playerShip.stats);
        ShipStats fighterStats = new ShipStats(null);
        ShipAPI fighter = mock(ShipAPI.class);
        when(fighter.getMutableStats()).thenReturn(fighterStats.stats);
        ChartPlayerModifiers.applyToFighter(fighter, carrier);
        assertEquals(0.8f, fighterStats.maxSpeed.getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
    }

    @Test
    void crampedRaisesTheDeploymentCostOfPlayerShipsAndBattleOnlyStatsLeaveShipsAlone() {
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.DEPLOYMENT_COST, 1.25f, ChartFleetStat.ENEMY_DEPLOYMENT_COST, 0.8f,
                ChartFleetStat.COMMAND_POINT_RATE, 0.7f), playerFleet);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        StatBonus deploymentCost = new StatBonus();
        when(stats.getFleetMember()).thenReturn(playerMember);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getMod(Stats.DEPLOYMENT_POINTS_MOD)).thenReturn(deploymentCost);

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(25f, deploymentCost.computeEffective(20f), 0.0001f);
        assertFalse(ChartFleetStat.ENEMY_DEPLOYMENT_COST.appliesToShips());
        assertFalse(ChartFleetStat.COMMAND_POINT_RATE.appliesToShips());
    }

    @Test
    void shieldAndArmorDrawbacksReachTheirShipStatsAndEnemyDamageStaysOffShips() {
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.SHIELD_UPKEEP, 1.5f, ChartFleetStat.SHIELD_RAISE_RATE, 0.6f,
                ChartFleetStat.SHIELD_DAMAGE_TAKEN, 1.2f, ChartFleetStat.ARMOR_DAMAGE_TAKEN, 1.15f,
                ChartFleetStat.ENEMY_ENERGY_DAMAGE_DEALT, 1.2f, ChartFleetStat.ENEMY_OBJECTIVE_CAPTURE_RATE, 1.5f), playerFleet);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat upkeep = new MutableStat(1f);
        MutableStat raiseRate = new MutableStat(1f);
        MutableStat shieldTaken = new MutableStat(1f);
        MutableStat armorTaken = new MutableStat(1f);
        when(stats.getFleetMember()).thenReturn(playerMember);
        when(stats.getShieldUpkeepMult()).thenReturn(upkeep);
        when(stats.getShieldUnfoldRateMult()).thenReturn(raiseRate);
        when(stats.getShieldDamageTakenMult()).thenReturn(shieldTaken);
        when(stats.getArmorDamageTakenMult()).thenReturn(armorTaken);

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(1.5f, upkeep.getModifiedValue(), 0.0001f);
        assertEquals(0.6f, raiseRate.getModifiedValue(), 0.0001f);
        assertEquals(1.2f, shieldTaken.getModifiedValue(), 0.0001f);
        assertEquals(1.15f, armorTaken.getModifiedValue(), 0.0001f);
        assertFalse(ChartFleetStat.ENEMY_ENERGY_DAMAGE_DEALT.appliesToShips());
        assertFalse(ChartFleetStat.ENEMY_OBJECTIVE_CAPTURE_RATE.appliesToShips());
        assertTrue(ChartFleetStat.ENEMY_OBJECTIVE_CAPTURE_RATE.appliesToEnemyShips());
    }

    @Test
    void lessRepairSpeedLengthensWeaponAndEngineRepairTimes() {
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.WEAPON_AND_ENGINE_REPAIR_SPEED, 0.6f), playerFleet);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat weaponRepairTime = new MutableStat(1f);
        MutableStat engineRepairTime = new MutableStat(1f);
        when(stats.getFleetMember()).thenReturn(playerMember);
        when(stats.getCombatWeaponRepairTimeMult()).thenReturn(weaponRepairTime);
        when(stats.getCombatEngineRepairTimeMult()).thenReturn(engineRepairTime);

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(1f / 0.6f, weaponRepairTime.getModifiedValue(), 0.0001f);
        assertEquals(1f / 0.6f, engineRepairTime.getModifiedValue(), 0.0001f);
    }

    @Test
    void miredSlowsOnlyCruisersAndCapitalsAndStacksWithFleetWideTopSpeed() {
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.TOP_SPEED, 0.9f, ChartFleetStat.LARGE_SHIP_TOP_SPEED, 0.8f), playerFleet);
        for (HullSize hullSize : HullSize.values()) {
            MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
            ShipVariantAPI variant = mock(ShipVariantAPI.class);
            MutableStat maxSpeed = new MutableStat(100f);
            when(stats.getFleetMember()).thenReturn(playerMember);
            when(stats.getVariant()).thenReturn(variant);
            when(variant.getHullSize()).thenReturn(hullSize);
            when(stats.getMaxSpeed()).thenReturn(maxSpeed);

            ChartPlayerModifiers.applyToShip(stats);

            boolean large = hullSize == HullSize.CRUISER || hullSize == HullSize.CAPITAL_SHIP;
            assertEquals(large ? 72f : 90f, maxSpeed.getModifiedValue(), 0.0001f, hullSize.name());
        }
    }

    @Test
    void decrepitStrengthensTheDModsOfPlayerFleetShips() {
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.DMOD_EFFECT, 1.4f), playerFleet);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        MutableStat dModEffect = new MutableStat(1f);
        when(stats.getFleetMember()).thenReturn(playerMember);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getStat(Stats.DMOD_EFFECT_MULT)).thenReturn(dModEffect);

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(1.4f, dModEffect.getModifiedValue(), 0.0001f);
    }

    @Test
    void tarnishedCutsTheDamageOfPlayerFleetShipsAndTheirFightersByItsPercentForEachSMod() {
        ChartPlayerModifiers.setBattleRules(new ChartBattleRules(0, false, false, 0f, 0f, -5f));
        ShipVariantAPI threeSMods = mock(ShipVariantAPI.class);
        when(threeSMods.getSMods()).thenReturn(new LinkedHashSet<>(List.of("a", "b", "c")));
        ShipAPI playerShip = mock(ShipAPI.class);
        when(playerShip.getFleetMember()).thenReturn(playerMember);
        when(playerShip.getMutableStats()).thenReturn(mock(MutableShipStatsAPI.class));
        when(playerShip.getMutableStats().getFleetMember()).thenReturn(playerMember);
        when(playerShip.getVariant()).thenReturn(threeSMods);
        ShipAPI fighter = mock(ShipAPI.class);
        ShipAPI unmodded = mock(ShipAPI.class);
        when(unmodded.getFleetMember()).thenReturn(playerMember);
        when(unmodded.getVariant()).thenReturn(mock(ShipVariantAPI.class));
        ShipAPI otherShip = mock(ShipAPI.class);
        when(otherShip.getFleetMember()).thenReturn(mock(FleetMemberAPI.class));
        when(otherShip.getVariant()).thenReturn(threeSMods);

        ChartPlayerModifiers.afterShipCreation(playerShip);
        ChartPlayerModifiers.applyToFighter(fighter, playerShip);
        ChartPlayerModifiers.afterShipCreation(unmodded);
        ChartPlayerModifiers.afterShipCreation(otherShip);

        ArgumentCaptor<ChartSModDamageListener> added = ArgumentCaptor.forClass(ChartSModDamageListener.class);
        verify(playerShip).addListener(added.capture());
        assertEquals(0.85f, added.getValue().mult(), 0.0001f);
        verify(fighter).addListener(any(ChartSModDamageListener.class));
        verify(unmodded, never()).addListener(any());
        verify(otherShip, never()).addListener(any());
        verify(playerShip, never()).setShipSystemDisabled(true);

        DamageAPI damage = mock(DamageAPI.class);
        MutableStat damageModifier = new MutableStat(1f);
        when(damage.getModifier()).thenReturn(damageModifier);
        added.getValue().modifyDamageDealt(null, null, damage, null, false);
        assertEquals(0.85f, damageModifier.getModifiedValue(), 0.0001f);
    }

    @Test
    void inertDisablesTheShipSystemsOfPlayerFleetShipsOnlyAndClearsWithTheRun() {
        ChartPlayerModifiers.setBattleRules(new ChartBattleRules(0, true, false, 0f, 0f, 0f));
        ShipAPI playerShip = mock(ShipAPI.class);
        when(playerShip.getFleetMember()).thenReturn(playerMember);
        ShipAPI otherShip = mock(ShipAPI.class);
        when(otherShip.getFleetMember()).thenReturn(mock(FleetMemberAPI.class));

        assertTrue(ChartPlayerModifiers.isActive());
        ChartPlayerModifiers.afterShipCreation(playerShip);
        ChartPlayerModifiers.afterShipCreation(otherShip);

        verify(playerShip).setShipSystemDisabled(true);
        verify(otherShip, never()).setShipSystemDisabled(true);

        ChartPlayerModifiers.clear(playerFleet);
        ShipAPI laterShip = mock(ShipAPI.class);
        when(laterShip.getFleetMember()).thenReturn(playerMember);
        ChartPlayerModifiers.afterShipCreation(laterShip);
        assertFalse(ChartPlayerModifiers.isActive());
        verify(laterShip, never()).setShipSystemDisabled(true);
    }

    @Test
    void nothingIsTouchedWhileNoConditionsAreActive() {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        when(stats.getFleetMember()).thenReturn(playerMember);

        ChartPlayerModifiers.applyToShip(stats);

        verify(stats, never()).getMaxSpeed();
    }

    private static final class ShipStats {
        final MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        final MutableStat maxSpeed = new MutableStat(100f);
        final MutableStat energyTaken = new MutableStat(1f);
        final MutableStat energyShieldTaken = new MutableStat(1f);
        final StatBonus missileRange = new StatBonus();
        final StatBonus missileAmmo = new StatBonus();

        ShipStats(FleetMemberAPI member) {
            when(stats.getFleetMember()).thenReturn(member);
            when(stats.getMaxSpeed()).thenReturn(maxSpeed);
            when(stats.getEnergyDamageTakenMult()).thenReturn(energyTaken);
            when(stats.getEnergyShieldDamageTakenMult()).thenReturn(energyShieldTaken);
            when(stats.getBallisticWeaponRangeBonus()).thenReturn(new StatBonus());
            when(stats.getEnergyWeaponRangeBonus()).thenReturn(new StatBonus());
            when(stats.getMissileWeaponRangeBonus()).thenReturn(missileRange);
            when(stats.getMissileAmmoBonus()).thenReturn(missileAmmo);
        }
    }

    @Test
    void auraRollsReduceTheEffectAndAreaOfTheAurasOfShipsInYourFleet() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_AURA_EFFECT_PERCENT, -40f),
                new AppliedEffect(ChartModifier.CHART_AURA_AREA_OF_EFFECT_PERCENT, -30f)));
        ChartPlayerModifiers.set(context.fleetStatMults(), playerFleet);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        StatBonus effect = new StatBonus();
        StatBonus area = new StatBonus();
        when(stats.getFleetMember()).thenReturn(playerMember);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getMod("exiledSector_auraEffectPercent")).thenReturn(effect);
        when(dynamic.getMod("exiledSector_auraAreaOfEffectPercent")).thenReturn(area);

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(-40f, effect.getFlatBonus(), 0.001f);
        assertEquals(-30f, area.getFlatBonus(), 0.001f);
        assertTrue(ChartModifier.CHART_AURA_EFFECT_PERCENT.description(-40f).plain().contains("40% reduced effect"));
    }

    @Test
    void bluntedGivesShipsInYourFleetLessCriticalStrikeMultiplier() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_CRITICAL_STRIKE_MULTIPLIER_MULT, -20f)));
        ChartPlayerModifiers.set(context.fleetStatMults(), playerFleet);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        StatBonus multiplier = new StatBonus();
        when(stats.getFleetMember()).thenReturn(playerMember);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getMod(CriticalHits.Stat.DAMAGE_BONUS.key(WeaponScope.ALL))).thenReturn(multiplier);

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(0.8f, multiplier.getMult(), 0.001f);
        assertEquals("Ships in your fleet have 20% less critical strike multiplier in the system",
                ChartModifier.CHART_CRITICAL_STRIKE_MULTIPLIER_MULT.description(-20f).plain());
    }
}
