package exiledsector.charts.effect;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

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

@RecordedKitMocks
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
        ChartPlayerModifiers.set(Map.of(ChartFleetStat.TOP_SPEED, 0.8f), playerFleet);
        MutableShipStatsAPI playerStats = statsOf(playerMember);
        MutableShipStatsAPI otherStats = statsOf(mock(FleetMemberAPI.class));

        ChartPlayerModifiers.applyToShip(playerStats);
        ChartPlayerModifiers.applyToShip(otherStats);

        assertEquals(0.8f, playerStats.getMaxSpeed().getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
        assertNull(otherStats.getMaxSpeed().getMultStatMod(ChartPlayerModifiers.MOD_ID));

        ShipAPI carrier = TestShip.ship().member(playerMember).stats(playerStats).build();
        ShipAPI fighter = TestShip.fighter().build();
        ChartPlayerModifiers.applyToFighter(fighter, carrier);
        assertEquals(0.8f, fighter.getMutableStats().getMaxSpeed().getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.0001f);
    }

    private static Map<ChartFleetStat, Float> rolled(ChartModifier modifier, float value) {
        return ChartGenContext.of(List.of(new AppliedEffect(modifier, value))).fleetStatMults();
    }

    static Stream<Arguments> playerShipStats() {
        return Stream.of(
                Arguments.of("top speed", Map.of(ChartFleetStat.TOP_SPEED, 0.8f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getMaxSpeed().getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 0.8f),
                Arguments.of("missile weapon range", Map.of(ChartFleetStat.MISSILE_WEAPON_RANGE, 0.9f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getMissileWeaponRangeBonus().getMultBonus(ChartPlayerModifiers.MOD_ID).getValue(), 0.9f),
                Arguments.of("missile ammo", Map.of(ChartFleetStat.MISSILE_AMMO, 0.7f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getMissileAmmoBonus().getMultBonus(ChartPlayerModifiers.MOD_ID).getValue(), 0.7f),
                Arguments.of("energy damage taken on hull and armour", Map.of(ChartFleetStat.ENERGY_DAMAGE_TAKEN, 1.25f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getEnergyDamageTakenMult().getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 1.25f),
                Arguments.of("energy damage taken on shields", Map.of(ChartFleetStat.ENERGY_DAMAGE_TAKEN, 1.25f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getEnergyShieldDamageTakenMult().getMultStatMod(ChartPlayerModifiers.MOD_ID).getValue(), 1.25f),
                Arguments.of("deployment cost", Map.of(ChartFleetStat.DEPLOYMENT_COST, 1.25f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getDynamic().getMod(Stats.DEPLOYMENT_POINTS_MOD).computeEffective(20f), 25f),
                Arguments.of("shield upkeep", Map.of(ChartFleetStat.SHIELD_UPKEEP, 1.5f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getShieldUpkeepMult().getModifiedValue(), 1.5f),
                Arguments.of("shield raise rate", Map.of(ChartFleetStat.SHIELD_RAISE_RATE, 0.6f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getShieldUnfoldRateMult().getModifiedValue(), 0.6f),
                Arguments.of("shield damage taken", Map.of(ChartFleetStat.SHIELD_DAMAGE_TAKEN, 1.2f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getShieldDamageTakenMult().getModifiedValue(), 1.2f),
                Arguments.of("armour damage taken", Map.of(ChartFleetStat.ARMOR_DAMAGE_TAKEN, 1.15f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getArmorDamageTakenMult().getModifiedValue(), 1.15f),
                Arguments.of("less repair speed lengthens weapon repairs", Map.of(ChartFleetStat.WEAPON_AND_ENGINE_REPAIR_SPEED, 0.6f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getCombatWeaponRepairTimeMult().getModifiedValue(), 1f / 0.6f),
                Arguments.of("less repair speed lengthens engine repairs", Map.of(ChartFleetStat.WEAPON_AND_ENGINE_REPAIR_SPEED, 0.6f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getCombatEngineRepairTimeMult().getModifiedValue(), 1f / 0.6f),
                Arguments.of("d-mod effect", Map.of(ChartFleetStat.DMOD_EFFECT, 1.4f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getDynamic().getStat(Stats.DMOD_EFFECT_MULT).getModifiedValue(), 1.4f),
                Arguments.of("aura effect", rolled(ChartModifier.CHART_AURA_EFFECT_PERCENT, -40f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getDynamic().getMod("exiledSector_auraEffectPercent").getFlatBonus(), -40f),
                Arguments.of("aura area of effect", rolled(ChartModifier.CHART_AURA_AREA_OF_EFFECT_PERCENT, -30f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getDynamic().getMod("exiledSector_auraAreaOfEffectPercent").getFlatBonus(), -30f),
                Arguments.of("critical strike multiplier", rolled(ChartModifier.CHART_CRITICAL_STRIKE_MULTIPLIER_MULT, -20f),
                        (ToDoubleFunction<MutableShipStatsAPI>) stats -> stats.getDynamic().getMod(CriticalHits.Stat.DAMAGE_BONUS.key(WeaponScope.ALL)).getMult(), 0.8f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("playerShipStats")
    void drawbacksReachTheirShipStatsOnPlayerFleetShips(String label, Map<ChartFleetStat, Float> mults, ToDoubleFunction<MutableShipStatsAPI> read,
                                                         float expected) {
        ChartPlayerModifiers.set(mults, playerFleet);
        MutableShipStatsAPI stats = statsOf(playerMember);

        ChartPlayerModifiers.applyToShip(stats);

        assertEquals(expected, read.applyAsDouble(stats), 0.001);
    }

    static Stream<Arguments> statsThatLeavePlayerShipsAlone() {
        return Stream.of(
                Arguments.of(ChartFleetStat.ENEMY_DEPLOYMENT_COST, false),
                Arguments.of(ChartFleetStat.COMMAND_POINT_RATE, false),
                Arguments.of(ChartFleetStat.ENEMY_ENERGY_DAMAGE_DEALT, true),
                Arguments.of(ChartFleetStat.ENEMY_OBJECTIVE_CAPTURE_RATE, true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("statsThatLeavePlayerShipsAlone")
    void battleAndEnemyStatsLeavePlayerShipsAlone(ChartFleetStat stat, boolean appliesToEnemyShips) {
        assertFalse(stat.appliesToShips());
        assertEquals(appliesToEnemyShips, stat.appliesToEnemyShips());
    }

    @Test
    void auraAndCriticalStrikeDrawbacksReadAsReducedAndLess() {
        assertTrue(ChartModifier.CHART_AURA_EFFECT_PERCENT.description(-40f).plain().contains("40% reduced effect"));
        assertTrue(ChartModifier.CHART_CRITICAL_STRIKE_MULTIPLIER_MULT.description(-20f).plain().contains("20% less critical strike multiplier"));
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
}
