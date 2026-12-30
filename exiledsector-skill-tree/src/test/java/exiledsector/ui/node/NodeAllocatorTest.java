package exiledsector.ui.node;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ItemCostLedger;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
    void aMissingReserveIsNeverCountedAsFreeOpForMoreNodes() {
        ShipTrees.chooseStartingRoot(data(), root);
        ShipTrees.allocate(data(), frontShield, 3);
        when(variant.computeOPCost(any())).thenReturn(97);

        NodeAllocator.Snapshot snapshot = allocatorStartingAt(root).snapshot();

        assertEquals(100 - 97, snapshot.totalOpBudget());
        assertFalse(snapshot.canAllocate(coreSlot));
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

    private SkillNode choiceNodeWithPricedOptions() {
        TestTrees.registered(TestTrees.type("scanner", "Scanner", SkillTier.SMALL).itemCost(new SkillItemCost("alpha_core", 1f)).build());
        TestTrees.registered(TestTrees.type("sensor", "Sensor", SkillTier.SMALL).itemCost(new SkillItemCost("beta_core", 2f)).build());
        return TestTrees.node("picker_1", TestTrees.type("picker", "Picker", SkillTier.SMALL).choiceOptionIds(List.of("scanner", "sensor")).build(), "root_1");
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
    void theStartingRootCanBeUnchosenUntilAnotherNodeIsAllocatedAndUnchoosingRefreshesTheShip() {
        ShipTrees.chooseStartingRoot(data(), root);
        NodeAllocator allocator = allocatorStartingAt(root);

        assertTrue(allocator.canUnchooseStartingRoot(root));
        assertFalse(allocator.canUnchooseStartingRoot(frontShield));
        assertTrue(allocator.unchooseStartingRoot(root));

        assertFalse(data().isAllocated("root_1"));
        verify(member).updateStats();
    }

    private TemplateStepExecutor executor(List<SkillNode> allocated) {
        return executor(allocated, () -> false);
    }

    private TemplateStepExecutor executor(List<SkillNode> allocated, BooleanSupplier freeAllocationsOnly) {
        ShipTrees.chooseStartingRoot(data(), root);
        NodeAllocator allocator = allocatorStartingAt(root);
        return new TemplateStepExecutor(allocator, allocator::snapshot, allocated::add, freeAllocationsOnly);
    }
}
