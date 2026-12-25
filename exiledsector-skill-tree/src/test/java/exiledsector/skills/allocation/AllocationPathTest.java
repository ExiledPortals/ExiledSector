package exiledsector.skills.allocation;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.ShipFactsFixture;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.TestTrees;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.random.RandomGenerator;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.small;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AllocationPathTest {

    private static final ShipFacts FRIGATE = ShipFactsFixture.of(HullSize.FRIGATE, ShieldType.FRONT).baseArmor(100f).build();
    private static final RandomGenerator LAST_OPTION = new RandomGenerator() {
        @Override
        public long nextLong() {
            return 0L;
        }

        @Override
        public int nextInt(int bound) {
            return bound - 1;
        }
    };

    private ShipSkillData data;

    @BeforeEach
    void setUp() {
        SkillNode root = node("root", type("root_type", SkillTier.ROOT).build());
        data = new ShipSkillData();
        StartingRoots.choose(data, root);
    }

    private static SkillNode wormhole(String id, String pairedNodeId, String... connectedTo) {
        SkillNode node = TestTrees.wormhole(id, type(id + "_type", SkillTier.WORMHOLE).build(), pairedNodeId, connectedTo);
        SkillTree.register(node);
        return node;
    }

    private static SkillType choiceType(String id, SkillType... options) {
        return registered(type(id, SkillTier.SMALL).choiceOptionIds(Arrays.stream(options).map(SkillType::getId).toList()).build());
    }

    private AllocationCheck gate() {
        NodeEligibility.Context eligibility = NodeEligibility.Context.of(data, FRIGATE, null, itemId -> 0);
        return new AllocationCheck(data, SkillTree.topology(), "root", new AllocationCheck.Budget(100, 2, 50), eligibility);
    }

    private List<AllocationPath.Step> pathTo(SkillNode target, SkillType preferredOption) {
        return AllocationPath.to(target, gate(), SkillTree.topology(), node -> false, new AllocationPath.Choices(preferredOption, List.of()), LAST_OPTION);
    }

    private List<AllocationPath.Step> pathWithTemplate(SkillNode target, List<SkillType> templateSelections) {
        return AllocationPath.to(target, gate(), SkillTree.topology(), node -> false, new AllocationPath.Choices(null, templateSelections), LAST_OPTION);
    }

    private AllocationPath.Step towardNearest(SkillNode... targets) {
        return AllocationPath.towardNearest(List.of(targets), gate(), SkillTree.topology(), node -> false, new AllocationPath.Choices(null, List.of()), LAST_OPTION);
    }

    private static SkillType affinity(String id, SkillEffect effect) {
        return registered(type(id, SkillTier.SMALL).effects(List.of(new SkillTypeEffect(effect, 5f))).build());
    }

    private static List<String> ids(List<AllocationPath.Step> path) {
        return path.stream().map(step -> step.node().getId()).toList();
    }

    @Test
    void theShortestRouteFromTheAllocatedTreeIsTaken() {
        small("a", "root");
        small("b", "a");
        small("c", "root");
        SkillNode target = small("target", "b", "c");

        assertEquals(List.of("c", "target"), ids(pathTo(target, null)));
    }

    @Test
    void thePathStartsFromAnyAllocatedNode() {
        SkillNode a = small("a", "root");
        small("b", "a");
        SkillNode target = small("target", "b");
        ShipTrees.allocate(data, a, 2);

        assertEquals(List.of("b", "target"), ids(pathTo(target, null)));
    }

    @Test
    void thePathCrossesAWormholeWithoutAllocatingItsFarSideSeparately() {
        small("p", "root");
        wormhole("near", "far", "p", "far");
        wormhole("far", "near", "near");
        small("beyond", "far");
        small("long1", "root");
        small("long2", "long1");
        small("long3", "long2");
        small("long4", "long3");
        SkillNode target = small("target", "beyond", "long4");

        assertEquals(List.of("p", "near", "beyond", "target"), ids(pathTo(target, null)));
    }

    @Test
    void theFarSideOfAWormholeIsReachedByAllocatingTheNearSide() {
        small("p", "root");
        wormhole("near", "far", "p", "far");
        SkillNode far = wormhole("far", "near", "near");

        assertEquals(List.of("p", "near"), ids(pathTo(far, null)));
    }

    @Test
    void aWormholeCanBeTheTarget() {
        small("p", "root");
        SkillNode near = wormhole("near", "far", "p", "far");
        wormhole("far", "near", "near");

        assertEquals(List.of("p", "near"), ids(pathTo(near, null)));
    }

    @Test
    void anIneligibleNodeIsRoutedAround() {
        node("capital_only", type("capital_type", SkillTier.SMALL).requiredHullSizes(List.of(HullSize.CAPITAL_SHIP)).build(), "root");
        small("a", "root");
        small("b", "a");
        SkillNode target = small("target", "capital_only", "b");

        assertEquals(List.of("a", "b", "target"), ids(pathTo(target, null)));
    }

    @Test
    void anAlreadyAllocatedOrUnreachableTargetHasNoPath() {
        SkillNode a = small("a", "root");
        SkillNode island = small("island", "nowhere");
        ShipTrees.allocate(data, a, 2);

        assertTrue(pathTo(a, null).isEmpty());
        assertTrue(pathTo(island, null).isEmpty());
    }

    @Test
    void thePreferredOptionIsUsedWhereItFits() {
        SkillType first = registered(type("first", SkillTier.SMALL).build());
        SkillType second = registered(type("second", SkillTier.SMALL).build());
        SkillNode choice = node("choice", choiceType("choice_type", first, second), "root");

        assertEquals(first, pathTo(choice, first).get(0).option());
    }

    @Test
    void withoutAFittingPreferenceAnEarlierChoiceOfTheSameTypeIsReused() {
        SkillType first = registered(type("first", SkillTier.SMALL).build());
        SkillType second = registered(type("second", SkillTier.SMALL).build());
        SkillType unrelated = registered(type("unrelated", SkillTier.SMALL).build());
        SkillType shared = choiceType("choice_type", first, second);
        SkillNode earlier = node("earlier", shared, "root");
        SkillNode target = node("target", shared, "root");
        ShipTrees.allocate(data, earlier, first, 2);

        assertEquals(first, pathTo(target, unrelated).get(0).option());
    }

    @Test
    void withNoEarlierChoiceAnOptionIsRolledAndReusedAlongThePath() {
        SkillType first = registered(type("first", SkillTier.SMALL).build());
        SkillType second = registered(type("second", SkillTier.SMALL).build());
        SkillType shared = choiceType("choice_type", first, second);
        node("a", shared, "root");
        SkillNode target = node("target", shared, "a");

        RandomGenerator countingUp = new RandomGenerator() {
            private int calls;

            @Override
            public long nextLong() {
                return 0L;
            }

            @Override
            public int nextInt(int bound) {
                return calls++ % bound;
            }
        };

        List<AllocationPath.Step> path = AllocationPath.to(target, gate(), SkillTree.topology(), node -> false, new AllocationPath.Choices(null, List.of()), countingUp);

        assertEquals(List.of(first, first), path.stream().map(AllocationPath.Step::option).toList());
    }

    @Test
    void plainNodesCarryNoOption() {
        SkillNode target = small("target", "root");

        assertNull(pathTo(target, null).get(0).option());
    }

    @Test
    void withNoEarlierChoiceTheTemplatesMostChosenAffinityIsTaken() {
        SkillType lowTech = affinity("low", SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT);
        SkillType highTech = affinity("high", SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT);
        SkillType greaterLowTech = affinity("greater_low", SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT);
        SkillNode choice = node("choice", choiceType("affinity_type", lowTech, highTech), "root");

        assertEquals(lowTech, pathWithTemplate(choice, List.of(highTech, lowTech, greaterLowTech)).get(0).option());
    }

    @Test
    void aTiedTemplateFallsBackToTheRootsAffinity() {
        node("root", type("root_type", SkillTier.ROOT).effects(List.of(new SkillTypeEffect(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, 5f))).build());
        SkillType lowTech = affinity("low", SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT);
        SkillType highTech = affinity("high", SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT);
        SkillType midline = affinity("mid", SpecialSkillEffect.MIDLINE_AFFINITY_FLAT);
        SkillNode choice = node("choice", choiceType("affinity_type", highTech, lowTech, midline), "root");

        assertEquals(lowTech, pathWithTemplate(choice, List.of(highTech, midline)).get(0).option());
        assertEquals(lowTech, pathWithTemplate(choice, List.of()).get(0).option());
    }

    @Test
    void theStepTowardTheNearestTargetIsTheFirstNodeOfItsShortestRoute() {
        small("a", "root");
        small("b", "a");
        SkillNode far = small("far", "b");
        small("c", "root");
        SkillNode near = small("near", "c");

        assertEquals("c", towardNearest(far, near).node().getId());
        assertEquals("a", towardNearest(far).node().getId());
    }

    @Test
    void anAdjacentOrUnreachableTargetGivesNoStep() {
        SkillNode adjacent = small("adjacent", "root");
        SkillNode island = small("island", "nowhere");

        assertNull(towardNearest(adjacent, island));
    }
}
