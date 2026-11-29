package exiledsector.items;

import com.fs.starfarer.api.campaign.SpecialItemData;
import exiledsector.skills.ShipSkillData;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetiredItemDefinitionsTest {

    private static final String RETIRED = "retired_cell";
    private static final String CURRENT = "current_cell";

    @AfterEach
    void clear() {
        ItemDefinitions.clear();
        RetiredItemDefinitions.clear();
    }

    private static ItemDefinition definition(String id) {
        return new ItemDefinition(id, ItemKind.BRIDGE, id, ItemDefinition.FALLBACK_ICON, 1f, false, "", List.of(), List.of(), "", null, null,
                List.of(), ItemDefinition.NO_SOCKET_LIMIT);
    }

    private static ShipSkillData shipHolding(String socketedItemId, String sectionItemId) {
        ShipSkillData shipData = new ShipSkillData();
        shipData.getAllocatedNodeIds().add("socket");
        shipData.socketItem("socket", socketedItemId);
        shipData.unlockSection("bow");
        shipData.installInSection("bow", sectionItemId);
        return shipData;
    }

    @Test
    void retiredItemsLeaveTheStoreAndEverySlotThatHeldThem() {
        ItemDefinitions.register(List.of(definition(RETIRED), definition(CURRENT)));
        ItemStore store = new ItemStore();
        Item socketed = store.add(new ItemData(RETIRED, 1L, List.of(), null));
        Item stored = store.add(new ItemData(RETIRED, 2L, List.of(), null));
        Item kept = store.add(new ItemData(CURRENT, 3L, List.of(), null));
        ItemDefinitions.clear();
        ItemDefinitions.register(List.of(definition(CURRENT)));
        ShipSkillData retiredHolder = shipHolding(socketed.id(), stored.id());
        ShipSkillData currentHolder = shipHolding(kept.id(), kept.id());

        assertEquals(2, RetiredItemDefinitions.removeFrom(Set.of(RETIRED), List.of(store), List.of(retiredHolder, currentHolder)));

        assertEquals(List.of(kept), store.owned());
        assertNull(store.find(socketed.id()));
        assertTrue(retiredHolder.getSocketedItems().isEmpty());
        assertTrue(retiredHolder.getSectionItems().isEmpty());
        assertEquals(Map.of("socket", kept.id()), currentHolder.getSocketedItems());
        assertEquals(Map.of("bow", kept.id()), currentHolder.getSectionItems());
    }

    @Test
    void cargoStacksMatchOnTheirItemDefinition() throws Exception {
        RetiredItemDefinitions.register(new JSONArray().put(new JSONObject().put("id", RETIRED)));
        Set<String> retiredIds = RetiredItemDefinitions.ids();
        SpecialItemData retiredStack = new SpecialItemData(ItemData.ITEM_ID, new ItemData(RETIRED, 1L).encode());
        SpecialItemData retiredListing = new SpecialItemData(ItemData.LISTING_ITEM_ID, new ItemData(RETIRED, 1L).encode());
        SpecialItemData currentStack = new SpecialItemData(ItemData.ITEM_ID, new ItemData(CURRENT, 1L).encode());

        assertEquals(Set.of(RETIRED), retiredIds);
        assertTrue(RetiredItemDefinitions.holds(retiredStack, retiredIds));
        assertTrue(RetiredItemDefinitions.holds(retiredListing, retiredIds));
        assertFalse(RetiredItemDefinitions.holds(currentStack, retiredIds));
        assertFalse(RetiredItemDefinitions.holds(new SpecialItemData("some_vanilla_item", null), retiredIds));
    }
}
