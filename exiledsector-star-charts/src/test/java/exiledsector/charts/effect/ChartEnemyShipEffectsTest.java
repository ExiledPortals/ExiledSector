package exiledsector.charts.effect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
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
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.listeners.CombatListenerManagerAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.ChartIds;
import exiledsector.charts.StarChartSettings;
import exiledsector.charts.StarChartsDomain;
import exiledsector.charts.anomaly.HeldGuards;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.effectsource.ShipEffectContext;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.npc.grant.NpcGrantInflationListener;
import exiledsector.skills.npc.grant.NpcGrantOrigin;
import exiledsector.skills.npc.grant.NpcGrantSet;
import exiledsector.skills.npc.grant.NpcGrantSource;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.damage.HitMix;
import exiledsector.skills.skilleffect.damage.MixedHitBlender;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.AdditionalMatchers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ChartEnemyShipEffectsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static final float TOLERANCE = 0.0001f;

    private static ChartGenContext enemyRules() {
        return ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ENEMY_OBJECTIVE_CAPTURE_RATE_MULT, 50f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_KINETIC_DAMAGE_MULT, 20f),
                new AppliedEffect(ChartModifier.CHART_TOP_SPEED_MULT, -20f)));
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
        assertTrue(ChartEnemyShipEffects.grantedNodeIds(fleet.getMemoryWithoutUpdate()).isEmpty());
        assertNull(fleet.getMemoryWithoutUpdate().getString(NpcGrants.MEMORY_KEY));
    }

    @Test
    void inflationThatSwapsInAFreshVariantGetsTheHullModBackOnlyOnGrantedFleets() {
        ShipVariantAPI granted = TestVariant.create();
        FleetMemberAPI member = memberWith(granted);
        CampaignFleetAPI fleet = fleetWith(member);
        ChartEnemyShipEffects.grant(fleet, enemyRules());
        ShipVariantAPI inflated = TestVariant.create();
        when(member.getVariant()).thenReturn(inflated);
        ShipVariantAPI untouched = mock(ShipVariantAPI.class);
        CampaignFleetAPI ungranted = fleetWith(memberWith(untouched));

        new ChartEnemyInflationListener().reportFleetInflated(fleet, null);
        new ChartEnemyInflationListener().reportFleetInflated(ungranted, null);

        verify(inflated).addMod(SkillTreeHullMod.ID);
        verify(untouched, never()).addMod(anyString());
    }

    @Test
    void aFleetWhoseOnlyGrantsAreNotTheChartsGetsTheHullModOnlyOnItsGrantedShips() {
        ShipVariantAPI granted = TestVariant.create();
        ShipVariantAPI ungranted = TestVariant.create();
        FleetMemberAPI grantedMember = TestMember.member("granted").variant(granted).build();
        CampaignFleetAPI fleet = fleetWith(grantedMember, TestMember.member("ungranted").variant(ungranted).build());
        NpcGrants.writer(new NpcGrantOrigin(StarChartsDomain.ID, "volumeLike", null)).memberNodes("granted", List.of("some_node_1")).writeTo(fleet);

        new ChartEnemyInflationListener().reportFleetInflated(fleet, null);
        new NpcGrantInflationListener().reportFleetInflated(fleet, null);

        verify(granted, atLeastOnce()).addMod(SkillTreeHullMod.ID);
        verify(ungranted, never()).addMod(anyString());
    }

    @Test
    void inBattleTheMemberReadsItsOwnFleetRatherThanTheCombinedOne() {
        ShipVariantAPI variant = TestVariant.create();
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
        ShipVariantAPI variant = TestVariant.create();
        FleetMemberAPI member = memberWith(variant);
        CampaignFleetAPI fleet = fleetWith(member);
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ENEMY_FREEBOOTERS_CHARGE, 1f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_HULLBREACHER_ROUNDS, 1f), new AppliedEffect(ChartModifier.CHART_ENEMY_KINETIC_DAMAGE_MULT, 20f)));

        ChartEnemyShipEffects.grant(fleet, context);

        assertEquals(Set.of("freebooters_charge_1", "hullbreacher_rounds_1"),
                Set.copyOf(ChartFleetDifficulty.INSTANCE.grantedNodeIds(fleet.getMemoryWithoutUpdate())));
        assertEquals(Map.of(ChartFleetStat.ENEMY_KINETIC_DAMAGE_DEALT, 1.2f), ChartEnemyShipEffects.grantedTo(member).statMults());
        verify(variant).addMod(SkillTreeHullMod.ID);
    }

    @Test
    void fleetsTheChartGrantedNoNodesHandTheTreeBuilderNone() {
        ShipVariantAPI variant = TestVariant.create();
        CampaignFleetAPI fleet = fleetWith(memberWith(variant));

        ChartEnemyShipEffects.grant(fleet, enemyRules());

        assertNull(ChartFleetDifficulty.INSTANCE.grantedNodeIds(fleet.getMemoryWithoutUpdate()));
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
        } finally {
            Global.LOADING_SAVE = false;
        }
    }

    @Test
    void fleetsTheChartGrantedNothingGetNoEffects() {
        FleetMemberAPI member = memberWith(mock(ShipVariantAPI.class));
        CampaignFleetAPI fleet = fleetWith(member);

        ChartEnemyShipEffects.grant(fleet, ChartGenContext.none());

        verify(fleet.getMemoryWithoutUpdate(), never()).set(anyString(), any());
        assertSame(ChartEnemyShipEffects.Granted.NONE, ChartEnemyShipEffects.grantedTo(member));
        assertTrue(NpcGrantSource.INSTANCE.contributions(new ShipEffectContext(null, member, null, null)).isEmpty());
        assertSame(ChartEnemyShipEffects.Granted.NONE, ChartEnemyShipEffects.grantedTo(null));
    }

    @Test
    void grantedShipsCaptureFasterAndTheirShipsAndFightersDealMoreOfTheirDamageType() {
        ShipVariantAPI variant = TestVariant.create();
        FleetMemberAPI member = memberWith(variant);
        ChartEnemyShipEffects.grant(fleetWith(member), enemyRules());
        MutableShipStatsAPI stats = member.getStats();
        MutableStat captureRate = stats.getDynamic().getStat(Stats.SHIP_OBJECTIVE_CAP_RATE_MULT);
        ShipAPI ship = TestShip.ship().member(member).build();
        ShipAPI fighter = TestShip.fighter().build();

        ChartEnemyShipEffects.INSTANCE.applyToShip(stats);
        ChartEnemyShipEffects.INSTANCE.afterShipCreation(ship, null);
        ChartEnemyShipEffects.INSTANCE.applyToFighter(fighter, ship);

        verify(variant).addMod(SkillTreeHullMod.ID);
        assertEquals(1.5f, captureRate.getModifiedValue(), TOLERANCE);
        verify(ship).addListener(any(ChartEnemyDamageListener.class));
        verify(fighter).addListener(any(ChartEnemyDamageListener.class));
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
    void theEnemyDamageListenerRaisesOnlyItsDamageType() {
        ChartEnemyDamageListener listener = ChartEnemyDamageListener.of(Map.of(ChartFleetStat.ENEMY_KINETIC_DAMAGE_DEALT, 1.2f));
        List<Object> registered = registeredCombatListeners();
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
        assertNull(ChartEnemyDamageListener.of(Map.of(ChartFleetStat.ENEMY_OBJECTIVE_CAPTURE_RATE, 1.5f)));
    }

    @Test
    void onAShipTheEnemyDamageListenerScalesTheHitsBaseDamage() {
        ChartEnemyDamageListener listener = ChartEnemyDamageListener.of(Map.of(ChartFleetStat.ENEMY_KINETIC_DAMAGE_DEALT, 1.2f));
        List<Object> registered = registeredCombatListeners();
        ShipAPI target = TestShip.create();
        DamageAPI kinetic = damageOf(DamageType.KINETIC);

        listener.modifyDamageDealt(null, target, kinetic, null, false);

        assertNull(blenderIn(registered).modifyDamageTaken(null, target, kinetic, null, false));
        verify(kinetic).setDamage(AdditionalMatchers.eq(120f, 1e-3f));
        assertTrue(kinetic.getModifier().getMultMods().isEmpty());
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

    private static ChartGenContext criticalStrikeAndAuraRules() {
        return ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ENEMY_CRITICAL_STRIKE_CHANCE_FLAT, 10f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_CRITICAL_STRIKE_CHANCE_PERCENT, 25f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_CRITICAL_STRIKE_MULTIPLIER_FLAT, 30f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_AURA_AREA_OF_EFFECT_PERCENT, 40f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_CRITICAL_STRIKE_DAMAGE_TAKEN_MULT, -40f)));
    }

    private static Map<SkillEffect, Float> magnitudes(List<SkillTypeEffect> effects) {
        Map<SkillEffect, Float> magnitudes = new HashMap<>();
        effects.forEach(effect -> magnitudes.merge(effect.effect(), effect.magnitude(), Float::sum));
        return magnitudes;
    }

    @Test
    void criticalStrikeAndAuraAreaRollsReachEnemyShipsAndOnlyCriticalStrikeRollsTheirModules() {
        ShipVariantAPI variant = TestVariant.create();
        FleetMemberAPI member = memberWith(variant);
        ChartEnemyShipEffects.grant(fleetWith(member), criticalStrikeAndAuraRules());
        Map<SkillEffect, Float> expected = Map.of(SkillEffect.byName("CRITICAL_STRIKE_CHANCE_FLAT"), 10f,
                SkillEffect.byName("CRITICAL_STRIKE_CHANCE_PERCENT"), 25f, SkillEffect.byName("CRITICAL_STRIKE_MULTIPLIER_FLAT"), 30f,
                SkillEffect.byName("AURA_AREA_OF_EFFECT_PERCENT"), 40f);

        List<EffectContribution> contributions = NpcGrantSource.INSTANCE.contributions(new ShipEffectContext(null, member, null, HullSize.CRUISER));
        ShipVariantAPI moduleVariant = TestVariant.of(HullSize.DESTROYER);
        Map<SkillEffect, Float> moduleTotals = NpcGrantSource.INSTANCE.moduleContributions(
                new ShipEffectContext(new ShipSkillData(), member, variant, HullSize.CRUISER), mock(ResolvedTree.class), moduleVariant);

        assertEquals(1, contributions.size());
        assertEquals("Star Chart modifiers", NpcGrantSource.INSTANCE.originName(contributions.get(0).origin(), null));
        assertEquals(expected, magnitudes(contributions.get(0).effects()));
        Map<SkillEffect, Float> expectedOnModules = new HashMap<>(expected);
        expectedOnModules.remove(SkillEffect.byName("AURA_AREA_OF_EFFECT_PERCENT"));
        assertEquals(expectedOnModules, moduleTotals);
        assertEquals(Map.of(ChartFleetStat.ENEMY_CRITICAL_STRIKE_DAMAGE_TAKEN, 0.6f), ChartEnemyShipEffects.grantedTo(member).statMults());
    }

    @Test
    void enemyShipsAndTheirStrikecraftTakeLessExtraDamageFromCriticalStrikes() {
        ShipVariantAPI variant = TestVariant.create();
        FleetMemberAPI member = memberWith(variant);
        ChartEnemyShipEffects.grant(fleetWith(member), criticalStrikeAndAuraRules());
        MutableShipStatsAPI stats = member.getStats();
        ShipAPI ship = TestShip.ship().member(member).build();
        ShipAPI fighter = TestShip.fighter().build();
        StatBonus shipTaken = extraDamageTaken(stats);
        StatBonus fighterTaken = extraDamageTaken(fighter.getMutableStats());

        ChartEnemyShipEffects.INSTANCE.applyToShip(stats);
        ChartEnemyShipEffects.INSTANCE.applyToFighter(fighter, ship);

        assertEquals(0.6f, shipTaken.getMult(), TOLERANCE);
        assertEquals(0.6f, fighterTaken.getMult(), TOLERANCE);
    }

    private static StatBonus extraDamageTaken(MutableShipStatsAPI stats) {
        return stats.getDynamic().getMod(CriticalHits.Stat.EXTRA_DAMAGE_TAKEN.key(WeaponScope.ALL));
    }

    @Test
    void auraShipsAreChosenAtGenerationAndOnlyTheyCarryTheirHullItemsAura() {
        ShipVariantAPI variant = TestVariant.create();
        FleetMemberAPI first = TestMember.member("first").variant(variant).build();
        FleetMemberAPI second = TestMember.member("second").variant(variant).build();
        FleetMemberAPI third = TestMember.member("third").variant(variant).build();
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ENEMY_ANGER_AURA_SHIPS, 2f)));
        assertEquals(Map.of("unique_anger", 2), context.enemyAuraShips());

        CampaignFleetAPI fleet = fleetWith(first, second, third);
        ChartEnemyShipEffects.grant(fleet, context);

        NpcGrantSet chartGrants = NpcGrants.recorded(fleet.getMemoryWithoutUpdate()).set(ChartEnemyShipEffects.GRANT_ORIGIN);
        assertEquals(2, chartGrants.byMemberId().size());
        List<FleetMemberAPI> carriers = new ArrayList<>();
        for (FleetMemberAPI member : List.of(first, second, third)) {
            List<String> auras = chartGrants.memberGrants(member.getId()).auraHullItemIds();
            if (!auras.isEmpty()) {
                assertEquals(List.of("unique_anger"), auras);
                carriers.add(member);
            }
        }
        assertEquals(2, carriers.size());
        FleetMemberAPI bystander = List.of(first, second, third).stream().filter(member -> !carriers.contains(member)).findFirst().orElseThrow();
        assertTrue(NpcGrantSource.INSTANCE.contributions(new ShipEffectContext(null, bystander, null, HullSize.CRUISER)).isEmpty());
        Object carrierKey = NpcGrantSource.INSTANCE.cacheKey(new ShipEffectContext(null, carriers.get(0), null, HullSize.CRUISER));
        Object bystanderKey = NpcGrantSource.INSTANCE.cacheKey(new ShipEffectContext(null, bystander, null, HullSize.CRUISER));
        assertNotEquals(carrierKey, bystanderKey);
    }

    @Test
    void eliteShipsAreChosenAtGenerationAndOnlyTheyRaiseTheirNotablesAndDropMoreItems() {
        ShipVariantAPI variant = TestVariant.create();
        FleetMemberAPI first = TestMember.member("first").variant(variant).build();
        FleetMemberAPI second = TestMember.member("second").variant(variant).build();
        FleetMemberAPI third = TestMember.member("third").variant(variant).build();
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
        List<EffectContribution> eliteContributions = NpcGrantSource.INSTANCE.contributions(new ShipEffectContext(null, elites.get(0), null, HullSize.CRUISER));
        assertEquals(1, eliteContributions.size());
        assertEquals(Map.of(SkillEffect.byName("CHOSEN_NOTABLES_EFFECT_PERCENT"), ChartEliteShips.NOTABLE_EFFECT_PERCENT), magnitudes(eliteContributions.get(0).effects()));
        assertEquals("Star Chart modifiers", NpcGrantSource.INSTANCE.originName(eliteContributions.get(0).origin(), null));
        assertTrue(NpcGrantSource.INSTANCE.contributions(new ShipEffectContext(null, ordinary, null, HullSize.CRUISER)).isEmpty());
        assertNotEquals(NpcGrantSource.INSTANCE.cacheKey(new ShipEffectContext(null, elites.get(0), null, HullSize.CRUISER)),
                NpcGrantSource.INSTANCE.cacheKey(new ShipEffectContext(null, ordinary, null, HullSize.CRUISER)));
        assertEquals(1f + ChartEliteShips.ITEM_QUANTITY_MORE_PERCENT / 100f, ChartEliteShips.itemQuantityMult(ChartEnemyShipEffects.isElite(fleet, elites.get(0))), TOLERANCE);
        assertEquals(1f, ChartEliteShips.itemQuantityMult(ChartEnemyShipEffects.isElite(fleet, ordinary)), TOLERANCE);
    }

    @Test
    void uniqueItemAndDamageRollsReachEnemyShipsAsTheirOwnEffects() {
        ShipVariantAPI variant = TestVariant.create();
        FleetMemberAPI member = memberWith(variant);
        ChartEnemyShipEffects.grant(fleetWith(member), ChartGenContext.of(List.of(
                new AppliedEffect(ChartModifier.CHART_ENEMY_HELPLESS_CRITICAL_STRIKE_CHANCE_FLAT, 20f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_CRITICAL_STRIKE_EMP_PERCENT, 15f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_DAMAGE_TO_CREWED_SHIP_PERCENT, 30f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_DISPLACER_FAILSAFE_HULL_PERCENT, 30f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_TERMINAL_DESCENT_HULL_DAMAGE_TAKEN_MULT, -25f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_SHIELD_DAMAGE_PASSED_TO_ALLY_PERCENT, 30f))));

        List<EffectContribution> contributions = NpcGrantSource.INSTANCE.contributions(new ShipEffectContext(null, member, null, HullSize.CRUISER));

        assertEquals(Map.of(SkillEffect.byName("CRITICAL_STRIKE_CHANCE_AGAINST_HELPLESS_SHIP_FLAT"), 20f, SkillEffect.byName("CRITICAL_STRIKE_EMP_PERCENT"), 15f,
                SkillEffect.byName("DAMAGE_TO_CREWED_SHIP_PERCENT"), 30f, SkillEffect.byName("DISPLACER_FAILSAFE_HULL_PERCENT"), 30f,
                SkillEffect.byName("TERMINAL_DESCENT_HULL_DAMAGE_TAKEN_MULT"), -25f, SkillEffect.byName("SHIELD_DAMAGE_PASSED_TO_ALLY_PERCENT"), 30f),
                magnitudes(contributions.get(0).effects()));
    }

    @Test
    void aFleetSavedWithTheOldEnemyEffectsKeyMovesItsGrantsIntoTheSharedFormAndKeepsItsStatMults() {
        FleetMemberAPI first = TestMember.member("first").variant(TestVariant.create()).build();
        FleetMemberAPI second = TestMember.member("second").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = fleetWith(first, second);
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        memory.set(ChartIds.ENEMY_EFFECTS_MEMORY_KEY, "stat:ENEMY_KINETIC_DAMAGE_DEALT=1.2;node:hullbreacher_rounds_1"
                + ";effect:CRITICAL_STRIKE_CHANCE_FLAT=10.0;aura:first=unique_anger;elite:second");

        assertTrue(NpcGrants.migrate(fleet));

        assertEquals("stat:ENEMY_KINETIC_DAMAGE_DEALT=1.2", memory.getString(ChartIds.ENEMY_EFFECTS_MEMORY_KEY));
        assertEquals(Map.of(ChartFleetStat.ENEMY_KINETIC_DAMAGE_DEALT, 1.2f), ChartEnemyShipEffects.grantedTo(first).statMults());
        assertEquals(List.of("hullbreacher_rounds_1"), ChartEnemyShipEffects.grantedNodeIds(memory));
        assertTrue(ChartEnemyShipEffects.isElite(fleet, second));
        assertFalse(ChartEnemyShipEffects.isElite(fleet, first));
        NpcGrantSet chartGrants = NpcGrants.recorded(memory).set(ChartEnemyShipEffects.GRANT_ORIGIN);
        assertEquals(Map.of(SkillEffect.byName("CRITICAL_STRIKE_CHANCE_FLAT"), 10f), chartGrants.fleetWide().effects());
        assertEquals(List.of("unique_anger"), chartGrants.memberGrants("first").auraHullItemIds());
        assertFalse(NpcGrants.migrate(fleet));
        verify(fleet.getFleetData()).setSyncNeeded();
    }

    @Test
    void aGuardFleetHeldOnlyInItsSitesMemoryKeepsItsOldGrantsAndMovesThemWhenFirstRead() {
        FleetMemberAPI guard = TestMember.member("guard").variant(TestVariant.create()).build();
        CampaignFleetAPI guards = fleetWith(guard);
        MemoryAPI memory = guards.getMemoryWithoutUpdate();
        memory.set(ChartIds.ENEMY_EFFECTS_MEMORY_KEY, "node:hullbreacher_rounds_1;effect:CRITICAL_STRIKE_CHANCE_FLAT=10.0;elite:guard");
        PlanetAPI site = mock(PlanetAPI.class);
        MemoryAPI siteMemory = new Memory();
        when(site.getMemoryWithoutUpdate()).thenReturn(siteMemory);
        when(site.getLocation()).thenReturn(new Vector2f());
        HeldGuards.held(site, "$exiledSector_testGuards", () -> guards);

        assertEquals(List.of("hullbreacher_rounds_1"), ChartEnemyShipEffects.grantedNodeIds(memory));
        assertTrue(memory.contains(ChartIds.ENEMY_EFFECTS_MEMORY_KEY));
        verify(guards.getFleetData(), never()).setSyncNeeded();

        List<EffectContribution> contributions = NpcGrantSource.INSTANCE.contributions(new ShipEffectContext(null, guard, null, HullSize.CRUISER));

        assertEquals(2, contributions.size());
        assertFalse(memory.contains(ChartIds.ENEMY_EFFECTS_MEMORY_KEY));
        assertTrue(memory.contains(NpcGrants.MEMORY_KEY));
        assertTrue(ChartEnemyShipEffects.isElite(guards, guard));
        assertEquals(List.of("hullbreacher_rounds_1"), ChartEnemyShipEffects.grantedNodeIds(memory));
        verify(guards.getFleetData()).setSyncNeeded();
    }

    @Test
    void anOldKeyHoldingOnlyStatMultsStaysAndOneHoldingOnlyGrantsIsRemoved() {
        CampaignFleetAPI statsOnly = fleetWith(memberWith(TestVariant.create()));
        statsOnly.getMemoryWithoutUpdate().set(ChartIds.ENEMY_EFFECTS_MEMORY_KEY, "stat:ENEMY_KINETIC_DAMAGE_DEALT=1.2");
        CampaignFleetAPI grantsOnly = fleetWith(memberWith(TestVariant.create()));
        grantsOnly.getMemoryWithoutUpdate().set(ChartIds.ENEMY_EFFECTS_MEMORY_KEY, "node:hullbreacher_rounds_1");

        assertFalse(NpcGrants.migrate(statsOnly));
        assertFalse(NpcGrants.migrate(fleetWith(memberWith(TestVariant.create()))));
        assertTrue(NpcGrants.migrate(grantsOnly));

        assertEquals("stat:ENEMY_KINETIC_DAMAGE_DEALT=1.2", statsOnly.getMemoryWithoutUpdate().getString(ChartIds.ENEMY_EFFECTS_MEMORY_KEY));
        assertFalse(grantsOnly.getMemoryWithoutUpdate().contains(ChartIds.ENEMY_EFFECTS_MEMORY_KEY));
        assertEquals(List.of("hullbreacher_rounds_1"), ChartEnemyShipEffects.grantedNodeIds(grantsOnly.getMemoryWithoutUpdate()));
    }

    @Test
    void theLoadSweepMovesOldGrantsOfFleetsInEveryStarSystemAndHyperspace() {
        CampaignFleetAPI inSystem = fleetWith(memberWith(TestVariant.create()));
        inSystem.getMemoryWithoutUpdate().set(ChartIds.ENEMY_EFFECTS_MEMORY_KEY, "node:hullbreacher_rounds_1");
        CampaignFleetAPI inHyperspace = fleetWith(memberWith(TestVariant.create()));
        inHyperspace.getMemoryWithoutUpdate().set(ChartIds.ENEMY_EFFECTS_MEMORY_KEY, "elite:anyone");
        CampaignFleetAPI withoutOldKey = fleetWith(memberWith(TestVariant.create()));
        SectorAPI sector = mock(SectorAPI.class);
        StarSystemAPI system = mock(StarSystemAPI.class);
        LocationAPI hyperspace = mock(LocationAPI.class);
        when(sector.getStarSystems()).thenReturn(List.of(system));
        when(sector.getHyperspace()).thenReturn(hyperspace);
        when(system.getFleets()).thenReturn(List.of(inSystem, withoutOldKey));
        when(hyperspace.getFleets()).thenReturn(List.of(inHyperspace));

        assertEquals(2, ChartEnemyShipEffects.moveLegacyGrants(sector));
        assertFalse(inSystem.getMemoryWithoutUpdate().contains(ChartIds.ENEMY_EFFECTS_MEMORY_KEY));
        assertFalse(inHyperspace.getMemoryWithoutUpdate().contains(ChartIds.ENEMY_EFFECTS_MEMORY_KEY));
    }

    @Test
    void switchingStarChartsOffStopsItsEnemyGrantsUntilItIsSwitchedBackOn() {
        FleetMemberAPI member = memberWith(TestVariant.create());
        CampaignFleetAPI fleet = fleetWith(member);
        ChartEnemyShipEffects.grant(fleet, ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ENEMY_CRITICAL_STRIKE_CHANCE_FLAT, 10f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_HULLBREACHER_ROUNDS, 1f), new AppliedEffect(ChartModifier.CHART_ENEMY_ELITE_SHIPS, 1f))));
        ShipEffectContext context = new ShipEffectContext(null, member, null, HullSize.CRUISER);

        try {
            StarChartSettings.SWITCH.setForTests(false);

            assertTrue(NpcGrantSource.INSTANCE.contributions(context).isEmpty());
            assertTrue(ChartEnemyShipEffects.grantedNodeIds(fleet.getMemoryWithoutUpdate()).isEmpty());
            assertFalse(ChartEnemyShipEffects.isElite(fleet, member));
        } finally {
            StarChartSettings.SWITCH.setForTests(true);
        }

        assertEquals(2, NpcGrantSource.INSTANCE.contributions(context).size());
        assertEquals(List.of("hullbreacher_rounds_1"), ChartEnemyShipEffects.grantedNodeIds(fleet.getMemoryWithoutUpdate()));
        assertTrue(ChartEnemyShipEffects.isElite(fleet, member));
    }
}
