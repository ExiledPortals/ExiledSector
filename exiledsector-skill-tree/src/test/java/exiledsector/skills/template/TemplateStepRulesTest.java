package exiledsector.skills.template;

import exiledsector.skills.allocation.AllocationCheck;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.allocation.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TemplateStepRulesTest {

    private static final BiFunction<SkillNode, SkillType, AllocationCheck.Verdict> ALLOWED = (node, option) -> AllocationCheck.Verdict.GRANTED;

    private ShipSkillData data;

    @BeforeEach
    void setUp() {
        SkillNode root = node("root", type("root", SkillTier.ROOT).build(), "root");
        node("armor", type("armor_type", SkillTier.SMALL).build(), "root");
        node("lobster", type("lobster_type", SkillTier.SMALL).itemCost(new SkillItemCost("lobster", 1000f)).build(), "root");
        registered(type("hull", SkillTier.SMALL).build());
        registered(type("pricey", SkillTier.SMALL).itemCost(new SkillItemCost("alpha_core", 1f)).build());
        node("slot", type("slot_type", SkillTier.SMALL).choiceOptionIds(List.of("hull", "pricey")).build(), "root");
        data = new ShipSkillData();
        StartingRoots.choose(data, root);
    }

    private StepVerdict verdict(String nodeId, String option) {
        return TemplateStepRules.verdict(new TemplateStep(nodeId, option), data, "root", ALLOWED);
    }

    @Test
    void anOrdinaryReachableUnblockedNodeIsAllocated() {
        assertEquals(StepVerdict.ALLOCATE, verdict("armor", null));
        assertEquals(StepVerdict.ALLOCATE, verdict("slot", "hull"));
    }

    @Test
    void unknownRootAndAlreadyAllocatedNodesAreNotAttempted() {
        ShipTrees.allocate(data, SkillTree.get("armor"), 1);

        assertEquals(StepVerdict.UNKNOWN_NODE, verdict("removed_by_update", null));
        assertEquals(StepVerdict.ALREADY_ALLOCATED, verdict("root", null));
        assertEquals(StepVerdict.ALREADY_ALLOCATED, verdict("armor", null));
    }

    @Test
    void itemCostsAreNeverSpentEvenWhenNothingElseBlocksTheNode() {
        assertEquals(StepVerdict.ITEM_COST, verdict("lobster", null));
        assertEquals(StepVerdict.ITEM_COST, verdict("slot", "pricey"));
    }

    @Test
    void aChoiceNodeNeedsOneOfItsOwnOptions() {
        assertEquals(StepVerdict.NO_OPTION, verdict("slot", null));
        assertEquals(StepVerdict.NO_OPTION, verdict("slot", "armor_type"));
    }

    @Test
    void aNodeTheGateCannotPlaceIsNotAllocatableWhileAnIneligibleOneIsBlocked() {
        for (AllocationCheck.Refusal refusal : List.of(AllocationCheck.Refusal.NOT_CONNECTED, AllocationCheck.Refusal.NODE_CAP,
                AllocationCheck.Refusal.OUT_OF_OP)) {
            assertEquals(StepVerdict.NOT_ALLOCATABLE, TemplateStepRules.verdict(new TemplateStep("armor", null), data, "root", refusing(refusal)));
        }
        assertEquals(StepVerdict.BLOCKED, TemplateStepRules.verdict(new TemplateStep("armor", null), data, "root",
                refusing(AllocationCheck.Refusal.INELIGIBLE)));
    }

    @Test
    void theGateIsAskedAboutTheTemplatesChosenOption() {
        List<String> askedOptions = new ArrayList<>();
        BiFunction<SkillNode, SkillType, AllocationCheck.Verdict> blockHull = (node, option) -> {
            askedOptions.add(option == null ? null : option.getId());
            return option != null && option.getId().equals("hull") ? new AllocationCheck.Verdict(AllocationCheck.Refusal.INELIGIBLE, null)
                    : AllocationCheck.Verdict.GRANTED;
        };

        assertEquals(StepVerdict.BLOCKED, TemplateStepRules.verdict(new TemplateStep("slot", "hull"), data, "root", blockHull));
        assertEquals(List.of("hull"), askedOptions);
    }

    private static BiFunction<SkillNode, SkillType, AllocationCheck.Verdict> refusing(AllocationCheck.Refusal refusal) {
        return (node, option) -> new AllocationCheck.Verdict(refusal, null);
    }

    @Test
    void theNodeCountShownForATemplateLeavesOutNodesTheTreeNoLongerHas() {
        SkillTreeTemplate template = new SkillTreeTemplate("id", "Brawler", "root", null, List.of(
                new TemplateStep("armor", null), new TemplateStep("removed_by_update", null), new TemplateStep("slot", "hull")), Map.of(), Set.of());

        assertEquals(2, template.knownStepCount());
    }
}
