package exiledsector.effects;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipSystemSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.MockShips;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.CloneableTestHullSpec;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSkillEffect;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSwap;
import exiledsector.skills.skilleffect.weapon.WeaponSlotConversion;
import exiledsector.skills.skilleffect.weapon.RetypableTestSlot;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillDataResolver;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import lunalib.lunaSettings.LunaSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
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

    private MockedStatic<Global> globalMock;
    private MockedStatic<LunaSettings> lunaSettingsMock;

    @BeforeEach
    void setUp() {
        SkillDataResolver.clearCache();
        SectorAPI sector = mock(SectorAPI.class);
        when(sector.getPersistentData()).thenReturn(new HashMap<>());
        lunaSettingsMock = Mockito.mockStatic(LunaSettings.class, invocation -> null);
        globalMock = Mockito.mockStatic(Global.class);
        globalMock.when(Global::getSector).thenReturn(sector);
        SkillTree.clearNodes();
        SkillTree.clearTypes();
    }

    @AfterEach
    void tearDown() {
        globalMock.close();
        lunaSettingsMock.close();
        SkillTree.clearNodes();
        SkillTree.clearTypes();
    }

    private static CloneableTestHullSpec hullSpec(Set<String> tags, RetypableTestSlot slot) {
        CloneableTestHullSpec spec = mock(CloneableTestHullSpec.class);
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
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        ShipHullSpecAPI[] currentHull = {stockHull};
        when(variant.getHullSpec()).thenAnswer(call -> currentHull[0]);
        doAnswer(call -> currentHull[0] = call.getArgument(0)).when(variant).setHullSpecAPI(any());
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        when(variant.getHullSize()).thenReturn(HullSize.CRUISER);
        return variant;
    }

    private static FleetMemberAPI member() {
        return MockShips.member(SHIP_ID).build();
    }

    private static SkillNode fafnirNode() {
        SkillType type = new SkillType.Builder("fafnir", "Dual-Feed Mounts", "a.png", SkillTier.NOTABLE)
                .effects(List.of(new SkillTypeEffect(WeaponSkillEffect.BALLISTIC_SLOTS_HYBRID, 0f))).build();
        SkillNode node = new SkillNode("fafnir_1", type, List.of(), 0f, 0f);
        SkillTree.register(node);
        return node;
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
        assertTrue(WeaponSlotConversion.converted(variant.getHullSpec()));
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
        assertFalse(WeaponSlotConversion.converted(variant.getHullSpec()));
        assertEquals(WeaponType.BALLISTIC, slotType(variant));
    }

    @Test
    void twoNodesChangingTheSameMountsGiveThemTheMorePermissiveTypeWithNoConflict() {
        ShipHullSpecAPI stockHull = hullSpec(new LinkedHashSet<>(), new RetypableTestSlot(SLOT_ID, WeaponType.BALLISTIC, false));
        ShipVariantAPI variant = refitVariant(stockHull);
        ShipTrees.allocate(ShipSkillDataManager.get(SHIP_ID), fafnirNode(), 1);
        SkillType retrofit = new SkillType.Builder("retrofit", "Retrofit", "b.png", SkillTier.NOTABLE)
                .effects(List.of(new SkillTypeEffect(WeaponSkillEffect.BALLISTIC_SLOTS_ENERGY, 0f))).build();
        SkillNode retrofitNode = new SkillNode("retrofit_1", retrofit, List.of(), 0f, 0f);
        SkillTree.register(retrofitNode);
        ShipTrees.allocate(ShipSkillDataManager.get(SHIP_ID), retrofitNode, 1);

        SkillTreeHullMod.syncHullSpecChanges(member(), variant);

        assertEquals(WeaponType.HYBRID, slotType(variant));
        assertEquals(Set.of(), SkillTreeHullMod.slotConversionConflicts(ShipSkillDataManager.get(SHIP_ID), variant));
        assertEquals(Set.of(), SkillTreeHullMod.slotConversionConflicts(ShipSkillDataManager.get("no-tree"), variant));
    }

    @Test
    void allocatingAConcordShiftNodeSwapsTheSystemAndUnallocatingItPutsTheOriginalBack() {
        SettingsAPI settings = mock(SettingsAPI.class);
        when(settings.getShipSystemSpec(SecretsOfTheFrontierCompat.CONCORD_SHIFT_SYSTEM_ID)).thenReturn(mock(ShipSystemSpecAPI.class));
        globalMock.when(Global::getSettings).thenReturn(settings);
        ShipVariantAPI variant = refitVariant(hullSpec(new LinkedHashSet<>(), new RetypableTestSlot(SLOT_ID, WeaponType.BALLISTIC, false)));
        FleetMemberAPI member = member();
        SkillType concordType = new SkillType.Builder("concord", "Concord", "c.png", SkillTier.NOTABLE)
                .effects(List.of(new SkillTypeEffect(ShipSystemSkillEffect.REPLACE_SYSTEM_WITH_CONCORD_SHIFT, 1f))).build();
        SkillNode concordNode = new SkillNode("concord_1", concordType, List.of(), 0f, 0f);
        SkillTree.register(concordNode);
        ShipTrees.allocate(ShipSkillDataManager.get(SHIP_ID), concordNode, 1);

        SkillTreeHullMod.syncHullSpecChanges(member, variant);
        assertEquals(SecretsOfTheFrontierCompat.CONCORD_SHIFT_SYSTEM_ID, variant.getHullSpec().getShipSystemId());

        ShipTrees.deallocate(ShipSkillDataManager.get(SHIP_ID), concordNode);
        SkillTreeHullMod.syncHullSpecChanges(member, variant);
        assertEquals(BURN_DRIVE, variant.getHullSpec().getShipSystemId());
        assertFalse(ShipSystemSwap.swapped(variant.getHullSpec()));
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
