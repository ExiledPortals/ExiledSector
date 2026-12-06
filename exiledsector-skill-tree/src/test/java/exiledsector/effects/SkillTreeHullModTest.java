package exiledsector.effects;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.PhantomHullModStatus;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillDataResolver;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TestTrees;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.battle.BattleSkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.logistics.LogisticsSkillEffect;
import exiledsector.skills.skilleffect.phase.PhaseSkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.magiclib.util.MagicIncompatibleHullmods;
import org.mockito.InOrder;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SkillTreeHullModTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static FleetMemberAPI memberWithId(String id) {
        return TestMember.member(id).build();
    }

    private static MutableShipStatsAPI statsOf(FleetMemberAPI member) {
        MutableShipStatsAPI stats = TestStats.create();
        when(stats.getFleetMember()).thenReturn(member);
        return stats;
    }

    private static ShipAPI shipOf(FleetMemberAPI member) {
        return TestShip.ship().member(member).build();
    }

    private static SkillNode allocateOnShipA(SkillNode node) {
        ShipTrees.allocate(ShipSkillDataManager.get("ship-a"), node, 1);
        return node;
    }

    private static SkillType typeWithEffects(String id, SkillTier tier, SkillTypeEffect... effects) {
        return TestTrees.type(id, tier).effects(List.of(effects)).build();
    }

    private static SkillType exclusiveType(String id, String exclusiveHullModId) {
        return TestTrees.type(id, SkillTier.NOTABLE).exclusiveHullModIds(List.of(exclusiveHullModId)).build();
    }

    private static MutableShipStatsAPI statsAfterBeforeShipCreation(String memberId, HullSize hullSize) {
        MutableShipStatsAPI stats = statsOf(memberWithId(memberId));
        new SkillTreeHullMod().applyEffectsBeforeShipCreation(hullSize, stats, "exiledSector_core");
        return stats;
    }

    @Test
    void appliesTheEffectOfEachAllocatedNodeWithOneRegisteredOnTheTree() {
        allocateOnShipA(TestTrees.node("hull_1", TestTrees.typeWithEffect("hull", "Reinforced Hull", SkillTier.SMALL, DefenseSkillEffect.HULL_PERCENT, 10f)));

        MutableShipStatsAPI stats = statsAfterBeforeShipCreation("ship-a", HullSize.FRIGATE);

        assertEquals(10f, stats.getHullBonus().getPercentBonus("exiledSector_skill_hull_1_HULL_PERCENT").getValue());
    }

    private StatBonus hullBonusAfterAllocating(float... hullMultMagnitudes) {
        for (int i = 0; i < hullMultMagnitudes.length; i++) {
            allocateOnShipA(TestTrees.node("hull_mult_node_" + i,
                    TestTrees.typeWithEffect("hull_mult_" + i, "Hull", SkillTier.SMALL, DefenseSkillEffect.HULL_MULT, hullMultMagnitudes[i])));
        }
        return statsAfterBeforeShipCreation("ship-a", HullSize.FRIGATE).getHullBonus();
    }

    @Test
    void moreMultipliersFromSeveralNodesCompoundIntoOneModifier() {
        StatBonus hullBonus = hullBonusAfterAllocating(2f, 2f, 5f);

        assertEquals(1.02f * 1.02f * 1.05f, hullBonus.getMultBonus("exiledSector_skillMult_HULL_MULT").getValue(), 0.0001f);
        assertTrue(hullBonus.getMultBonuses().keySet().stream().noneMatch(modId -> modId.startsWith("exiledSector_skill_")));
    }

    @Test
    void moreAndLessMultipliersOnOneEffectCompound() {
        StatBonus hullBonus = hullBonusAfterAllocating(15f, -30f);

        assertEquals(1.15f * 0.7f, hullBonus.getMultBonus("exiledSector_skillMult_HULL_MULT").getValue(), 0.0001f);
    }

    @Test
    void lessMultipliersCompoundSoTheyNeverReachOneHundredPercentLess() {
        StatBonus hullBonus = hullBonusAfterAllocating(-75f, -50f);

        assertEquals(0.125f, hullBonus.getMultBonus("exiledSector_skillMult_HULL_MULT").getValue(), 0.0001f);
    }

    @Test
    void appliesTheSelectedOptionsEffectForAChoiceNodeNotThePlaceholders() {
        SkillType hullOption = TestTrees.registered(TestTrees.typeWithEffect("hull", "Reinforced Hull", SkillTier.SMALL, DefenseSkillEffect.HULL_PERCENT, 10f));
        SkillNode slotNode = TestTrees.node("slot_1", TestTrees.type("slot", "Optional Skill", SkillTier.SMALL).choiceOptionIds(List.of("hull")).build());
        ShipTrees.selectOption(ShipSkillDataManager.get("ship-a"), slotNode, hullOption, 1);

        MutableShipStatsAPI stats = statsAfterBeforeShipCreation("ship-a", HullSize.FRIGATE);

        assertEquals(10f, stats.getHullBonus().getPercentBonus("exiledSector_skill_slot_1_HULL_PERCENT").getValue());
    }

    @Test
    void appliesEachEffectOnANodeWithMultipleEffectsIndependently() {
        allocateOnShipA(TestTrees.node("heavy_armor_1", typeWithEffects("heavyarmor", SkillTier.NOTABLE,
                new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 15f), new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 5f))));

        MutableShipStatsAPI stats = statsAfterBeforeShipCreation("ship-a", HullSize.FRIGATE);

        assertEquals(15f, stats.getArmorBonus().getPercentBonus("exiledSector_skill_heavy_armor_1_ARMOR_PERCENT").getValue());
        assertEquals(5f, stats.getHullBonus().getPercentBonus("exiledSector_skill_heavy_armor_1_HULL_PERCENT").getValue());
    }

    @Test
    void theSameEffectTwiceOnOneNodeStacksInsteadOfOverwritingItself() {
        allocateOnShipA(TestTrees.node("doubled_1", typeWithEffects("doubled", SkillTier.NOTABLE,
                new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f), new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 5f))));

        MutableShipStatsAPI stats = statsAfterBeforeShipCreation("ship-a", HullSize.FRIGATE);

        assertEquals(10f, stats.getHullBonus().getPercentBonus("exiledSector_skill_doubled_1_HULL_PERCENT").getValue());
        assertEquals(5f, stats.getHullBonus().getPercentBonus("exiledSector_skill_doubled_1_HULL_PERCENT_2").getValue());
    }

    @Test
    void skipsNodesWithNoEffectDefinedYet() {
        allocateOnShipA(TestTrees.node("capacitors_1", SkillTier.SMALL));

        MutableShipStatsAPI stats = statsAfterBeforeShipCreation("ship-a", HullSize.FRIGATE);

        verify(stats, never()).getHullBonus();
    }

    @Test
    void delegatesToTheRealVanillaHullModEffectWhenTypeSpecifiesOne() {
        HullModEffect vanillaEffect = allocateVanillaHullModNode("safetyoverrides");
        MutableShipStatsAPI stats = statsOf(memberWithId("ship-a"));

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, "exiledSector_core");

        verify(vanillaEffect).applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, "safetyoverrides");
    }

    @Test
    void doesNothingWhenTheShipHasNoFleetMember() {
        MutableShipStatsAPI stats = TestStats.create();

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, "exiledSector_core");

        verify(stats, never()).getHullBonus();
    }

    @Test
    void beforeShipCreationRemovesARealHullModThatConflictsWithAnAllocatedSkill() {
        allocateOnShipA(TestTrees.node("shield_conversion_front_1", exclusiveType("frontemitter", "adaptiveshields")));
        MutableShipStatsAPI stats = statsOf(memberWithId("ship-a"));
        ShipVariantAPI variant = TestVariant.variant().mods("adaptiveshields").build();
        when(stats.getVariant()).thenReturn(variant);
        game.settings();

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, "exiledSector_core");

        verify(variant).removeMod("adaptiveshields");
        verify(variant).removeMod("ML_incompatibleHullmodWarning");
        verify(variant).addMod("exiledSector_conflictWarning");
        verify(variant, never()).removeMod(SkillTreeHullMod.ID);
        assertEquals(new SkillConflictWarnings.Removal("adaptiveshields", "frontemitter"), SkillConflictWarnings.get(variant));
    }

    @Test
    void beforeShipCreationNeverRemovesTheUmbrellaHullModEvenWhenTheConflictingHullModIsSModded() {
        allocateOnShipA(TestTrees.node("hull_1", exclusiveType("hull", "armoredcladding")));
        MutableShipStatsAPI stats = statsOf(memberWithId("ship-a"));
        ShipVariantAPI variant = TestVariant.variant().sMods("armoredcladding").build();
        when(stats.getVariant()).thenReturn(variant);
        game.settings();

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, "exiledSector_core");

        verify(variant, never()).removeMod(SkillTreeHullMod.ID);
        verify(variant, never()).removeMod("armoredcladding");
        verify(variant, never()).addMod("exiledSector_conflictWarning");
        assertNull(SkillConflictWarnings.get(variant));
    }

    @Test
    void aPermaModThatConflictsIsNeverReportedAsRemoved() {
        allocateOnShipA(TestTrees.node("hull_1", exclusiveType("hull", "armoredcladding")));
        ShipVariantAPI variant = TestVariant.variant().permaMods("armoredcladding").build();

        HullModConflictResolver.removeConflicts(memberWithId("ship-a"), variant);

        verify(variant, never()).addMod("exiledSector_conflictWarning");
        assertNull(SkillConflictWarnings.get(variant));
    }

    @Test
    void theWarningStaysAfterTheConflictIsResolvedUntilThePlayerRemovesIt() {
        SkillNode frontNode = allocateOnShipA(TestTrees.node("shield_conversion_front_1", exclusiveType("frontemitter", "adaptiveshields")));
        FleetMemberAPI member = memberWithId("ship-a");
        ShipSkillData data = ShipSkillDataManager.get("ship-a");
        ShipVariantAPI variant = TestVariant.variant().mods("adaptiveshields").build();
        game.settings();

        HullModConflictResolver.removeConflicts(member, variant);
        verify(variant).addMod("exiledSector_conflictWarning");

        ShipTrees.deallocate(data, frontNode);
        assertFalse(variant.hasHullMod("adaptiveshields"));
        assertTrue(variant.hasHullMod("exiledSector_conflictWarning"));

        HullModConflictResolver.removeConflicts(member, variant);

        verify(variant, never()).removeMod("exiledSector_conflictWarning");
        assertEquals("adaptiveshields", SkillConflictWarnings.get(variant).removedHullModId());

        when(variant.hasHullMod("exiledSector_conflictWarning")).thenReturn(false);

        HullModConflictResolver.removeConflicts(member, variant);

        assertNull(SkillConflictWarnings.get(variant));
    }

    @Test
    void aWarningWithNoRecordedRemovalIsTakenOff() {
        ShipVariantAPI variant = TestVariant.variant().mods("exiledSector_conflictWarning").build();

        HullModConflictResolver.removeConflicts(List.of(), variant);

        verify(variant).removeMod("exiledSector_conflictWarning");
    }

    private static SkillNode registerMilitarizedNode(String... connectedTo) {
        PhantomHullModStatus.markActive("militarized_subsystems");
        return TestTrees.node("militarized_subsystems_1", TestTrees.type("militarized_subsystems", "Militarized Subsystems", SkillTier.NOTABLE)
                .phantomHullModIds(List.of("militarized_subsystems")).build(), connectedTo);
    }

    @Test
    void syncInstalledHullModsInstallsTheHullModAsATaggedPermaModWhileTheNodeIsAllocated() {
        allocateOnShipA(registerMilitarizedNode());
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getTags()).thenReturn(List.of());

        syncPhantoms(memberWithId("ship-a"), variant);

        verify(variant).addPermaMod("militarized_subsystems");
        verify(variant).addTag("exiledSector_installed_militarized_subsystems");
    }

    private static SkillNode registerPhantomSafetyOverridesNode() {
        return TestTrees.node("safety_overrides_1", TestTrees.type("safety_overrides", SkillTier.KEYSTONE)
                .phantomHullModIds(List.of("safetyoverrides")).build());
    }

    private void makeSafetyOverridesAPhantom() {
        HullModSpecAPI spec = game.hullMod("safetyoverrides");
        when(spec.getEffectClass()).thenReturn(RecordingHullModEffect.class.getName());
        when(spec.getEffect()).thenAnswer(invocation -> {
            PhantomHullModEffect effect = new PhantomHullModEffect();
            effect.init(spec);
            return effect;
        });
        PhantomHullMods.install(List.of("safetyoverrides"));
    }

    @Test
    void aPhantomHullModIsPlacedAsATaggedPermaModOnlyOnceItsVanillaEffectIsWrapped() {
        allocateOnShipA(registerPhantomSafetyOverridesNode());
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getTags()).thenReturn(List.of());

        syncPhantoms(memberWithId("ship-a"), variant);
        verify(variant, never()).addPermaMod("safetyoverrides");

        makeSafetyOverridesAPhantom();
        syncPhantoms(memberWithId("ship-a"), variant);

        verify(variant).addPermaMod("safetyoverrides");
        verify(variant).addTag("exiledSector_installed_safetyoverrides");
    }

    private static ShipVariantAPI variantWhereAModTriedToStripThePhantomFor(String causeId) {
        ShipVariantAPI variant = TestVariant.create();
        when(variant.hasHullMod("ML_incompatibleHullmodWarning")).thenReturn(true);
        when(variant.hasHullMod("safetyoverrides")).thenReturn(true);
        when(variant.hasHullMod(causeId)).thenReturn(true);
        when(variant.hasTag("exiledSector_installed_safetyoverrides")).thenReturn(true);
        when(variant.getHullMods()).thenReturn(new LinkedHashSet<>(List.of("safetyoverrides", causeId)));
        MagicIncompatibleHullmods.removeHullmodWithWarning(variant, "safetyoverrides", causeId);
        return variant;
    }

    @Test
    void aHullModThatTriesToStripAPhantomIsRemovedInsteadAndThePlayerIsWarned() {
        allocateOnShipA(registerPhantomSafetyOverridesNode());
        makeSafetyOverridesAPhantom();
        game.hullMod("nskr_volatile");
        ShipVariantAPI variant = variantWhereAModTriedToStripThePhantomFor("nskr_volatile");

        HullModConflictResolver.removeConflicts(memberWithId("ship-a"), variant);

        verify(variant).removeMod("ML_incompatibleHullmodWarning");
        verify(variant).removeMod("nskr_volatile");
        verify(variant).addMod("exiledSector_conflictWarning");
        assertEquals("nskr_volatile", SkillConflictWarnings.get(variant).removedHullModId());
    }

    @Test
    void aPermanentHullModThatTriesToStripAPhantomIsNeverReportedAsRemoved() {
        allocateOnShipA(registerPhantomSafetyOverridesNode());
        makeSafetyOverridesAPhantom();
        game.hullMod("nskr_volatile");
        ShipVariantAPI variant = variantWhereAModTriedToStripThePhantomFor("nskr_volatile");
        when(variant.getPermaMods()).thenReturn(new LinkedHashSet<>(List.of("safetyoverrides", "nskr_volatile")));

        HullModConflictResolver.removeConflicts(memberWithId("ship-a"), variant);

        verify(variant, never()).removeMod("nskr_volatile");
        verify(variant, never()).addMod("exiledSector_conflictWarning");
        assertNull(SkillConflictWarnings.get(variant));
    }

    @Test
    void aStripAttemptAgainstAHullModTheTreeDoesNotProvideIsLeftToMagicLib() {
        allocateOnShipA(registerMilitarizedNode());
        makeSafetyOverridesAPhantom();
        game.hullMod("nskr_volatile");
        ShipVariantAPI variant = variantWhereAModTriedToStripThePhantomFor("nskr_volatile");

        HullModConflictResolver.removeConflicts(memberWithId("ship-a"), variant);

        verify(variant, never()).removeMod("ML_incompatibleHullmodWarning");
        verify(variant, never()).removeMod("nskr_volatile");
    }

    @Test
    void syncInstalledHullModsRemovesOnlyHullModsItInstalledOnceTheNodeIsNoLongerAllocated() {
        registerMilitarizedNode();
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getTags()).thenReturn(List.of("exiledSector_installed_militarized_subsystems", "some_other_tag"));

        syncPhantoms(memberWithId("ship-a"), variant);

        verify(variant).removePermaMod("militarized_subsystems");
        verify(variant).removeTag("exiledSector_installed_militarized_subsystems");
        verify(variant, never()).removeTag("some_other_tag");
    }

    private static boolean syncPhantoms(FleetMemberAPI member, ShipVariantAPI variant) {
        List<AllocatedNode> allocatedNodes = AllocatedNode.of(SkillDataResolver.resolve(member, variant));
        return PhantomInstallSync.sync(SkillTreeEffectSource.phantomHullModIdsOf(allocatedNodes), variant);
    }

    private static ShipVariantAPI variantWithTreeInstalledMilitarizedSubsystems(boolean permanent) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.hasHullMod("militarized_subsystems")).thenReturn(true);
        when(variant.hasTag("exiledSector_installed_militarized_subsystems")).thenReturn(true);
        when(variant.getPermaMods()).thenReturn(new LinkedHashSet<>(permanent ? List.of("militarized_subsystems") : List.of()));
        when(variant.getTags()).thenReturn(List.of("exiledSector_installed_militarized_subsystems", "some_other_tag"));
        return variant;
    }

    @Test
    void syncMakesOnlyTheTreesOwnCopiesThatTheBuildInDialogMadeNormalPermanentAgain() {
        allocateOnShipA(registerMilitarizedNode());
        ShipVariantAPI demoted = variantWithTreeInstalledMilitarizedSubsystems(false);
        ShipVariantAPI intact = variantWithTreeInstalledMilitarizedSubsystems(true);

        assertTrue(syncPhantoms(memberWithId("ship-a"), demoted));
        assertFalse(syncPhantoms(memberWithId("ship-a"), intact));

        verify(demoted).addPermaMod("militarized_subsystems");
        verify(demoted, never()).addTag(anyString());
        verify(intact, never()).addPermaMod(anyString());
    }

    @Test
    void aCopyOfTheHullModThePlayerInstalledThemselvesIsNeitherTakenOverNorMadePermanent() {
        allocateOnShipA(registerMilitarizedNode());
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.hasHullMod("militarized_subsystems")).thenReturn(true);
        when(variant.getPermaMods()).thenReturn(new LinkedHashSet<>());
        when(variant.getTags()).thenReturn(List.of());

        syncPhantoms(memberWithId("ship-a"), variant);

        verify(variant, never()).addPermaMod(anyString());
        verify(variant, never()).addTag(anyString());
    }

    @Test
    void anInstalledHullModThePlayerBuiltInAsAnSModStaysWhenTheNodeIsRemoved() {
        registerMilitarizedNode();
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getTags()).thenReturn(List.of("exiledSector_installed_militarized_subsystems"));
        when(variant.getSMods()).thenReturn(new LinkedHashSet<>(List.of("militarized_subsystems")));

        syncPhantoms(memberWithId("ship-a"), variant);

        verify(variant, never()).removePermaMod(anyString());
        verify(variant).removeTag("exiledSector_installed_militarized_subsystems");
    }

    @Test
    void removeHullModsConflictingWithAllocatedSkillsLeavesAHullModTheSkillTreeInstalledItself() {
        allocateOnShipA(registerMilitarizedNode());
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.hasHullMod("militarized_subsystems")).thenReturn(true);
        when(variant.hasTag("exiledSector_installed_militarized_subsystems")).thenReturn(true);

        HullModConflictResolver.removeConflicts(memberWithId("ship-a"), variant);

        verify(variant, never()).removeMod("militarized_subsystems");
        verify(variant, never()).addMod("exiledSector_conflictWarning");
    }

    @Test
    void removeHullModsConflictingWithAllocatedSkillsNeverStripsABuiltInHullMod() {
        allocateOnShipA(TestTrees.node("integrated_targeting_unit_1", exclusiveType("targetingunit", "advancedcore")));
        ShipVariantAPI variant = TestVariant.variant().builtInMods("advancedcore").build();

        HullModConflictResolver.removeConflicts(memberWithId("ship-a"), variant);

        verify(variant, never()).removeMod("advancedcore");
        verify(variant, never()).addMod("exiledSector_conflictWarning");
    }

    @Test
    void removeHullModsConflictingWithAllocatedSkillsAlsoStripsWhatAChoiceNodesContainerExcludes() {
        SkillType plain = TestTrees.registered(TestTrees.type("plain", SkillTier.SMALL).build());
        SkillNode slotNode = TestTrees.node("slot_1", TestTrees.type("slot", SkillTier.SMALL)
                .exclusiveHullModIds(List.of("heavyarmor")).choiceOptionIds(List.of("plain")).build());
        ShipTrees.selectOption(ShipSkillDataManager.get("ship-a"), slotNode, plain, 1);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.hasHullMod("heavyarmor")).thenReturn(true);
        when(variant.getHullMods()).thenReturn(new LinkedHashSet<>(List.of("heavyarmor")));
        when(variant.getSMods()).thenReturn(new LinkedHashSet<>());
        game.settings();

        HullModConflictResolver.removeConflicts(memberWithId("ship-a"), variant);

        verify(variant).removeMod("heavyarmor");
        verify(variant).addMod("exiledSector_conflictWarning");
    }

    @Test
    void removeHullModsConflictingWithAllocatedSkillsDoesNothingWhenNoConflictWasEverPresent() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.hasHullMod("exiledSector_conflictWarning")).thenReturn(false);

        HullModConflictResolver.removeConflicts(memberWithId("ship-a"), variant);

        verify(variant, never()).removeMod("exiledSector_conflictWarning");
    }

    @Test
    void beforeShipCreationDoesNotRemoveAnythingWhenNoConflictingHullModIsInstalled() {
        allocateOnShipA(TestTrees.node("shield_conversion_front_1", exclusiveType("frontemitter", "adaptiveshields")));
        MutableShipStatsAPI stats = statsOf(memberWithId("ship-a"));
        ShipVariantAPI variant = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "ship-a").build();
        when(stats.getVariant()).thenReturn(variant);
        game.settings();

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, "exiledSector_core");

        verify(variant, never()).removeMod(anyString());
    }

    @Test
    void beforeShipCreationReservesThePaidNodesAtTheCurrentPerNodeCost() {
        FleetMemberAPI member = TestMember.member("ship-a").hullSize(HullSize.FRIGATE).build();
        game.luna().set(SkillNodeOpCost.FRIGATE_FIELD_ID, 2);
        ShipTrees.allocate(ShipSkillDataManager.get("ship-a"), TestTrees.unregistered("armor_1", TestTrees.type("t", SkillTier.SMALL).build()), 4);
        MutableShipStatsAPI stats = statsOf(member);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(stats.getVariant()).thenReturn(variant);
        HullModSpecAPI reserveSpec = game.hullMod("exiledSector_opReserve_2");

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, "exiledSector_core");

        verify(variant).addMod("exiledSector_opReserve_2");
        verify(reserveSpec, never()).setFrigateCost(anyInt());
    }

    @Test
    void beforeShipCreationRemovesEveryReserveWhenNoOpHasBeenSpentOnAllocatedNodes() {
        ShipSkillDataManager.get("ship-a");
        MutableShipStatsAPI stats = statsOf(memberWithId("ship-a"));
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(stats.getVariant()).thenReturn(variant);
        when(variant.getHullMods()).thenReturn(List.of("exiledSector_opReserve_5", "exiledSector_opReserve_1"));

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, "exiledSector_core");

        verify(variant).removeMod("exiledSector_opReserve_5");
        verify(variant).removeMod("exiledSector_opReserve_1");
        verify(variant, never()).addMod(startsWith("exiledSector_opReserve_"));
    }

    @Test
    void aShipWithoutARecordGetsNoReserveAndNoSkillRecord() {
        MutableShipStatsAPI stats = statsOf(memberWithId("temporary-copy"));
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(stats.getVariant()).thenReturn(variant);

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, SkillTreeHullMod.ID);

        assertNull(ShipSkillDataManager.find("temporary-copy"));
        verify(variant, never()).addMod(anyString());
    }

    @Test
    void aCopyWithoutARecordKeepsTheReservesOfTheShipWhoseVariantItShares() {
        ShipVariantAPI sharedVariant = mock(ShipVariantAPI.class);
        when(sharedVariant.getHullMods()).thenReturn(List.of("exiledSector_opReserve_4"));

        OpReserveHullMods.sync(memberWithId("temporary-copy"), sharedVariant);

        verify(sharedVariant, never()).removeMod(anyString());
        verify(sharedVariant, never()).addMod(anyString());
    }

    @Test
    void aShipWithARecordButNoPaidNodesDropsEveryReserveAndNothingElse() {
        ShipSkillDataManager.get("reset-ship");
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getHullMods()).thenReturn(List.of("exiledSector_opReserve_4", "exiledSector_opReserve_90", "hardenedshieldemitter"));

        OpReserveHullMods.sync(memberWithId("reset-ship"), variant);

        verify(variant).removeMod("exiledSector_opReserve_4");
        verify(variant).removeMod("exiledSector_opReserve_90");
        verify(variant, never()).removeMod("hardenedshieldemitter");
    }

    @Test
    void stalePaidReservesAreSwappedForTheCoinsMatchingThisShipsSpentOp() {
        FleetMemberAPI member = TestMember.member("ship-a").hullSize(HullSize.FRIGATE).build();
        allocateOnShipA(TestTrees.unregistered("armor_1", TestTrees.type("t", SkillTier.SMALL).build()));
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getHullMods()).thenReturn(List.of("hardenedshieldemitter", "exiledSector_opReserve_7", "exiledSector_opReserve_30"));
        game.hullMod("exiledSector_opReserve_1");

        OpReserveHullMods.sync(member, variant);

        verify(variant).removeMod("exiledSector_opReserve_7");
        verify(variant).removeMod("exiledSector_opReserve_30");
        verify(variant, never()).removeMod("hardenedshieldemitter");
        verify(variant).addMod("exiledSector_opReserve_1");
    }

    @Test
    void refundingTheLastPaidNodeClearsTheReservesFromTheShipAndTheRefitWorkingCopyAlike() {
        ShipSkillDataManager.get("ship-a");
        ShipVariantAPI memberVariant = mock(ShipVariantAPI.class);
        ShipVariantAPI refitWorkingCopy = mock(ShipVariantAPI.class);
        when(memberVariant.getHullMods()).thenReturn(List.of("exiledSector_opReserve_3"));
        when(refitWorkingCopy.getHullMods()).thenReturn(List.of("exiledSector_opReserve_3"));
        FleetMemberAPI member = memberWithId("ship-a");

        OpReserveHullMods.sync(member, memberVariant);
        OpReserveHullMods.sync(member, refitWorkingCopy);

        verify(memberVariant).removeMod("exiledSector_opReserve_3");
        verify(refitWorkingCopy).removeMod("exiledSector_opReserve_3");
    }

    @Test
    void delegatesToTheRealVanillaHullModEffectAfterShipCreationWhenTypeSpecifiesOne() {
        HullModEffect vanillaEffect = allocateVanillaHullModNode("frontshield");
        ShipAPI ship = shipOf(memberWithId("ship-a"));

        new SkillTreeHullMod().applyEffectsAfterShipCreation(ship, "exiledSector_core");

        verify(vanillaEffect).applyEffectsAfterShipCreation(ship, "frontshield");
    }

    private HullModEffect allocateVanillaHullModNode(String hullModId) {
        allocateOnShipA(TestTrees.node(hullModId + "_1", TestTrees.type(hullModId, SkillTier.KEYSTONE).vanillaHullModId(hullModId).build()));
        HullModEffect vanillaEffect = mock(HullModEffect.class);
        when(game.hullMod(hullModId).getEffect()).thenReturn(vanillaEffect);
        return vanillaEffect;
    }

    @Test
    void advanceInCombatDelegatesToTheRealVanillaHullModEffect() {
        HullModEffect vanillaEffect = allocateVanillaHullModNode("missile_autoloader");
        ShipAPI ship = shipOf(memberWithId("ship-a"));

        new SkillTreeHullMod().advanceInCombat(ship, 0.1f);

        verify(vanillaEffect).advanceInCombat(ship, 0.1f);
    }

    @Test
    void afterShipCreationSkipsNodesWithoutAVanillaHullMod() {
        allocateOnShipA(TestTrees.node("hull_1", TestTrees.typeWithEffect("hull", "Reinforced Hull", SkillTier.SMALL, DefenseSkillEffect.HULL_PERCENT, 10f)));
        ShipAPI ship = shipOf(memberWithId("ship-a"));
        SettingsAPI settings = game.settings();

        new SkillTreeHullMod().applyEffectsAfterShipCreation(ship, "exiledSector_core");

        verify(settings, never()).getHullModSpec(anyString());
    }

    @Test
    void fighterSpawnDelegatesToTheRealVanillaHullModEffectWhenTypeSpecifiesOne() {
        HullModEffect vanillaEffect = allocateVanillaHullModNode("defensive_targeting_array");
        ShipAPI ship = shipOf(memberWithId("ship-a"));
        ShipAPI fighter = TestShip.fighter().build();

        new SkillTreeHullMod().applyEffectsToFighterSpawnedByShip(fighter, ship, "exiledSector_core");

        verify(vanillaEffect).applyEffectsToFighterSpawnedByShip(fighter, ship, "defensive_targeting_array");
    }

    private static SkillEffect mockEffect(String name) {
        SkillEffect effect = mock(SkillEffect.class);
        when(effect.name()).thenReturn(name);
        return effect;
    }

    private static void allocateEffectNode(String nodeId, SkillEffect effect, float magnitude) {
        allocateOnShipA(TestTrees.node(nodeId, TestTrees.typeWithEffect(nodeId + "_type", nodeId, SkillTier.NOTABLE, effect, magnitude)));
    }

    @Test
    void fighterSpawnCallsApplyToFighterSpawnedByShipOnNonPassthroughEffects() {
        SkillEffect fighterEffect = mockEffect("TEST_EFFECT");
        allocateEffectNode("strikecraft_weapon_damage_1", fighterEffect, 15f);
        ShipAPI ship = shipOf(memberWithId("ship-a"));
        ShipAPI fighter = TestShip.fighter().build();

        new SkillTreeHullMod().applyEffectsToFighterSpawnedByShip(fighter, ship, "exiledSector_core");

        verify(fighterEffect).applyToFighterSpawnedByShip(fighter, ship, "exiledSector_skill_strikecraft_weapon_damage_1_TEST_EFFECT", 15f);
    }

    @Test
    void laterFighterLaunchesReuseTheTreeResolvedForTheCarriersCombatPlan() {
        SkillEffect fighterEffect = mockEffect("TEST_EFFECT");
        allocateEffectNode("strikecraft_weapon_damage_1", fighterEffect, 15f);
        ShipAPI ship = shipOf(memberWithId("ship-a"));
        ShipAPI firstFighter = TestShip.fighter().build();
        ShipAPI secondFighter = TestShip.fighter().build();

        new SkillTreeHullMod().applyEffectsToFighterSpawnedByShip(firstFighter, ship, "exiledSector_core");
        ShipCombatPlan plan = (ShipCombatPlan) ship.getCustomData().values().stream().filter(ShipCombatPlan.class::isInstance).findFirst().orElseThrow();
        new SkillTreeHullMod().applyEffectsToFighterSpawnedByShip(secondFighter, ship, "exiledSector_core");

        assertNotNull(plan.resolvedTree());
        assertTrue(ship.getCustomData().containsValue(plan));
        verify(fighterEffect).applyToFighterSpawnedByShip(secondFighter, ship, "exiledSector_skill_strikecraft_weapon_damage_1_TEST_EFFECT", 15f);
    }

    @Test
    void fighterSpawnDoesNothingWhenTheShipHasNoFleetMember() {
        ShipAPI ship = TestShip.create();

        new SkillTreeHullMod().applyEffectsToFighterSpawnedByShip(TestShip.fighter().build(), ship, "exiledSector_core");

        game.global().verify(Global::getSettings, never());
    }

    @Test
    void afterShipCreationCallsApplyAfterShipCreationOnNonPassthroughEffects() {
        SkillEffect listenerEffect = mockEffect("TEST_EFFECT");
        allocateEffectNode("high_scatter_amplifier_1", listenerEffect, 50f);
        ShipAPI ship = shipOf(memberWithId("ship-a"));

        new SkillTreeHullMod().applyEffectsAfterShipCreation(ship, "exiledSector_core");

        verify(listenerEffect).applyAfterShipCreation(ship, "exiledSector_skill_high_scatter_amplifier_1_TEST_EFFECT", 50f);
    }

    @Test
    void damageReshapingEffectsAreAppliedBeforeEveryOtherEffectWhateverTheAllocationOrder() {
        SkillEffect reader = mockEffect("READER");
        SkillEffect reshaper = mockEffect("RESHAPER");
        when(reshaper.reshapesDealtDamage()).thenReturn(true);
        allocateEffectNode("reader_1", reader, 1f);
        allocateEffectNode("reshaper_1", reshaper, 1f);
        ShipAPI ship = shipOf(memberWithId("ship-a"));

        new SkillTreeHullMod().applyEffectsAfterShipCreation(ship, "exiledSector_core");

        InOrder order = inOrder(reshaper, reader);
        order.verify(reshaper).applyAfterShipCreation(ship, "exiledSector_skill_reshaper_1_RESHAPER", 1f);
        order.verify(reader).applyAfterShipCreation(ship, "exiledSector_skill_reader_1_READER", 1f);
    }

    @Test
    void finalDamageReadingEffectsAreAppliedAfterEveryOtherEffectWhateverTheAllocationOrder() {
        SkillEffect finalReader = mockEffect("FINAL_READER");
        when(finalReader.readsFinalDealtDamage()).thenReturn(true);
        SkillEffect modifier = mockEffect("MODIFIER");
        allocateEffectNode("final_reader_1", finalReader, 1f);
        allocateEffectNode("modifier_1", modifier, 1f);
        ShipAPI ship = shipOf(memberWithId("ship-a"));

        new SkillTreeHullMod().applyEffectsAfterShipCreation(ship, "exiledSector_core");

        InOrder order = inOrder(modifier, finalReader);
        order.verify(modifier).applyAfterShipCreation(ship, "exiledSector_skill_modifier_1_MODIFIER", 1f);
        order.verify(finalReader).applyAfterShipCreation(ship, "exiledSector_skill_final_reader_1_FINAL_READER", 1f);
        verify(finalReader, times(1)).applyAfterShipCreation(ship, "exiledSector_skill_final_reader_1_FINAL_READER", 1f);
    }

    @Test
    void afterShipCreationDoesNothingWhenTheShipHasNoFleetMember() {
        ShipAPI ship = TestShip.create();

        new SkillTreeHullMod().applyEffectsAfterShipCreation(ship, "exiledSector_core");

        game.global().verify(Global::getSettings, never());
    }

    private static SkillNode registerTemporaryHullNode() {
        return TestTrees.node("surge_1", TestTrees.type("surge", SkillTier.SMALL)
                .effects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f)))
                .temporaryAfterDeploymentSeconds(60f)
                .build());
    }

    @Test
    void aTemporaryNodeIsLeftAloneWhileItsWindowIsOpen() {
        allocateOnShipA(registerTemporaryHullNode());
        ShipAPI ship = shipOf(memberWithId("ship-a"));
        when(ship.getFullTimeDeployed()).thenReturn(30f);

        new SkillTreeHullMod().advanceInCombat(ship, 0.1f);

        assertTrue(ship.getMutableStats().getHullBonus().getPercentBonuses().isEmpty());
    }

    @Test
    void aTemporaryNodeIsZeroedOnceWhenItsWindowCloses() {
        allocateOnShipA(registerTemporaryHullNode());
        ShipAPI ship = shipOf(memberWithId("ship-a"));
        StatBonus hull = mock(StatBonus.class);
        when(ship.getMutableStats().getHullBonus()).thenReturn(hull);
        when(ship.getFullTimeDeployed()).thenReturn(59f, 61f, 62f);
        SkillTreeHullMod hullMod = new SkillTreeHullMod();

        hullMod.advanceInCombat(ship, 0.1f);
        hullMod.advanceInCombat(ship, 0.1f);
        hullMod.advanceInCombat(ship, 0.1f);

        verify(hull, times(1)).modifyPercent("exiledSector_skill_surge_1_HULL_PERCENT", 0f);
        verify(hull, never()).modifyPercent("exiledSector_skill_surge_1_HULL_PERCENT", 10f);
    }

    @Test
    void advanceInCombatResolvesTheShipsTreeOnlyOnce() {
        allocateOnShipA(registerTemporaryHullNode());
        ShipAPI ship = shipOf(memberWithId("ship-a"));
        SkillTreeHullMod hullMod = new SkillTreeHullMod();

        hullMod.advanceInCombat(ship, 0.1f);
        hullMod.advanceInCombat(ship, 0.1f);
        hullMod.advanceInCombat(ship, 0.1f);

        verify(ship, times(1)).getVariant();
    }

    private static ShipAPI ventingShip(boolean venting) {
        allocateOnShipA(TestTrees.node("resistant_flux_conduits_1", TestTrees.typeWithEffect("fluxbreakers", "Resistant Flux Conduits", SkillTier.NOTABLE,
                FluxSkillEffect.FLUX_DISSIPATION_WHILE_VENTING_PERCENT, 25f)));
        FluxTrackerAPI fluxTracker = mock(FluxTrackerAPI.class);
        when(fluxTracker.isVenting()).thenReturn(venting);
        return TestShip.ship().member(memberWithId("ship-a")).fluxTracker(fluxTracker).build();
    }

    @Test
    void advanceInCombatAppliesConditionalEffectWhileVenting() {
        ShipAPI ship = ventingShip(true);

        new SkillTreeHullMod().advanceInCombat(ship, 0.1f);

        assertEquals(25f, ship.getMutableStats().getFluxDissipation()
                .getPercentStatMod("exiledSector_skill_resistant_flux_conduits_1_FLUX_DISSIPATION_WHILE_VENTING_PERCENT").getValue());
    }

    @Test
    void advanceInCombatRemovesConditionalEffectWhenNotVenting() {
        ShipAPI ship = ventingShip(false);
        MutableStat dissipation = mock(MutableStat.class);
        when(ship.getMutableStats().getFluxDissipation()).thenReturn(dissipation);

        new SkillTreeHullMod().advanceInCombat(ship, 0.1f);

        verify(dissipation).modifyPercent("exiledSector_skill_resistant_flux_conduits_1_FLUX_DISSIPATION_WHILE_VENTING_PERCENT", 0f);
    }

    @Test
    void advanceInCombatDoesNotTouchNonConditionalEffects() {
        allocateOnShipA(TestTrees.node("hull_1", TestTrees.typeWithEffect("hull", "Reinforced Hull", SkillTier.SMALL, DefenseSkillEffect.HULL_PERCENT, 10f)));
        ShipAPI ship = shipOf(memberWithId("ship-a"));

        new SkillTreeHullMod().advanceInCombat(ship, 0.1f);

        verify(ship, never()).getFluxTracker();
        verify(ship.getMutableStats(), never()).getHullBonus();
    }

    @Test
    void advanceInCombatDoesNothingWhenTheShipHasNoFleetMember() {
        ShipAPI ship = TestShip.create();

        new SkillTreeHullMod().advanceInCombat(ship, 0.1f);

        verify(ship, never()).getFluxTracker();
    }

    private static TestShip shipWithPhaseAnchor() {
        allocateOnShipA(TestTrees.node("phase_anchor_1", TestTrees.typeWithEffect("phase_anchor", "Phase Anchor", SkillTier.NOTABLE,
                PhaseSkillEffect.COMBAT_BOOST_WHILE_PHASED, 100f)));
        return TestShip.ship().member(memberWithId("ship-a"));
    }

    @Test
    void advanceInCombatDoublesStatsWhilePhased() {
        ShipAPI ship = shipWithPhaseAnchor().phased().build();

        new SkillTreeHullMod().advanceInCombat(ship, 0.1f);

        assertEquals(2f, ship.getMutableStats().getFluxDissipation().getMultStatMod("exiledSector_skillMult_COMBAT_BOOST_WHILE_PHASED").getValue());
    }

    @Test
    void advanceInCombatUndoesTheBoostWhenNotPhased() {
        ShipAPI ship = shipWithPhaseAnchor().build();
        MutableStat dissipation = mock(MutableStat.class);
        MutableStat missileAmmoRegen = mock(MutableStat.class);
        when(ship.getMutableStats().getFluxDissipation()).thenReturn(dissipation);
        when(ship.getMutableStats().getMissileAmmoRegenMult()).thenReturn(missileAmmoRegen);

        new SkillTreeHullMod().advanceInCombat(ship, 0.1f);

        verify(dissipation).modifyMult("exiledSector_skillMult_COMBAT_BOOST_WHILE_PHASED", 1f);
        verify(missileAmmoRegen).modifyMult("exiledSector_skillMult_COMBAT_BOOST_WHILE_PHASED", 1f);
    }

    private static void allocateOperationsCenter() {
        allocateOnShipA(TestTrees.node("operations_center_1", TestTrees.typeWithEffect("operations_center", "Operations Center", SkillTier.NOTABLE,
                BattleSkillEffect.COMMAND_POINT_RECOVERY_WHILE_FLAGSHIP, 250f)));
    }

    @Test
    void advanceInCombatGrantsCommandPointRecoveryWhenFlagship() {
        allocateOperationsCenter();
        ShipAPI ship = shipOf(memberWithId("ship-a"));
        game.combat().playerShip(ship);

        new SkillTreeHullMod().advanceInCombat(ship, 0.1f);

        assertEquals(2.5f, ship.getMutableStats().getDynamic().getMod("command_point_rate_flat")
                .getFlatBonus("exiledSector_skill_operations_center_1_COMMAND_POINT_RECOVERY_WHILE_FLAGSHIP").getValue());
    }

    @Test
    void advanceInCombatWithholdsCommandPointRecoveryWhenNotFlagship() {
        allocateOperationsCenter();
        ShipAPI ship = TestShip.ship().member(memberWithId("ship-a")).captain(mock(PersonAPI.class)).build();
        game.combat().playerShip(TestShip.create());
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        when(ship.getMutableStats().getDynamic()).thenReturn(dynamic);
        StatBonus commandPointRate = mock(StatBonus.class);
        when(dynamic.getMod("command_point_rate_flat")).thenReturn(commandPointRate);

        new SkillTreeHullMod().advanceInCombat(ship, 0.1f);

        verify(commandPointRate).modifyFlat("exiledSector_skill_operations_center_1_COMMAND_POINT_RECOVERY_WHILE_FLAGSHIP", 0f);
    }

    @Test
    void anNpcBuildSkipsTheRecoveryBonusButKeepsTheNodesOtherEffects() {
        SkillNode bulkheadsNode = TestTrees.node("reinforced_bulkheads_1", typeWithEffects("reinforcedhull", SkillTier.NOTABLE,
                new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 40f), new SkillTypeEffect(DefenseSkillEffect.SHIP_RECOVERY_CHANCE_BONUS, 1000f)));
        ShipSkillDataManager.get("npc-ship").markNpcBuild();
        ShipTrees.allocate(ShipSkillDataManager.get("npc-ship"), bulkheadsNode, 1);
        ShipTrees.allocate(ShipSkillDataManager.get("player-ship"), bulkheadsNode, 1);

        MutableShipStatsAPI npcStats = statsOf(memberWithId("npc-ship"));
        MutableShipStatsAPI playerStats = statsOf(memberWithId("player-ship"));
        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.CRUISER, npcStats, SkillTreeHullMod.ID);
        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.CRUISER, playerStats, SkillTreeHullMod.ID);

        String hullModId = "exiledSector_skill_reinforced_bulkheads_1_HULL_PERCENT";
        assertEquals(40f, npcStats.getHullBonus().getPercentBonus(hullModId).getValue());
        assertTrue(npcStats.getDynamic().getMod(Stats.INDIVIDUAL_SHIP_RECOVERY_MOD).getFlatBonuses().isEmpty());
        assertEquals(40f, playerStats.getHullBonus().getPercentBonus(hullModId).getValue());
        assertEquals(1000f, playerStats.getDynamic().getMod(Stats.INDIVIDUAL_SHIP_RECOVERY_MOD)
                .getFlatBonus("exiledSector_skill_reinforced_bulkheads_1_SHIP_RECOVERY_CHANCE_BONUS").getValue());
    }

    private static ShipVariantAPI npcVariant(String... nodeIds) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getTags()).thenReturn(List.of("exiledSector_npcTree|bulwark|" + nodeIds.length + "|root_1,"
                + String.join(",", nodeIds)));
        return variant;
    }

    private static MutableShipStatsAPI npcStats(String memberId, ShipVariantAPI variant) {
        MutableShipStatsAPI stats = statsOf(memberWithId(memberId));
        when(stats.getVariant()).thenReturn(variant);
        return stats;
    }

    @Test
    void crewBasedGroundSupportCountsCrewBonusesFromNodesAllocatedAfterIt() {
        TestTrees.root("root_1", "Root");
        TestTrees.node("ground_1", TestTrees.typeWithEffect("ground", "Ground", SkillTier.NOTABLE, LogisticsSkillEffect.GROUND_SUPPORT_PER_MAX_CREW_PERCENT, 25f), "root_1");
        TestTrees.node("crew_1", TestTrees.typeWithEffect("crew", "Crew", SkillTier.SMALL, LogisticsSkillEffect.CREW_CAPACITY_PERCENT, 50f), "root_1");
        ShipVariantAPI variant = npcVariant("ground_1", "crew_1");
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getMaxCrew()).thenReturn(400f);
        when(variant.getHullSpec()).thenReturn(hullSpec);
        MutableShipStatsAPI stats = npcStats("npc-raider", variant);

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.CRUISER, stats, SkillTreeHullMod.ID);

        assertEquals(150f, stats.getDynamic().getMod(Stats.FLEET_GROUND_SUPPORT).getFlatBonus(), 0.001f);
    }

    @Test
    void anNpcTaggedShipGetsItsTaggedNodesEffectsWithoutCreatingASavedTree() {
        TestTrees.root("root_1", "Root");
        TestTrees.node("hull_1", TestTrees.typeWithEffect("hull", "Hull", SkillTier.SMALL, DefenseSkillEffect.HULL_PERCENT, 10f), "root_1");
        MutableShipStatsAPI stats = npcStats("npc-ship", npcVariant("hull_1"));

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, SkillTreeHullMod.ID);

        assertEquals(10f, stats.getHullBonus().getPercentBonus("exiledSector_skill_hull_1_HULL_PERCENT").getValue());
        assertTrue(game.persistentData().isEmpty());
    }

    @Test
    void anNpcTaggedShipNeverReservesOpOrStripsConflictingHullmods() {
        TestTrees.root("root_1", "Root");
        TestTrees.node("shield_conversion_front_1", exclusiveType("frontemitter", "adaptiveshields"), "root_1");
        ShipVariantAPI variant = npcVariant("shield_conversion_front_1");
        when(variant.hasHullMod("adaptiveshields")).thenReturn(true);
        MutableShipStatsAPI stats = npcStats("npc-ship", variant);
        SettingsAPI settings = game.settings();

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, SkillTreeHullMod.ID);

        verify(variant, never()).removeMod(anyString());
        verify(variant, never()).addMod(anyString());
        verify(settings, never()).getHullModSpec(anyString());
        assertTrue(game.persistentData().isEmpty());
    }

    @Test
    void anNpcTaggedShipStillGetsThePhantomHullModsItsNodesPlace() {
        TestTrees.root("root_1", "Root");
        registerMilitarizedNode("root_1");
        ShipVariantAPI variant = npcVariant("militarized_subsystems_1");
        MutableShipStatsAPI stats = npcStats("npc-ship", variant);

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, stats, SkillTreeHullMod.ID);

        verify(variant).addPermaMod("militarized_subsystems");
        verify(variant).addTag("exiledSector_installed_militarized_subsystems");
    }

    @Test
    void theGamesOpCostPassAppliesNodeStatsButNeverEditsTheVariant() {
        TestTrees.root("root_1", "Root");
        PhantomHullModStatus.markActive("militarized_subsystems");
        TestTrees.node("militarized_subsystems_1", TestTrees.type("militarized_subsystems", "Militarized Subsystems", SkillTier.NOTABLE)
                .phantomHullModIds(List.of("militarized_subsystems"))
                .effects(List.of(new SkillTypeEffect(LogisticsSkillEffect.BURN_LEVEL_FLAT, 1f)))
                .build(), "root_1");
        ShipVariantAPI variant = npcVariant("militarized_subsystems_1");
        MutableShipStatsAPI opCostStats = TestStats.create();
        when(opCostStats.getVariant()).thenReturn(variant);

        new SkillTreeHullMod().applyEffectsBeforeShipCreation(HullSize.FRIGATE, opCostStats, SkillTreeHullMod.ID);

        assertEquals(1f, opCostStats.getMaxBurnLevel().getFlatStatMod("exiledSector_skill_militarized_subsystems_1_BURN_LEVEL_FLAT").getValue());
        verify(variant, never()).addPermaMod(anyString());
        verify(variant, never()).addTag(anyString());
        verify(variant, never()).addMod(anyString());
        verify(variant, never()).removeMod(anyString());
    }

    @Test
    void publicSyncHelpersLeaveNpcTaggedShipsAlone() {
        TestTrees.root("root_1", "Root");
        ShipVariantAPI variant = npcVariant();
        SettingsAPI settings = game.settings();

        OpReserveHullMods.sync(memberWithId("npc-ship"), variant);
        HullModConflictResolver.removeConflicts(memberWithId("npc-ship"), variant);

        verify(settings, never()).getHullModSpec(anyString());
        verify(variant, never()).addMod(anyString());
        verify(variant, never()).removeMod(anyString());
        assertTrue(game.persistentData().isEmpty());
    }

    @Test
    void combatHooksReadTheNpcTreeFromTheShipsVariant() {
        TestTrees.root("root_1", "Root");
        SkillEffect listenerEffect = mockEffect("TEST_EFFECT");
        when(listenerEffect.appliesToNpcShips()).thenReturn(true);
        TestTrees.node("listener_1", TestTrees.typeWithEffect("listener", "Listener", SkillTier.NOTABLE, listenerEffect, 50f), "root_1");
        ShipAPI ship = TestShip.ship().variant(npcVariant("listener_1")).build();

        new SkillTreeHullMod().applyEffectsAfterShipCreation(ship, SkillTreeHullMod.ID);

        verify(listenerEffect).applyAfterShipCreation(ship, "exiledSector_skill_listener_1_TEST_EFFECT", 50f);
        assertTrue(game.persistentData().isEmpty());
    }

    private MutableShipStatsAPI damageTakenAfterAllocating(SkillTypeEffect... nodeEffects) {
        for (int i = 0; i < nodeEffects.length; i++) {
            allocateOnShipA(TestTrees.node("damage_taken_node_" + i, typeWithEffects("damage_taken_" + i, SkillTier.SMALL, nodeEffects[i])));
        }
        return statsAfterBeforeShipCreation("ship-a", HullSize.FRIGATE);
    }

    @Test
    void empDamageTakenReductionsUnderTheCapApplyAsUsual() {
        MutableStat empTaken = damageTakenAfterAllocating(new SkillTypeEffect(DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT, -30f),
                new SkillTypeEffect(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT, -10f)).getEmpDamageTakenMult();

        assertEquals(0.7f, empTaken.getMultStatMod("exiledSector_skillMult_EMP_DAMAGE_TAKEN_MULT").getValue());
        assertEquals(-10f, empTaken.getPercentStatMod("exiledSector_skill_damage_taken_node_1_EMP_DAMAGE_TAKEN_PERCENT").getValue());
        assertNull(empTaken.getMultStatMod("exiledSector_skillCapped_EMP_DAMAGE_TAKEN_MULT"));
    }

    @Test
    void empDamageTakenReductionsFromMultipliersAndPercentagesTogetherStopAtEightyPercent() {
        MutableStat empTaken = damageTakenAfterAllocating(new SkillTypeEffect(DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT, -50f),
                new SkillTypeEffect(DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT, -40f),
                new SkillTypeEffect(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT, -15f),
                new SkillTypeEffect(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT, -15f),
                new SkillTypeEffect(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT, -15f)).getEmpDamageTakenMult();

        assertEquals(0.2f, empTaken.getMultStatMod("exiledSector_skillCapped_EMP_DAMAGE_TAKEN_MULT").getValue(), 0.0001f);
        assertNull(empTaken.getMultStatMod("exiledSector_skillMult_EMP_DAMAGE_TAKEN_MULT"));
        assertTrue(empTaken.getPercentMods().isEmpty());
    }

    @Test
    void energyDamageTakenReductionsStopAtEightyPercentOnHullAndShields() {
        SkillTypeEffect[] reductions = new SkillTypeEffect[16];
        Arrays.fill(reductions, new SkillTypeEffect(DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT, -6f));
        MutableShipStatsAPI stats = damageTakenAfterAllocating(reductions);

        assertEquals(-80f, stats.getEnergyDamageTakenMult().getPercentStatMod("exiledSector_skillCapped_ENERGY_DAMAGE_TAKEN_PERCENT").getValue());
        assertEquals(-80f, stats.getEnergyShieldDamageTakenMult().getPercentStatMod("exiledSector_skillCapped_ENERGY_DAMAGE_TAKEN_PERCENT").getValue());
        assertTrue(stats.getEnergyDamageTakenMult().getPercentMods().keySet().stream().noneMatch(modId -> modId.startsWith("exiledSector_skill_")));
    }
}
