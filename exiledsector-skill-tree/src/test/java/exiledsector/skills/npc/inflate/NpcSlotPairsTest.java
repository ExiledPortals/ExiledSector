package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.testkit.TestHullSpec;
import org.junit.jupiter.api.Test;

import java.util.List;

import static exiledsector.testkit.TestWeaponSlot.slot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcSlotPairsTest {

    private static ShipHullSpecAPI hullWith(WeaponSlotAPI... slots) {
        return TestHullSpec.hullSpec().weaponSlots(slots).build();
    }

    @Test
    void mirroredSlotsOfTheSameMountPairUpAndTheCentrelineSlotStaysAlone() {
        ShipHullSpecAPI hull = hullWith(
                slot("WS 001").at(30f, 20f).angle(15f).build(),
                slot("WS 002").at(30f, -20f).angle(-15f).build(),
                slot("WS 003").at(50f, 0f).build(),
                slot("WS 004").type(WeaponType.ENERGY).size(WeaponSize.MEDIUM).hardpoint().at(-10f, 12f).angle(5f).build(),
                slot("WS 005").type(WeaponType.ENERGY).size(WeaponSize.MEDIUM).hardpoint().at(-10f, -12f).angle(-5f).build());

        NpcSlotPairs pairs = NpcSlotPairs.of(hull);

        assertEquals(List.of(new NpcSlotPairs.Pair("WS 001", "WS 002"), new NpcSlotPairs.Pair("WS 004", "WS 005")), pairs.pairs());
        assertEquals("WS 001", pairs.partnerOf("WS 002"));
        assertNull(pairs.partnerOf("WS 003"));
    }

    @Test
    void slotsThatDifferInSizeTypeMountPositionOrAngleNeverPair() {
        ShipHullSpecAPI hull = hullWith(
                slot("size_a").at(0f, 20f).build(),
                slot("size_b").size(WeaponSize.MEDIUM).at(0f, -20f).build(),
                slot("type_a").at(10f, 20f).build(),
                slot("type_b").type(WeaponType.MISSILE).at(10f, -20f).build(),
                slot("mount_a").at(20f, 20f).build(),
                slot("mount_b").hardpoint().at(20f, -20f).build(),
                slot("place_a").at(40f, 20f).build(),
                slot("place_b").at(60f, -20f).build(),
                slot("angle_a").at(80f, 20f).angle(30f).build(),
                slot("angle_b").at(80f, -20f).angle(30f).build());

        assertEquals(List.of(), NpcSlotPairs.of(hull).pairs());
    }

    @Test
    void anglesWrapAroundTheRearOfTheShip() {
        ShipHullSpecAPI hull = hullWith(
                slot("rear_left").at(-40f, 15f).angle(180f).build(),
                slot("rear_right").at(-40f, -15f).angle(180f).build());

        assertEquals(List.of(new NpcSlotPairs.Pair("rear_left", "rear_right")), NpcSlotPairs.of(hull).pairs());
    }

    @Test
    void builtInSlotsAreNotFittedSoNeverPair() {
        ShipHullSpecAPI hull = hullWith(
                slot("built_in").builtIn().at(0f, 20f).build(),
                slot("fitted").at(0f, -20f).build());

        assertEquals(List.of(), NpcSlotPairs.of(hull).pairs());
    }

    @Test
    void eachSlotPairsWithItsClosestMirror() {
        ShipHullSpecAPI hull = hullWith(
                slot("left").at(0f, 20f).build(),
                slot("right_near").at(1.5f, -20f).build(),
                slot("right_exact").at(0f, -20f).build());

        assertEquals(List.of(new NpcSlotPairs.Pair("left", "right_exact")), NpcSlotPairs.of(hull).pairs());
    }
}
