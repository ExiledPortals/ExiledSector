package exiledsector.items.hull;

import exiledsector.items.HullItemSocketLimits;
import exiledsector.items.HullItemType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.TestItemRows;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.custody.SocketCustody;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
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
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullItemSocketingTest {

    private final Map<String, ShipSkillData> ships = new LinkedHashMap<>();
    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private ItemStore store;

    @BeforeEach
    void setUp() throws Exception {
        store = ItemStore.get();
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.row("officer", "bridge", "HULL_PERCENT:10:10"))
                .put(HullItemRows.row("captain", "bridge", "HULL_PERCENT:10:10"))
                .put(HullItemRows.row("plating", "armor_plating", "HULL_PERCENT:10:10"))
                .put(HullItemRows.row("emitter", "shield_generator", "HULL_PERCENT:10:10"))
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

    private ShipSkillData shipWithSockets(String shipId) {
        ShipSkillData shipData = new ShipSkillData();
        SkillType socketKind = new SkillType.Builder("socket_type", "Socket", "", SkillTier.SOCKET).build();
        for (String socketId : List.of("socket_1", "socket_2", "socket_3")) {
            ShipTrees.allocate(shipData, TestTrees.node(socketId, socketKind), 1);
        }
        ships.put(shipId, shipData);
        return shipData;
    }

    private Item owned(String definitionId, long seed) {
        return store.add(ItemDefinitions.get(definitionId), seed);
    }

    @Test
    void aWarrantySavedBeforeItsTargetingModifierExistedGainsItOnLoad() {
        SectionItem saved = new SectionItem("old_warranty", "warranty", 7L,
                List.of(RolledModifier.single(ModifierSlot.PREFIX, new RolledLine("HULL_PERCENT", 1f))));

        assertEquals(2, saved.explicits().size());
        assertTrue(saved.targetsAnotherItem());
        assertNotNull(saved.targetSection());
    }

    @Test
    void theTuningNanoswarmRerollsATargetingItemsTargetToAnotherSectionEvenWithFixedModifiers() {
        SectionItem warranty = (SectionItem) owned("warranty", 7L);
        HullItemType firstTarget = warranty.targetSection();

        assertTrue(ItemCrafting.canTune(warranty, warranty.definition(), Set.of()));
        assertNotNull(ItemCrafting.tune(warranty, new Random(3L), Set.of()));

        assertNotEquals(firstTarget, warranty.targetSection());
        assertNotEquals(HullItemType.BRIDGE, warranty.targetSection());
        assertTrue(warranty.implicitLines(true).size() >= 2);
        SectionItem restored = new SectionItem(new UnresolvedItem(warranty));
        assertEquals(warranty.targetSection(), restored.targetSection());
    }

    @Test
    void aTargetingItemNeverTargetsItsOwnSectionAndAPlainItemTargetsNothing() {
        for (long seed = 1L; seed < 200L; seed++) {
            SectionItem warranty = (SectionItem) owned("warranty", seed);
            assertTrue(warranty.targetsAnotherItem());
            assertNotEquals(HullItemType.BRIDGE, warranty.targetSection());
        }
        SectionItem plain = (SectionItem) owned("officer", 1L);
        assertFalse(plain.targetsAnotherItem());
        assertNull(plain.targetSection());
    }

    @Test
    void aShipHoldsOneHullItemPerSection() {
        ShipSkillData shipData = shipWithSockets("ship");
        Item officer = owned("officer", 1L);
        Item captain = owned("captain", 2L);
        Item plating = owned("plating", 3L);
        shipData.socketItem("socket_1", officer.id());

        assertEquals(captain.name() + " can't be installed: this ship already has a Bridge hull item.",
                HullItemSocketLimits.refusal(captain, "socket_2", shipData.getSocketedItems()).text(captain.name()));
        assertTrue(HullItemSocketLimits.refusal(captain, "socket_1", shipData.getSocketedItems()).allowed(), "replacing the one already socketed is fine");
        assertTrue(HullItemSocketLimits.refusal(officer, "socket_2", shipData.getSocketedItems()).allowed(), "moving the same item is fine");
        assertTrue(HullItemSocketLimits.refusal(plating, "socket_2", shipData.getSocketedItems()).allowed(), "another section is fine");
        assertFalse(HullItemSocketLimits.limitReached(owned("chip", 4L), "socket_2", shipData.getSocketedItems()));
    }

    @Test
    void theLoadSweepKeepsTheFirstItemOfASectionBySocketIdAndReturnsTheRest() {
        ShipSkillData shipData = shipWithSockets("ship");
        Item officer = owned("officer", 1L);
        Item captain = owned("captain", 2L);
        Item plating = owned("plating", 3L);
        shipData.socketItem("socket_2", captain.id());
        shipData.socketItem("socket_1", officer.id());
        shipData.socketItem("socket_3", plating.id());

        assertEquals(List.of(captain), HullItemSocketLimits.unsocketExtras(ships, store));
        assertEquals(Map.of("socket_1", officer.id(), "socket_3", plating.id()), shipData.getSocketedItems());
        assertEquals(List.of(), HullItemSocketLimits.unsocketExtras(ships, store));
    }

    @Test
    void sectionAndCrewRequirementsAreCheckedAgainstTheFit() {
        SectionItem veteran = (SectionItem) owned("veteran", 1L);
        SectionItem relay = (SectionItem) owned("relay", 2L);
        SectionItem officer = (SectionItem) owned("officer", 3L);
        SectionItem emitter = (SectionItem) owned("emitter", 4L);

        assertEquals("req_crewed", veteran.itemRequirementTag());
        assertEquals("req_automated", relay.itemRequirementTag());
        assertNull(officer.itemRequirementTag());
        assertNotNull(veteran.limitLine());
        assertNull(officer.limitLine());
        assertEquals("req_crewed", veteran.unmetRequirement(automatedFit()));
        assertNull(veteran.unmetRequirement(fit(ShieldType.FRONT)));
        assertEquals("req_automated", relay.unmetRequirement(fit(ShieldType.FRONT)));
        assertNull(relay.unmetRequirement(automatedFit()));
        assertNull(officer.unmetRequirement(automatedFit()));
        assertEquals("req_shields", emitter.unmetRequirement(fit(ShieldType.NONE)));
        assertNull(emitter.unmetRequirement(fit(ShieldType.FRONT)));
        assertNull(emitter.unmetRequirement(null));
    }

    @Test
    void anUnknownCrewValueIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> SectionItem.parseDefinition(HullItemRows.row("robot", "bridge", "HULL_PERCENT:1:1").put("crew", "robots")));
    }

    @Test
    void aSocketedHullItemIsInstalledInItsSocketAndOnlyThere() {
        ShipSkillData shipData = shipWithSockets("ship");
        Item officer = owned("officer", 1L);
        shipData.socketItem("socket_1", officer.id());

        assertEquals(new SocketCustody.Installation("ship", "socket_1"), SocketCustody.installations(ships).get(officer.id()));
        assertTrue(SocketCustody.isInstalled(ships, officer));
    }

    @Test
    void aSoldShipReturnsItsItemsAndALostShipTakesThemWithIt() {
        ShipSkillData sold = shipWithSockets("sold");
        Item kept = owned("officer", 1L);
        sold.socketItem("socket_1", kept.id());
        ShipSkillData destroyed = shipWithSockets("destroyed");
        Item gone = owned("officer", 2L);
        destroyed.socketItem("socket_1", gone.id());
        Set<String> lost = new HashSet<>(Set.of("destroyed"));

        SocketCustody.reconcile(ships, Set.of(), lost, store);

        assertEquals(Map.of(), sold.getSocketedItems());
        assertEquals(List.of(kept), store.owned());
    }
}
