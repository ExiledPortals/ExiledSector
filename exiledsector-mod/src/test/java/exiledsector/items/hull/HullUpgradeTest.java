package exiledsector.items.hull;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.TestSaves;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.TestItems;
import exiledsector.items.custody.SocketCustody;
import exiledsector.items.schematic.RefitSchematic;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullUpgradeTest {

    private final Map<String, ShipSkillData> ships = new LinkedHashMap<>();
    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private ItemStore store;

    @BeforeEach
    void setUp() throws Exception {
        store = ItemStore.get();
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.row("officer", "bridge", "HULL_PERCENT:10:10"))
                .put(HullItemRows.uniqueRow("warranty", "bridge", "HULL_PERCENT:1:1; TARGETED_HULL_ITEM_EFFECT_PERCENT:100:100"))
                .put(HullItemRows.row("veteran", "bridge", "HULL_PERCENT:10:10").put("crew", "crewed"))
                .put(HullItemRows.row("relay", "bridge", "HULL_PERCENT:10:10").put("crew", "automated"))
                .put(ItemFixtures.subroutineRow("chip")));
    }

    private static ShipProfile fit(ShieldType shieldType) {
        return ShipProfileFixture.of(HullSize.CRUISER, shieldType).baseArmor(1000f).phaseHull(shieldType == ShieldType.PHASE).build();
    }

    private ShipSkillData shipWithPoints(String shipId, int points) {
        ShipSkillData shipData = new ShipSkillData();
        for (RefitSchematic schematic : RefitSchematic.values()) {
            if (schematic.points() == points) {
                store.addSchematics(schematic, 1);
                assertTrue(HullUpgradeRules.applySchematic(shipData, schematic, store));
            }
        }
        assertEquals(points, HullUpgradePoints.of(shipData));
        ships.put(shipId, shipData);
        return shipData;
    }

    @Test
    void pointsUnlockSectionsWithinTheShipsRestrictionsAndLockingRefundsThem() {
        ShipSkillData shipData = shipWithPoints("ship", 2);

        assertEquals(HullUpgradeRules.UnlockBlock.UNMET_REQUIREMENT, HullUpgradeRules.unlockBlock(shipData, ShipSection.SHIELD_GENERATOR, fit(ShieldType.NONE)));
        assertTrue(HullUpgradeRules.unlock(shipData, ShipSection.BRIDGE, fit(ShieldType.NONE)));
        assertEquals(HullUpgradeRules.UnlockBlock.ALREADY_UNLOCKED, HullUpgradeRules.unlockBlock(shipData, ShipSection.BRIDGE, fit(ShieldType.NONE)));
        assertTrue(HullUpgradeRules.unlock(shipData, ShipSection.SHIELD_GENERATOR, fit(ShieldType.FRONT)));
        assertEquals(HullUpgradeRules.UnlockBlock.NO_POINTS, HullUpgradeRules.unlockBlock(shipData, ShipSection.REACTOR, fit(ShieldType.FRONT)));
        assertFalse(HullUpgradeRules.unlock(shipData, ShipSection.REACTOR, fit(ShieldType.FRONT)));

        Item officer = store.add(ItemDefinitions.get("officer"), 1L);
        assertTrue(HullUpgradeRules.socket(shipData, ShipSection.BRIDGE, officer, fit(ShieldType.FRONT), ships));
        assertTrue(HullUpgradeRules.lock(shipData, ShipSection.BRIDGE));

        assertEquals(1, HullUpgradePoints.unspent(shipData));
        assertEquals(List.of("shield_generator"), shipData.getUnlockedSectionIds());
        assertFalse(SocketCustody.isInstalled(ships, officer));
        assertEquals(List.of(officer), store.owned());
    }

    @Test
    void itemsOnlyGoIntoUnlockedSocketsOfTheirOwnTypeAndOnlyOnce() {
        ShipSkillData shipData = shipWithPoints("ship", 2);
        HullUpgradeRules.unlock(shipData, ShipSection.BRIDGE, fit(ShieldType.FRONT));
        Item officer = store.add(ItemDefinitions.get("officer"), 1L);
        Item chip = store.add(ItemDefinitions.get("chip"), 2L);

        assertFalse(HullUpgradeRules.socket(shipData, ShipSection.REACTOR, officer, fit(ShieldType.FRONT), ships));
        assertFalse(HullUpgradeRules.socket(shipData, ShipSection.BRIDGE, chip, fit(ShieldType.FRONT), ships));
        assertTrue(HullUpgradeRules.socket(shipData, ShipSection.BRIDGE, officer, fit(ShieldType.FRONT), ships));
        ShipSkillData otherShip = shipWithPoints("other", 1);
        HullUpgradeRules.unlock(otherShip, ShipSection.BRIDGE, fit(ShieldType.FRONT));
        assertFalse(HullUpgradeRules.socket(otherShip, ShipSection.BRIDGE, officer, fit(ShieldType.FRONT), ships));
        assertEquals(SocketCustody.Installation.inSection("ship", "bridge"), SocketCustody.installations(ships).get(officer.id()));
    }

    @Test
    void aRespecKeepsTheSectionAndAMetamorphosedMisfitLeavesItsSocket() {
        ShipSkillData shipData = shipWithPoints("ship", 1);
        HullUpgradeRules.unlock(shipData, ShipSection.BRIDGE, fit(ShieldType.FRONT));
        Item officer = store.add(ItemDefinitions.get("officer"), 1L);
        HullUpgradeRules.socket(shipData, ShipSection.BRIDGE, officer, fit(ShieldType.FRONT), ships);

        ShipTrees.resetAllocations(shipData);
        assertEquals(List.of("bridge"), shipData.getUnlockedSectionIds());
        Item metamorphosed = TestItems.withLines(officer.id(), "chip", 3L, List.of());
        store.replace(officer, metamorphosed);

        assertTrue(SocketCustody.unsocketIfMisfit(ships, metamorphosed));
        assertNull(shipData.getSectionItem("bridge"));
        assertNotNull(store.find(officer.id()));
    }

    @Test
    void schematicCountsAndAppliedPointsSurviveASave() {
        store.addSchematics(RefitSchematic.MILITARY, 3);
        ShipSkillData shipData = shipWithPoints("ship", 4);

        ItemStore loaded = TestSaves.roundTrip(TestSaves.withItemAliases(), store);
        ShipSkillData loadedShip = TestSaves.roundTrip(TestSaves.withItemAliases(), shipData);

        assertEquals(3, loaded.schematicCount(RefitSchematic.MILITARY));
        assertTrue(loaded.takeSchematic(RefitSchematic.MILITARY));
        assertEquals(Map.of(RefitSchematic.MILITARY, 2), loaded.schematicCounts());
        assertEquals(4, HullUpgradePoints.of(loadedShip));
    }
}
