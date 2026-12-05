package exiledsector.charts.effect;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.MockShips;
import exiledsector.ProjectFiles;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChartEnemyAurasTest {

    @AfterEach
    void tearDown() {
        ChartEnemyAuras.resetForTests();
    }

    @Test
    void eachChosenCombatShipGetsOneListedHullItemAndCiviliansAndWingsAreSkipped() throws Exception {
        ChartEnemyAuras.register(new JSONArray("[{\"hull_item\": \"unique_anger\", \"weight\": \"1\"},"
                + "{\"hull_item\": \"unique_wrath\", \"weight\": \"0\"}]"));
        FleetMemberAPI first = MockShips.member("first").build();
        FleetMemberAPI second = MockShips.member("second").build();
        FleetMemberAPI tanker = MockShips.member("tanker").build();
        when(tanker.isCivilian()).thenReturn(true);
        FleetMemberAPI wing = MockShips.member("wing").build();
        when(wing.isFighterWing()).thenReturn(true);
        List<FleetMemberAPI> members = List.of(first, tanker, wing, second);

        Map<String, String> oneShip = ChartEnemyAuras.assign(members, 1, new Random(7));
        Map<String, String> everyShip = ChartEnemyAuras.assign(members, 4, new Random(7));

        assertEquals(1, oneShip.size());
        assertTrue(Set.of("first", "second").containsAll(oneShip.keySet()));
        assertEquals(Map.of("first", "unique_anger", "second", "unique_anger"), everyShip);
        assertTrue(ChartEnemyAuras.assign(members, 0, new Random(7)).isEmpty());
    }

    @Test
    void withoutAListNoShipGetsAnAura() {
        assertTrue(ChartEnemyAuras.assign(List.of(MockShips.member("first").build()), 3, new Random(1)).isEmpty());
    }

    @Test
    void anAuraCarriesEveryLineOfItsHullItemAtItsHullSize() {
        ItemDefinition haste = mock(ItemDefinition.class);
        when(haste.pool()).thenReturn(List.of(PoolEntry.of(ModifierSlot.PREFIX, "AURA_TOP_SPEED_PERCENT", 2.5f, 2.5f, 1f),
                PoolEntry.of(ModifierSlot.PREFIX, "AURA_MANEUVERABILITY_PERCENT", 2f, 4f, 1f),
                PoolEntry.of(ModifierSlot.PREFIX, "NOT_AN_EFFECT", 1f, 1f, 1f)));

        List<SkillTypeEffect> effects;
        try (MockedStatic<ItemDefinitions> definitions = Mockito.mockStatic(ItemDefinitions.class)) {
            definitions.when(() -> ItemDefinitions.get("unique_haste")).thenReturn(haste);
            effects = ChartEnemyAuras.effects("unique_haste", HullSize.CRUISER);
            assertTrue(ChartEnemyAuras.effects("unique_missing", HullSize.CRUISER).isEmpty());
        }

        assertEquals(List.of(new SkillTypeEffect(SkillEffect.byName("AURA_TOP_SPEED_PERCENT"), 2.5f),
                new SkillTypeEffect(SkillEffect.byName("AURA_MANEUVERABILITY_PERCENT"), 3f)), effects);
        assertTrue(ChartEnemyAuras.effects(null, HullSize.CRUISER).isEmpty());
    }

    @Test
    void theAuraShipsModifierRollsOnlyWhileAListedHullItemIsLoaded() throws Exception {
        assertFalse(ChartModifier.CHART_ENEMY_AURA_SHIPS.canRoll());
        ChartEnemyAuras.register(new JSONArray("[{\"hull_item\": \"unique_anger\", \"weight\": \"1\"}]"));
        try (MockedStatic<ItemDefinitions> definitions = Mockito.mockStatic(ItemDefinitions.class)) {
            assertFalse(ChartModifier.CHART_ENEMY_AURA_SHIPS.canRoll());
            definitions.when(() -> ItemDefinitions.get("unique_anger")).thenReturn(mock(ItemDefinition.class));
            assertTrue(ChartModifier.CHART_ENEMY_AURA_SHIPS.canRoll());
        }
    }

    @Test
    void everyShippedRowNamesAUniqueHullItemWhoseModifiersAreAllAuras() throws Exception {
        Map<String, JSONObject> hullItems = new HashMap<>();
        JSONArray hullItemRows = ProjectFiles.csvRows("data/config/exiledSector/hull_items.csv");
        for (int i = 0; i < hullItemRows.length(); i++) {
            JSONObject row = hullItemRows.getJSONObject(i);
            hullItems.put(row.optString("id", ""), row);
        }
        JSONArray rows = ProjectFiles.csvRows(ChartEnemyAuras.PATH);
        assertTrue(rows.length() > 0);
        for (int i = 0; i < rows.length(); i++) {
            String hullItemId = rows.getJSONObject(i).optString("hull_item", "");
            JSONObject hullItem = hullItems.get(hullItemId);
            assertTrue(hullItem != null && "true".equals(hullItem.optString("unique", "")), hullItemId + " is a unique hull item");
            assertTrue(hullItem.optString("suffixes", "").isBlank(), hullItemId + " has no suffixes");
            for (String reference : hullItem.optString("prefixes", "").split(";")) {
                assertTrue(reference.trim().startsWith("@AURA_"), hullItemId + " lists only aura modifiers, found " + reference);
            }
        }
    }
}
