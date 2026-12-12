package exiledsector.charts.effect;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ProjectFiles;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartEnemyAurasTest {

    private static final String ENEMY_AURA_MODIFIER_PREFIX = "CHART_ENEMY_";
    private static final String ENEMY_AURA_MODIFIER_SUFFIX = "_AURA_SHIPS";

    @Test
    void eachAuraGoesToItsOwnCombatShipsAndCiviliansAndWingsAreSkipped() {
        FleetMemberAPI first = TestMember.member("first").build();
        FleetMemberAPI second = TestMember.member("second").build();
        FleetMemberAPI third = TestMember.member("third").build();
        FleetMemberAPI tanker = TestMember.member("tanker").civilian().build();
        FleetMemberAPI wing = TestMember.member("wing").fighterWing().build();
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
        FleetMemberAPI frigate = TestMember.member("frigate").hullSize(HullSize.FRIGATE).build();
        FleetMemberAPI capital = TestMember.member("capital").hullSize(HullSize.CAPITAL_SHIP).build();
        FleetMemberAPI destroyer = TestMember.member("destroyer").hullSize(HullSize.DESTROYER).build();
        FleetMemberAPI cruiser = TestMember.member("cruiser").hullSize(HullSize.CRUISER).build();
        FleetMemberAPI tanker = TestMember.member("tanker").hullSize(HullSize.CAPITAL_SHIP).civilian().build();
        List<FleetMemberAPI> members = List.of(frigate, tanker, destroyer, capital, cruiser);

        for (long seed = 0; seed < 10; seed++) {
            Map<String, String> assigned = ChartEnemyAuras.assign(members, Map.of("unique_anger", 2), new Random(seed));

            assertEquals(Set.of("capital", "cruiser"), assigned.keySet());
        }
    }

    @Test
    void anAuraCarriesEveryLineOfItsHullItemAtItsHullSize() {
        ItemDefinitions.register(List.of(TestItemDefinition.definition("unique_haste").unique()
                .uniqueModifiers(PoolEntry.of(ModifierSlot.UNIQUE, "AURA_TOP_SPEED_PERCENT", 2.5f, 2.5f, 1f),
                        PoolEntry.of(ModifierSlot.UNIQUE, "AURA_MANEUVERABILITY_PERCENT", 2f, 4f, 1f),
                        PoolEntry.of(ModifierSlot.UNIQUE, "NOT_AN_EFFECT", 1f, 1f, 1f)).build()));

        List<SkillTypeEffect> effects = ChartEnemyAuras.effects("unique_haste", HullSize.CRUISER);
        assertTrue(ChartEnemyAuras.effects("unique_missing", HullSize.CRUISER).isEmpty());

        assertEquals(List.of(new SkillTypeEffect(SkillEffect.byName("AURA_TOP_SPEED_PERCENT"), 2.5f),
                new SkillTypeEffect(SkillEffect.byName("AURA_MANEUVERABILITY_PERCENT"), 3f)), effects);
        assertTrue(ChartEnemyAuras.effects(null, HullSize.CRUISER).isEmpty());
    }

    @Test
    void anAuraModifierNamesItsAuraAndRollsOnlyWhileItsHullItemIsLoaded() {
        ChartModifier modifier = ChartModifier.CHART_ENEMY_ANGER_AURA_SHIPS;

        assertFalse(modifier.canRoll());
        ItemDefinitions.register(List.of(TestItemDefinition.definition("unique_anger").name("Andrada's Anger").unique()
                .uniqueModifiers(PoolEntry.of(ModifierSlot.UNIQUE, "AURA_ADDED_HIGH_EXPLOSIVE_DAMAGE_FLAT", 7f, 7f, 1f)).build()));

        assertTrue(modifier.canRoll());
        assertEquals("3 ships in each enemy fleet have the aura of Andrada's Anger", modifier.description(3f).plain());
        assertEquals("1 ship in each enemy fleet has the aura of Andrada's Anger", modifier.description(1f).plain());
        assertEquals("Andrada's Anger", modifier.detailTitle());
        assertEquals(1, modifier.detailLines().size());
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
            assertTrue(hullItem.optString("prefixes", "").isBlank() && hullItem.optString("suffixes", "").isBlank(),
                    name + " names a hull item without prefixes or suffixes");
            for (String reference : hullItem.optString(ItemDefinition.UNIQUE_LINES_COLUMN, "").split(";")) {
                assertTrue(reference.trim().startsWith("@AURA_"), name + " names a hull item with only aura modifiers, found " + reference);
            }
        }
        assertEquals(12, auraModifiers);
    }
}
