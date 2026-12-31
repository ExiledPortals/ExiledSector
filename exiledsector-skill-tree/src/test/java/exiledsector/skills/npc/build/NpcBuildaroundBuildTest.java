package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.TestCsv;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.json.JSONArray;
import org.json.JSONException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcBuildaroundBuildTest {

    private static final ShipProfile BALLISTIC_CRUISER =
            ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final List<String> LOGISTICS_TAGS = List.of(LogisticsNodes.TAG);

    @BeforeEach
    void setUp() {
        TestTrees.node("root", registered(type("root_type", SkillTier.ROOT).build()));
        TestTrees.node("lead_1", registered(type("lead", SkillTier.SMALL).build()), "root");
    }

    private static void notable(String typeId, List<String> typeTags) {
        TestTrees.node(typeId + "_1", registered(type(typeId, SkillTier.NOTABLE).tags(typeTags).build()), "lead_1");
    }

    private static NpcTreeBuild build(List<String> requiredTypeIds, List<String> integratedTypeIds) {
        NpcBuildRequest request = NpcBuildRequestFixture.of(BALLISTIC_CRUISER, 12).build()
                .withBuildaroundNeeds(new NpcBuildaroundNeeds(requiredTypeIds, integratedTypeIds, null, Map.of(), List.of(), null));
        return NpcSkillTreeBuilder.generate(request, new Random(1L));
    }

    private static NpcBuildaroundNeeds needingEither(String requiredTypeId, String alternativeTypeId) {
        return new NpcBuildaroundNeeds(List.of(requiredTypeId), List.of(), null, Map.of(requiredTypeId, List.of(alternativeTypeId)), List.of(), null);
    }

    @Test
    void requiredLogisticsNodesAreAllTakenPastTheLogisticsCapWhileOtherLogisticsNodesKeepTheNormalCap() {
        notable("burn_a", LOGISTICS_TAGS);
        notable("burn_b", LOGISTICS_TAGS);
        notable("burn_c", LOGISTICS_TAGS);
        notable("burn_d", LOGISTICS_TAGS);

        ShipSkillData shipData = build(List.of("burn_a", "burn_b", "burn_c"), List.of()).shipData();

        assertTrue(shipData.isAllocated("burn_a_1"));
        assertTrue(shipData.isAllocated("burn_b_1"));
        assertTrue(shipData.isAllocated("burn_c_1"));
        assertFalse(shipData.isAllocated("burn_d_1"));
        assertEquals(3, LogisticsNodes.allocated(shipData));
    }

    @Test
    void aRequiredNodeCountsAsTakenWhenTheShipAlreadyHoldsOneOfItsAlternatives() {
        notable("targeting_unit", List.of());
        notable("targeting_core", List.of());
        NpcBuildaroundNeeds eitherTargeting = needingEither("targeting_core", "targeting_unit");

        NpcTreeBuild granted = NpcSkillTreeBuilder.generate(NpcBuildRequestFixture.of(BALLISTIC_CRUISER, 12).grantedNodeIds(List.of("targeting_unit_1"))
                .build().withBuildaroundNeeds(eitherTargeting), new Random(1L));
        NpcTreeBuild plain = NpcSkillTreeBuilder.generate(NpcBuildRequestFixture.of(BALLISTIC_CRUISER, 12).build().withBuildaroundNeeds(eitherTargeting),
                new Random(1L));

        assertTrue(granted.shipData().isAllocated("targeting_unit_1"));
        assertFalse(granted.steps().contains(new NpcBuildStep("targeting_core_1", NpcBuildStep.BUILDAROUND)));
        assertTrue(plain.steps().contains(new NpcBuildStep("targeting_core_1", NpcBuildStep.BUILDAROUND)));
    }

    @Test
    void anOptionalNodeIsTakenAfterTheRequiredOnesOnlyWhenNoneOfThemMissed() {
        notable("held", List.of());
        notable("extra", List.of());
        registered(type("missing", SkillTier.NOTABLE).build());

        NpcTreeBuild complete = NpcSkillTreeBuilder.generate(NpcBuildRequestFixture.of(BALLISTIC_CRUISER, 12).build()
                .withBuildaroundNeeds(new NpcBuildaroundNeeds(List.of("held"), List.of(), null, Map.of(), List.of("extra"), null)), new Random(1L));
        NpcTreeBuild missed = NpcSkillTreeBuilder.generate(NpcBuildRequestFixture.of(BALLISTIC_CRUISER, 12).build()
                .withBuildaroundNeeds(new NpcBuildaroundNeeds(List.of("held", "missing"), List.of(), null, Map.of(), List.of("extra"), null)), new Random(1L));

        assertTrue(complete.steps().contains(new NpcBuildStep("extra_1", NpcBuildStep.BUILDAROUND)));
        assertTrue(missed.steps().contains(new NpcBuildStep("root", NpcBuildStep.BUILDAROUND_MISSED + "missing")));
        assertFalse(missed.steps().contains(new NpcBuildStep("extra_1", NpcBuildStep.BUILDAROUND)));
    }

    @Test
    void aCarriedHullModThatExcludesARequiredNodeIsRemovedInsteadOfConvertedUnlessItCountsAsTheRequiredNode() {
        TestTrees.node("heavy_armor_1", registered(type("heavy_armor", SkillTier.NOTABLE).exclusiveHullModIds(List.of("heavyarmor"))
                .exclusiveSkillTypeIds(List.of("critical_armor")).build()), "lead_1");
        notable("critical_armor", List.of());
        NpcBuildRequest request = NpcBuildRequestFixture.of(BALLISTIC_CRUISER, 12).hullMods(new NpcHullMods(Set.of("heavyarmor"), Set.of()))
                .freedOp(new NpcFreedOp(1, Map.of("heavyarmor", 3), 60)).build();

        NpcTreeBuild critical = NpcSkillTreeBuilder.generate(request.withBuildaroundNeeds(NpcBuildaroundNeeds.requiring(List.of("critical_armor"))), new Random(1L));
        NpcTreeBuild either = NpcSkillTreeBuilder.generate(request.withBuildaroundNeeds(needingEither("critical_armor", "heavy_armor")), new Random(1L));

        assertTrue(critical.shipData().isAllocated("critical_armor_1"));
        assertFalse(critical.shipData().isAllocated("heavy_armor_1"));
        assertTrue(critical.steps().contains(new NpcBuildStep("heavy_armor_1", NpcBuildStep.HULLMOD_REMOVED + "heavyarmor")));
        assertTrue(either.shipData().isAllocated("heavy_armor_1"));
    }

    @Test
    void aCarriedHullModWithoutANodeOfItsOwnIsRemovedForTheRequiredNodeThatExcludesItAndKeptWhenThatNodeIsMissed() {
        TestTrees.node("wide_shield_1", registered(type("wide_shield", SkillTier.NOTABLE).exclusiveHullModIds(List.of("wide_shield_mod", "frontemitter")).build()), "lead_1");
        registered(type("missing", SkillTier.NOTABLE).exclusiveHullModIds(List.of("missing_mod", "ruggedframe")).build());
        NpcBuildRequest request = NpcBuildRequestFixture.of(BALLISTIC_CRUISER, 12).hullMods(new NpcHullMods(Set.of("frontemitter", "ruggedframe"), Set.of()))
                .freedOp(new NpcFreedOp(1, Map.of("frontemitter", 3, "ruggedframe", 3), 60)).build();

        NpcTreeBuild build = NpcSkillTreeBuilder.generate(request.withBuildaroundNeeds(NpcBuildaroundNeeds.requiring(List.of("wide_shield", "missing"))),
                new Random(1L));

        assertTrue(build.shipData().isAllocated("wide_shield_1"));
        List<String> removals = build.steps().stream().map(NpcBuildStep::toString).filter(step -> step.contains(NpcBuildStep.HULLMOD_REMOVED)).toList();
        assertEquals(1, removals.size(), removals.toString());
        assertTrue(removals.get(0).contains("frontemitter"), removals.toString());
    }

    @Test
    void aRequiredNodeIsTakenEvenWhenAConvertedHullModPointsTheTreeTheOtherWay() throws JSONException {
        TestCsv.load("type", NpcNodeTags.DATA_PATH, new JSONArray("[{\"type\": \"targeting_unit\", \"tags\": \"long_range\"},"
                + " {\"type\": \"injector\", \"tags\": \"long_range:-1\"}]"), NpcNodeTags::load);
        TestTrees.node("targeting_unit_1", registered(type("targeting_unit", SkillTier.NOTABLE).exclusiveHullModIds(List.of("targetingunit"))
                .build()), "lead_1");
        notable("injector", List.of());
        NpcBuildRequest request = NpcBuildRequestFixture.of(BALLISTIC_CRUISER, 12).hullMods(new NpcHullMods(Set.of("targetingunit"), Set.of()))
                .freedOp(new NpcFreedOp(1, Map.of("targetingunit", 3), 60)).build();

        ShipSkillData required = NpcSkillTreeBuilder.generate(request.withBuildaroundNeeds(NpcBuildaroundNeeds.requiring(List.of("injector"))),
                new Random(1L)).shipData();
        ShipSkillData unplanned = NpcSkillTreeBuilder.generate(request, new Random(1L)).shipData();

        assertTrue(required.isAllocated("targeting_unit_1"));
        assertTrue(required.isAllocated("injector_1"));
        assertTrue(unplanned.isAllocated("targeting_unit_1"));
        assertFalse(unplanned.isAllocated("injector_1"));
    }

    @Test
    void requiredNodesComeFirstInTheIntegrationPriorityInTheirListedOrderAfterTheOnesMarkedIntegrated() {
        notable("first", List.of());
        notable("second", List.of());
        notable("rift", List.of());

        assertEquals(List.of("second_1", "first_1"), build(List.of("second", "first"), List.of()).integrationPriority().subList(0, 2));
        assertEquals(List.of("rift_1", "first_1", "second_1"),
                build(List.of("first", "rift", "second"), List.of("rift")).integrationPriority().subList(0, 3));
    }
}
