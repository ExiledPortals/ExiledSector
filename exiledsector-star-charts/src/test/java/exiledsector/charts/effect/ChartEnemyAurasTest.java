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
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.LinkedHashMap;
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

    private static final String ENEMY_AURA_MODIFIER_PREFIX = "CHART_ENEMY_";
    private static final String ENEMY_AURA_MODIFIER_SUFFIX = "_AURA_SHIPS";

    @Test
    void eachAuraGoesToItsOwnCombatShipsAndCiviliansAndWingsAreSkipped() {
        FleetMemberAPI first = MockShips.member("first").build();
        FleetMemberAPI second = MockShips.member("second").build();
        FleetMemberAPI third = MockShips.member("third").build();
        FleetMemberAPI tanker = MockShips.member("tanker").build();
        when(tanker.isCivilian()).thenReturn(true);
        FleetMemberAPI wing = MockShips.member("wing").build();
        when(wing.isFighterWing()).thenReturn(true);
        List<FleetMemberAPI> members = List.of(first, tanker, wing, second, third);
        Map<String, Integer> shipsByHullItemId = new LinkedHashMap<>();
        shipsByHullItemId.put("unique_anger", 2);
        shipsByHullItemId.put("unique_wrath", 4);

        Map<String, String> assigned = ChartEnemyAuras.assign(members, shipsByHullItemId, new Random(7));

        assertEquals(Set.of("first", "second", "third"), assigned.keySet());
        assertEquals(2, assigned.values().stream().filter("unique_anger"::equals).count());
        assertEquals(1, assigned.values().stream().filter("unique_wrath"::equals).count());
        assertTrue(ChartEnemyAuras.assign(members, Map.of(), new Random(7)).isEmpty());
    }

    @Test
    void aurasGoToTheLargestCombatShipsFirst() {
        FleetMemberAPI frigate = MockShips.member("frigate").hullSize(HullSize.FRIGATE).build();
        FleetMemberAPI capital = MockShips.member("capital").hullSize(HullSize.CAPITAL_SHIP).build();
        FleetMemberAPI destroyer = MockShips.member("destroyer").hullSize(HullSize.DESTROYER).build();
        FleetMemberAPI cruiser = MockShips.member("cruiser").hullSize(HullSize.CRUISER).build();
        FleetMemberAPI tanker = MockShips.member("tanker").hullSize(HullSize.CAPITAL_SHIP).build();
        when(tanker.isCivilian()).thenReturn(true);
        List<FleetMemberAPI> members = List.of(frigate, tanker, destroyer, capital, cruiser);

        for (long seed = 0; seed < 10; seed++) {
            Map<String, String> assigned = ChartEnemyAuras.assign(members, Map.of("unique_anger", 2), new Random(seed));

            assertEquals(Set.of("capital", "cruiser"), assigned.keySet());
        }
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
    void anAuraModifierNamesItsAuraAndRollsOnlyWhileItsHullItemIsLoaded() {
        ItemDefinition anger = mock(ItemDefinition.class);
        when(anger.displayName()).thenReturn("Andrada's Anger");
        when(anger.pool()).thenReturn(List.of(PoolEntry.of(ModifierSlot.PREFIX, "AURA_ADDED_HIGH_EXPLOSIVE_DAMAGE_FLAT", 7f, 7f, 1f)));
        ChartModifier modifier = ChartModifier.CHART_ENEMY_ANGER_AURA_SHIPS;

        assertFalse(modifier.canRoll());
        try (MockedStatic<ItemDefinitions> definitions = Mockito.mockStatic(ItemDefinitions.class)) {
            definitions.when(() -> ItemDefinitions.get("unique_anger")).thenReturn(anger);

            assertTrue(modifier.canRoll());
            assertEquals("3 ships in each enemy fleet have the aura of Andrada's Anger", modifier.description(3f).plain());
            assertEquals("1 ship in each enemy fleet has the aura of Andrada's Anger", modifier.description(1f).plain());
            assertEquals("Andrada's Anger", modifier.detailTitle());
            assertEquals(1, modifier.detailLines().size());
        }
    }

    @Test
    void everyAuraModifierNamesAUniqueHullItemWhoseModifiersAreAllAuras() throws Exception {
        Map<String, JSONObject> hullItems = new HashMap<>();
        JSONArray hullItemRows = ProjectFiles.csvRows("data/config/exiledSector/hull_items.csv");
        for (int i = 0; i < hullItemRows.length(); i++) {
            JSONObject row = hullItemRows.getJSONObject(i);
            hullItems.put(row.optString("id", ""), row);
        }
        int auraModifiers = 0;
        for (ChartModifier modifier : ChartModifier.values()) {
            String name = modifier.name();
            if (!name.startsWith(ENEMY_AURA_MODIFIER_PREFIX) || !name.endsWith(ENEMY_AURA_MODIFIER_SUFFIX)) {
                continue;
            }
            auraModifiers++;
            String auraName = name.substring(ENEMY_AURA_MODIFIER_PREFIX.length(), name.length() - ENEMY_AURA_MODIFIER_SUFFIX.length());
            JSONObject hullItem = hullItems.get("unique_" + auraName.toLowerCase());
            assertTrue(hullItem != null && "true".equals(hullItem.optString("unique", "")), name + " names a unique hull item");
            assertTrue(hullItem.optString("suffixes", "").isBlank(), name + " names a hull item without suffixes");
            for (String reference : hullItem.optString("prefixes", "").split(";")) {
                assertTrue(reference.trim().startsWith("@AURA_"), name + " names a hull item with only aura modifiers, found " + reference);
            }
        }
        assertEquals(12, auraModifiers);
    }
}
