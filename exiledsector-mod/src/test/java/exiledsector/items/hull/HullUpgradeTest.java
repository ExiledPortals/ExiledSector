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
import exiledsector.items.UnresolvedItem;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.custody.SocketCustody;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.schematic.RefitSchematic;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullUpgradeTest {

    private final Map<String, ShipSkillData> ships = new LinkedHashMap<>();
    private final Set<String> lost = new HashSet<>();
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

    private static ShipProfile automatedFit() {
        return ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).baseArmor(1000f).automated(true).build();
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
    void schematicCargoDataRoundTrips() {
        for (RefitSchematic schematic : RefitSchematic.values()) {
            assertEquals(schematic, RefitSchematic.of(schematic.toSpecialItem()));
        }
        assertEquals(RefitSchematic.DOMAIN, RefitSchematic.parse("domain"));
        assertNull(RefitSchematic.parse("FIGHTER"));
        assertNull(RefitSchematic.parse(""));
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
    void aWarrantySavedBeforeItsTargetingModifierExistedGainsItOnLoad() {
        HullItem saved = new HullItem("old_warranty", "warranty", 7L,
                List.of(RolledModifier.single(ModifierSlot.PREFIX, new RolledLine("HULL_PERCENT", 1f))));

        assertEquals(2, saved.explicits().size());
        assertTrue(saved.targetsAnotherItem());
        assertNotNull(saved.targetSection());
    }

    @Test
    void theTuningNanoswarmRerollsATargetingItemsTargetToAnotherSectionEvenWithFixedModifiers() {
        HullItem warranty = (HullItem) store.add(ItemDefinitions.get("warranty"), 7L);
        ShipSection firstTarget = warranty.targetSection();

        assertTrue(ItemCrafting.canTune(warranty, warranty.definition(), Set.of()));
        assertNotNull(ItemCrafting.tune(warranty, new java.util.Random(3L), Set.of()));

        assertNotEquals(firstTarget, warranty.targetSection());
        assertNotEquals(ShipSection.BRIDGE, warranty.targetSection());
        assertEquals(warranty.targetSection(), warranty.targetSection());
        assertTrue(warranty.implicitLines(true).size() >= 2);
        HullItem restored = new HullItem(new UnresolvedItem(warranty));
        assertEquals(warranty.targetSection(), restored.targetSection());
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
    void aSocketRefusalNamesTheFirstRuleTheItemBreaks() {
        ShipSkillData shipData = shipWithPoints("ship", 1);
        HullUpgradeRules.unlock(shipData, ShipSection.BRIDGE, fit(ShieldType.FRONT));
        Item veteran = store.add(ItemDefinitions.get("veteran"), 1L);
        Item chip = store.add(ItemDefinitions.get("chip"), 2L);

        assertEquals(HullUpgradeRules.SocketBlock.WRONG_SECTION, HullUpgradeRules.socketBlock(shipData, ShipSection.REACTOR, veteran, automatedFit()));
        assertEquals(HullUpgradeRules.SocketBlock.WRONG_SECTION, HullUpgradeRules.socketBlock(shipData, ShipSection.BRIDGE, chip, fit(ShieldType.FRONT)));
        assertEquals(HullUpgradeRules.SocketBlock.SECTION_LOCKED, HullUpgradeRules.socketBlock(new ShipSkillData(), ShipSection.BRIDGE, veteran,
                automatedFit()));
        assertEquals(HullUpgradeRules.SocketBlock.UNMET_REQUIREMENT, HullUpgradeRules.socketBlock(shipData, ShipSection.BRIDGE, veteran, automatedFit()));
        assertNull(HullUpgradeRules.socketBlock(shipData, ShipSection.BRIDGE, veteran, fit(ShieldType.FRONT)));
    }

    @Test
    void crewQuartersCanOnlyBeUnlockedOnACrewedShip() {
        ShipSkillData shipData = shipWithPoints("ship", 1);

        assertEquals(HullUpgradeRules.UnlockBlock.UNMET_REQUIREMENT, HullUpgradeRules.unlockBlock(shipData, ShipSection.CREW_QUARTERS, automatedFit()));
        assertFalse(HullUpgradeRules.unlock(shipData, ShipSection.CREW_QUARTERS, automatedFit()));
        assertTrue(HullUpgradeRules.unlock(shipData, ShipSection.CREW_QUARTERS, fit(ShieldType.FRONT)));
    }

    @Test
    void crewedItemsOnlyGoIntoCrewedShipsAndAutomatedItemsOnlyIntoAutomatedShips() {
        ShipSkillData shipData = shipWithPoints("ship", 1);
        HullUpgradeRules.unlock(shipData, ShipSection.BRIDGE, fit(ShieldType.FRONT));
        HullItem veteran = (HullItem) store.add(ItemDefinitions.get("veteran"), 1L);
        HullItem relay = (HullItem) store.add(ItemDefinitions.get("relay"), 2L);
        Item officer = store.add(ItemDefinitions.get("officer"), 3L);

        assertEquals("req_crewed", veteran.requirementTag());
        assertEquals("req_automated", relay.requirementTag());
        assertNull(((HullItem) officer).requirementTag());
        assertNotNull(veteran.limitLine());
        assertNull(officer.limitLine());
        assertFalse(HullUpgradeRules.canSocket(shipData, ShipSection.BRIDGE, veteran, automatedFit(), ships));
        assertTrue(HullUpgradeRules.canSocket(shipData, ShipSection.BRIDGE, officer, automatedFit(), ships));
        assertFalse(HullUpgradeRules.canSocket(shipData, ShipSection.BRIDGE, relay, fit(ShieldType.FRONT), ships));
        assertTrue(HullUpgradeRules.socket(shipData, ShipSection.BRIDGE, relay, automatedFit(), ships));
        assertTrue(HullUpgradeRules.socket(shipData, ShipSection.BRIDGE, veteran, fit(ShieldType.FRONT), ships));
    }

    @Test
    void anUnknownCrewValueIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> HullItem.parseDefinition(HullItemRows.row("robot", "bridge", "HULL_PERCENT:1:1").put("crew", "robots")));
    }

    @Test
    void aSoldShipReturnsItsItemsAndALostShipTakesThemWithIt() {
        ShipSkillData sold = shipWithPoints("sold", 1);
        HullUpgradeRules.unlock(sold, ShipSection.BRIDGE, fit(ShieldType.FRONT));
        Item kept = store.add(ItemDefinitions.get("officer"), 1L);
        HullUpgradeRules.socket(sold, ShipSection.BRIDGE, kept, fit(ShieldType.FRONT), ships);
        ShipSkillData destroyed = shipWithPoints("destroyed", 1);
        HullUpgradeRules.unlock(destroyed, ShipSection.BRIDGE, fit(ShieldType.FRONT));
        Item gone = store.add(ItemDefinitions.get("officer"), 2L);
        HullUpgradeRules.socket(destroyed, ShipSection.BRIDGE, gone, fit(ShieldType.FRONT), ships);
        lost.add("destroyed");

        SocketCustody.reconcile(ships, Set.of(), lost, store);

        assertEquals(Map.of(), sold.getSectionItems());
        assertEquals(List.of(kept), store.owned());
        assertEquals(1, HullUpgradePoints.of(sold));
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
    void theSchematicRevisionMovesOnlyWhenTheCountsChange() {
        int startRevision = store.shipSchematicRevision();

        store.addSchematics(RefitSchematic.SCRAPPED, 0);
        assertFalse(store.takeSchematic(RefitSchematic.SCRAPPED));
        assertEquals(startRevision, store.shipSchematicRevision());

        store.addSchematics(RefitSchematic.SCRAPPED, 2);
        int afterAdding = store.shipSchematicRevision();
        assertNotEquals(startRevision, afterAdding);

        assertTrue(store.takeSchematic(RefitSchematic.SCRAPPED));
        assertNotEquals(afterAdding, store.shipSchematicRevision());
    }

    @Test
    void craftingASchematicTradesTwentyFiveOfTheTierBelowForOne() {
        store.addSchematics(RefitSchematic.SCRAPPED, RefitSchematic.CRAFTING_COST + 1);
        store.addSchematics(RefitSchematic.STANDARD, RefitSchematic.CRAFTING_COST - 1);

        assertTrue(HullUpgradeRules.craftSchematic(RefitSchematic.STANDARD, store));
        assertTrue(HullUpgradeRules.craftSchematic(RefitSchematic.MILITARY, store));

        assertEquals(Map.of(RefitSchematic.SCRAPPED, 1, RefitSchematic.MILITARY, 1), store.schematicCounts());
    }

    @Test
    void craftingNeedsTheFullCostAndSkipsTheLowestAndHighestTiers() {
        store.addSchematics(RefitSchematic.SCRAPPED, RefitSchematic.CRAFTING_COST - 1);
        store.addSchematics(RefitSchematic.MILITARY, RefitSchematic.CRAFTING_COST * 4);

        assertFalse(HullUpgradeRules.craftSchematic(RefitSchematic.STANDARD, store));
        assertFalse(HullUpgradeRules.craftSchematic(RefitSchematic.DOMAIN, store));
        assertFalse(HullUpgradeRules.craftSchematic(RefitSchematic.SCRAPPED, store));
        assertFalse(HullUpgradeRules.canCraftSchematic(RefitSchematic.DOMAIN, RefitSchematic.CRAFTING_COST * 4));

        assertEquals(Map.of(RefitSchematic.SCRAPPED, RefitSchematic.CRAFTING_COST - 1, RefitSchematic.MILITARY, RefitSchematic.CRAFTING_COST * 4),
                store.schematicCounts());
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
