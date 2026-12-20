package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.util.ListMap;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class NpcHullFrameTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static final ShipProfile DESTROYER = ShipProfileFixture.of(HullSize.DESTROYER, ShieldType.FRONT).build();

    private static WeaponSlotAPI slot(WeaponType slotType, WeaponSize slotSize) {
        WeaponSlotAPI slot = mock(WeaponSlotAPI.class);
        when(slot.getWeaponType()).thenReturn(slotType);
        when(slot.getSlotSize()).thenReturn(slotSize);
        return slot;
    }

    private static FleetMemberAPI memberOf(ShipHullSpecAPI hullSpec) {
        ShipVariantAPI variant = TestVariant.variant().hullSpec(hullSpec).build();
        return TestMember.member().hullSpec(hullSpec).variant(variant).build();
    }

    private void stockVariants(String hullId, ShipVariantAPI... stockVariants) {
        SettingsAPI settings = game.settings();
        List<String> variantIds = new ArrayList<>();
        for (int i = 0; i < stockVariants.length; i++) {
            String variantId = hullId + "_stock" + i;
            variantIds.add(variantId);
            when(settings.doesVariantExist(variantId)).thenReturn(true);
            when(settings.getVariant(variantId)).thenReturn(stockVariants[i]);
        }
        ListMap<String> variantIdsByHull = new ListMap<>();
        variantIdsByHull.put(hullId, variantIds);
        when(settings.getHullIdToVariantListMap()).thenReturn(variantIdsByHull);
    }

    @Test
    void mountWeightsCountWeaponSlotsByTypeAndSkipDecorativeSystemAndBaySlots() {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec("gunboat").hullSize(HullSize.DESTROYER).build();
        WeaponSlotAPI systemSlot = slot(WeaponType.ENERGY, WeaponSize.SMALL);
        when(systemSlot.isSystemSlot()).thenReturn(true);
        List<WeaponSlotAPI> slots = List.of(slot(WeaponType.BALLISTIC, WeaponSize.LARGE), slot(WeaponType.BALLISTIC, WeaponSize.SMALL),
                slot(WeaponType.MISSILE, WeaponSize.MEDIUM), slot(WeaponType.DECORATIVE, WeaponSize.LARGE),
                slot(WeaponType.LAUNCH_BAY, WeaponSize.LARGE), systemSlot);
        when(hullSpec.getAllWeaponSlotsCopy()).thenReturn(slots);

        NpcHullFrame hullFrame = NpcHullFrame.of(memberOf(hullSpec), DESTROYER);

        assertEquals(5f, hullFrame.slotWeight(WeaponType.BALLISTIC), 1e-6f);
        assertEquals(2f, hullFrame.slotWeight(WeaponType.MISSILE), 1e-6f);
        assertEquals(7f, hullFrame.hullMountWeight(), 1e-6f);
    }

    @Test
    void aHullWhoseStockVariantsMostlyRunSafetyOverridesIsMarkedOnceAndRemembered() {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec("brawler").hullSize(HullSize.DESTROYER).build();
        stockVariants("brawler", TestVariant.variant().mods(HullMods.SAFETYOVERRIDES).build(),
                TestVariant.variant().mods(HullMods.SAFETYOVERRIDES).build(), TestVariant.variant().build());
        FleetMemberAPI member = memberOf(hullSpec);

        boolean first = NpcHullFrame.of(member, DESTROYER).stockSafetyOverrides();
        boolean second = NpcHullFrame.of(member, DESTROYER).stockSafetyOverrides();

        assertTrue(first);
        assertTrue(second);
        verify(game.settings(), times(1)).getHullIdToVariantListMap();
    }

    @Test
    void aHullWithOnlyAMinorityOfSafetyOverridesStockVariantsIsNotMarked() {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec("liner").hullSize(HullSize.DESTROYER).build();
        stockVariants("liner", TestVariant.variant().mods(HullMods.SAFETYOVERRIDES).build(), TestVariant.variant().build());

        assertFalse(NpcHullFrame.of(memberOf(hullSpec), DESTROYER).stockSafetyOverrides());
    }
}
