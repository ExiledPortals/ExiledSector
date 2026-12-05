package exiledsector.charts.effect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.listeners.CombatListenerManagerAPI;
import com.fs.starfarer.api.loading.VariantSource;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.MockShips;
import exiledsector.charts.ChartIds;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.effects.GrantedNodeOrigin;
import exiledsector.effects.GrantedNodes;
import exiledsector.effects.ResolvedTree;
import exiledsector.effects.ShipEffectContext;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.HitMix;
import exiledsector.skills.skilleffect.MixedHitBlender;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import org.junit.jupiter.api.Test;
import org.mockito.AdditionalMatchers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChartEnemyShipEffectsTest {

    private static final float TOLERANCE = 0.0001f;

    private static ChartGenContext enemyRules() {
        return ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ENEMY_OBJECTIVE_CAPTURE_RATE_PERCENT, 50f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_KINETIC_DAMAGE_PERCENT, 20f),
                new AppliedEffect(ChartModifier.CHART_TOP_SPEED_PERCENT, -20f)));
    }

    private static CampaignFleetAPI fleetWith(FleetMemberAPI... members) {
        Map<String, Object> values = new HashMap<>();
        MemoryAPI memory = mock(MemoryAPI.class);
        when(memory.getString(anyString())).thenAnswer(call -> (String) values.get(call.<String>getArgument(0)));
        doAnswer(call -> values.put(call.getArgument(0), call.getArgument(1))).when(memory).set(anyString(), any());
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
        return MockShips.member().variant(variant).build();
    }

    @Test
    void generationGrantsTheChartsEnemyRulesThroughTheHiddenHullModOnACopyOfAStockVariant() {
        ShipVariantAPI stock = mock(ShipVariantAPI.class);
        ShipVariantAPI copy = mock(ShipVariantAPI.class);
        when(stock.getSource()).thenReturn(VariantSource.STOCK);
        when(stock.clone()).thenReturn(copy);
        FleetMemberAPI member = memberWith(stock);
        fleetWith(member);
        CampaignFleetAPI fleet = member.getFleetData().getFleet();

        ChartEnemyShipEffects.grant(fleet, enemyRules());

        verify(copy).setSource(VariantSource.REFIT);
        verify(member).setVariant(copy, false, true);
        verify(copy).addMod(SkillTreeHullMod.ID);
        verify(stock, never()).addMod(anyString());
        ChartEnemyShipEffects.Granted granted = ChartEnemyShipEffects.grantedTo(member);
        assertEquals(Map.of(ChartFleetStat.ENEMY_OBJECTIVE_CAPTURE_RATE, 1.5f, ChartFleetStat.ENEMY_KINETIC_DAMAGE_DEALT, 1.2f), granted.statMults());
        assertNotNull(granted.damageListener());
        assertTrue(granted.nodeIds().isEmpty());
    }

    @Test
    void inflationThatSwapsInAFreshVariantGetsTheHullModBackOnlyOnGrantedFleets() {
        ShipVariantAPI granted = mock(ShipVariantAPI.class);
        when(granted.getSource()).thenReturn(VariantSource.REFIT);
        FleetMemberAPI member = memberWith(granted);
        CampaignFleetAPI fleet = fleetWith(member);
        ChartEnemyShipEffects.grant(fleet, enemyRules());
        ShipVariantAPI inflated = mock(ShipVariantAPI.class);
        when(inflated.getSource()).thenReturn(VariantSource.REFIT);
        when(member.getVariant()).thenReturn(inflated);
        ShipVariantAPI untouched = mock(ShipVariantAPI.class);
        CampaignFleetAPI ungranted = fleetWith(memberWith(untouched));

        new ChartEnemyInflationListener().reportFleetInflated(fleet, null);
        new ChartEnemyInflationListener().reportFleetInflated(ungranted, null);

        verify(inflated).addMod(SkillTreeHullMod.ID);
        verify(untouched, never()).addMod(anyString());
    }

    @Test
    void inBattleTheMemberReadsItsOwnFleetRatherThanTheCombinedOne() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        FleetMemberAPI member = memberWith(variant);
        CampaignFleetAPI source = fleetWith(member);
        ChartEnemyShipEffects.grant(source, enemyRules());
        FleetDataAPI sourceData = member.getFleetData();
        CampaignFleetAPI combined = fleetWith(member);
        when(member.getFleetDataForStats()).thenReturn(sourceData);

        assertEquals(2, ChartEnemyShipEffects.grantedTo(member).statMults().size());
        assertTrue(combined.getMemoryWithoutUpdate().getString(ChartIds.ENEMY_EFFECTS_MEMORY_KEY) == null);
    }

    @Test
    void grantedNodesTravelWithTheFleetToTheTreeBuilderBesideTheOtherEnemyRules() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        FleetMemberAPI member = memberWith(variant);
        CampaignFleetAPI fleet = fleetWith(member);
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ENEMY_FREEBOOTERS_CHARGE, 1f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_HULLBREACHER_ROUNDS, 1f), new AppliedEffect(ChartModifier.CHART_ENEMY_KINETIC_DAMAGE_PERCENT, 20f)));

        ChartEnemyShipEffects.grant(fleet, context);

        assertEquals(Set.of("freebooters_charge_1", "hullbreacher_rounds_1"),
                Set.copyOf(ChartFleetDifficulty.INSTANCE.grantedNodeIds(fleet.getMemoryWithoutUpdate())));
        assertEquals(Map.of(ChartFleetStat.ENEMY_KINETIC_DAMAGE_DEALT, 1.2f), ChartEnemyShipEffects.grantedTo(member).statMults());
        verify(variant).addMod(SkillTreeHullMod.ID);
    }

    @Test
    void fleetsTheChartGrantedNoNodesHandTheTreeBuilderNone() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        CampaignFleetAPI fleet = fleetWith(memberWith(variant));

        ChartEnemyShipEffects.grant(fleet, enemyRules());

        assertNull(ChartFleetDifficulty.INSTANCE.grantedNodeIds(fleet.getMemoryWithoutUpdate()));
    }

    @Test
    void fleetsTheChartGrantedNothingGetNoEffects() {
        FleetMemberAPI member = memberWith(mock(ShipVariantAPI.class));
        CampaignFleetAPI fleet = fleetWith(member);

        ChartEnemyShipEffects.grant(fleet, ChartGenContext.none());

        verify(fleet.getMemoryWithoutUpdate(), never()).set(anyString(), any());
        assertSame(ChartEnemyShipEffects.Granted.NONE, ChartEnemyShipEffects.grantedTo(member));
        assertTrue(ChartEnemyShipEffects.INSTANCE.contributions(new ShipEffectContext(null, member, null, null)).isEmpty());
        assertSame(ChartEnemyShipEffects.Granted.NONE, ChartEnemyShipEffects.grantedTo(null));
    }

    @Test
    void grantedShipsCaptureFasterAndTheirShipsAndFightersDealMoreOfTheirDamageType() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        FleetMemberAPI member = memberWith(variant);
        ChartEnemyShipEffects.grant(fleetWith(member), enemyRules());
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        MutableStat captureRate = new MutableStat(1f);
        when(stats.getFleetMember()).thenReturn(member);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getStat(Stats.SHIP_OBJECTIVE_CAP_RATE_MULT)).thenReturn(captureRate);
        ShipAPI ship = mock(ShipAPI.class);
        ShipAPI fighter = mock(ShipAPI.class);
        when(ship.getFleetMember()).thenReturn(member);

        ChartEnemyShipEffects.INSTANCE.applyToShip(stats);
        ChartEnemyShipEffects.INSTANCE.afterShipCreation(ship, null);
        ChartEnemyShipEffects.INSTANCE.applyToFighter(fighter, ship);

        verify(variant).addMod(SkillTreeHullMod.ID);
        assertEquals(1.5f, captureRate.getModifiedValue(), TOLERANCE);
        verify(ship).addListener(any(ChartEnemyDamageListener.class));
        verify(fighter).addListener(any(ChartEnemyDamageListener.class));
    }

    @Test
    void aGrantedShipsModulesGetItsShipRulesAndDamageListener() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        FleetMemberAPI member = memberWith(variant);
        ChartEnemyShipEffects.grant(fleetWith(member), enemyRules());
        ShipEffectContext parentContext = new ShipEffectContext(new ShipSkillData(), member, variant, HullSize.CAPITAL_SHIP);
        MutableShipStatsAPI moduleStats = mock(MutableShipStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        MutableStat captureRate = new MutableStat(1f);
        when(moduleStats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getStat(Stats.SHIP_OBJECTIVE_CAP_RATE_MULT)).thenReturn(captureRate);
        ShipAPI module = mock(ShipAPI.class);

        ChartEnemyShipEffects.INSTANCE.applyToModule(parentContext, moduleStats);
        ChartEnemyShipEffects.INSTANCE.afterModuleCreation(parentContext, module);

        assertEquals(1.5f, captureRate.getModifiedValue(), TOLERANCE);
        verify(module).addListener(any(ChartEnemyDamageListener.class));
    }

    @Test
    void nodesGrantedWithoutATreeReachTheModulesAsPermanentTotals() {
        ShipVariantAPI moduleVariant = mock(ShipVariantAPI.class);
        when(moduleVariant.getHullSize()).thenReturn(HullSize.CRUISER);
        SkillTypeEffect fluxCapacity = new SkillTypeEffect(SkillEffect.byName("FLUX_CAPACITY_PERCENT"), 10f);
        ResolvedTree parentTree = mock(ResolvedTree.class);
        when(parentTree.contributions()).thenReturn(List.of(
                EffectContribution.scaledPermanent(new GrantedNodeOrigin("hullbreacher_rounds_1"), "granted_", List.of(fluxCapacity)),
                EffectContribution.scaledPermanent("tree node", "tree_", List.of(fluxCapacity))));
        List<EffectContribution> moduleNodes = List.of(EffectContribution.scaledPermanent("granted", "granted_", List.of(fluxCapacity, fluxCapacity)),
                new EffectContribution("burst", "burst_", List.of(fluxCapacity), 30f, null, true, true));
        ShipEffectContext parentContext = new ShipEffectContext(new ShipSkillData(), memberWith(mock(ShipVariantAPI.class)), null, HullSize.CAPITAL_SHIP);

        Map<SkillEffect, Float> moduleTotals;
        try (MockedStatic<GrantedNodes> grantedNodes = Mockito.mockStatic(GrantedNodes.class)) {
            grantedNodes.when(() -> GrantedNodes.withoutTree(eq(List.of("hullbreacher_rounds_1")),
                    argThat(context -> context.variant() == moduleVariant), eq(ChartEnemyShipEffects.NODE_MOD_ID_PREFIX))).thenReturn(moduleNodes);
            moduleTotals = ChartEnemyShipEffects.INSTANCE.moduleContributions(parentContext, parentTree, moduleVariant);
        }

        assertEquals(Map.of(SkillEffect.byName("FLUX_CAPACITY_PERCENT"), 20f), moduleTotals);
        assertTrue(ChartEnemyShipEffects.INSTANCE.moduleContributions(parentContext, mock(ResolvedTree.class), moduleVariant).isEmpty());
    }

    @Test
    void theEnemyDamageListenerRaisesOnlyItsDamageType() {
        ChartEnemyDamageListener listener = ChartEnemyDamageListener.of(Map.of(ChartFleetStat.ENEMY_KINETIC_DAMAGE_DEALT, 1.2f));
        List<Object> registered = new ArrayList<>();
        CombatEngineAPI engine = combatEngine(registered);
        try (MockedStatic<Global> global = Mockito.mockStatic(Global.class)) {
            global.when(Global::getCombatEngine).thenReturn(engine);
            CombatEntityAPI missile = mock(CombatEntityAPI.class);
            DamageAPI kinetic = damageOf(DamageType.KINETIC);
            DamageAPI energy = damageOf(DamageType.ENERGY);

            assertNull(listener.modifyDamageDealt(null, missile, kinetic, null, false));
            assertNull(listener.modifyDamageDealt(null, missile, energy, null, true));
            String modId = blenderIn(registered).modifyDamageTaken(null, missile, kinetic, null, false);

            assertNotNull(modId);
            assertEquals(1.2f, kinetic.getModifier().getMultStatMod(modId).getValue(), TOLERANCE);
            assertNull(blenderIn(registered).modifyDamageTaken(null, missile, energy, null, true));
            assertTrue(energy.getModifier().getMultMods().isEmpty());
        }
        assertNull(ChartEnemyDamageListener.of(Map.of(ChartFleetStat.ENEMY_OBJECTIVE_CAPTURE_RATE, 1.5f)));
    }

    @Test
    void onAShipTheEnemyDamageListenerScalesTheHitsBaseDamage() {
        ChartEnemyDamageListener listener = ChartEnemyDamageListener.of(Map.of(ChartFleetStat.ENEMY_KINETIC_DAMAGE_DEALT, 1.2f));
        List<Object> registered = new ArrayList<>();
        CombatEngineAPI engine = combatEngine(registered);
        try (MockedStatic<Global> global = Mockito.mockStatic(Global.class)) {
            global.when(Global::getCombatEngine).thenReturn(engine);
            ShipAPI target = mock(ShipAPI.class);
            when(target.getMutableStats()).thenReturn(mock(MutableShipStatsAPI.class));
            DamageAPI kinetic = damageOf(DamageType.KINETIC);

            listener.modifyDamageDealt(null, target, kinetic, null, false);

            assertNull(blenderIn(registered).modifyDamageTaken(null, target, kinetic, null, false));
            verify(kinetic).setDamage(AdditionalMatchers.eq(120f, 1e-3f));
            assertTrue(kinetic.getModifier().getMultMods().isEmpty());
        }
    }

    @Test
    void aPartlyConvertedHitTakesEachTypesMultByItsShare() {
        ChartEnemyDamageListener listener = ChartEnemyDamageListener.of(Map.of(ChartFleetStat.ENEMY_KINETIC_DAMAGE_DEALT, 1.2f,
                ChartFleetStat.ENEMY_HIGH_EXPLOSIVE_DAMAGE_DEALT, 1.5f));
        ShipAPI attacker = mock(ShipAPI.class);
        HitMix.Resolver converter = hit -> hit.convert(DamageType.KINETIC, DamageType.HIGH_EXPLOSIVE, 0.4f);
        when(attacker.hasListenerOfClass(HitMix.Resolver.class)).thenReturn(true);
        when(attacker.getListeners(HitMix.Resolver.class)).thenReturn(List.of(converter));
        DamagingProjectileAPI projectile = mock(DamagingProjectileAPI.class);
        when(projectile.getSource()).thenReturn(attacker);
        List<Object> registered = new ArrayList<>();
        CombatEngineAPI engine = combatEngine(registered);
        try (MockedStatic<Global> global = Mockito.mockStatic(Global.class)) {
            global.when(Global::getCombatEngine).thenReturn(engine);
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
    }

    private static CombatEngineAPI combatEngine(List<Object> registered) {
        CombatEngineAPI engine = mock(CombatEngineAPI.class);
        CombatListenerManagerAPI listeners = mock(CombatListenerManagerAPI.class);
        when(engine.getCustomData()).thenReturn(new HashMap<>());
        when(engine.getListenerManager()).thenReturn(listeners);
        doAnswer(call -> registered.add(call.getArgument(0))).when(listeners).addListener(any());
        when(listeners.getListeners(any())).thenAnswer(call -> {
            Class<?> listenerType = call.getArgument(0);
            return registered.stream().filter(listenerType::isInstance).toList();
        });
        return engine;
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

    private static ChartGenContext criticalStrikeAndAuraRules() {
        return ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ENEMY_CRITICAL_STRIKE_CHANCE_FLAT, 10f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_CRITICAL_STRIKE_CHANCE_PERCENT, 25f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_CRITICAL_STRIKE_MULTIPLIER_FLAT, 30f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_AURA_AREA_OF_EFFECT_PERCENT, 40f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_CRITICAL_STRIKE_DAMAGE_TAKEN_PERCENT, -40f)));
    }

    private static Map<SkillEffect, Float> magnitudes(List<SkillTypeEffect> effects) {
        Map<SkillEffect, Float> magnitudes = new HashMap<>();
        effects.forEach(effect -> magnitudes.merge(effect.effect(), effect.magnitude(), Float::sum));
        return magnitudes;
    }

    @Test
    void criticalStrikeAndAuraAreaRollsReachEnemyShipsAndTheirModulesAsSkillEffects() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        FleetMemberAPI member = memberWith(variant);
        ChartEnemyShipEffects.grant(fleetWith(member), criticalStrikeAndAuraRules());
        Map<SkillEffect, Float> expected = Map.of(SkillEffect.byName("CRITICAL_STRIKE_CHANCE_FLAT"), 10f,
                SkillEffect.byName("CRITICAL_STRIKE_CHANCE_PERCENT"), 25f, SkillEffect.byName("CRITICAL_STRIKE_MULTIPLIER_FLAT"), 30f,
                SkillEffect.byName("AURA_AREA_OF_EFFECT_PERCENT"), 40f);

        List<EffectContribution> contributions = ChartEnemyShipEffects.INSTANCE.contributions(new ShipEffectContext(null, member, null, HullSize.CRUISER));
        ShipVariantAPI moduleVariant = mock(ShipVariantAPI.class);
        when(moduleVariant.getHullSize()).thenReturn(HullSize.DESTROYER);
        Map<SkillEffect, Float> moduleTotals = ChartEnemyShipEffects.INSTANCE.moduleContributions(
                new ShipEffectContext(new ShipSkillData(), member, variant, HullSize.CRUISER), mock(ResolvedTree.class), moduleVariant);

        assertEquals(1, contributions.size());
        assertEquals(ChartEnemyShipEffects.EFFECT_MOD_ID_PREFIX, contributions.get(0).modIdPrefix());
        assertEquals(expected, magnitudes(contributions.get(0).effects()));
        assertEquals(expected, moduleTotals);
        assertEquals(Map.of(ChartFleetStat.ENEMY_CRITICAL_STRIKE_DAMAGE_TAKEN, 0.6f), ChartEnemyShipEffects.grantedTo(member).statMults());
    }

    @Test
    void enemyShipsAndTheirStrikecraftTakeLessExtraDamageFromCriticalStrikes() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        FleetMemberAPI member = memberWith(variant);
        ChartEnemyShipEffects.grant(fleetWith(member), criticalStrikeAndAuraRules());
        StatBonus shipTaken = new StatBonus();
        StatBonus fighterTaken = new StatBonus();
        MutableShipStatsAPI stats = statsWithExtraDamageTaken(shipTaken);
        when(stats.getFleetMember()).thenReturn(member);
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getFleetMember()).thenReturn(member);
        ShipAPI fighter = mock(ShipAPI.class);
        MutableShipStatsAPI fighterStats = statsWithExtraDamageTaken(fighterTaken);
        when(fighter.getMutableStats()).thenReturn(fighterStats);

        ChartEnemyShipEffects.INSTANCE.applyToShip(stats);
        ChartEnemyShipEffects.INSTANCE.applyToFighter(fighter, ship);

        assertEquals(0.6f, shipTaken.getMult(), TOLERANCE);
        assertEquals(0.6f, fighterTaken.getMult(), TOLERANCE);
    }

    private static MutableShipStatsAPI statsWithExtraDamageTaken(StatBonus taken) {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getMod(CriticalHits.Stat.EXTRA_DAMAGE_TAKEN.key(WeaponScope.ALL))).thenReturn(taken);
        return stats;
    }

    @Test
    void auraShipsAreChosenAtGenerationAndOnlyTheyCarryTheirHullItemsAura() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        FleetMemberAPI first = MockShips.member("first").variant(variant).build();
        FleetMemberAPI second = MockShips.member("second").variant(variant).build();
        FleetMemberAPI third = MockShips.member("third").variant(variant).build();
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ENEMY_ANGER_AURA_SHIPS, 2f)));
        assertEquals(Map.of("unique_anger", 2), context.enemyAuraShips());

        ChartEnemyShipEffects.grant(fleetWith(first, second, third), context);

        ChartEnemyShipEffects.Granted granted = ChartEnemyShipEffects.grantedTo(first);
        assertEquals(2, granted.auraHullItemIdByMemberId().size());
        assertEquals(Set.of("unique_anger"), Set.copyOf(granted.auraHullItemIdByMemberId().values()));
        List<FleetMemberAPI> carriers = new ArrayList<>();
        for (FleetMemberAPI member : List.of(first, second, third)) {
            if (granted.auraHullItemIdOf(member) != null) {
                carriers.add(member);
            }
        }
        assertEquals(2, carriers.size());
        FleetMemberAPI bystander = List.of(first, second, third).stream().filter(member -> !carriers.contains(member)).findFirst().orElseThrow();
        assertTrue(ChartEnemyShipEffects.INSTANCE.contributions(new ShipEffectContext(null, bystander, null, HullSize.CRUISER)).isEmpty());
        Object carrierKey = ChartEnemyShipEffects.INSTANCE.cacheKey(new ShipEffectContext(null, carriers.get(0), null, HullSize.CRUISER));
        Object bystanderKey = ChartEnemyShipEffects.INSTANCE.cacheKey(new ShipEffectContext(null, bystander, null, HullSize.CRUISER));
        assertNotEquals(carrierKey, bystanderKey);
    }

    @Test
    void eliteShipsAreChosenAtGenerationAndOnlyTheyRaiseTheirNotablesAndDropMoreItems() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        FleetMemberAPI first = MockShips.member("first").variant(variant).build();
        FleetMemberAPI second = MockShips.member("second").variant(variant).build();
        FleetMemberAPI third = MockShips.member("third").variant(variant).build();
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ENEMY_ELITE_SHIPS, 2f)));
        assertEquals(2, context.eliteShips());
        CampaignFleetAPI fleet = fleetWith(first, second, third);

        ChartEnemyShipEffects.grant(fleet, context);

        List<FleetMemberAPI> elites = new ArrayList<>();
        for (FleetMemberAPI member : List.of(first, second, third)) {
            if (ChartEnemyShipEffects.isElite(fleet, member)) {
                elites.add(member);
            }
        }
        assertEquals(2, elites.size());
        FleetMemberAPI ordinary = List.of(first, second, third).stream().filter(member -> !elites.contains(member)).findFirst().orElseThrow();
        List<EffectContribution> eliteContributions = ChartEnemyShipEffects.INSTANCE.contributions(new ShipEffectContext(null, elites.get(0), null, HullSize.CRUISER));
        assertEquals(1, eliteContributions.size());
        assertEquals(Map.of(SkillEffect.byName("CHOSEN_NOTABLES_EFFECT_PERCENT"), 100f), magnitudes(eliteContributions.get(0).effects()));
        assertTrue(ChartEnemyShipEffects.INSTANCE.contributions(new ShipEffectContext(null, ordinary, null, HullSize.CRUISER)).isEmpty());
        assertNotEquals(ChartEnemyShipEffects.INSTANCE.cacheKey(new ShipEffectContext(null, elites.get(0), null, HullSize.CRUISER)),
                ChartEnemyShipEffects.INSTANCE.cacheKey(new ShipEffectContext(null, ordinary, null, HullSize.CRUISER)));
        assertEquals(1.5f, ChartEliteShips.itemQuantityMult(ChartEnemyShipEffects.isElite(fleet, elites.get(0))), TOLERANCE);
        assertEquals(1f, ChartEliteShips.itemQuantityMult(ChartEnemyShipEffects.isElite(fleet, ordinary)), TOLERANCE);
        assertEquals(3, ChartEliteShips.BOOSTED_NOTABLES);
    }

    @Test
    void uniqueItemAndDamageRollsReachEnemyShipsAsTheirOwnEffects() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        FleetMemberAPI member = memberWith(variant);
        ChartEnemyShipEffects.grant(fleetWith(member), ChartGenContext.of(List.of(
                new AppliedEffect(ChartModifier.CHART_ENEMY_HELPLESS_CRITICAL_STRIKE_CHANCE_FLAT, 20f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_CRITICAL_STRIKE_EMP_PERCENT, 15f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_DAMAGE_TO_CREWED_SHIP_PERCENT, 30f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_DISPLACER_FAILSAFE_HULL_PERCENT, 30f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_TERMINAL_DESCENT_HULL_DAMAGE_TAKEN_PERCENT, -25f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_SHIELD_DAMAGE_PASSED_TO_ALLY_PERCENT, 30f))));

        List<EffectContribution> contributions = ChartEnemyShipEffects.INSTANCE.contributions(new ShipEffectContext(null, member, null, HullSize.CRUISER));

        assertEquals(Map.of(SkillEffect.byName("CRITICAL_STRIKE_CHANCE_AGAINST_HELPLESS_SHIP_FLAT"), 20f, SkillEffect.byName("CRITICAL_STRIKE_EMP_PERCENT"), 15f,
                SkillEffect.byName("DAMAGE_TO_CREWED_SHIP_PERCENT"), 30f, SkillEffect.byName("DISPLACER_FAILSAFE_HULL_PERCENT"), 30f,
                SkillEffect.byName("TERMINAL_DESCENT_HULL_DAMAGE_TAKEN_PERCENT"), -25f, SkillEffect.byName("SHIELD_DAMAGE_PASSED_TO_ALLY_PERCENT"), 30f),
                magnitudes(contributions.get(0).effects()));
    }
}
