package exiledsector.effectsource;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.items.ItemStore;
import exiledsector.items.lpc.FakeWingSpec;
import exiledsector.items.lpc.UnlockedLpc;
import exiledsector.items.lpc.UnlockedLpcFixtures;
import exiledsector.items.weapon.UnlockedWeapon;
import exiledsector.items.weapon.UnlockedWeaponFixtures;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSlot;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@RecordedKitMocks
class UnlockedGearReturnTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void anUnfitDrmWeaponGoesBackToStorageWithoutATokenReachingCargo() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(ItemStore.get(), "lightmortar", "aaa");
        weapon.mountOn("ship");
        ShipVariantAPI variant = TestVariant.variant()
                .hullSpec(TestHullSpec.hullSpec().weaponSlots(TestWeaponSlot.slot("WS0").type(WeaponType.ENERGY).build(),
                        TestWeaponSlot.slot("WS1").type(WeaponType.ENERGY).build()).build())
                .weapon("WS0", TestWeaponSpec.weapon(weapon.specId()).build())
                .weapon("WS1", TestWeaponSpec.weapon("lightmortar").build())
                .build();

        List<String> returnedWeaponIds = UnfitWeapons.returnUnfitWeapons(variant, game.cargo());

        assertEquals(List.of("lightmortar"), returnedWeaponIds);
        assertNull(variant.getWeaponId("WS0"));
        assertNull(weapon.mountedOnShipId());
        verify(game.cargo(), never()).addWeapons(weapon.specId(), 1);
        verify(game.cargo()).addWeapons("lightmortar", 1);
    }

    @Test
    void anUnhousedDrmWingGoesBackToStorageWithoutATokenReachingCargo() throws Exception {
        UnlockedLpcFixtures.install(FakeWingSpec.wing("talon_wing", WingRole.INTERCEPTOR));
        UnlockedLpc lpc = UnlockedLpcFixtures.lpc(ItemStore.get(), "talon_wing", "bbb");
        lpc.mountOn("carrier");
        ShipVariantAPI variant = TestVariant.variant().wings("talon_wing", lpc.specId(), "talon_wing").build();
        FleetMemberAPI carrier = TestMember.member("carrier").variant(variant).build();
        carrier.getStats().getNumFighterBays().setBaseValue(1);

        List<String> returnedWingIds = FighterBayOverflow.returnUnhousedWings(carrier, variant, game.cargo());

        assertEquals(List.of("talon_wing"), returnedWingIds);
        assertEquals(Arrays.asList("talon_wing", "", ""), variant.getWings());
        assertNull(lpc.mountedOnShipId());
        verify(game.cargo(), never()).addFighters(lpc.specId(), 1);
        verify(game.cargo()).addFighters("talon_wing", 1);
    }
}
