package exiledsector.ui.node;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.econ.CommoditySpecAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.effects.OpReserveParity;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.AllocationCheck;
import exiledsector.skills.ItemCostLedger;
import exiledsector.skills.NodeEligibility;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.skills.template.StepVerdict;
import exiledsector.skills.template.TemplateStep;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import org.apache.log4j.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class NodeAllocatorTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private SettingsAPI settings;
    private CargoAPI cargo;
    private FleetMemberAPI member;
    private ShipVariantAPI variant;
    private ShipVariantAPI shipVariant;

    private SkillNode root;
    private SkillNode frontShield;
    private SkillType omniShieldType;
    private SkillType armorType;
    private SkillNode coreSlot;
    private SkillNode unreachable;

    @BeforeEach
    void setUp() {
        cargo = game.cargo();
        settings = game.settings();

        root = TestTrees.node("root_1", TestTrees.type("root", "Low Tech", SkillTier.ROOT).build());
        frontShield = TestTrees.node("makeshift_shield_generator_1", TestTrees.type("frontshield", "Front Shield", SkillTier.NOTABLE).build(), "root_1");
        omniShieldType = TestTrees.type("omnishield", "Omni Shield", SkillTier.NOTABLE).exclusiveSkillTypeIds(List.of("frontshield")).build();
        armorType = TestTrees.type("heavyarmor", "Heavy Armor", SkillTier.NOTABLE).exclusiveHullModIds(List.of("heavyarmor")).build();
        coreSlot = TestTrees.node("core_1", TestTrees.type("core", "Core Slot", SkillTier.NOTABLE)
                .itemCost(new SkillItemCost("alpha_core", 1f)).build(), "root_1");
        SkillNode gate = TestTrees.node("gate_1", TestTrees.type("gate", "Gate", SkillTier.SMALL).build(), "makeshift_shield_generator_1");
        unreachable = TestTrees.node("beyond_1", TestTrees.type("beyond", "Beyond", SkillTier.SMALL).build(), gate.getId());

        member = mock(FleetMemberAPI.class);
        when(member.getId()).thenReturn("ship-1");
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec().hullSize(HullSize.CRUISER).ordnancePoints(100).build();
        when(member.getHullSpec()).thenReturn(hullSpec);
        variant = mock(ShipVariantAPI.class);
        when(variant.computeOPCost(any())).thenReturn(80);
        shipVariant = mock(ShipVariantAPI.class);
        when(shipVariant.getSource()).thenReturn(VariantSource.REFIT);
        when(member.getVariant()).thenReturn(shipVariant);
    }

    private static String blockReason(NodeAllocator allocator, SkillType type) {
        return allocator.snapshot().allocationRefusalReason(TestTrees.unregistered("unplaced_" + type.getId(), type), null);
    }

    private NodeAllocator allocatorStartingAt(SkillNode startingRoot) {
        return new NodeAllocator(member, variant, () -> startingRoot);
    }

    private static ShipSkillData data() {
        return ShipSkillDataManager.get("ship-1");
    }

    @Test
    void theStartingRootIsFreeAndEveryOtherNodeCostsThePerNodeOp() {
        NodeAllocator.Snapshot snapshot = allocatorStartingAt(root).snapshot();

        assertEquals(0, snapshot.gate().opCostFor(root));
        assertEquals(SkillNodeOpCost.perNode(HullSize.CRUISER), snapshot.gate().opCostFor(frontShield));
    }

    private void reserveOnVariant(int cost) {
        HullModSpecAPI reserve = mock(HullModSpecAPI.class);
        when(reserve.getCostFor(any())).thenReturn(cost);
        when(settings.getHullModSpec("exiledSector_opReserve_3")).thenReturn(reserve);
        when(variant.getHullMods()).thenReturn(List.of("exiledSector_opReserve_3"));
    }

    @Test
    void theBudgetIsTheShipsFreeOpPlusTheOpItsReserveAlreadyHolds() {
        ShipTrees.chooseStartingRoot(data(), root);
        ShipTrees.allocate(data(), frontShield, 3);
        reserveOnVariant(3);

        assertEquals(100 - 80 + 3, allocatorStartingAt(root).snapshot().totalOpBudget());
    }

    @Test
    void theBudgetCheckReportsAReserveThatDisagreesWithThePaidNodes() {
        ShipTrees.chooseStartingRoot(data(), root);
        ShipTrees.allocate(data(), frontShield, 3);
        reserveOnVariant(1);
        Logger logger = mock(Logger.class);

        try (MockedStatic<Logger> loggerMock = Mockito.mockStatic(Logger.class)) {
            loggerMock.when(() -> Logger.getLogger(OpReserveParity.class)).thenReturn(logger);
            allocatorStartingAt(root).snapshot();
        }

        verify(logger).warn(contains("while allocating nodes"));
        verify(logger).warn(contains("its paid nodes cost 3 OP but the variant reserves 1 OP"));
    }

    @Test
    void aMissingReserveIsNeverCountedAsFreeOpForMoreNodes() {
        ShipTrees.chooseStartingRoot(data(), root);
        ShipTrees.allocate(data(), frontShield, 3);
        when(variant.computeOPCost(any())).thenReturn(97);

        NodeAllocator.Snapshot snapshot = allocatorStartingAt(root).snapshot();

        assertEquals(100 - 97, snapshot.totalOpBudget());
        assertFalse(snapshot.canAllocate(coreSlot));
    }

    @Test
    void theSnapshotKnowsWhichNodesCanBeAllocatedNext() {
        ShipTrees.chooseStartingRoot(data(), root);

        NodeAllocator.Snapshot snapshot = allocatorStartingAt(root).snapshot();

        assertTrue(snapshot.canAllocate(frontShield));
        assertFalse(snapshot.canAllocate(unreachable));
    }

    @Test
    void theStartingRootCanNeverBeDeallocated() {
        ShipTrees.chooseStartingRoot(data(), root);

        assertEquals(AllocationCheck.Refusal.STARTING_ROOT, allocatorStartingAt(root).snapshot().gate().deallocation(root).refusal());
    }

    @Test
    void anAllocatedTypeThatIsExclusiveBlocksAllocation() {
        ShipTrees.chooseStartingRoot(data(), root);
        ShipTrees.allocate(data(), frontShield, 0);

        assertEquals("This ship already has Front Shield allocated.", blockReason(allocatorStartingAt(root), omniShieldType));
    }

    @Test
    void anExclusivityDeclaredOnlyByTheAllocatedTypeStillBlocksAllocation() {
        SkillNode lister = TestTrees.node("lister_1", TestTrees.type("lister", "Lister", SkillTier.NOTABLE)
                .exclusiveSkillTypeIds(List.of("listed")).build(), "root_1");
        SkillType listed = TestTrees.type("listed", "Listed", SkillTier.NOTABLE).build();
        ShipTrees.chooseStartingRoot(data(), root);
        ShipTrees.allocate(data(), lister, 0);

        assertEquals("This ship already has Lister allocated.", blockReason(allocatorStartingAt(root), listed));
    }

    @Test
    void aNodeRestrictedToOtherHullSizesIsBlocked() {
        SkillType frigateOnly = TestTrees.type("frigate_only", "Frigate Only", SkillTier.SMALL).requiredHullSizes(List.of(HullSize.FRIGATE)).build();
        SkillType cruiserOrCapital = TestTrees.type("large_only", "Large Only", SkillTier.SMALL)
                .requiredHullSizes(List.of(HullSize.CRUISER, HullSize.CAPITAL_SHIP)).build();

        assertNotNull(blockReason(allocatorStartingAt(root), frigateOnly));
        assertNull(blockReason(allocatorStartingAt(root), cruiserOrCapital));
    }

    @Test
    void anInstalledExclusiveHullmodBlocksAllocation() {
        HullModSpecAPI spec = mock(HullModSpecAPI.class);
        when(spec.getDisplayName()).thenReturn("Heavy Armor");
        when(settings.getHullModSpec("heavyarmor")).thenReturn(spec);
        when(variant.hasHullMod("heavyarmor")).thenReturn(true);

        assertEquals("Ship already has Heavy Armor installed.", blockReason(allocatorStartingAt(root), armorType));
    }

    @Test
    void aHullModTheSkillTreePlacedItselfNeverBlocksANodeThatStandsInForIt() {
        when(variant.hasHullMod("magazines")).thenReturn(true);
        when(variant.hasTag("exiledSector_installed_magazines")).thenReturn(true);
        SkillType magazines = TestTrees.type("magazines", "Expanded Magazines", SkillTier.NOTABLE)
                .exclusiveHullModIds(List.of("magazines")).phantomHullModIds(List.of("magazines")).build();

        assertNull(blockReason(allocatorStartingAt(root), magazines));
    }

    @Test
    void aChoiceNodesContainerRulesApplyToTheOptionChosen() {
        HullModSpecAPI spec = mock(HullModSpecAPI.class);
        when(spec.getDisplayName()).thenReturn("Heavy Armor");
        when(settings.getHullModSpec("heavyarmor")).thenReturn(spec);
        when(variant.hasHullMod("heavyarmor")).thenReturn(true);
        SkillType plain = TestTrees.type("plain", "Plain", SkillTier.SMALL).build();
        TestTrees.registered(plain);
        SkillNode slot = TestTrees.node("slot_1", TestTrees.type("slot", "Slot", SkillTier.SMALL).exclusiveHullModIds(List.of("heavyarmor"))
                .choiceOptionIds(List.of("plain")).build(), "root_1");

        assertEquals("Ship already has Heavy Armor installed.", allocatorStartingAt(root).snapshot().allocationRefusalReason(slot, plain));
    }

    @Test
    void aNodeWhoseItemIsNotInCargoIsBlockedUntilItIs() {
        CommoditySpecAPI spec = mock(CommoditySpecAPI.class);
        when(spec.getName()).thenReturn("Alpha Core");
        when(settings.getCommoditySpec("alpha_core")).thenReturn(spec);
        NodeAllocator allocator = allocatorStartingAt(root);

        assertEquals("Requires 1 Alpha Core (have 0).", allocator.snapshot().allocationRefusalReason(coreSlot, null));
        assertFalse(allocator.snapshot().canAllocate(coreSlot));
        when(cargo.getCommodityQuantity("alpha_core")).thenReturn(1f);
        assertNull(allocator.snapshot().allocationRefusalReason(coreSlot, null));
        assertTrue(allocator.snapshot().canAllocate(coreSlot));
    }

    @Test
    void allocatingANodeTakesItsItemAndRemovingItRefundsItRefreshingTheShipEachTime() {
        ShipTrees.chooseStartingRoot(data(), root);
        when(cargo.getCommodityQuantity("alpha_core")).thenReturn(1f);
        NodeAllocator allocator = allocatorStartingAt(root);
        allocator.snapshot();
        clearInvocations(member);

        assertTrue(allocator.allocate(coreSlot, null, allocator.snapshot()));
        verify(cargo).removeCommodity("alpha_core", 1f);
        assertTrue(allocator.deallocate(coreSlot, allocator.snapshot()));
        verify(cargo).addCommodity("alpha_core", 1f);
        verify(member, times(2)).updateStats();
        assertNull(ItemCostLedger.paidItemCost(data(), "core_1"));
    }

    @Test
    void removingAnItemNodeThatWasNeverChargedRefundsNothing() {
        ShipTrees.chooseStartingRoot(data(), root);
        ShipTrees.allocate(data(), coreSlot, 0);
        NodeAllocator allocator = allocatorStartingAt(root);

        assertTrue(allocator.deallocate(coreSlot, allocator.snapshot()));

        verify(cargo, never()).addCommodity(anyString(), anyFloat());
    }

    private SkillNode choiceNodeWithPricedOptions() {
        TestTrees.registered(TestTrees.type("scanner", "Scanner", SkillTier.SMALL).itemCost(new SkillItemCost("alpha_core", 1f)).build());
        TestTrees.registered(TestTrees.type("sensor", "Sensor", SkillTier.SMALL).itemCost(new SkillItemCost("beta_core", 2f)).build());
        return TestTrees.node("picker_1", TestTrees.type("picker", "Picker", SkillTier.SMALL).choiceOptionIds(List.of("scanner", "sensor")).build(), "root_1");
    }

    @Test
    void anOptionsItemCostIsChargedWhenChosenAndRefundedWhenTheNodeIsRemoved() {
        SkillNode picker = choiceNodeWithPricedOptions();
        ShipTrees.chooseStartingRoot(data(), root);
        when(cargo.getCommodityQuantity("alpha_core")).thenReturn(1f);
        NodeAllocator allocator = allocatorStartingAt(root);

        assertTrue(allocator.allocate(picker, SkillTree.getType("scanner"), allocator.snapshot()));
        verify(cargo).removeCommodity("alpha_core", 1f);
        assertEquals(new SkillItemCost("alpha_core", 1f), ItemCostLedger.paidItemCost(data(), "picker_1"));

        assertTrue(allocator.deallocate(picker, allocator.snapshot()));
        verify(cargo).addCommodity("alpha_core", 1f);
    }

    @Test
    void anOptionWhoseItemIsNotInCargoCannotBeChosen() {
        SkillNode picker = choiceNodeWithPricedOptions();
        ShipTrees.chooseStartingRoot(data(), root);
        when(cargo.getCommodityQuantity("alpha_core")).thenReturn(1f);
        CommoditySpecAPI spec = mock(CommoditySpecAPI.class);
        when(spec.getName()).thenReturn("Beta Core");
        when(settings.getCommoditySpec("beta_core")).thenReturn(spec);
        NodeAllocator allocator = allocatorStartingAt(root);
        NodeAllocator.Snapshot snapshot = allocator.snapshot();

        assertTrue(snapshot.canAllocate(picker));
        assertEquals("Requires 2 Beta Core (have 0).", snapshot.optionRefusalReason(picker, SkillTree.getType("sensor")));
        assertFalse(allocator.allocate(picker, SkillTree.getType("sensor"), snapshot));
        assertFalse(data().isAllocated("picker_1"));
    }

    @Test
    void switchingOptionsRefundsTheOldOptionsItemAndChargesTheNewOne() {
        SkillNode picker = choiceNodeWithPricedOptions();
        ShipTrees.chooseStartingRoot(data(), root);
        when(cargo.getCommodityQuantity("alpha_core")).thenReturn(1f);
        when(cargo.getCommodityQuantity("beta_core")).thenReturn(2f);
        NodeAllocator allocator = allocatorStartingAt(root);
        assertTrue(allocator.allocate(picker, SkillTree.getType("scanner"), allocator.snapshot()));

        assertTrue(allocator.switchOption(picker, SkillTree.getType("sensor"), allocator.snapshot()));

        verify(cargo).addCommodity("alpha_core", 1f);
        verify(cargo).removeCommodity("beta_core", 2f);
        assertEquals(new SkillItemCost("beta_core", 2f), ItemCostLedger.paidItemCost(data(), "picker_1"));
        assertEquals(SkillTree.getType("sensor"), picker.resolveEffectiveType(data()));
    }

    @Test
    void switchingBetweenTwoMutuallyExclusiveOptionsDoesNotConflictWithTheOptionBeingReplaced() {
        TestTrees.registered(TestTrees.type("front_mode", "Front Mode", SkillTier.SMALL).exclusiveSkillTypeIds(List.of("omni_mode")).build());
        TestTrees.registered(TestTrees.type("omni_mode", "Omni Mode", SkillTier.SMALL).exclusiveSkillTypeIds(List.of("front_mode")).build());
        SkillNode mode = TestTrees.node("mode_1", TestTrees.type("mode", "Mode", SkillTier.SMALL).choiceOptionIds(List.of("front_mode", "omni_mode")).build(),
                "root_1");
        ShipTrees.chooseStartingRoot(data(), root);
        ShipTrees.selectOption(data(), mode, SkillTree.getType("front_mode"), 0);
        NodeAllocator allocator = allocatorStartingAt(root);

        AllocationCheck gate = allocator.snapshot().gate();
        assertTrue(gate.optionSwitch(mode, SkillTree.getType("omni_mode")).allowed());
        assertEquals(AllocationCheck.Refusal.SAME_OPTION, gate.optionSwitch(mode, SkillTree.getType("front_mode")).refusal());
    }

    @Test
    void aChoiceContainerBehindAnUnmetUnlockConditionIsLockedWhicheverOptionIsChosen() {
        TestTrees.registered(TestTrees.type("open_option", "Open Option", SkillTier.SMALL).build());
        SkillNode sealed = TestTrees.node("sealed_1", TestTrees.type("sealed", "Sealed", SkillTier.SMALL).choiceOptionIds(List.of("open_option"))
                .unlockConditions(List.of(UnlockCondition.minShipLevel(5))).build(), "root_1");
        ShipTrees.chooseStartingRoot(data(), root);

        AllocationCheck.Verdict verdict = allocatorStartingAt(root).snapshot().gate().allocation(sealed, SkillTree.getType("open_option"));

        assertEquals(NodeEligibility.Kind.LOCKED, verdict.block().kind());
    }

    @Test
    void aNeighbourThatTheEligibilityRulesRefuseDoesNotCountAsAllocatable() {
        SkillNode frigateOnly = TestTrees.node("frigate_only_1", TestTrees.type("frigate_only", "Frigate Only", SkillTier.SMALL)
                .requiredHullSizes(List.of(HullSize.FRIGATE)).build(), "root_1");
        ShipTrees.chooseStartingRoot(data(), root);
        NodeAllocator allocator = allocatorStartingAt(root);

        assertFalse(allocator.snapshot().canAllocate(frigateOnly));
        assertEquals("This node can't be allocated on this hull size.", allocator.snapshot().refusalReason(frigateOnly));
        assertFalse(allocator.allocate(frigateOnly, null, allocator.snapshot()));
    }

    @Test
    void runningOutOfOpIsExplainedButAnUnconnectedNodeIsNot() {
        ShipTrees.chooseStartingRoot(data(), root);
        when(variant.computeOPCost(any())).thenReturn(100);

        String outOfOp = allocatorStartingAt(root).snapshot().refusalReason(frontShield);

        assertEquals("Not enough ordnance points: needs " + SkillNodeOpCost.perNode(HullSize.CRUISER) + " OP, 0 OP free.", outOfOp);
        assertNull(allocatorStartingAt(root).snapshot().refusalReason(unreachable));
    }

    @Test
    void theSnapshotHandsOutOneMemoisedVerdictPerNode() {
        ShipTrees.chooseStartingRoot(data(), root);
        AllocationCheck gate = allocatorStartingAt(root).snapshot().gate();

        assertSame(gate.allocation(frontShield), gate.allocation(frontShield));
        assertSame(gate.deallocation(root), gate.deallocation(root));
    }

    @Test
    void theFirstPaidNodeAfterChoosingTheRootReservesItsOpOnTheVariantBeingEdited() {
        String reserveId = "exiledSector_opReserve_" + SkillNodeOpCost.perNode(HullSize.CRUISER);
        when(settings.getHullModSpec(reserveId)).thenReturn(mock(HullModSpecAPI.class));
        NodeAllocator allocator = allocatorStartingAt(root);
        assertTrue(allocator.chooseStartingRoot(root));

        assertTrue(allocator.allocate(frontShield, null, allocator.snapshot()));

        verify(variant).addMod(reserveId);
    }

    @Test
    void aRefusedAllocationTakesNoItemAndDoesNotRefreshTheShip() {
        ShipTrees.chooseStartingRoot(data(), root);
        NodeAllocator allocator = allocatorStartingAt(root);
        allocator.snapshot();
        clearInvocations(member);

        assertFalse(allocator.allocate(unreachable, null, allocator.snapshot()));

        verifyNoInteractions(cargo);
        verify(member, never()).updateStats();
    }

    @Test
    void aNodeBehindAnUnmetUnlockConditionIsLockedAndHidden() {
        SkillNode secret = TestTrees.node("secret_1", TestTrees.type("secret", "Secret", SkillTier.NOTABLE)
                .unlockConditions(List.of(UnlockCondition.minShipLevel(5))).build(), "root_1");
        NodeAllocator allocator = allocatorStartingAt(root);

        assertEquals("Unidentified - explore the sector to discover this node.", allocator.snapshot().allocationRefusalReason(secret, null));
        assertNull(allocator.snapshot().refusalReason(secret));
        assertTrue(allocator.snapshot().isHidden(secret));
        assertFalse(allocator.snapshot().isHidden(frontShield));
    }

    @Test
    void aDeactivatedSecondInCommandSModOfAnExclusiveHullmodBlocksAllocation() {
        HullModSpecAPI spec = mock(HullModSpecAPI.class);
        when(spec.getDisplayName()).thenReturn("Heavy Armor");
        when(settings.getHullModSpec("heavyarmor")).thenReturn(spec);
        when(variant.hasTag("sc_inactive_smods_heavyarmor")).thenReturn(true);
        SkillSpecAPI skill = mock(SkillSpecAPI.class);
        when(skill.getName()).thenReturn("Best of the Best");
        when(settings.getSkillSpec("best_of_the_best")).thenReturn(skill);

        assertEquals("Ship has a deactivated Heavy Armor S-mod that Best of the Best will restore.",
                blockReason(allocatorStartingAt(root), armorType));
    }

    @Test
    void aHullRequirementTagBlocksTheNodeUntilTheHullMeetsIt() {
        when(member.getVariant()).thenReturn(variant);
        SkillType civilianOnly = TestTrees.type("civilian_only", "Civilian Only", SkillTier.SMALL)
                .tags(List.of("req_civilian_hull")).build();

        assertNotNull(blockReason(allocatorStartingAt(root), civilianOnly));
        when(variant.hasHullMod(HullMods.CIVGRADE)).thenReturn(true);
        assertNull(blockReason(allocatorStartingAt(root), civilianOnly));
    }

    @Test
    void aRespecPlanListsEveryDependentBeforeTheNodeItself() {
        SkillNode hangar = TestTrees.node("hangar_1", TestTrees.type("hangar", "Hangar", SkillTier.NOTABLE).build(), "root_1");
        ShipTrees.chooseStartingRoot(data(), root);
        ShipTrees.allocate(data(), hangar, 0);

        assertEquals(List.of(hangar, root), allocatorStartingAt(root).respecPlan(root));
    }

    @Test
    void allocatingAnOptionChargesTheNodeRecordsTheChoiceAndRefreshesTheShip() {
        SkillType hangarOption = TestTrees.type("hangar_option", "Hangar Option", SkillTier.NOTABLE).build();
        TestTrees.registered(hangarOption);
        SkillNode choice = TestTrees.node("choice_1", TestTrees.type("choice", "Choice", SkillTier.NOTABLE)
                .choiceOptionIds(List.of("hangar_option")).build(), "root_1");
        ShipTrees.chooseStartingRoot(data(), root);
        NodeAllocator allocator = allocatorStartingAt(root);
        allocator.snapshot();
        clearInvocations(member);

        assertTrue(allocator.allocate(choice, hangarOption, allocator.snapshot()));

        assertTrue(data().isAllocated("choice_1"));
        assertEquals(hangarOption, choice.resolveEffectiveType(data()));
        assertEquals(SkillNodeOpCost.perNode(HullSize.CRUISER), ShipTrees.getSpentOp(data(), SkillNodeOpCost.perNode(HullSize.CRUISER)));
        verify(member).updateStats();
    }

    @Test
    void aChoiceNodeCannotBeAllocatedWithoutAnOption() {
        TestTrees.registered(TestTrees.type("only_option", "Only Option", SkillTier.SMALL).build());
        SkillNode choice = TestTrees.node("choice_1", TestTrees.type("choice", "Choice", SkillTier.SMALL).choiceOptionIds(List.of("only_option")).build(),
                "root_1");
        ShipTrees.chooseStartingRoot(data(), root);
        NodeAllocator allocator = allocatorStartingAt(root);

        assertTrue(allocator.snapshot().canAllocate(choice));
        assertFalse(allocator.allocate(choice, null, allocator.snapshot()));
    }

    @Test
    void allocatingOnAShipThatHasNotHadItsHullModInstalledYetInstallsItOnTheShipAndTheRefitCopy() {
        ShipTrees.chooseStartingRoot(data(), root);

        NodeAllocator allocator = allocatorStartingAt(root);
        assertTrue(allocator.allocate(frontShield, null, allocator.snapshot()));

        verify(shipVariant).addPermaMod(SkillTreeHullMod.ID);
        verify(variant).addPermaMod(SkillTreeHullMod.ID);
    }

    @Test
    void choosingTheStartingRootOnlyWorksOnce() {
        NodeAllocator allocator = allocatorStartingAt(null);

        assertTrue(allocator.chooseStartingRoot(root));
        assertFalse(allocator.chooseStartingRoot(root));
        assertTrue(data().isAllocated("root_1"));
    }

    @Test
    void theStartingRootCanBeUnchosenUntilAnotherNodeIsAllocatedAndUnchoosingRefreshesTheShip() {
        ShipTrees.chooseStartingRoot(data(), root);
        NodeAllocator allocator = allocatorStartingAt(root);

        assertTrue(allocator.canUnchooseStartingRoot(root));
        assertFalse(allocator.canUnchooseStartingRoot(frontShield));
        assertTrue(allocator.unchooseStartingRoot(root));

        assertFalse(data().isAllocated("root_1"));
        verify(member).updateStats();
    }

    @Test
    void theStartingRootIsLockedOnceAnotherNodeIsAllocated() {
        ShipTrees.chooseStartingRoot(data(), root);
        ShipTrees.allocate(data(), frontShield, 0);
        NodeAllocator allocator = allocatorStartingAt(root);

        assertFalse(allocator.canUnchooseStartingRoot(root));
        assertFalse(allocator.unchooseStartingRoot(root));
        assertTrue(data().isAllocated("root_1"));
    }

    private TemplateStepExecutor executor(List<SkillNode> allocated) {
        return executor(allocated, () -> false);
    }

    private TemplateStepExecutor executor(List<SkillNode> allocated, BooleanSupplier freeAllocationsOnly) {
        ShipTrees.chooseStartingRoot(data(), root);
        NodeAllocator allocator = allocatorStartingAt(root);
        return new TemplateStepExecutor(allocator, allocator::snapshot, allocated::add, freeAllocationsOnly);
    }

    @Test
    void aTemplateStepAllocatesItsNodeTheWayAClickWould() {
        List<SkillNode> allocated = new ArrayList<>();

        StepVerdict verdict = executor(allocated).attempt(new TemplateStep("makeshift_shield_generator_1", null));

        assertEquals(StepVerdict.ALLOCATE, verdict);
        assertTrue(data().isAllocated("makeshift_shield_generator_1"));
        assertEquals(List.of(frontShield), allocated);
    }

    @Test
    void aTemplateStepNeverSpendsCargoOnANodeWithAnItemCost() {
        when(cargo.getCommodityQuantity("alpha_core")).thenReturn(5f);

        assertEquals(StepVerdict.ITEM_COST, executor(new ArrayList<>()).attempt(new TemplateStep("core_1", null)));
        assertFalse(data().isAllocated("core_1"));
        verify(cargo, never()).removeCommodity(anyString(), anyFloat());
    }

    @Test
    void aTemplateStepSkipsNodesThatAreUnreachableOrBlocked() {
        TestTrees.node("frigate_only_1", TestTrees.type("frigate_only", "Frigate Only", SkillTier.SMALL)
                .requiredHullSizes(List.of(HullSize.FRIGATE)).build(), "root_1");
        TemplateStepExecutor executor = executor(new ArrayList<>());

        assertEquals(StepVerdict.NOT_ALLOCATABLE, executor.attempt(new TemplateStep("beyond_1", null)));
        assertEquals(StepVerdict.BLOCKED, executor.attempt(new TemplateStep("frigate_only_1", null)));
        assertEquals(StepVerdict.ALREADY_ALLOCATED, executor.attempt(new TemplateStep("root_1", null)));
    }

    @Test
    void aTemplateStepOnAChoiceNodeAllocatesTheTemplatesOption() {
        SkillType option = TestTrees.type("hull_option", "Hull Option", SkillTier.SMALL).build();
        TestTrees.registered(option);
        SkillNode slot = TestTrees.node("slot_1", TestTrees.type("slot", "Slot", SkillTier.SMALL).choiceOptionIds(List.of("hull_option")).build(), "root_1");

        assertEquals(StepVerdict.ALLOCATE, executor(new ArrayList<>()).attempt(new TemplateStep("slot_1", "hull_option")));
        assertEquals(option, slot.resolveEffectiveType(data()));
    }

    @Test
    void pointsRunOutWhenTheNextNodeWouldNotFitTheShipsFreeOp() {
        TemplateStepExecutor executor = executor(new ArrayList<>());
        assertTrue(executor.hasPointsLeft());

        when(variant.computeOPCost(any())).thenReturn(99);
        assertFalse(executor.hasPointsLeft());
    }

    @Test
    void pointsRunOutWithoutFreeAllocationsWhenAutoAllocateMayNotSpendOp() {
        boolean[] freeAllocationsOnly = {false};
        TemplateStepExecutor executor = executor(new ArrayList<>(), () -> freeAllocationsOnly[0]);
        assertTrue(executor.hasPointsLeft());

        freeAllocationsOnly[0] = true;
        assertFalse(executor.hasPointsLeft());

        data().addFreeAllocation();
        assertTrue(executor.hasPointsLeft());
    }
}
