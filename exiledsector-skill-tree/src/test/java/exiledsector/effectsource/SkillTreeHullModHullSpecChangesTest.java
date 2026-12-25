package exiledsector.effectsource;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipSystemSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.compat.EmergentThreatsSubsystems;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.CloneableTestHullSpec;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSkillEffect;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSwap;
import exiledsector.skills.skilleffect.weapon.RetypableTestSlot;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SkillTreeHullModHullSpecChangesTest {

    private static final String SHIP_ID = "ship-a";
    private static final String SLOT_ID = "WS0001";
    private static final String BURN_DRIVE = "burndrive";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static CloneableTestHullSpec hullSpec(Set<String> tags, RetypableTestSlot slot) {
        CloneableTestHullSpec spec = mock(CloneableTestHullSpec.class);
        when(spec.getHullSize()).thenReturn(HullSize.CRUISER);
        when(spec.getAllWeaponSlotsCopy()).thenAnswer(call -> new ArrayList<>(List.of(slot)));
        when(spec.getWeaponSlotAPI(slot.getId())).thenReturn(slot);
        String[] currentSystem = {BURN_DRIVE};
        when(spec.getTags()).thenReturn(tags);
        when(spec.hasTag(anyString())).thenAnswer(call -> tags.contains(call.<String>getArgument(0)));
        doAnswer(call -> tags.add(call.getArgument(0))).when(spec).addTag(anyString());
        when(spec.getShipSystemId()).thenAnswer(call -> currentSystem[0]);
        doAnswer(call -> currentSystem[0] = call.getArgument(0)).when(spec).setShipSystemId(any());
        when(spec.clone()).thenAnswer(call -> {
            CloneableTestHullSpec copy = hullSpec(new LinkedHashSet<>(tags), slot.copy());
            copy.setShipSystemId(currentSystem[0]);
            return copy;
        });
        return spec;
    }

    private static ShipVariantAPI refitVariant(ShipHullSpecAPI stockHull) {
        return TestVariant.of(stockHull);
    }

    private static FleetMemberAPI member() {
        return TestMember.member(SHIP_ID).build();
    }

    private static SkillNode fafnirNode() {
        return TestTrees.node("fafnir_1", TestTrees.typeWithEffect("fafnir", "Dual-Feed Mounts", SkillTier.NOTABLE,
                WeaponSkillEffect.BALLISTIC_SLOTS_HYBRID, 0f));
    }

    private static WeaponType slotType(ShipVariantAPI variant) {
        return variant.getHullSpec().getWeaponSlotAPI(SLOT_ID).getWeaponType();
    }

    @Test
    void allocatingTheNodeMakesTheEditedVariantsBallisticSlotsHybridRightAway() {
        ShipHullSpecAPI stockHull = hullSpec(new LinkedHashSet<>(), new RetypableTestSlot(SLOT_ID, WeaponType.BALLISTIC, false));
        ShipVariantAPI variant = refitVariant(stockHull);
        ShipTrees.allocate(ShipSkillDataManager.get(SHIP_ID), fafnirNode(), 1);

        SkillTreeHullMod.syncHullSpecChanges(member(), variant);

        assertNotSame(stockHull, variant.getHullSpec());
        assertEquals(WeaponType.HYBRID, slotType(variant));
    }

    @Test
    void unallocatingTheNodeTurnsTheEditedVariantsSlotsBackToBallisticRightAway() {
        ShipHullSpecAPI stockHull = hullSpec(new LinkedHashSet<>(), new RetypableTestSlot(SLOT_ID, WeaponType.BALLISTIC, false));
        ShipVariantAPI variant = refitVariant(stockHull);
        FleetMemberAPI member = member();
        SkillNode fafnir = fafnirNode();
        ShipTrees.allocate(ShipSkillDataManager.get(SHIP_ID), fafnir, 1);
        SkillTreeHullMod.syncHullSpecChanges(member, variant);
        ShipHullSpecAPI hybridHull = variant.getHullSpec();

        ShipTrees.deallocate(ShipSkillDataManager.get(SHIP_ID), fafnir);
        SkillTreeHullMod.syncHullSpecChanges(member, variant);

        assertNotSame(hybridHull, variant.getHullSpec());
        assertEquals(WeaponType.BALLISTIC, slotType(variant));
    }

    @Test
    void twoNodesChangingTheSameMountsGiveThemTheMorePermissiveTypeWithNoConflict() {
        ShipHullSpecAPI stockHull = hullSpec(new LinkedHashSet<>(), new RetypableTestSlot(SLOT_ID, WeaponType.BALLISTIC, false));
        ShipVariantAPI variant = refitVariant(stockHull);
        ShipTrees.allocate(ShipSkillDataManager.get(SHIP_ID), fafnirNode(), 1);
        SkillNode retrofitNode = TestTrees.node("retrofit_1", TestTrees.typeWithEffect("retrofit", "Retrofit", SkillTier.NOTABLE,
                WeaponSkillEffect.BALLISTIC_SLOTS_ENERGY, 0f));
        ShipTrees.allocate(ShipSkillDataManager.get(SHIP_ID), retrofitNode, 1);

        SkillTreeHullMod.syncHullSpecChanges(member(), variant);

        assertEquals(WeaponType.HYBRID, slotType(variant));
        assertEquals(Set.of(), SkillTreeHullMod.slotConversionConflicts(ShipSkillDataManager.get(SHIP_ID), variant));
        assertEquals(Set.of(), SkillTreeHullMod.slotConversionConflicts(ShipSkillDataManager.get("no-tree"), variant));
    }

    @Test
    void allocatingAConcordShiftNodeSwapsTheSystemAndUnallocatingItPutsTheOriginalBack() {
        when(game.settings().getShipSystemSpec(SecretsOfTheFrontierCompat.CONCORD_SHIFT_SYSTEM_ID)).thenReturn(mock(ShipSystemSpecAPI.class));
        ShipVariantAPI variant = refitVariant(hullSpec(new LinkedHashSet<>(), new RetypableTestSlot(SLOT_ID, WeaponType.BALLISTIC, false)));
        FleetMemberAPI member = member();
        SkillNode concordNode = TestTrees.node("concord_1", TestTrees.typeWithEffect("concord", "Concord", SkillTier.NOTABLE,
                ShipSystemSkillEffect.REPLACE_SYSTEM_WITH_CONCORD_SHIFT, 1f));
        ShipTrees.allocate(ShipSkillDataManager.get(SHIP_ID), concordNode, 1);

        SkillTreeHullMod.syncHullSpecChanges(member, variant);
        assertEquals(SecretsOfTheFrontierCompat.CONCORD_SHIFT_SYSTEM_ID, variant.getHullSpec().getShipSystemId());

        ShipTrees.deallocate(ShipSkillDataManager.get(SHIP_ID), concordNode);
        SkillTreeHullMod.syncHullSpecChanges(member, variant);
        assertEquals(BURN_DRIVE, variant.getHullSpec().getShipSystemId());
        assertFalse(ShipSystemSwap.swapped(variant.getHullSpec()));
    }

    @Test
    void twoSystemSwapsThatStillMeetOnOneShipLeaveItsOwnSystemAndShowAConflict() {
        when(game.settings().getShipSystemSpec(SecretsOfTheFrontierCompat.CONCORD_SHIFT_SYSTEM_ID)).thenReturn(mock(ShipSystemSpecAPI.class));
        when(game.settings().getShipSystemSpec(EmergentThreatsSubsystems.FLEET_JUMP_SYSTEM_ID)).thenReturn(mock(ShipSystemSpecAPI.class));
        ShipVariantAPI variant = refitVariant(hullSpec(new LinkedHashSet<>(), new RetypableTestSlot(SLOT_ID, WeaponType.BALLISTIC, false)));
        ShipTrees.allocate(ShipSkillDataManager.get(SHIP_ID), TestTrees.node("concord_1", TestTrees.typeWithEffect("concord", "Concord",
                SkillTier.NOTABLE, ShipSystemSkillEffect.REPLACE_SYSTEM_WITH_CONCORD_SHIFT, 1f)), 1);
        ShipTrees.allocate(ShipSkillDataManager.get(SHIP_ID), TestTrees.node("jump_1", TestTrees.typeWithEffect("jump", "Jump",
                SkillTier.NOTABLE, ShipSystemSkillEffect.REPLACE_SYSTEM_WITH_FLEET_JUMP, 1f)), 1);

        SkillTreeHullMod.syncHullSpecChanges(member(), variant);

        assertEquals(BURN_DRIVE, variant.getHullSpec().getShipSystemId());
        assertTrue(SkillTreeHullMod.systemSwapConflict(ShipSkillDataManager.get(SHIP_ID), variant));
        assertFalse(SkillTreeHullMod.systemSwapConflict(ShipSkillDataManager.get("no-tree"), variant));
    }

    @Test
    void aShipWithoutTheNodeKeepsItsHullSpec() {
        ShipHullSpecAPI stockHull = hullSpec(new LinkedHashSet<>(), new RetypableTestSlot(SLOT_ID, WeaponType.BALLISTIC, false));
        ShipVariantAPI variant = refitVariant(stockHull);

        SkillTreeHullMod.syncHullSpecChanges(member(), variant);
        SkillTreeHullMod.syncHullSpecChanges(member(), null);

        assertSame(stockHull, variant.getHullSpec());
    }
}
