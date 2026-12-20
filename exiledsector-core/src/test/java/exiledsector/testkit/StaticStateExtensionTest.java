package exiledsector.testkit;

import exiledsector.TestCsv;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.HullItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.crafting.ItemCraftingCosts;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class StaticStateExtensionTest {

    @Test
    @Order(1)
    void aTestRegistersAnItem() {
        ItemDefinitions.register(List.of(TestItemDefinition.definition("leaked", HullItemType.BRIDGE).build()));

        assertNotNull(ItemDefinitions.get("leaked"));
    }

    @Test
    @Order(2)
    void theNextTestStartsWithoutIt() {
        assertNull(ItemDefinitions.get("leaked"));
    }

    @Test
    @Order(3)
    void aTestLoadsATableHeldInsideAStaticObject() throws JSONException {
        TestCsv.load("item", ItemCraftingCosts.dataPath(), new JSONArray().put(new JSONObject().put("item", "leaked").put("partsCost", "5")), ItemCraftingCosts::load);

        assertEquals(5, ItemCraftingCosts.cost("leaked", -1));
    }

    @Test
    @Order(4)
    void theNextTestStartsWithTheTableEmpty() {
        assertEquals(-1, ItemCraftingCosts.cost("leaked", -1));
    }
}
