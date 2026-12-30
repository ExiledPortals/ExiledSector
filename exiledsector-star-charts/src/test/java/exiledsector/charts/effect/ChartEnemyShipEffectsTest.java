package exiledsector.charts.effect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.listeners.CombatListenerManagerAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.effects.ShipEffectContext;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.skilleffect.HitMix;
import exiledsector.skills.skilleffect.MixedHitBlender;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChartEnemyShipEffectsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static final float TOLERANCE = 0.0001f;

    private static ChartGenContext enemyRules() {
        return ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ENEMY_OBJECTIVE_CAPTURE_RATE_PERCENT, 50f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_KINETIC_DAMAGE_PERCENT, 20f),
                new AppliedEffect(ChartModifier.CHART_TOP_SPEED_PERCENT, -20f)));
    }

    private static CampaignFleetAPI fleetWith(FleetMemberAPI... members) {
        MemoryAPI memory = spy(new Memory());
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleet.getMemoryWithoutUpdate()).thenReturn(memory);
        when(fleet.getFleetData()).thenReturn(fleetData);
        when(fleetData.getFleet()).thenReturn(fleet);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(members));
        for (FleetMemberAPI member : members) {
            when(member.getFleetData()).thenReturn(fleetData);
        }
        return fleet;
    }

    private static FleetMemberAPI memberWith(ShipVariantAPI variant) {
        return TestMember.member().variant(variant).build();
    }

    @Test
    void generationGrantsTheChartsEnemyRulesThroughTheHiddenHullMod() {
        ShipVariantAPI variant = TestVariant.create();
        FleetMemberAPI member = memberWith(variant);
        CampaignFleetAPI fleet = fleetWith(member);

        ChartEnemyShipEffects.grant(fleet, enemyRules());

        verify(variant).addMod(SkillTreeHullMod.ID);
        ChartEnemyShipEffects.Granted granted = ChartEnemyShipEffects.grantedTo(member);
        assertEquals(Map.of(ChartFleetStat.ENEMY_OBJECTIVE_CAPTURE_RATE, 1.5f, ChartFleetStat.ENEMY_KINETIC_DAMAGE_DEALT, 1.2f), granted.statMults());
        assertNotNull(granted.damageListener());
        assertTrue(granted.nodeIds().isEmpty());
    }

    @Test
    void shipStatPassesWhileASaveLoadsSkipTheFleetsChartEffectsInsteadOfReadingItsHalfReadMemory() {
        FleetMemberAPI member = memberWith(TestVariant.create());
        CampaignFleetAPI fleet = fleetWith(member);
        ChartEnemyShipEffects.grant(fleet, enemyRules());
        MemoryAPI halfReadMemory = mock(MemoryAPI.class);
        when(halfReadMemory.getString(anyString())).thenThrow(new NullPointerException("this.data is null"));
        when(fleet.getMemoryWithoutUpdate()).thenReturn(halfReadMemory);

        Global.LOADING_SAVE = true;
        try {
            assertSame(ChartEnemyShipEffects.Granted.NONE, ChartEnemyShipEffects.grantedTo(member));
            assertEquals(List.of(), ChartEnemyShipEffects.INSTANCE.cacheKey(new ShipEffectContext(null, member, null, null)));
        } finally {
            Global.LOADING_SAVE = false;
        }
    }

    @Test
    void aGrantedShipsModulesAndTheirFightersGetItsShipRulesAndDamageListener() {
        ShipVariantAPI variant = TestVariant.create();
        FleetMemberAPI member = memberWith(variant);
        ChartEnemyShipEffects.grant(fleetWith(member), enemyRules());
        ShipEffectContext parentContext = new ShipEffectContext(new ShipSkillData(), member, variant, HullSize.CAPITAL_SHIP);
        MutableShipStatsAPI moduleStats = TestStats.create();
        MutableStat captureRate = moduleStats.getDynamic().getStat(Stats.SHIP_OBJECTIVE_CAP_RATE_MULT);
        ShipAPI module = TestShip.create();

        ChartEnemyShipEffects.INSTANCE.applyToModule(parentContext, moduleStats);
        ChartEnemyShipEffects.INSTANCE.afterModuleCreation(parentContext, module);
        ShipAPI moduleFighter = TestShip.fighter().build();
        ChartEnemyShipEffects.INSTANCE.applyToModuleFighter(parentContext, moduleFighter, module);

        assertEquals(1.5f, captureRate.getModifiedValue(), TOLERANCE);
        verify(module).addListener(any(ChartEnemyDamageListener.class));
        verify(moduleFighter).addListener(any(ChartEnemyDamageListener.class));
    }

    @Test
    void aPartlyConvertedHitTakesEachTypesMultByItsShare() {
        ChartEnemyDamageListener listener = ChartEnemyDamageListener.of(Map.of(ChartFleetStat.ENEMY_KINETIC_DAMAGE_DEALT, 1.2f,
                ChartFleetStat.ENEMY_HIGH_EXPLOSIVE_DAMAGE_DEALT, 1.5f));
        ShipAPI attacker = TestShip.create();
        HitMix.Resolver converter = hit -> hit.convert(DamageType.KINETIC, DamageType.HIGH_EXPLOSIVE, 0.4f);
        attacker.addListener(converter);
        DamagingProjectileAPI projectile = mock(DamagingProjectileAPI.class);
        when(projectile.getSource()).thenReturn(attacker);
        List<Object> registered = registeredCombatListeners();
        CombatEntityAPI missile = mock(CombatEntityAPI.class);
        DamageAPI kinetic = damageOf(DamageType.KINETIC);

        listener.forShip(attacker).modifyDamageDealt(projectile, missile, kinetic, null, false);
        String modId = blenderIn(registered).modifyDamageTaken(projectile, missile, kinetic, null, false);

        assertEquals(1.32f, kinetic.getModifier().getMultStatMod(modId).getValue(), TOLERANCE);

        DamageAPI arcDamage = damageOf(DamageType.KINETIC);
        listener.forShip(attacker).modifyDamageDealt(null, missile, arcDamage, null, false);
        String arcModId = blenderIn(registered).modifyDamageTaken(null, missile, arcDamage, null, false);

        assertEquals(1.32f, arcDamage.getModifier().getMultStatMod(arcModId).getValue(), TOLERANCE);
    }

    private List<Object> registeredCombatListeners() {
        List<Object> registered = new ArrayList<>();
        CombatListenerManagerAPI listeners = game.combat().listeners();
        doAnswer(call -> registered.add(call.getArgument(0))).when(listeners).addListener(any());
        when(listeners.getListeners(any())).thenAnswer(call -> {
            Class<?> listenerType = call.getArgument(0);
            return registered.stream().filter(listenerType::isInstance).toList();
        });
        return registered;
    }

    private static MixedHitBlender blenderIn(List<Object> registered) {
        return registered.stream().filter(MixedHitBlender.class::isInstance).map(MixedHitBlender.class::cast).findFirst().orElseThrow();
    }

    private static DamageAPI damageOf(DamageType type) {
        DamageAPI damage = mock(DamageAPI.class);
        MutableStat modifier = new MutableStat(1f);
        when(damage.getType()).thenReturn(type);
        when(damage.getBaseDamage()).thenReturn(100f);
        when(damage.getModifier()).thenReturn(modifier);
        return damage;
    }
}
