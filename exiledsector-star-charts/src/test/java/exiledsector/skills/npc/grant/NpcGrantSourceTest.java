package exiledsector.skills.npc.grant;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.charts.StarChartsDomain;
import exiledsector.charts.effect.ChartEnemyShipEffects;
import exiledsector.effectsource.GrantedNodeOrigin;
import exiledsector.effectsource.GrantedNodes;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.effectsource.ShipEffectContext;
import exiledsector.effectsource.ShipEffectSources;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcGrantSourceTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static final NpcGrantOrigin CHART = ChartEnemyShipEffects.GRANT_ORIGIN;
    private static final NpcGrantOrigin SECOND_SOURCE = new NpcGrantOrigin(StarChartsDomain.ID, "second", "settings.tab.starCharts");
    private static final NpcGrantOrigin UNINSTALLED_DOMAIN = new NpcGrantOrigin("skillTree", "chartEnemy", "chart.modifier.enemySource");
    private static final SkillEffect FLUX_CAPACITY = SkillEffect.byName("FLUX_CAPACITY_PERCENT");
    private static final SkillEffect CRITICAL_STRIKE_CHANCE = SkillEffect.byName("CRITICAL_STRIKE_CHANCE_FLAT");

    private static FleetMemberAPI member(String memberId) {
        return TestMember.member(memberId).variant(TestVariant.create()).build();
    }

    private static List<EffectContribution> contributionsOf(FleetMemberAPI member) {
        return NpcGrantSource.INSTANCE.contributions(new ShipEffectContext(null, member, null, HullSize.CRUISER));
    }

    private static Object cacheKeyOf(FleetMemberAPI member) {
        return NpcGrantSource.INSTANCE.cacheKey(new ShipEffectContext(null, member, null, HullSize.CRUISER));
    }

    private static String nameOf(EffectContribution contribution) {
        return NpcGrantSource.INSTANCE.originName(contribution.origin(), null);
    }

    private static List<String> grantedNodeIdsIn(List<EffectContribution> contributions) {
        List<String> nodeIds = new ArrayList<>();
        contributions.forEach(contribution -> {
            if (contribution.origin() instanceof NpcGrantSource.NodeOrigin node) {
                nodeIds.add(node.nodeId());
            }
        });
        return nodeIds;
    }

    private MockedStatic<NpcGrantOrigins> namedOrigins;

    @BeforeEach
    void nameTheSecondSource() {
        namedOrigins = Mockito.mockStatic(NpcGrantOrigins.class, Mockito.CALLS_REAL_METHODS);
        namedOrigins.when(() -> NpcGrantOrigins.resolve(StarChartsDomain.ID, SECOND_SOURCE.id())).thenReturn(SECOND_SOURCE);
    }

    @AfterEach
    void forgetTheSecondSourcesName() {
        namedOrigins.close();
    }

    private static void registerAnger() {
        ItemDefinitions.register(List.of(TestItemDefinition.definition("unique_anger").name("Andrada's Anger").unique()
                .uniqueModifiers(PoolEntry.of(ModifierSlot.UNIQUE, "AURA_ADDED_HIGH_EXPLOSIVE_DAMAGE_FLAT", 7f, 7f, 1f)).build()));
    }

    private static MockedStatic<GrantedNodes> everyNodeAddsFluxCapacity() {
        MockedStatic<GrantedNodes> grantedNodes = Mockito.mockStatic(GrantedNodes.class);
        grantedNodes.when(() -> GrantedNodes.withoutTree(anyList(), any(), eq(NpcGrantSource.NODE_MOD_ID_PREFIX))).thenAnswer(call -> {
            List<String> nodeIds = call.getArgument(0);
            return nodeIds.stream().map(nodeId -> EffectContribution.scaledPermanent(new GrantedNodeOrigin(nodeId, nodeId, false), "granted_" + nodeId + "_",
                    List.of(new SkillTypeEffect(FLUX_CAPACITY, 10f)))).toList();
        });
        return grantedNodes;
    }

    @Test
    void eachShipGetsItsFleetsNodesAndItsOwnAndEachNodeIsNamedByTheSourceThatGrantedItFirst() {
        FleetMemberAPI first = member("first");
        FleetMemberAPI second = member("second");
        CampaignFleetAPI fleet = TestFleet.of(first, second);
        NpcGrants.writer(CHART).fleetNodes(List.of("fleet_node")).writeTo(fleet);
        NpcGrants.writer(SECOND_SOURCE).memberNodes("first", List.of("own_node", "fleet_node")).writeTo(fleet);

        List<EffectContribution> firstContributions;
        List<EffectContribution> secondContributions;
        try (MockedStatic<GrantedNodes> ignored = everyNodeAddsFluxCapacity()) {
            firstContributions = contributionsOf(first);
            secondContributions = contributionsOf(second);
        }

        assertEquals(List.of("fleet_node", "own_node"), grantedNodeIdsIn(firstContributions));
        assertEquals(List.of("fleet_node"), grantedNodeIdsIn(secondContributions));
        assertEquals("Star Chart modifiers", nameOf(firstContributions.get(0)));
        assertEquals("Star Charts", nameOf(firstContributions.get(1)));
        assertEquals(List.of("fleet_node", "own_node"), NpcGrants.nodeIdsFor(fleet.getMemoryWithoutUpdate(), "first"));
        assertNotEquals(cacheKeyOf(first), cacheKeyOf(second));
    }

    @Test
    void eachSourcesEffectsStaySeparateUnderItsOwnNameAndTheEliteBoostAppliesOnce() {
        FleetMemberAPI first = member("first");
        CampaignFleetAPI fleet = TestFleet.of(first);
        NpcGrants.writer(CHART).fleetEffects(Map.of(CRITICAL_STRIKE_CHANCE, 10f)).memberElite("first").writeTo(fleet);
        NpcGrants.writer(SECOND_SOURCE).memberEffects("first", Map.of(CRITICAL_STRIKE_CHANCE, 5f)).memberElite("first").writeTo(fleet);

        List<EffectContribution> contributions = contributionsOf(first);

        assertEquals(3, contributions.size());
        assertEquals(List.of("Star Chart modifiers", "Star Charts", "Star Chart modifiers"), contributions.stream().map(NpcGrantSourceTest::nameOf).toList());
        assertEquals("exiledSector_npcGrant_starCharts_chartEnemy_effect_", contributions.get(0).modIdPrefix());
        assertEquals("exiledSector_npcGrant_starCharts_second_effect_", contributions.get(1).modIdPrefix());
        assertEquals(List.of(new SkillTypeEffect(SkillEffect.byName("CHOSEN_NOTABLES_EFFECT_PERCENT"), NpcGrantSource.ELITE_NOTABLE_EFFECT_PERCENT)),
                contributions.get(2).effects());
        Map<SkillEffect, Float> moduleTotals = NpcGrantSource.INSTANCE.moduleContributions(new ShipEffectContext(new ShipSkillData(), first, null, HullSize.CRUISER),
                mock(ResolvedTree.class), TestVariant.of(HullSize.DESTROYER));
        assertEquals(Map.of(CRITICAL_STRIKE_CHANCE, 15f), moduleTotals);
    }

    @Test
    void grantsOfADomainThatIsNotEnabledAddNothing() {
        FleetMemberAPI first = member("first");
        CampaignFleetAPI fleet = TestFleet.of(first);
        NpcGrants.writer(UNINSTALLED_DOMAIN).fleetEffects(Map.of(CRITICAL_STRIKE_CHANCE, 10f)).memberElite("first").writeTo(fleet);

        assertTrue(contributionsOf(first).isEmpty());

        NpcGrants.writer(CHART).fleetEffects(Map.of(CRITICAL_STRIKE_CHANCE, 3f)).writeTo(fleet);

        List<EffectContribution> contributions = contributionsOf(first);
        assertEquals(1, contributions.size());
        assertEquals(List.of(new SkillTypeEffect(CRITICAL_STRIKE_CHANCE, 3f)), contributions.get(0).effects());
    }

    @Test
    void shipStatPassesWhileASaveLoadsSkipTheFleetsGrantsInsteadOfReadingItsHalfReadMemory() {
        FleetMemberAPI first = member("first");
        CampaignFleetAPI fleet = TestFleet.of(first);
        NpcGrants.writer(CHART).fleetEffects(Map.of(CRITICAL_STRIKE_CHANCE, 3f)).writeTo(fleet);
        MemoryAPI halfReadMemory = mock(MemoryAPI.class);
        when(halfReadMemory.getString(anyString())).thenThrow(new NullPointerException("this.data is null"));
        when(fleet.getMemoryWithoutUpdate()).thenReturn(halfReadMemory);

        Global.LOADING_SAVE = true;
        try {
            assertTrue(contributionsOf(first).isEmpty());
            assertFalse(NpcGrantSource.grantsTreeNodes(first));
        } finally {
            Global.LOADING_SAVE = false;
        }
    }

    @Test
    void anAuraIsNamedByItsHullItemAndStaysOffTheShipsModules() {
        registerAnger();
        FleetMemberAPI first = member("first");
        CampaignFleetAPI fleet = TestFleet.of(first);
        NpcGrants.writer(CHART).memberAura("first", "unique_anger").writeTo(fleet);

        List<EffectContribution> contributions = contributionsOf(first);

        assertEquals(1, contributions.size());
        assertEquals("Andrada's Anger", nameOf(contributions.get(0)));
        assertTrue(NpcGrantSource.INSTANCE.moduleContributions(new ShipEffectContext(new ShipSkillData(), first, null, HullSize.CRUISER),
                mock(ResolvedTree.class), TestVariant.of(HullSize.DESTROYER)).isEmpty());
    }

    @Test
    void anAuraGrantedByTwoSourcesAppliesOnceUnderTheFirstSourcesModId() {
        registerAnger();
        FleetMemberAPI first = member("first");
        CampaignFleetAPI fleet = TestFleet.of(first);
        NpcGrants.writer(CHART).memberAura("first", "unique_anger").writeTo(fleet);
        NpcGrants.writer(SECOND_SOURCE).memberAura("first", "unique_anger").writeTo(fleet);

        List<EffectContribution> contributions = contributionsOf(first);

        assertEquals(1, contributions.size());
        assertEquals("exiledSector_npcGrant_starCharts_chartEnemy_aura_unique_anger_", contributions.get(0).modIdPrefix());
    }

    @Test
    void theSharedSourceIsAmongEveryShipsEffectSourcesAndNamesEachGrantedNodeByItsSource() {
        FleetMemberAPI first = member("first");
        CampaignFleetAPI fleet = TestFleet.of(first);
        NpcGrants.writer(CHART).fleetNodes(List.of("fleet_node")).writeTo(fleet);

        assertTrue(ShipEffectSources.all().contains(NpcGrantSource.INSTANCE));
        List<EffectContribution> contributions;
        try (MockedStatic<GrantedNodes> ignored = everyNodeAddsFluxCapacity()) {
            contributions = contributionsOf(first);
        }
        assertEquals(1, contributions.size());
        assertEquals(new NpcGrantSource.NodeOrigin(CHART, "fleet_node"), contributions.get(0).origin());
        assertEquals("Star Chart modifiers", nameOf(contributions.get(0)));
    }

    @Test
    void nodesGrantedWithoutATreeReachTheModulesAsPermanentTotals() {
        ShipVariantAPI moduleVariant = TestVariant.of(HullSize.CRUISER);
        SkillTypeEffect fluxCapacity = new SkillTypeEffect(FLUX_CAPACITY, 10f);
        ResolvedTree parentTree = mock(ResolvedTree.class);
        when(parentTree.contributions()).thenReturn(List.of(
                EffectContribution.scaledPermanent(new NpcGrantSource.NodeOrigin(CHART, "hullbreacher_rounds_1"), "granted_", List.of(fluxCapacity)),
                EffectContribution.scaledPermanent("tree node", "tree_", List.of(fluxCapacity))));
        SkillTypeEffect malfunctionAura = new SkillTypeEffect(SkillEffect.byName("MALFUNCTION_AURA_PERCENT"), 5f);
        List<EffectContribution> moduleNodes = List.of(EffectContribution.scaledPermanent("granted", "granted_", List.of(fluxCapacity, fluxCapacity, malfunctionAura)),
                new EffectContribution("burst", "burst_", List.of(fluxCapacity), 30f, null, true, true));
        ShipEffectContext parentContext = new ShipEffectContext(new ShipSkillData(), member("parent"), null, HullSize.CAPITAL_SHIP);

        Map<SkillEffect, Float> moduleTotals;
        try (MockedStatic<GrantedNodes> grantedNodes = Mockito.mockStatic(GrantedNodes.class)) {
            grantedNodes.when(() -> GrantedNodes.withoutTree(eq(List.of("hullbreacher_rounds_1")),
                    argThat(context -> context.variant() == moduleVariant), eq(NpcGrantSource.NODE_MOD_ID_PREFIX))).thenReturn(moduleNodes);
            moduleTotals = NpcGrantSource.INSTANCE.moduleContributions(parentContext, parentTree, moduleVariant);
        }

        assertEquals(Map.of(FLUX_CAPACITY, 20f), moduleTotals);
        assertTrue(NpcGrantSource.INSTANCE.moduleContributions(parentContext, mock(ResolvedTree.class), moduleVariant).isEmpty());
    }
}
