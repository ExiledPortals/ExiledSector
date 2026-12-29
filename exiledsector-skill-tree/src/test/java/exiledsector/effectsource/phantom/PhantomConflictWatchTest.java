package exiledsector.effectsource.phantom;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.compat.MagicLibCompat;
import exiledsector.effectsource.ShipTreeSync;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.hullmod.InstalledHullMods;
import exiledsector.skills.hullmod.LearnedPhantomConflicts;
import exiledsector.skills.shiptree.AiSubsystemNodes;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.tags.SkillTags;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.magiclib.util.MagicIncompatibleHullmods;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PhantomConflictWatchTest {

    private static final String SAFETY_OVERRIDES = "safetyoverrides";
    private static final String IFF_OVERRIDE = "zea_edf_iff_override";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        game.settings();
    }

    @AfterEach
    void tearDown() {
        MagicIncompatibleHullmods.clearData();
    }

    private static ShipVariantAPI variant(String hullId, List<String> hullMods, Set<String> builtIns) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getHullId()).thenReturn(hullId);
        when(hullSpec.isBuiltInMod(anyString())).thenAnswer(invocation -> builtIns.contains(invocation.<String>getArgument(0)));
        when(variant.getHullSpec()).thenReturn(hullSpec);
        when(variant.getHullMods()).thenAnswer(invocation -> new LinkedHashSet<>(hullMods));
        when(variant.hasHullMod(anyString())).thenAnswer(invocation -> hullMods.contains(invocation.<String>getArgument(0)));
        when(variant.getPermaMods()).thenReturn(new LinkedHashSet<>());
        when(variant.getSMods()).thenReturn(new LinkedHashSet<>());
        when(variant.hasTag(InstalledHullMods.tag(SAFETY_OVERRIDES))).thenReturn(true);
        return variant;
    }

    private static ShipVariantAPI attemptedRemoval(String hullId, String cause, boolean causeBuiltIn) {
        List<String> hullMods = new ArrayList<>(List.of(SAFETY_OVERRIDES, cause, MagicLibCompat.WARNING_HULLMOD_ID));
        ShipVariantAPI variant = variant(hullId, hullMods, causeBuiltIn ? Set.of(cause) : Set.of());
        MagicIncompatibleHullmods.removeHullmodWithWarning(variant, SAFETY_OVERRIDES, cause);
        return variant;
    }

    private static FleetMemberAPI member(String memberId) {
        return TestMember.member(memberId).build();
    }

    private static boolean blocks(String hullId, Set<String> hullMods) {
        return LearnedPhantomConflicts.conflictFor(SAFETY_OVERRIDES, hullId, hullMods::contains) != null;
    }

    @Test
    void aBuiltInHullModThatTriesToRemoveThePhantomIsLearnedByName() {
        ShipVariantAPI variant = attemptedRemoval("cetan", "csp_cetanframe", true);

        PhantomConflictWatch.inspect(member("ship-a"), variant, Set.of(SAFETY_OVERRIDES), true);

        assertTrue(blocks("any_other_hull", Set.of("csp_cetanframe")));
        assertFalse(blocks("cetan", Set.of()));
        assertTrue(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void aRemovableHullModThatTriesToRemoveThePhantomIsLeftToTheResolver() {
        ShipVariantAPI variant = attemptedRemoval("wolf", "rat_exogrid_overload", false);

        PhantomConflictWatch.inspect(member("ship-a"), variant, Set.of(SAFETY_OVERRIDES), true);

        assertFalse(blocks("wolf", Set.of("rat_exogrid_overload")));
        assertFalse(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void aRemovalAttemptWithNoNamedCauseTeachesNothing() {
        ShipVariantAPI variant = attemptedRemoval("necro", "", true);

        PhantomConflictWatch.inspect(member("ship-a"), variant, Set.of(SAFETY_OVERRIDES), true);

        assertTrue(LearnedPhantomConflicts.isEmpty());
        assertFalse(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void aRemovalRecordIsNotReadWithoutMagicLibsWarningOnTheShip() {
        List<String> hullMods = new ArrayList<>(List.of(SAFETY_OVERRIDES, "csp_cetanframe"));
        ShipVariantAPI variant = variant("cetan", hullMods, Set.of("csp_cetanframe"));
        MagicIncompatibleHullmods.removeHullmodWithWarning(variant, SAFETY_OVERRIDES, "csp_cetanframe");

        PhantomConflictWatch.inspect(member("ship-a"), variant, Set.of(SAFETY_OVERRIDES), true);

        assertTrue(LearnedPhantomConflicts.isEmpty());
    }

    @Test
    void aPhantomActuallyStrippedIsLearnedForThatHullOnly() {
        ShipVariantAPI variant = variant("asm_skin", List.of("asm_amorphous_alloy", "hardenedshieldemitter"), Set.of("asm_amorphous_alloy"));

        PhantomConflictWatch.inspect(member("ship-a"), variant, Set.of(SAFETY_OVERRIDES), true);

        assertTrue(blocks("asm_skin", Set.of()));
        assertFalse(blocks("asm_other_skin", Set.of("asm_amorphous_alloy")));
        assertTrue(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void npcShipsTeachConflictsButAreNeverReverted() {
        ShipVariantAPI variant = attemptedRemoval("cetan", "csp_cetanframe", true);

        PhantomConflictWatch.inspect(member("npc"), variant, Set.of(SAFETY_OVERRIDES), false);

        assertTrue(blocks("cetan", Set.of("csp_cetanframe")));
        assertFalse(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void anUntouchedPhantomIsNotAConflict() {
        ShipVariantAPI variant = variant("cetan", List.of(SAFETY_OVERRIDES, "csp_cetanframe"), Set.of("csp_cetanframe"));

        PhantomConflictWatch.inspect(member("ship-a"), variant, Set.of(SAFETY_OVERRIDES), true);

        assertTrue(LearnedPhantomConflicts.isEmpty());
        assertFalse(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void learnedConflictsStopThePhantomBeingPlacedOnThatShipOnly() {
        LearnedPhantomConflicts.learnHullMod(SAFETY_OVERRIDES, "csp_cetanframe");
        ShipVariantAPI cetan = variant("cetan", List.of("csp_cetanframe"), Set.of("csp_cetanframe"));
        when(cetan.hasTag(InstalledHullMods.tag(SAFETY_OVERRIDES))).thenReturn(false);
        ShipVariantAPI wolf = variant("wolf", List.of(), Set.of());

        assertEquals(Set.of(), PhantomConflictWatch.withoutLearnedConflicts(Set.of(SAFETY_OVERRIDES), cetan));
        assertEquals(Set.of(SAFETY_OVERRIDES), PhantomConflictWatch.withoutLearnedConflicts(Set.of(SAFETY_OVERRIDES), wolf));
    }

    @Test
    void aLearnedHullModFittedAsAnOrdinaryRemovableModDoesNotBeatTheNode() {
        LearnedPhantomConflicts.learnHullMod(SAFETY_OVERRIDES, "csp_cetanframe");
        ShipVariantAPI fittedByHand = variant("wolf", List.of("csp_cetanframe"), Set.of());
        ShipVariantAPI sModded = variant("wolf", List.of("csp_cetanframe"), Set.of());
        when(sModded.getSMods()).thenReturn(new LinkedHashSet<>(List.of("csp_cetanframe")));

        assertEquals(Set.of(SAFETY_OVERRIDES), PhantomConflictWatch.withoutLearnedConflicts(Set.of(SAFETY_OVERRIDES), fittedByHand));
        assertEquals(Set.of(), PhantomConflictWatch.withoutLearnedConflicts(Set.of(SAFETY_OVERRIDES), sModded));
    }

    private ShipSkillData treeWithOverrides(String memberId) {
        return treeWith(memberId, TestTrees.type("safety_overrides", "Safety Overrides", SkillTier.NOTABLE).effects(List.of())
                .phantomHullModIds(List.of(SAFETY_OVERRIDES)).build());
    }

    private ShipSkillData treeWithShunt(String memberId) {
        return treeWith(memberId, TestTrees.type("shield_shunt", "Shield Shunt", SkillTier.NOTABLE).effects(List.of())
                .exclusiveHullModIds(List.of(IFF_OVERRIDE)).build());
    }

    private ShipSkillData treeWith(String memberId, SkillType overridesType) {
        SkillType rootType = TestTrees.registered(TestTrees.type("root", "Root", SkillTier.ROOT).effects(List.of()).build());
        SkillType plainType = TestTrees.registered(TestTrees.type("plain", "Plain", SkillTier.SMALL).effects(List.of()).build());
        TestTrees.registered(overridesType);
        SkillNode root = TestTrees.node("root_1", rootType, "overrides_1");
        SkillNode overrides = TestTrees.node("overrides_1", overridesType, "root_1", "beyond_1");
        SkillNode beyond = TestTrees.node("beyond_1", plainType, "overrides_1");
        ShipSkillData data = ShipSkillDataManager.get(memberId);
        StartingRoots.choose(data, root);
        ShipTrees.allocate(data, overrides, 3);
        ShipTrees.allocate(data, beyond, 3);
        return data;
    }

    private void playerFleetHolds(FleetMemberAPI... members) {
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(members));
    }

    private static FleetMemberAPI fittedMember(String memberId, ShipVariantAPI variant) {
        return TestMember.member(memberId).variant(variant).build();
    }

    @Test
    void aQueuedRevertRemovesTheProvidingNodeAndWhatDependedOnIt() {
        ShipSkillData data = treeWithOverrides("ship-a");
        ShipVariantAPI variant = attemptedRemoval("cetan", "csp_cetanframe", true);
        playerFleetHolds(fittedMember("ship-a", variant));
        PhantomConflictWatch.inspect(member("ship-a"), variant, Set.of(SAFETY_OVERRIDES), true);

        try (MockedStatic<ShipTreeSync> sync = Mockito.mockStatic(ShipTreeSync.class)) {
            assertTrue(PhantomConflictWatch.applyPendingReverts("ship-a"));
        }

        assertTrue(data.isAllocated("root_1"));
        assertFalse(data.isAllocated("overrides_1"));
        assertFalse(data.isAllocated("beyond_1"));
        assertFalse(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void aConflictingAiSubsystemIsReleasedSoItsRevertIsNotQueuedAgain() {
        SkillType rootType = TestTrees.registered(TestTrees.type("root", "Root", SkillTier.ROOT).effects(List.of()).build());
        SkillType subsystemType = TestTrees.registered(TestTrees.type("adaptive_overrides", "Adaptive Overrides", SkillTier.NOTABLE)
                .effects(List.of()).phantomHullModIds(List.of(SAFETY_OVERRIDES)).tags(List.of(SkillTags.AI_SUBSYSTEM)).build());
        SkillNode root = TestTrees.node("root_1", rootType);
        SkillNode subsystem = TestTrees.node("adaptive_overrides_1", subsystemType);
        ShipSkillData data = ShipSkillDataManager.get("ship-a");
        StartingRoots.choose(data, root);
        ShipTrees.allocateGranted(data, subsystem);
        ShipVariantAPI variant = attemptedRemoval("cetan", "csp_cetanframe", true);
        playerFleetHolds(fittedMember("ship-a", variant));
        PhantomConflictWatch.inspect(member("ship-a"), variant, Set.of(SAFETY_OVERRIDES), true);

        try (MockedStatic<ShipTreeSync> sync = Mockito.mockStatic(ShipTreeSync.class)) {
            assertTrue(PhantomConflictWatch.applyPendingReverts("ship-a"));
        }

        assertFalse(data.isAllocated("adaptive_overrides_1"));
        assertTrue(data.isAllocated("root_1"));
        PhantomConflictWatch.queueRevertsForBlocked(member("ship-a"), Set.of(SAFETY_OVERRIDES), Set.of(), true);
        assertFalse(PhantomConflictWatch.applyPendingReverts("ship-a"));
    }

    @Test
    void aShipNoLongerInThePlayerFleetIsNeverRevertedOrRefunded() {
        ShipSkillData data = treeWithOverrides("sold-ship");
        ShipVariantAPI variant = attemptedRemoval("cetan", "csp_cetanframe", true);
        playerFleetHolds();
        PhantomConflictWatch.inspect(member("sold-ship"), variant, Set.of(SAFETY_OVERRIDES), true);

        assertFalse(PhantomConflictWatch.applyPendingReverts());

        assertTrue(data.isAllocated("overrides_1"));
        assertFalse(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void aPlayerFleetWithoutFleetDataRevertsNothingAndDoesNotThrow() {
        ShipSkillData data = treeWithOverrides("ship-a");
        ShipVariantAPI variant = attemptedRemoval("cetan", "csp_cetanframe", true);
        when(game.playerFleet().getFleetData()).thenReturn(null);
        PhantomConflictWatch.inspect(member("ship-a"), variant, Set.of(SAFETY_OVERRIDES), true);

        assertFalse(assertDoesNotThrow(() -> PhantomConflictWatch.applyPendingReverts()));

        assertTrue(data.isAllocated("overrides_1"));
        assertFalse(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void aRevertIsDroppedWhenTheShipNoLongerHasTheConflict() {
        ShipSkillData data = treeWithOverrides("ship-a");
        PhantomConflictWatch.inspect(member("ship-a"), attemptedRemoval("cetan", "csp_cetanframe", true), Set.of(SAFETY_OVERRIDES), true);
        playerFleetHolds(fittedMember("ship-a", variant("wolf", List.of(), Set.of())));

        assertFalse(PhantomConflictWatch.applyPendingReverts());

        assertTrue(data.isAllocated("overrides_1"));
    }

    @Test
    void aBuiltInHullModTheNodeDeclaresAConflictWithRevertsTheNodeAndWhatDependedOnIt() {
        ShipSkillData data = treeWithShunt("ship-a");
        ShipVariantAPI variant = variant("zea_edf_seiryu", List.of(IFF_OVERRIDE), Set.of(IFF_OVERRIDE));
        FleetMemberAPI member = fittedMember("ship-a", variant);
        playerFleetHolds(member);

        PhantomConflictWatch.queueRevertsForFixedConflicts(member, variant, AllocatedNode.of(data), true);
        try (MockedStatic<ShipTreeSync> sync = Mockito.mockStatic(ShipTreeSync.class)) {
            assertTrue(PhantomConflictWatch.applyPendingReverts("ship-a"));
        }

        assertTrue(data.isAllocated("root_1"));
        assertFalse(data.isAllocated("overrides_1"));
        assertFalse(data.isAllocated("beyond_1"));
    }

    @Test
    void anSModTheNodeDeclaresAConflictWithAlsoRevertsTheNode() {
        ShipSkillData data = treeWithShunt("ship-a");
        ShipVariantAPI variant = variant("wolf", List.of(IFF_OVERRIDE), Set.of());
        when(variant.getSMods()).thenReturn(new LinkedHashSet<>(List.of(IFF_OVERRIDE)));

        PhantomConflictWatch.queueRevertsForFixedConflicts(member("ship-a"), variant, AllocatedNode.of(data), true);

        assertTrue(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void aBuiltInAiSubsystemIntegrationNeverQueuesARevertOfTheIntegrationNode() {
        String aiSubsystemIntegration = "vice_ai_subsystem_integration";
        SkillType rootType = TestTrees.registered(TestTrees.type("root", "Root", SkillTier.ROOT).effects(List.of()).build());
        SkillType integrationType = TestTrees.registered(TestTrees.type(AiSubsystemNodes.INTEGRATION_TYPE_ID, "AI Subsystem Integration",
                SkillTier.NOTABLE).effects(List.of()).phantomHullModIds(List.of(aiSubsystemIntegration)).build());
        SkillNode integration = TestTrees.node("ai_subsystem_integration_1", integrationType);
        ShipSkillData data = ShipSkillDataManager.get("ship-a");
        StartingRoots.choose(data, TestTrees.node("root_1", rootType));
        ShipTrees.allocateGranted(data, integration);
        data.integrate(integration.getId());
        ShipVariantAPI variant = variant("wolf", List.of(aiSubsystemIntegration), Set.of());
        when(variant.getSMods()).thenReturn(new LinkedHashSet<>(List.of(aiSubsystemIntegration)));

        PhantomConflictWatch.queueRevertsForFixedConflicts(member("ship-a"), variant, AllocatedNode.of(data), true);

        assertFalse(PhantomConflictWatch.hasPendingReverts());
        assertTrue(data.isIntegrated(integration.getId()));
    }

    @Test
    void aRemovableOrAbsentDeclaredConflictIsLeftToTheResolver() {
        ShipSkillData data = treeWithShunt("ship-a");

        PhantomConflictWatch.queueRevertsForFixedConflicts(member("ship-a"), variant("wolf", List.of(IFF_OVERRIDE), Set.of()),
                AllocatedNode.of(data), true);
        PhantomConflictWatch.queueRevertsForFixedConflicts(member("ship-a"), variant("wolf", List.of(), Set.of()),
                AllocatedNode.of(data), true);

        assertFalse(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void npcTreesAreNeverQueuedForDeclaredConflicts() {
        ShipSkillData data = treeWithShunt("npc");
        ShipVariantAPI variant = variant("zea_edf_seiryu", List.of(IFF_OVERRIDE), Set.of(IFF_OVERRIDE));

        PhantomConflictWatch.queueRevertsForFixedConflicts(member("npc"), variant, AllocatedNode.of(data), false);

        assertFalse(PhantomConflictWatch.hasPendingReverts());
    }

    @Test
    void aDeclaredRevertIsDroppedWhenTheHullModIsNoLongerFixed() {
        ShipSkillData data = treeWithShunt("ship-a");
        ShipVariantAPI seiryu = variant("zea_edf_seiryu", List.of(IFF_OVERRIDE), Set.of(IFF_OVERRIDE));
        PhantomConflictWatch.queueRevertsForFixedConflicts(member("ship-a"), seiryu, AllocatedNode.of(data), true);
        playerFleetHolds(fittedMember("ship-a", variant("wolf", List.of(), Set.of())));

        assertFalse(PhantomConflictWatch.applyPendingReverts());

        assertTrue(data.isAllocated("overrides_1"));
    }

    @Test
    void aShipWhosePhantomIsBlockedByALearnedConflictIsQueuedEvenWithoutAFreshDetection() {
        LearnedPhantomConflicts.learnHullMod(SAFETY_OVERRIDES, "csp_cetanframe");
        Set<String> wanted = Set.of(SAFETY_OVERRIDES);

        PhantomConflictWatch.queueRevertsForBlocked(member("npc"), wanted, Set.of(), false);
        assertFalse(PhantomConflictWatch.hasPendingReverts());
        PhantomConflictWatch.queueRevertsForBlocked(member("ship-a"), wanted, wanted, true);
        assertFalse(PhantomConflictWatch.hasPendingReverts());
        PhantomConflictWatch.queueRevertsForBlocked(member("ship-a"), wanted, Set.of(), true);
        assertTrue(PhantomConflictWatch.hasPendingReverts());

        PhantomConflictWatch.clearPendingReverts();
        assertFalse(PhantomConflictWatch.hasPendingReverts());
    }
}
