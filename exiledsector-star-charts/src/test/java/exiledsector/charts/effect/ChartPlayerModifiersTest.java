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
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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

    private static MutableShipStatsAPI statsOf(FleetMemberAPI member) {
        MutableShipStatsAPI stats = TestStats.create();
        when(stats.getFleetMember()).thenReturn(member);
        return stats;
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
        MutableShipStatsAPI playerStats = statsOf(playerMember);
        MutableShipStatsAPI otherStats = statsOf(mock(FleetMemberAPI.class));

        ChartPlayerModifiers.applyToShip(playerStats);
        ChartPlayerModifiers.applyToShip(otherStats);

        assertEquals(0.8f, playerStats.getMaxSpeed().getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertEquals(0.9f, playerStats.getMissileWeaponRangeBonus().getMultBonus(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertEquals(0.7f, playerStats.getMissileAmmoBonus().getMultBonus(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertEquals(1.25f, playerStats.getEnergyDamageTakenMult().getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertEquals(1.25f, playerStats.getEnergyShieldDamageTakenMult().getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertNull(otherStats.getMaxSpeed().getMultStatMod(ChartPlayerModifiers.MOD_ID));

        ShipAPI carrier = TestShip.ship().member(playerMember).stats(playerStats).build();
        ShipAPI fighter = TestShip.fighter().build();
        ChartPlayerModifiers.applyToFighter(fighter, carrier);
        assertEquals(0.8f, fighter.getMutableStats().getMaxSpeed().getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
    }

    @Test
    void crampedRaisesTheDeploymentCostOfPlayerShipsAndBattleOnlyStatsLeaveShipsAlone() {
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.DEPLOYMENT_COST, 1.25f, ChartFleetStat.ENEMY_DEPLOYMENT_COST, 0.8f,
                ChartFleetStat.COMMAND_POINT_RATE, 0.7f), playerFleet);
        MutableShipStatsAPI stats = statsOf(playerMember);
        StatBonus deploymentCost = stats.getDynamic().getMod(Stats.DEPLOYMENT_POINTS_MOD);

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
        MutableShipStatsAPI stats = statsOf(playerMember);

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(1.5f, stats.getShieldUpkeepMult().getModifiedValue(), 0.0001f);
        assertEquals(0.6f, stats.getShieldUnfoldRateMult().getModifiedValue(), 0.0001f);
        assertEquals(1.2f, stats.getShieldDamageTakenMult().getModifiedValue(), 0.0001f);
        assertEquals(1.15f, stats.getArmorDamageTakenMult().getModifiedValue(), 0.0001f);
        assertFalse(ChartFleetStat.ENEMY_ENERGY_DAMAGE_DEALT.appliesToShips());
        assertFalse(ChartFleetStat.ENEMY_OBJECTIVE_CAPTURE_RATE.appliesToShips());
        assertTrue(ChartFleetStat.ENEMY_OBJECTIVE_CAPTURE_RATE.appliesToEnemyShips());
    }

    @Test
    void lessRepairSpeedLengthensWeaponAndEngineRepairTimes() {
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.WEAPON_AND_ENGINE_REPAIR_SPEED, 0.6f), playerFleet);
        MutableShipStatsAPI stats = statsOf(playerMember);

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(1f / 0.6f, stats.getCombatWeaponRepairTimeMult().getModifiedValue(), 0.0001f);
        assertEquals(1f / 0.6f, stats.getCombatEngineRepairTimeMult().getModifiedValue(), 0.0001f);
    }

    @Test
    void miredSlowsOnlyCruisersAndCapitalsAndStacksWithFleetWideTopSpeed() {
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.TOP_SPEED, 0.9f, ChartFleetStat.LARGE_SHIP_TOP_SPEED, 0.8f), playerFleet);
        for (HullSize hullSize : HullSize.values()) {
            ShipVariantAPI variant = TestVariant.of(hullSize);
            MutableShipStatsAPI stats = statsOf(playerMember);
            when(stats.getVariant()).thenReturn(variant);
            MutableStat maxSpeed = stats.getMaxSpeed();
            maxSpeed.setBaseValue(100f);

            ChartPlayerModifiers.applyToShip(stats);

            boolean large = hullSize == HullSize.CRUISER || hullSize == HullSize.CAPITAL_SHIP;
            assertEquals(large ? 72f : 90f, maxSpeed.getModifiedValue(), 0.0001f, hullSize.name());
        }
    }

    @Test
    void decrepitStrengthensTheDModsOfPlayerFleetShips() {
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.DMOD_EFFECT, 1.4f), playerFleet);
        MutableShipStatsAPI stats = statsOf(playerMember);

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(1.4f, stats.getDynamic().getStat(Stats.DMOD_EFFECT_MULT).getModifiedValue(), 0.0001f);
    }

    @Test
    void tarnishedCutsTheDamageOfPlayerFleetShipsAndTheirFightersByItsPercentForEachSMod() {
        ChartPlayerModifiers.setBattleRules(new ChartBattleRules(0, false, false, 0f, 0f, -5f));
        ShipVariantAPI threeSMods = TestVariant.variant().sMods("a", "b", "c").build();
        ShipAPI playerShip = TestShip.ship().member(playerMember).variant(threeSMods).build();
        ShipAPI fighter = TestShip.fighter().build();
        ShipAPI unmodded = TestShip.ship().member(playerMember).build();
        ShipAPI otherShip = TestShip.ship().member(mock(FleetMemberAPI.class)).variant(threeSMods).build();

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
        ShipAPI playerShip = TestShip.ship().member(playerMember).build();
        ShipAPI otherShip = TestShip.ship().member(mock(FleetMemberAPI.class)).build();

        assertTrue(ChartPlayerModifiers.isActive());
        ChartPlayerModifiers.afterShipCreation(playerShip);
        ChartPlayerModifiers.afterShipCreation(otherShip);

        verify(playerShip).setShipSystemDisabled(true);
        verify(otherShip, never()).setShipSystemDisabled(true);

        ChartPlayerModifiers.clear(playerFleet);
        ShipAPI laterShip = TestShip.ship().member(playerMember).build();
        ChartPlayerModifiers.afterShipCreation(laterShip);
        assertFalse(ChartPlayerModifiers.isActive());
        verify(laterShip, never()).setShipSystemDisabled(true);
    }

    @Test
    void drawbacksAndBattleRulesReachTheModulesOfPlayerFleetShipsOnly() {
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.TOP_SPEED, 0.8f), playerFleet);
        ChartPlayerModifiers.setBattleRules(new ChartBattleRules(0, true, false, 0f, 0f, 0f));
        MutableShipStatsAPI playerModuleStats = TestStats.create();
        MutableShipStatsAPI otherModuleStats = TestStats.create();
        ShipAPI playerModule = TestShip.ship().stats(playerModuleStats).build();
        ShipAPI otherModule = TestShip.ship().stats(otherModuleStats).build();
        FleetMemberAPI otherParent = mock(FleetMemberAPI.class);

        ChartPlayerModifiers.applyToModule(playerMember, playerModuleStats);
        ChartPlayerModifiers.applyToModule(otherParent, otherModuleStats);
        ChartPlayerModifiers.afterModuleCreation(playerMember, playerModule);
        ChartPlayerModifiers.afterModuleCreation(otherParent, otherModule);
        ShipAPI fighter = TestShip.fighter().build();
        ChartPlayerModifiers.applyToModuleFighter(playerMember, fighter, playerModule);

        assertEquals(0.8f, playerModuleStats.getMaxSpeed().getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertNull(otherModuleStats.getMaxSpeed().getMultStatMod(ChartPlayerModifiers.MOD_ID));
        verify(playerModule).setShipSystemDisabled(true);
        verify(otherModule, never()).setShipSystemDisabled(true);
        assertEquals(0.8f, fighter.getMutableStats().getMaxSpeed().getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
    }

    @Test
    void nothingIsTouchedWhileNoConditionsAreActive() {
        MutableShipStatsAPI stats = statsOf(playerMember);

        ChartPlayerModifiers.applyToShip(stats);

        verify(stats, never()).getMaxSpeed();
    }

    @Test
    void auraRollsReduceTheEffectAndAreaOfTheAurasOfShipsInYourFleet() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_AURA_EFFECT_PERCENT, -40f),
                new AppliedEffect(ChartModifier.CHART_AURA_AREA_OF_EFFECT_PERCENT, -30f)));
        ChartPlayerModifiers.set(context.fleetStatMults(), playerFleet);
        MutableShipStatsAPI stats = statsOf(playerMember);
        StatBonus effect = stats.getDynamic().getMod("exiledSector_auraEffectPercent");
        StatBonus area = stats.getDynamic().getMod("exiledSector_auraAreaOfEffectPercent");

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(-40f, effect.getFlatBonus(), 0.001f);
        assertEquals(-30f, area.getFlatBonus(), 0.001f);
        assertTrue(ChartModifier.CHART_AURA_EFFECT_PERCENT.description(-40f).plain().contains("40% reduced effect"));
    }

    @Test
    void bluntedGivesShipsInYourFleetLessCriticalStrikeMultiplier() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_CRITICAL_STRIKE_MULTIPLIER_MULT, -20f)));
        ChartPlayerModifiers.set(context.fleetStatMults(), playerFleet);
        MutableShipStatsAPI stats = statsOf(playerMember);
        StatBonus multiplier = stats.getDynamic().getMod(CriticalHits.Stat.DAMAGE_BONUS.key(WeaponScope.ALL));

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(0.8f, multiplier.getMult(), 0.001f);
        assertEquals("Ships in your fleet have 20% less critical strike multiplier in the system",
                ChartModifier.CHART_CRITICAL_STRIKE_MULTIPLIER_MULT.description(-20f).plain());
    }
}
