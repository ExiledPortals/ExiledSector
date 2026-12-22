package exiledsector.tools;

import exiledsector.effects.NpcSampleFleets;
import exiledsector.skills.npc.modpool.EnabledModList;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class EditorSampleFleetsTest {

    private static final Set<String> GAZE_SLOTS = Set.of("beam_anchor", "hil_brawler", "graviton_escort", "line_holder");
    private static final Set<String> HEGEMONY_SLOTS = Set.of("ballistic_line", "ballistic_artillery", "armoured_anchor", "carrier_support", "escort");
    private static final String GAZE_REQUEST = "{\"plan\": \"diktat_gaze_battery\", \"faction\": \"sindrian_diktat\", \"fleetType\": \"patrolLarge\","
            + " \"fleetPoints\": 150, \"quality\": \"FACTION\", \"seed\": 1}";
    private static final String TEST_MOD_NAME = "Test Mod";
    private static final String MODDED_HULL_ID = "eagle";
    private static final String SCRIPTED_WEAPON_ID = "vulcan";

    @TempDir
    Path modFolder;

    @Test
    void aThemedPlanForcesItsThemeADefaultPlanRollsNoneAndEveryShipShowsItsBuildAndTheSlotItWouldTake() throws Exception {
        assumeTrue(NpcSampleFleets.available());

        try (EditorSampleFleets sampleFleets = new EditorSampleFleets()) {
            JSONObject gaze = sampleFleets.fleet(new JSONObject(GAZE_REQUEST));
            JSONObject hegemony = sampleFleets.fleet(new JSONObject("{\"plan\": \"hegemony_default\", \"faction\": \"hegemony\","
                    + " \"fleetType\": \"patrolMedium\", \"fleetPoints\": 80, \"quality\": \"LOW\", \"level\": 10, \"seed\": 2}"));
            JSONObject examples = sampleFleets.slotExamples(new JSONObject("{\"plan\": \"diktat_gaze_battery\", \"slot\": \"beam_anchor\","
                    + " \"faction\": \"sindrian_diktat\", \"fleetType\": \"patrolLarge\", \"quality\": \"FACTION\", \"seed\": 1}"));

            JSONObject gazeAsVanilla = sampleFleets.fleet(new JSONObject(GAZE_REQUEST).put("content", "vanilla"));

            assertFalse(gaze.has("error"), gaze.optString("error"));
            assertEquals(withoutMillis(gaze).toString(), withoutMillis(gazeAsVanilla).toString());
            assertNoModKeys(gaze.getJSONObject("ours").getJSONArray("ships"));
            assertEquals("diktat_gaze_battery", gaze.getString("themeId"));
            assertShipsTakeSlotsOf(gaze.getJSONObject("ours").getJSONArray("ships"), GAZE_SLOTS);
            assertEquals(hullIds(gaze.getJSONObject("ours").getJSONArray("ships")), hullIds(gaze.getJSONObject("twin").getJSONArray("ships")));
            assertTrue(gaze.getJSONObject("ours").has("realised"));
            assertFalse(hegemony.has("error"), hegemony.optString("error"));
            assertTrue(hegemony.isNull("themeId"));
            assertTrue(hegemony.getJSONObject("ours").isNull("realised"));
            assertShipsTakeSlotsOf(hegemony.getJSONObject("ours").getJSONArray("ships"), HEGEMONY_SLOTS);
            assertFalse(examples.has("error"), examples.optString("error"));
            JSONArray exampleShips = examples.getJSONArray("ships");
            assertTrue(exampleShips.length() > 0 && exampleShips.length() <= EditorSampleFleets.DEFAULT_EXAMPLE_COUNT);
            for (int index = 0; index < exampleShips.length(); index++) {
                JSONObject ship = exampleShips.getJSONObject(index);
                assertEquals("beam_anchor", ship.getString("slot"));
                assertEquals("anchor", ship.getString("job"));
                assertTrue(Set.of("CRUISER", "CAPITAL_SHIP").contains(ship.getString("hullSize")));
                assertTrue(ship.getJSONArray("officerSkills").length() > 0);
            }
        }
    }

    @Test
    void aHelperBuildsOnlyTheContentItServesAndTheModListHelperAnswersNothingElse() throws Exception {
        try (EditorSampleFleets vanilla = new EditorSampleFleets(); EditorSampleFleets modList = EditorSampleFleets.forModList(modFolder)) {
            assertEquals("This helper builds vanilla samples, not modlist", vanilla.fleet(new JSONObject(GAZE_REQUEST).put("content", "modlist")).getString("error"));
            assertEquals("This helper builds modlist samples, not vanilla", modList.fleet(new JSONObject(GAZE_REQUEST)).getString("error"));
            assertThrows(IllegalArgumentException.class, () -> vanilla.fleet(new JSONObject(GAZE_REQUEST).put("content", "steam")));
            assertEquals(EditorDescriber.SAMPLES_ONLY,
                    new JSONObject(new EditorDescriber(modList).respond("{\"buildPlanFacts\": {\"plans\": []}}")).getString("error"));
        }
    }

    @Test
    void theModListHelperLoadsTheEnabledModsOffersTheirFactionsAndNamesTheModOfModdedHullsAndScriptedWeapons() throws Exception {
        assumeTrue(NpcSampleFleets.available());
        writeTestMod();
        GameContent contentBefore = GameContent.current();

        try (EditorSampleFleets sampleFleets = EditorSampleFleets.forModList(modFolder)) {
            JSONObject content = sampleFleets.content(new JSONObject().put("content", "modlist"));
            JSONObject fleet = sampleFleets.fleet(new JSONObject("{\"plan\": \"hegemony_default\", \"faction\": \"test_faction\", \"fleetType\": \"patrolMedium\","
                    + " \"fleetPoints\": 120, \"quality\": \"FACTION\", \"seed\": 1, \"content\": \"modlist\"}"));

            assertFalse(content.has("error"), content.optString("error"));
            assertEquals("[{\"name\":\"Test Mod\",\"id\":\"test_mod\"}]", withoutFolders(content.getJSONArray("mods")).toString());
            assertEquals("[\"uninstalled_mod\"]", content.getJSONArray("missing").toString());
            assertEquals("superweapons", content.getJSONArray("skipped").getJSONObject(0).getString("id"));
            assertEquals("test_faction", content.getJSONArray("factions").getJSONObject(0).getString("id"));
            assertEquals("Test Faction", content.getJSONArray("factions").getJSONObject(0).getString("name"));
            assertFalse(fleet.has("error"), fleet.optString("error"));
            JSONArray ships = fleet.getJSONObject("ours").getJSONArray("ships");
            boolean carriesScriptedWeapon = false;
            for (int index = 0; index < ships.length(); index++) {
                JSONObject ship = ships.getJSONObject(index);
                assertEquals(MODDED_HULL_ID.equals(ship.getString("hullId")), TEST_MOD_NAME.equals(ship.optString("mod")), ship.toString());
                JSONArray weapons = ship.getJSONArray("weapons");
                boolean shipCarriesScriptedWeapon = false;
                for (int weaponIndex = 0; weaponIndex < weapons.length(); weaponIndex++) {
                    JSONObject weapon = weapons.getJSONObject(weaponIndex);
                    boolean scripted = SCRIPTED_WEAPON_ID.equals(weapon.getString("id"));
                    assertEquals(scripted, weapon.optBoolean("scripted"), weapon.toString());
                    assertEquals(scripted, TEST_MOD_NAME.equals(weapon.optString("mod")), weapon.toString());
                    shipCarriesScriptedWeapon |= scripted;
                }
                assertEquals(shipCarriesScriptedWeapon, ship.optBoolean("scriptedWeapons"), ship.toString());
                carriesScriptedWeapon |= shipCarriesScriptedWeapon;
            }
            assertTrue(carriesScriptedWeapon, ships.toString());
            assertTrue(hullIds(ships).contains(MODDED_HULL_ID), hullIds(ships).toString());
        } finally {
            GameContent.use(contentBefore);
        }
    }

    private void writeTestMod() throws Exception {
        Path testMod = modFolder.resolve("Test Mod");
        Path data = testMod.resolve("data");
        write(modFolder.resolve(EnabledModList.ENABLED_MODS_FILE), "{\"enabledMods\": [\"test_mod\", \"superweapons\", \"uninstalled_mod\"]}");
        write(testMod.resolve("mod_info.json"), "{\"id\": \"test_mod\", \"name\": \"" + TEST_MOD_NAME + "\"}");
        write(modFolder.resolve("Superweapons Arsenal/mod_info.json"), "{\"id\": \"superweapons\", \"name\": \"Superweapons Arsenal\"}");
        write(modFolder.resolve("Superweapons Arsenal/data/weapons/weapon_data.csv"), "name,id\n");
        write(data.resolve("hulls/ship_data.csv"), vanillaCsvRow("hulls/ship_data.csv", MODDED_HULL_ID));
        write(data.resolve("weapons/weapon_data.csv"), vanillaCsvRow("weapons/weapon_data.csv", SCRIPTED_WEAPON_ID));
        JSONObject scriptedWeapon = VanillaWeaponData.readLenientJson(VanillaWeaponData.GAME_DATA_FOLDER.resolve("weapons/" + SCRIPTED_WEAPON_ID + ".wpn"));
        write(data.resolve("weapons/" + SCRIPTED_WEAPON_ID + ".wpn"), scriptedWeapon.put("everyFrameEffect", "testmod.TestEffect").toString());
        write(data.resolve("world/factions/test_faction.faction"), "{\"id\": \"test_faction\", \"displayName\": \"Test Faction\","
                + " \"knownShips\": {\"hulls\": [\"eagle\", \"hammerhead\", \"enforcer\", \"lasher\", \"wolf\"]},"
                + " \"knownWeapons\": {\"tags\": [\"base_bp\", \"lowtech_bp\", \"midline_bp\"], \"weapons\": [\"" + SCRIPTED_WEAPON_ID + "\"]}}");
    }

    private static String vanillaCsvRow(String relativePath, String rowId) throws IOException {
        List<String> lines = Files.readAllLines(VanillaWeaponData.GAME_DATA_FOLDER.resolve(relativePath), StandardCharsets.UTF_8);
        String row = lines.stream().filter(line -> line.split(",", 3).length > 1 && line.split(",", 3)[1].equals(rowId)).findFirst().orElseThrow();
        return lines.get(0) + "\n" + row + "\n";
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    private static JSONObject withoutMillis(JSONObject response) {
        response.remove("millis");
        return response;
    }

    private static JSONArray withoutFolders(JSONArray mods) throws Exception {
        for (int index = 0; index < mods.length(); index++) {
            mods.getJSONObject(index).remove("folder");
        }
        return mods;
    }

    private static void assertNoModKeys(JSONArray ships) throws Exception {
        for (int index = 0; index < ships.length(); index++) {
            JSONObject ship = ships.getJSONObject(index);
            assertFalse(ship.has("mod") || ship.has("scriptedWeapons"), ship.toString());
            JSONArray weapons = ship.getJSONArray("weapons");
            for (int weaponIndex = 0; weaponIndex < weapons.length(); weaponIndex++) {
                assertFalse(weapons.getJSONObject(weaponIndex).has("mod") || weapons.getJSONObject(weaponIndex).has("scripted"));
            }
        }
    }

    private static void assertShipsTakeSlotsOf(JSONArray ships, Set<String> slotIds) throws Exception {
        assertTrue(ships.length() > 0);
        for (int index = 0; index < ships.length(); index++) {
            JSONObject ship = ships.getJSONObject(index);
            assertTrue(slotIds.contains(ship.getString("slot")), ship.getString("slot"));
            assertFalse(ship.getString("hullName").isEmpty());
            assertTrue(ship.getDouble("dp") > 0d);
            JSONArray weapons = ship.getJSONArray("weapons");
            for (int weaponIndex = 0; weaponIndex < weapons.length(); weaponIndex++) {
                assertFalse(weapons.getJSONObject(weaponIndex).getString("name").isEmpty());
            }
        }
    }

    private static List<String> hullIds(JSONArray ships) throws Exception {
        List<String> hullIds = new ArrayList<>();
        for (int index = 0; index < ships.length(); index++) {
            hullIds.add(ships.getJSONObject(index).getString("hullId"));
        }
        return hullIds;
    }
}
