package exiledsector.items.hull;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.ItemStore;
import exiledsector.items.schematic.RefitSchematic;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.testkit.TestLuna;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullUpgradePointsTest {

    private final ItemStore store = new ItemStore();

    private static ShipProfile fit() {
        return ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).baseArmor(1000f).build();
    }

    private static ShipSkillData shipWithStoredPoints(int storedPoints) {
        ShipSkillData shipData = new ShipSkillData();
        shipData.setStoredHullUpgradePoints(storedPoints);
        return shipData;
    }

    private static void usePoints(String pointsOption) {
        try (TestLuna luna = new TestLuna()) {
            luna.set(HullUpgradesSetting.POINTS_FIELD_ID, pointsOption);
            HullUpgradesSetting.reloadSettings();
        }
    }

    @Test
    void starChartProgressIgnoresStoredPointsAndKeepsThemForSwitchingBack() {
        ShipSkillData shipData = shipWithStoredPoints(4);
        usePoints(HullUpgradesSetting.STAR_CHART_PROGRESS);

        assertFalse(HullUpgradePoints.chartsEnabled());
        assertEquals(HullUpgradePoints.STARTING_POINTS, HullUpgradePoints.of(shipData));
        assertEquals(HullUpgradePoints.STARTING_POINTS + HullUpgradePoints.CHART_TIER_STEPS.size(), HullUpgradePoints.maxPoints());

        usePoints(HullUpgradesSetting.REFIT_SCHEMATICS);
        assertEquals(4, HullUpgradePoints.of(shipData));
    }

    @Test
    void eachSchematicTakesAnyShipBelowItsTierStraightToItAndIsUsedUp() {
        for (RefitSchematic schematic : RefitSchematic.values()) {
            for (int startPoints = HullUpgradePoints.STARTING_POINTS; startPoints < schematic.points(); startPoints++) {
                String scenario = schematic.name() + " on " + startPoints;
                store.addSchematics(schematic, 1);
                ShipSkillData shipData = shipWithStoredPoints(startPoints);

                assertNull(HullUpgradeRules.upgradeBlock(shipData, schematic, store.schematicCount(schematic)), scenario);
                assertTrue(HullUpgradeRules.applySchematic(shipData, schematic, store), scenario);
                assertEquals(schematic.points(), HullUpgradePoints.of(shipData), scenario);
                assertEquals(0, store.schematicCount(schematic), scenario);
            }
        }
    }

    @Test
    void aSchematicIsRefusedOnAShipAtOrAboveItsTierAndIsKept() {
        for (RefitSchematic schematic : RefitSchematic.values()) {
            store.addSchematics(schematic, 1);
        }
        for (RefitSchematic schematic : RefitSchematic.values()) {
            for (int startPoints = schematic.points(); startPoints < HullUpgradePoints.MOST_POINTS; startPoints++) {
                String scenario = schematic.name() + " on " + startPoints;
                ShipSkillData shipData = shipWithStoredPoints(startPoints);

                assertEquals(HullUpgradeRules.UpgradeBlock.AT_OR_ABOVE_TIER, HullUpgradeRules.upgradeBlock(shipData, schematic, 1), scenario);
                assertFalse(HullUpgradeRules.applySchematic(shipData, schematic, store), scenario);
                assertEquals(startPoints, HullUpgradePoints.of(shipData), scenario);
            }
            ShipSkillData fullShip = shipWithStoredPoints(HullUpgradePoints.MOST_POINTS);
            assertEquals(HullUpgradeRules.UpgradeBlock.AT_MAX_POINTS, HullUpgradeRules.upgradeBlock(fullShip, schematic, 1), schematic.name());
            assertFalse(HullUpgradeRules.applySchematic(fullShip, schematic, store), schematic.name());
        }
        assertEquals(HullUpgradeRules.UpgradeBlock.NONE_IN_STORAGE, HullUpgradeRules.upgradeBlock(new ShipSkillData(), RefitSchematic.SCRAPPED, 0));
        for (RefitSchematic schematic : RefitSchematic.values()) {
            assertEquals(1, store.schematicCount(schematic), schematic.name());
        }
    }

    /*
     * @sps hull-upgrade-test.over-budget-switch
     * @what Verify switching to chart progression preserves three unlocks but blocks a replacement until enough points are freed.
     * @params none
     * @sideEffects Reloads the hull upgrade points setting through TestLuna and changes section locks on the test ship.
     * @throws AssertionError - Existing unlocks, remaining points or subsequent lock and unlock decisions differ from expectations.
     */
    @Test
    void switchingModesNeverLocksASectionButAnOverBudgetShipCannotUnlockMore() {
        ShipSkillData shipData = shipWithStoredPoints(3);
        assertTrue(HullUpgradeRules.unlock(shipData, ShipSection.BRIDGE, fit()));
        assertTrue(HullUpgradeRules.unlock(shipData, ShipSection.REACTOR, fit()));
        assertTrue(HullUpgradeRules.unlock(shipData, ShipSection.ENGINE_ROOM, fit()));

        usePoints(HullUpgradesSetting.STAR_CHART_PROGRESS);

        assertEquals(List.of("bridge", "reactor", "engine_room"), shipData.getUnlockedSectionIds());
        assertEquals(0, HullUpgradePoints.unspent(shipData));
        assertEquals(HullUpgradeRules.UnlockBlock.NO_POINTS, HullUpgradeRules.unlockBlock(shipData, ShipSection.ARMOR_PLATING, fit()));
        assertFalse(HullUpgradeRules.unlock(shipData, ShipSection.ARMOR_PLATING, fit()));
        assertTrue(HullUpgradeRules.lock(shipData, ShipSection.REACTOR));
        assertTrue(HullUpgradeRules.lock(shipData, ShipSection.ENGINE_ROOM));
        assertEquals(HullUpgradeRules.UnlockBlock.NO_POINTS, HullUpgradeRules.unlockBlock(shipData, ShipSection.ARMOR_PLATING, fit()));
        assertTrue(HullUpgradeRules.lock(shipData, ShipSection.BRIDGE));
        assertTrue(HullUpgradeRules.unlock(shipData, ShipSection.ARMOR_PLATING, fit()));
    }
}
