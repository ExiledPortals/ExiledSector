package exiledsector.effects;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.DamageTakenCaps;
import exiledsector.skills.PhantomHullModStatus;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillDataResolver;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.logistics.LogisticsSkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.InOrder;

import java.util.LinkedHashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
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
    void appliesTheSelectedOptionsEffectForAChoiceNodeNotThePlaceholders() {
        SkillType hullOption = TestTrees.registered(TestTrees.typeWithEffect("hull", "Reinforced Hull", SkillTier.SMALL, DefenseSkillEffect.HULL_PERCENT, 10f));
        SkillNode slotNode = TestTrees.node("slot_1", TestTrees.type("slot", "Optional Skill", SkillTier.SMALL).choiceOptionIds(List.of("hull")).build());
        ShipTrees.selectOption(ShipSkillDataManager.get("ship-a"), slotNode, hullOption, 1);

        MutableShipStatsAPI stats = statsAfterBeforeShipCreation("ship-a", HullSize.FRIGATE);

        assertEquals(10f, stats.getHullBonus().getPercentBonus("exiledSector_skill_slot_1_HULL_PERCENT").getValue());
    }

    private static SkillNode registerMilitarizedNode(String... connectedTo) {
        PhantomHullModStatus.markActive("militarized_subsystems");
        return TestTrees.node("militarized_subsystems_1", TestTrees.type("militarized_subsystems", "Militarized Subsystems", SkillTier.NOTABLE)
                .phantomHullModIds(List.of("militarized_subsystems")).build(), connectedTo);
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

    /*
     * @sps skill-tree.shared-hull-mod
     * @what Verify one vanilla call per creation pass and combat tick while both nodes contribute their own hull bonuses.
     * @params none
     * @sideEffects Allocates two test nodes, stubs the vanilla hull mod and applies effects to test ship stats.
     * @throws AssertionError - A callback count, argument or per-node bonus differs from the expected value.
     */
    @Test
    void twoNodesOfTheSameVanillaHullModTypeRunTheHullModOnceButEachAddsItsOwnLines() {
        SkillType shroudedLens = TestTrees.type("shrouded_lens", SkillTier.NOTABLE).vanillaHullModId("shrouded_lens")
                .effects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 5f))).build();
        allocateOnShipA(TestTrees.node("lens_1", shroudedLens));
        allocateOnShipA(TestTrees.node("lens_2", shroudedLens));
        HullModEffect vanillaEffect = mock(HullModEffect.class);
        when(game.hullMod("shrouded_lens").getEffect()).thenReturn(vanillaEffect);
        FleetMemberAPI member = memberWithId("ship-a");
        ShipAPI ship = shipOf(member);

        MutableShipStatsAPI stats = statsAfterBeforeShipCreation("ship-a", HullSize.FRIGATE);
        SkillTreeHullMod hullMod = new SkillTreeHullMod();
        hullMod.applyEffectsAfterShipCreation(ship, SkillTreeHullMod.ID);
        hullMod.applyEffectsAfterShipCreation2ndPass(ship, SkillTreeHullMod.ID);
        hullMod.advanceInCombat(ship, 0.1f);

        verify(vanillaEffect, times(1)).applyEffectsAfterShipCreation(ship, "shrouded_lens");
        verify(vanillaEffect, times(1)).applyEffectsAfterShipCreation2ndPass(ship, "shrouded_lens");
        verify(vanillaEffect, times(1)).advanceInCombat(ship, 0.1f);
        assertEquals(5f, stats.getHullBonus().getPercentBonus("exiledSector_skill_lens_1_HULL_PERCENT").getValue());
        assertEquals(5f, stats.getHullBonus().getPercentBonus("exiledSector_skill_lens_2_HULL_PERCENT").getValue());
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
    void damageReshapersApplyFirstAndFinalDamageReadersLastWhateverTheAllocationOrder() {
        SkillEffect finalReader = mockEffect("FINAL_READER");
        when(finalReader.readsFinalDealtDamage()).thenReturn(true);
        SkillEffect plain = mockEffect("PLAIN");
        SkillEffect reshaper = mockEffect("RESHAPER");
        when(reshaper.reshapesDealtDamage()).thenReturn(true);
        allocateEffectNode("final_reader_1", finalReader, 1f);
        allocateEffectNode("plain_1", plain, 1f);
        allocateEffectNode("reshaper_1", reshaper, 1f);
        ShipAPI ship = shipOf(memberWithId("ship-a"));

        new SkillTreeHullMod().applyEffectsAfterShipCreation(ship, "exiledSector_core");

        InOrder order = inOrder(reshaper, plain, finalReader);
        order.verify(reshaper).applyAfterShipCreation(ship, "exiledSector_skill_reshaper_1_RESHAPER", 1f);
        order.verify(plain).applyAfterShipCreation(ship, "exiledSector_skill_plain_1_PLAIN", 1f);
        order.verify(finalReader).applyAfterShipCreation(ship, "exiledSector_skill_final_reader_1_FINAL_READER", 1f);
        verify(finalReader, times(1)).applyAfterShipCreation(ship, "exiledSector_skill_final_reader_1_FINAL_READER", 1f);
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

    private MutableShipStatsAPI damageTakenAfterAllocating(SkillTypeEffect... nodeEffects) {
        for (int i = 0; i < nodeEffects.length; i++) {
            allocateOnShipA(TestTrees.node("damage_taken_node_" + i, typeWithEffects("damage_taken_" + i, SkillTier.SMALL, nodeEffects[i])));
        }
        return statsAfterBeforeShipCreation("ship-a", HullSize.FRIGATE);
    }

    @Test
    void eachDamageTakenStatStopsAtEightyPercentFromEveryEffectThatLowersIt() {
        MutableShipStatsAPI stats = damageTakenAfterAllocating(new SkillTypeEffect(DefenseSkillEffect.DAMAGE_TAKEN_PERCENT, -60f),
                new SkillTypeEffect(DefenseSkillEffect.HULL_DAMAGE_TAKEN_PERCENT, -40f));

        assertEquals(1f - DamageTakenCaps.MAX_REDUCTION_PERCENT / 100f, stats.getHullDamageTakenMult().getModifiedValue(), 1e-4f);
        assertEquals(0.4f, stats.getArmorDamageTakenMult().getModifiedValue(), 1e-4f);
        assertEquals(0.4f, stats.getShieldDamageTakenMult().getModifiedValue(), 1e-4f);
    }
}
