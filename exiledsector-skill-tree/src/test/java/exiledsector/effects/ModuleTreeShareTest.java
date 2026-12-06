package exiledsector.effects;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ProjectFiles;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.StatBaseline;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.ModuleShareOverride;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.loader.SkillTypeLoader;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.skilleffect.stationmodule.ModuleShare;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ModuleTreeShareTest {

    private static final float SHARE = 0.5f;
    private static final String PREFIX = "exiledSector_moduleShare_parent_";
    private static final List<HullSize> HULL_SIZES = List.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER, HullSize.CAPITAL_SHIP);

    private static Map<String, SkillType> realTypes;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    @BeforeAll
    static void loadRealTypes() throws Exception {
        realTypes = SkillTypeLoader.parseSkillTypes(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(RealSkillData.TYPES_FILE)));
    }

    private static SkillTypeEffect effect(String name, float magnitude) {
        return new SkillTypeEffect(SkillEffect.byName(name), magnitude);
    }

    private static SkillTreeEffectSource.NodeEffects node(SkillType.Builder type, SkillTypeEffect... resolvedEffects) {
        SkillType skillType = type.effects(List.of(resolvedEffects)).build();
        SkillNode skillNode = TestTrees.unregistered(skillType.getId(), skillType);
        return new SkillTreeEffectSource.NodeEffects(new AllocatedNode(skillNode, skillType), List.of(resolvedEffects));
    }

    private static SkillTreeEffectSource.NodeEffects node(SkillTypeEffect... resolvedEffects) {
        return node(type("node"), resolvedEffects);
    }

    private static SkillType.Builder type(String id) {
        return TestTrees.type(id, id, SkillTier.SMALL);
    }

    private static Map<SkillEffect, Float> totals(ShipVariantAPI moduleVariant, SkillTreeEffectSource.NodeEffects... nodes) {
        return ModuleTreeShare.sharedTotals(List.of(nodes), Set.of(), Map.of(), HullSize.CRUISER, moduleVariant, Map.of(), SHARE);
    }

    private static Map<SkillEffect, Float> totals(SkillTreeEffectSource.NodeEffects... nodes) {
        return totals(mock(ShipVariantAPI.class), nodes);
    }

    private static float total(Map<SkillEffect, Float> totals, String name) {
        return totals.get(SkillEffect.byName(name));
    }

    private static List<String> sharedNames(SkillType type, HullSize hullSize) {
        SkillNode skillNode = TestTrees.unregistered(type.getId(), type);
        SkillTreeEffectSource.NodeEffects node = new SkillTreeEffectSource.NodeEffects(new AllocatedNode(skillNode, type), type.effectsFor(hullSize));
        return ModuleTreeShare.sharedTotals(List.of(node), Set.of(), Map.of(), hullSize, mock(ShipVariantAPI.class), Map.of(), SHARE)
                .keySet().stream().map(SkillEffect::name).toList();
    }

    private static List<String> sharedNames(String realTypeId, HullSize hullSize) {
        return sharedNames(realTypes.get(realTypeId), hullSize);
    }

    @Test
    void percentAndFlatValuesScaleByTheShare() {
        Map<SkillEffect, Float> totals = totals(node(effect("FLUX_CAPACITY_PERCENT", 20f), effect("FLUX_DISSIPATION_FLAT", 10f)),
                node(effect("FLUX_CAPACITY_PERCENT", 10f)));

        assertEquals(15f, total(totals, "FLUX_CAPACITY_PERCENT"), 1e-4f);
        assertEquals(5f, total(totals, "FLUX_DISSIPATION_FLAT"), 1e-4f);
    }

    @Test
    void multipliersCompoundAcrossNodesBeforeTheShare() {
        assertEquals(28f, total(totals(node(effect("FLUX_CAPACITY_MULT", 20f)), node(effect("FLUX_CAPACITY_MULT", 30f))), "FLUX_CAPACITY_MULT"), 1e-4f);
        assertEquals(-46f, total(totals(node(effect("HULL_PERCENT", 10f), effect("ENERGY_WEAPON_DAMAGE_MULT", -80f)),
                node(effect("HULL_PERCENT", 10f), effect("ENERGY_WEAPON_DAMAGE_MULT", -60f))), "ENERGY_WEAPON_DAMAGE_MULT"), 1e-4f);
    }

    @Test
    void aNodeWhoseOnlySharedEffectsAreDrawbacksGivesNothing() {
        assertTrue(totals(node(effect("TOP_SPEED_PERCENT", 20f), effect("ARMOR_PERCENT", -10f))).isEmpty());
    }

    @Test
    void aNodeWithADrawbackModulesWouldNotGetGivesNothing() {
        assertTrue(totals(node(effect("ARMOR_PERCENT", 20f), effect("SHIELD_DAMAGE_TAKEN_MULT", 10f))).isEmpty());
        assertEquals(Map.of(SkillEffect.byName("ARMOR_PERCENT"), 10f), totals(node(effect("ARMOR_PERCENT", 20f), effect("TOP_SPEED_PERCENT", -10f))));
    }

    @Test
    void skippedEffectsAndExcludedNodesGiveNothing() {
        Map<SkillEffect, Float> totals = totals(node(effect("TOP_SPEED_PERCENT", 20f), effect("FLUX_CAPACITY_PERCENT", 10f)),
                node(effect("WEAPON_DAMAGE_PERCENT", -20f), effect("SHIELD_DAMAGE_SHARED_PERCENT", 20f)));

        assertEquals(Map.of(SkillEffect.byName("FLUX_CAPACITY_PERCENT"), 5f), totals);
    }

    @Test
    void temporaryNodesPassthroughsAndNoneOverridesGiveNothing() {
        assertTrue(totals(node(type("burst").temporaryAfterDeploymentSeconds(30f), effect("FLUX_CAPACITY_PERCENT", 10f))).isEmpty());
        assertTrue(totals(node(type("passthrough").vanillaHullModId("missile_autoloader"), effect("FLUX_CAPACITY_PERCENT", 10f))).isEmpty());
        assertTrue(totals(node(type("none").moduleShareOverride(ModuleShareOverride.NONE), effect("FLUX_CAPACITY_PERCENT", 10f))).isEmpty());
    }

    @Test
    void anAllOverrideSharesTheShareablePartOfAMixedNode() {
        assertEquals(Map.of(SkillEffect.byName("ARMOR_PERCENT"), 5f), totals(node(type("all").moduleShareOverride(ModuleShareOverride.ALL),
                effect("ARMOR_PERCENT", 10f), effect("SHIELD_DAMAGE_SHARED_PERCENT", 20f))));
    }

    @Test
    void realAutoNodesWithAnExcludedEffectShareNothing() {
        for (SkillType type : realTypes.values()) {
            if (type.getModuleShareOverride() != ModuleShareOverride.AUTO) continue;
            for (HullSize hullSize : HULL_SIZES) {
                boolean hasExcluded = type.effectsFor(hullSize).stream().anyMatch(effect -> effect.effect().moduleShare() == ModuleShare.EXCLUDE);
                if (hasExcluded) {
                    assertEquals(List.of(), sharedNames(type, hullSize), type.getId());
                }
            }
        }
    }

    @Test
    void realNodesWhoseUpsideIsExcludedNeverShareTheirDownside() {
        for (String typeId : List.of("shared_fate", "safety_overrides", "shield_conversion_omni", "shield_conversion_front",
                "unstable_injector", "nskr_volatile", "makeshift_shield_generator", "shield_shunt", "dynamic_grid")) {
            for (HullSize hullSize : HULL_SIZES) {
                assertEquals(List.of(), sharedNames(typeId, hullSize), typeId);
            }
        }
    }

    @Test
    void penaltiesOnSharedEffectsOfRealNodesTravelWithTheNode() {
        assertEquals(List.of("BEAM_WEAPON_RANGE_MULT", "BEAM_WEAPON_DAMAGE_PERCENT"), sharedNames("high_scatter_amplifier", HullSize.CRUISER));
    }

    @Test
    void aDrawbackModulesWouldNotGetStopsAWholeRealNodeSharing() {
        assertEquals(List.of(), sharedNames("freebooters_charge", HullSize.CRUISER));
        assertEquals(List.of(), sharedNames("advanced_optics", HullSize.CRUISER));
    }

    @Test
    void speedAndManeuverabilityDrawbacksNeverStopARealNodeSharing() {
        assertEquals(List.of("ARMOR_FLAT"), sharedNames("heavy_armor", HullSize.CAPITAL_SHIP));
    }

    @Test
    void realAllOverrideNodesShareTheShareablePartAndLeaveTheRestOnTheParent() {
        assertEquals(List.of("ARMOR_PERCENT"), sharedNames("armored_weapon_mounts", HullSize.CRUISER));
        assertEquals(List.of("FLUX_CAPACITY_PERCENT", "FLUX_CAPACITY_FLAT"), sharedNames("flux_coil_adjunct", HullSize.CAPITAL_SHIP));
    }

    @Test
    void aModuleWithTheNodesHullModOfItsOwnGetsNothingFromThatNode() {
        ShipVariantAPI builtInTargetingCore = TestVariant.variant().hullSize(HullSize.CRUISER).builtInMods("dedicated_targeting_core").build();
        ShipVariantAPI fittedExclusive = TestVariant.variant().hullSize(HullSize.CRUISER).mods("targetingunit").build();
        SkillTreeEffectSource.NodeEffects targetingCore = node(type("dtc").phantomHullModIds(List.of("dedicated_targeting_core"))
                .exclusiveHullModIds(List.of("targetingunit")), effect("BALLISTIC_WEAPON_DAMAGE_PERCENT", 40f));
        SkillTreeEffectSource.NodeEffects flux = node(effect("FLUX_CAPACITY_PERCENT", 10f));

        assertEquals(Map.of(SkillEffect.byName("FLUX_CAPACITY_PERCENT"), 5f), totals(builtInTargetingCore, targetingCore, flux));
        assertEquals(Map.of(SkillEffect.byName("FLUX_CAPACITY_PERCENT"), 5f), totals(fittedExclusive, targetingCore, flux));
        assertEquals(20f, total(totals(targetingCore, flux), "BALLISTIC_WEAPON_DAMAGE_PERCENT"), 1e-4f);
    }

    @Test
    void affinityBonusesReachTheModuleScaledTheWayTheParentsWere() {
        SkillTypeEffect lowTech = effect("LOW_TECH_AFFINITY_FLAT", 30f);
        EffectTotals parentTotals = EffectTotals.of(List.of(EffectContribution.scaledPermanent("node", "prefix_", List.of(lowTech))), 0.5f);
        Map<SkillEffect, Float> ratios = AffinitySteps.resolvedBonusRatios(parentTotals.contributions());
        float parentHull = parentTotals.pooledMultipliers().get(SkillEffect.byName("HULL_MULT"));

        assertTrue(ratios.get(SkillEffect.byName("HULL_MULT")) < 1f);
        Map<SkillEffect, Float> moduleTotals = ModuleTreeShare.sharedTotals(List.of(node(lowTech)), Set.of(), ratios, HullSize.CRUISER,
                mock(ShipVariantAPI.class), Map.of(), SHARE);
        assertEquals(parentHull * SHARE, total(moduleTotals, "HULL_MULT"), 1e-4f);
    }

    @Test
    void anAffinityTheParentExchangedAwayGivesTheModuleNoBonus() {
        SkillTypeEffect lowTech = effect("LOW_TECH_AFFINITY_FLAT", 30f);
        EffectTotals parentTotals = EffectTotals.of(List.of(EffectContribution.scaledPermanent("node", "prefix_", List.of(lowTech)),
                EffectContribution.scaledPermanent("item", "item_", List.of(effect("AFFINITY_EXCHANGE_TO_HIGH_TECH_PERCENT", 50f)))), 1f);
        Map<SkillEffect, Float> ratios = AffinitySteps.resolvedBonusRatios(parentTotals.contributions());

        Map<SkillEffect, Float> moduleTotals = ModuleTreeShare.sharedTotals(List.of(node(lowTech)), Set.of(), ratios, HullSize.CRUISER,
                mock(ShipVariantAPI.class), Map.of(), SHARE);
        assertEquals(0f, moduleTotals.getOrDefault(SkillEffect.byName("HULL_MULT"), 0f), 1e-4f);
    }

    @Test
    void anUnscaledParentSharesItsSteppedAffinityBonuses() {
        assertEquals(6f, total(totals(node(effect("LOW_TECH_AFFINITY_FLAT", 30f))), "HULL_MULT"), 1e-4f);
    }

    @Test
    void increasedAffinityOnTheParentRaisesTheModulesAffinityBonuses() {
        float doubled = total(totals(node(effect("LOW_TECH_AFFINITY_FLAT", 30f), effect("LOW_TECH_AFFINITY_PERCENT", 100f))), "HULL_MULT");

        assertEquals(total(totals(node(effect("LOW_TECH_AFFINITY_FLAT", 60f))), "HULL_MULT"), doubled, 1e-4f);
    }

    @Test
    void aSocketsSubroutineLinesReachTheModuleOneByOne() {
        SkillType socketType = type("subroutine_socket").effects(List.of()).build();
        AllocatedNode socket = new AllocatedNode(TestTrees.unregistered(socketType.getId(), socketType), socketType);
        List<SkillTypeEffect> subroutineLines = List.of(effect("FLUX_CAPACITY_PERCENT", 20f), effect("MALFUNCTION_AURA_PERCENT", 5f));

        Map<SkillEffect, Float> totals = totals(new SkillTreeEffectSource.NodeEffects(socket, subroutineLines, subroutineLines));

        assertEquals(Map.of(SkillEffect.byName("FLUX_CAPACITY_PERCENT"), 10f), totals);
    }

    @Test
    void otherLinesFiledUnderASocketStayOnTheParent() {
        SkillType socketType = type("subroutine_socket").effects(List.of()).build();
        AllocatedNode socket = new AllocatedNode(TestTrees.unregistered(socketType.getId(), socketType), socketType);

        assertTrue(totals(new SkillTreeEffectSource.NodeEffects(socket, List.of(effect("FLUX_CAPACITY_PERCENT", 20f)))).isEmpty());
    }

    private static void registerParent(boolean station, SkillTreeEffectSource.NodeEffects... nodes) {
        ShipVariantAPI parentVariant = TestVariant.variant().hullSize(HullSize.CRUISER).module("WS0001", TestVariant.of(HullSize.CRUISER)).build();
        TestMember parentMember = TestMember.member("parent");
        if (station) {
            parentMember.station();
        }
        ShipEffectContext parentContext = new ShipEffectContext(new ShipSkillData(), parentMember.build(), parentVariant, HullSize.CRUISER);
        List<EffectContribution> contributions = new ArrayList<>();
        for (SkillTreeEffectSource.NodeEffects node : nodes) {
            contributions.add(new EffectContribution(node.node(), "exiledSector_skill_" + node.node().node().getId() + "_", node.effects(),
                    null, null, true, true));
        }
        ShipEffectSource parentTree = new ShipEffectSource() {
            @Override
            public List<EffectContribution> contributions(ShipEffectContext context) {
                return contributions;
            }
        };
        ModuleParents.register(parentContext, ResolvedTree.of(parentContext, 1f, StatBaseline.NONE, DiminishingReturns.OFF, List.of(parentTree)));
    }

    private static MutableShipStatsAPI buildModule(ShipVariantAPI moduleVariant) {
        MutableShipStatsAPI stats = TestStats.create();
        FleetMemberAPI moduleMember = TestMember.create();
        when(stats.getFleetMember()).thenReturn(moduleMember);
        when(stats.getVariant()).thenReturn(moduleVariant);
        new ModuleHullMod().applyEffectsBeforeShipCreation(HullSize.CRUISER, stats, ModuleHullMod.ID);
        return stats;
    }

    private static TestVariant linkedModule() {
        return TestVariant.variant().hullSize(HullSize.CRUISER).tags(ModuleLinks.PARENT_TAG_PREFIX + "parent").permaMods(ModuleHullMod.ID);
    }

    private static MutableShipStatsAPI buildModule() {
        return buildModule(linkedModule().build());
    }

    @Test
    void aModuleBuildsWithTheWholeSharedTreeAndTheModuleBonuses() {
        registerParent(false, node(type("caps"), effect("FLUX_CAPACITY_PERCENT", 20f), effect("HULL_PERCENT", 10f)),
                node(type("bulkheads"), effect("MODULE_HULL_PERCENT", 20f), effect("MODULE_ARMOR_PERCENT", 10f)));

        MutableShipStatsAPI stats = buildModule();

        assertEquals(20f, stats.getFluxCapacity().getPercentStatMod(PREFIX + "FLUX_CAPACITY_PERCENT").getValue());
        assertEquals(30f, stats.getHullBonus().getPercentBonus(PREFIX + "HULL_PERCENT").getValue());
        assertEquals(10f, stats.getArmorBonus().getPercentBonus(PREFIX + "ARMOR_PERCENT").getValue());
    }

    @Test
    void aStationsModulesGetTheStationShare() {
        registerParent(true, node(effect("FLUX_CAPACITY_PERCENT", 20f)));

        assertEquals(20f, buildModule().getFluxCapacity().getPercentStatMod(PREFIX + "FLUX_CAPACITY_PERCENT").getValue());

        game.luna().set(ModuleShareSetting.STATION_FIELD_ID, 25);
        assertEquals(5f, buildModule().getFluxCapacity().getPercentStatMod(PREFIX + "FLUX_CAPACITY_PERCENT").getValue());
    }

    @Test
    void withTheShareOffModulesStillGetTheModuleBonuses() {
        game.luna().set(ModuleShareSetting.FIELD_ID, 0);
        registerParent(false, node(effect("FLUX_CAPACITY_PERCENT", 20f), effect("MODULE_ARMOR_PERCENT", 20f)));

        MutableShipStatsAPI stats = buildModule();

        assertTrue(stats.getFluxCapacity().getPercentMods().isEmpty());
        assertEquals(20f, stats.getArmorBonus().getPercentBonus(PREFIX + "ARMOR_PERCENT").getValue());
    }

    @Test
    void withTheSkillTreeSwitchedOffModulesBuildAtTheirPlainStats() {
        registerParent(false, node(effect("FLUX_CAPACITY_PERCENT", 20f), effect("MODULE_HULL_PERCENT", 20f)));
        SkillTreeSetting.setEnabledForTests(false);

        MutableShipStatsAPI stats = buildModule();

        assertTrue(stats.getFluxCapacity().getPercentMods().isEmpty());
        assertTrue(stats.getHullBonus().getPercentBonuses().isEmpty());
    }

    @Test
    void aDockedShipWithATreeOfItsOwnGetsNoShareOfTheParentsTree() {
        registerParent(false, node(effect("FLUX_CAPACITY_PERCENT", 20f), effect("MODULE_HULL_PERCENT", 20f)));
        ShipVariantAPI dockedCore = linkedModule().tags(ShipRecords.SHIP_TAG_PREFIX + "docked-core").build();

        MutableShipStatsAPI stats;
        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            records.when(() -> ShipSkillDataManager.find("docked-core")).thenReturn(new ShipSkillData());
            stats = buildModule(dockedCore);
        }

        assertTrue(stats.getFluxCapacity().getPercentMods().isEmpty());
        assertTrue(stats.getHullBonus().getPercentBonuses().isEmpty());
    }

    @Test
    void flatEffectsUseTheModulesHullSizeWhilePercentagesKeepTheParents() {
        SkillTreeEffectSource.NodeEffects heavyArmor = node(type("heavy_armor"), effect("ARMOR_FLAT", 200f), effect("ARMOR_PERCENT", 10f));
        BiFunction<AllocatedNode, HullSize, List<SkillTypeEffect>> rawEffects = (allocated, hullSize) ->
                List.of(effect("ARMOR_FLAT", hullSize == HullSize.FRIGATE ? 150f : 400f), effect("ARMOR_PERCENT", 10f));
        Map<String, Map<SkillEffect, Float>> flatScales = ModuleTreeShare.flatScales(List.of(heavyArmor), HullSize.CRUISER, HullSize.FRIGATE, rawEffects);

        Map<SkillEffect, Float> totals = ModuleTreeShare.sharedTotals(List.of(heavyArmor), Set.of(), Map.of(), HullSize.CRUISER,
                mock(ShipVariantAPI.class), flatScales, 1f);

        assertEquals(75f, total(totals, "ARMOR_FLAT"), 1e-3f);
        assertEquals(10f, total(totals, "ARMOR_PERCENT"), 1e-4f);
        assertTrue(ModuleTreeShare.flatScales(List.of(heavyArmor), HullSize.CRUISER, HullSize.CRUISER, rawEffects).isEmpty());
    }

    @Test
    void aModuleWithoutAHullSizeOfItsOwnUsesTheParents() {
        ShipVariantAPI noSize = mock(ShipVariantAPI.class);
        ShipVariantAPI frigate = TestVariant.of(HullSize.FRIGATE);

        assertEquals(HullSize.CAPITAL_SHIP, ModuleLinks.moduleHullSize(noSize, HullSize.CAPITAL_SHIP));
        assertEquals(HullSize.FRIGATE, ModuleLinks.moduleHullSize(frigate, HullSize.CAPITAL_SHIP));
    }

    @Test
    void onlyNodesWithAnEffectModulesShareReachThem() {
        SkillTreeEffectSource.NodeEffects heavyArmor = node(type("heavy_armor").phantomHullModIds(List.of("heavyarmor")), effect("ARMOR_FLAT", 400f));
        SkillTreeEffectSource.NodeEffects engines = node(type("engines").phantomHullModIds(List.of("augmentedengines")), effect("TOP_SPEED_PERCENT", 20f));

        assertTrue(ModuleTreeShare.reachesModules(heavyArmor.node(), HullSize.CRUISER, false));
        assertFalse(ModuleTreeShare.reachesModules(engines.node(), HullSize.CRUISER, false));
    }
}
