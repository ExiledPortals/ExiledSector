package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;

import static exiledsector.skills.npc.inflate.NpcTestWeapons.LONG_RANGE;
import static exiledsector.skills.npc.inflate.NpcTestWeapons.MIDDLE_RANGE;
import static exiledsector.skills.npc.inflate.NpcTestWeapons.SHORT_RANGE;
import static exiledsector.skills.npc.inflate.NpcTestWeapons.weapon;
import static exiledsector.testkit.TestWeaponSlot.slot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcSymmetryTest {

    private static final NpcSlotPairs SIDE_PAIR = new NpcSlotPairs(List.of(new NpcSlotPairs.Pair("left", "right")));
    private static final int ROLLS = 4000;

    @RegisterExtension
    final TestGame game = new TestGame();

    private final WeaponSpecAPI cheapGun = weapon("cheap_gun", SHORT_RANGE, 4);
    private final WeaponSpecAPI middleGun = weapon("middle_gun", MIDDLE_RANGE, 6);
    private final WeaponSpecAPI dearGun = weapon("dear_gun", LONG_RANGE, 9);

    private static final class FakeOrdnance implements NpcOrdnance {

        private final float spareOrdnance;
        private int fluxRefits;

        private FakeOrdnance(float spareOrdnance) {
            this.spareOrdnance = spareOrdnance;
        }

        @Override
        public float weaponCost(WeaponSpecAPI weapon, ShipVariantAPI variant) {
            return weapon.getOrdnancePointCost(null, null);
        }

        @Override
        public float spareOrdnance(ShipVariantAPI variant) {
            return spareOrdnance;
        }

        @Override
        public void spendSpareOnFlux(ShipVariantAPI variant) {
            fluxRefits++;
        }
    }

    private static FakeOrdnance mirror(ShipVariantAPI fitted, ShipVariantAPI template, float spareOrdnance) {
        FakeOrdnance ordnance = new FakeOrdnance(spareOrdnance);
        NpcSymmetry.mirrorFittedPairs(fitted, template, SIDE_PAIR, ordnance);
        return ordnance;
    }

    private ShipVariantAPI mirroredTemplate(WeaponSpecAPI weapon) {
        return TestVariant.variant().weapon("left", weapon).weapon("right", weapon).build();
    }

    private ShipVariantAPI fit(WeaponSpecAPI left, WeaponSpecAPI right) {
        return TestVariant.variant().weapon("left", left).weapon("right", right).build();
    }

    @Test
    void theTemplatesOwnWeaponGoesOnBothSidesWhenOneSideHasIt() {
        ShipVariantAPI fitted = fit(cheapGun, dearGun);

        mirror(fitted, mirroredTemplate(dearGun), 10f);

        assertEquals("dear_gun", fitted.getWeaponId("left"));
        assertEquals("dear_gun", fitted.getWeaponId("right"));
    }

    @Test
    void theTemplatesWeaponIsKeptEvenWhenTheOtherSideIsDearer() {
        ShipVariantAPI fitted = fit(dearGun, cheapGun);

        FakeOrdnance ordnance = mirror(fitted, mirroredTemplate(cheapGun), 0f);

        assertEquals("cheap_gun", fitted.getWeaponId("left"));
        assertEquals("cheap_gun", fitted.getWeaponId("right"));
        assertEquals(1, ordnance.fluxRefits);
    }

    @Test
    void withoutTheTemplatesWeaponTheDearerOfTheTwoIsMirrored() {
        ShipVariantAPI fitted = fit(middleGun, dearGun);

        mirror(fitted, mirroredTemplate(cheapGun), 3f);

        assertEquals("dear_gun", fitted.getWeaponId("left"));
        assertEquals("dear_gun", fitted.getWeaponId("right"));
    }

    @Test
    void theCheaperWeaponIsMirroredWhenTheOrdnanceRunsShort() {
        ShipVariantAPI fitted = fit(cheapGun, dearGun);

        FakeOrdnance ordnance = mirror(fitted, mirroredTemplate(dearGun), 4f);

        assertEquals("cheap_gun", fitted.getWeaponId("left"));
        assertEquals("cheap_gun", fitted.getWeaponId("right"));
        assertEquals(1, ordnance.fluxRefits);
    }

    @Test
    void aPairTheTemplateFittedDifferentlyKeepsWhatAutofitChose() {
        ShipVariantAPI template = fit(cheapGun, dearGun);
        ShipVariantAPI fitted = fit(dearGun, cheapGun);

        FakeOrdnance ordnance = mirror(fitted, template, 10f);

        assertEquals("dear_gun", fitted.getWeaponId("left"));
        assertEquals("cheap_gun", fitted.getWeaponId("right"));
        assertEquals(0, ordnance.fluxRefits);
    }

    @Test
    void anEmptySideIsLeftEmpty() {
        ShipVariantAPI fitted = TestVariant.variant().weapon("left", dearGun).build();

        mirror(fitted, mirroredTemplate(cheapGun), 10f);

        assertEquals("dear_gun", fitted.getWeaponId("left"));
        assertNull(fitted.getWeaponId("right"));
    }

    @Test
    void moduleWeaponsAreMirroredToo() {
        ShipHullSpecAPI moduleHull = TestHullSpec.hullSpec().weaponSlots(slot("left").at(0f, 20f).build(), slot("right").at(0f, -20f).build()).build();
        ShipVariantAPI template = TestVariant.variant()
                .module("MODULE_1", TestVariant.variant().hullSpec(moduleHull).weapon("left", cheapGun).weapon("right", cheapGun).build()).build();
        ShipVariantAPI fitted = TestVariant.variant()
                .module("MODULE_1", TestVariant.variant().hullSpec(moduleHull).weapon("left", dearGun).weapon("right", cheapGun).build()).build();

        NpcSymmetry.mirrorShip(fitted, template, false, new FakeOrdnance(0f));

        assertEquals("cheap_gun", fitted.getModuleVariant("MODULE_1").getWeaponId("left"));
        assertEquals("cheap_gun", fitted.getModuleVariant("MODULE_1").getWeaponId("right"));
    }

    @Test
    void anAsymmetricShipKeepsItsUnevenFit() {
        ShipHullSpecAPI hull = TestHullSpec.hullSpec().weaponSlots(slot("left").at(0f, 20f).build(), slot("right").at(0f, -20f).build()).build();
        ShipVariantAPI template = TestVariant.variant().hullSpec(hull).weapon("left", cheapGun).weapon("right", cheapGun).build();
        ShipVariantAPI fitted = TestVariant.variant().hullSpec(hull).weapon("left", dearGun).weapon("right", cheapGun).build();

        NpcSymmetry.mirrorShip(fitted, template, true, new FakeOrdnance(0f));

        assertEquals("dear_gun", fitted.getWeaponId("left"));
    }

    @Test
    void piratesScavengersAndTheLuddicPathFitAsTheyPlease() {
        assertTrue(NpcSymmetry.fleetAllowsAsymmetry(Factions.PIRATES, null));
        assertTrue(NpcSymmetry.fleetAllowsAsymmetry(Factions.LUDDIC_PATH, null));
        assertTrue(NpcSymmetry.fleetAllowsAsymmetry(Factions.INDEPENDENT, FleetTypes.SCAVENGER_MEDIUM));
        assertFalse(NpcSymmetry.fleetAllowsAsymmetry(Factions.HEGEMONY, FleetTypes.PATROL_MEDIUM));
        assertTrue(NpcSymmetry.shipIsAsymmetric(true, new Random(1L)));
    }

    @Test
    void aboutOneInTwentyOtherShipsIsAsymmetric() {
        Random random = new Random(3L);
        int asymmetric = 0;
        for (int roll = 0; roll < ROLLS; roll++) {
            if (NpcSymmetry.shipIsAsymmetric(false, random)) {
                asymmetric++;
            }
        }

        assertEquals(NpcSymmetry.ASYMMETRIC_SHIP_CHANCE, asymmetric / (float) ROLLS, 0.015f);
    }
}
