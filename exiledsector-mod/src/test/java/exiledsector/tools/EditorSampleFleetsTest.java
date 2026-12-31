package exiledsector.tools;

import exiledsector.ProjectFiles;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
import exiledsector.skills.npc.report.NpcSampleFleets;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class EditorSampleFleetsTest {

    private static final double TOLERANCE = 0.01d;
    private static final Set<String> GAZE_SLOTS = Set.of("beam_anchor", "hil_brawler", "graviton_escort", "objective_runner");
    private static final Set<String> SIEGE_LINE_SLOTS = Set.of("artillery_anchor", "he_breaker", "carrier_support", "objective_runner");
    private static final String GAZE_REQUEST = "{\"plan\": \"gaze_battery\", \"faction\": \"sindrian_diktat\", \"fleetType\": \"patrolLarge\","
            + " \"fleetPoints\": 150, \"seed\": 1}";
    private static final String TEST_MOD_NAME = "Test Mod";
    private static final String MODDED_HULL_ID = "eagle";
    private static final String SCRIPTED_WEAPON_ID = "vulcan";
    private static final int FLEETS_FOR_SCRIPTED_WEAPONS = 4;
    private static final int HANGAR_RAIDER_FLEETS = 4;
    private static final String SCRIPTED_HULL_MOD_NAME = "Test Integration";

    @TempDir
    Path modFolder;

    @Test
    void anElitePlanBuildsItsFleetAndEveryShipShowsItsBuildTheSlotItTakesAndItsBuildaroundChecklist() throws Exception {
        assumeTrue(NpcSampleFleets.available());

        try (EditorSampleFleets sampleFleets = new EditorSampleFleets()) {
            JSONObject gaze = sampleFleets.fleet(new JSONObject(GAZE_REQUEST));
            JSONObject siegeLine = sampleFleets.fleet(new JSONObject("{\"plan\": \"siege_line\", \"faction\": \"hegemony\","
                    + " \"fleetType\": \"patrolMedium\", \"fleetPoints\": 80, \"level\": 10, \"seed\": 2}"));
            JSONObject gazeAsVanilla = sampleFleets.fleet(new JSONObject(GAZE_REQUEST).put("content", "vanilla"));

            assertFalse(gaze.has("error"), gaze.optString("error"));
            assertEquals(withoutMillis(gaze).toString(), withoutMillis(gazeAsVanilla).toString());
            JSONArray gazeShips = gaze.getJSONObject("fleet").getJSONArray("ships");
            assertNoModKeys(gazeShips);
            assertEquals("gaze_battery", gaze.getString("elitePlanId"));
            assertShipsTakeSlotsOf(gazeShips, GAZE_SLOTS);
            assertTrue(gaze.getJSONObject("fleet").has("realised"));
            for (int index = 0; index < gazeShips.length(); index++) {
                JSONObject ship = gazeShips.getJSONObject(index);
                assertTrue(ship.getInt("officerLevel") >= 0, ship.toString());
                assertFalse(ship.getString("personality").isEmpty());
                JSONObject buildaround = ship.optJSONObject("buildaround");
                if (buildaround != null && "beam_anchor".equals(ship.getString("slot"))) {
                    assertEquals("lions_gaze_battery", buildaround.getString("id"));
                    assertEquals("lions_gaze", buildaround.getJSONArray("nodes").getJSONObject(0).getString("id"));
                    assertTrue(buildaround.getJSONArray("nodes").getJSONObject(0).getBoolean("applies"));
                    assertEquals("beam>=0.5", buildaround.getJSONArray("weaponRules").getJSONObject(0).getString("rule"));
                }
            }
            assertFalse(siegeLine.has("error"), siegeLine.optString("error"));
            assertEquals("siege_line", siegeLine.getString("elitePlanId"));
            assertShipsTakeSlotsOf(siegeLine.getJSONObject("fleet").getJSONArray("ships"), SIEGE_LINE_SLOTS);
        }
    }

    @Test
    void factionTechPlacesEveryFactionOnTheTechLineWithSkinsCountingAsTheirBaseHullsAndAutomatedFactionsIncluded() throws Exception {
        assumeTrue(NpcSampleFleets.available());

        try (EditorSampleFleets sampleFleets = new EditorSampleFleets()) {
            JSONObject answer = sampleFleets.factionTech(new JSONObject("{\"content\": \"vanilla\"}"));

            assertFalse(answer.has("error"), answer.optString("error"));
            Map<String, JSONObject> factionsById = new HashMap<>();
            JSONArray factions = answer.getJSONArray("factions");
            for (int index = 0; index < factions.length(); index++) {
                factionsById.put(factions.getJSONObject(index).getString("id"), factions.getJSONObject(index));
            }
            String derived = factionsById.values().stream().map(faction -> faction.optString("id") + "=" + faction.opt("derived") + " "
                    + faction.optJSONObject("shares")).sorted().reduce("", (all, line) -> all + "\n" + line);
            assertEquals(NpcElitePlan.TECH_REACH, answer.getDouble("reach"), TOLERANCE);
            assertTrue(factionsById.get("hegemony").getDouble("derived") < 25d, derived);
            assertTrue(factionsById.get("tritachyon").getDouble("derived") > 85d, derived);
            assertEquals(50d, factionsById.get("persean").getDouble("derived"), TOLERANCE, derived);
            assertEquals(50d, factionsById.get("lions_guard").getDouble("derived"), TOLERANCE, derived);
            assertEquals(0d, factionsById.get("luddic_church").getDouble("derived"), TOLERANCE, derived);
            List<Double> archetypePositions = archetypeTechPositions();
            for (String factionId : List.of("hegemony", "tritachyon", "persean", "sindrian_diktat", "luddic_church", "luddic_path", "pirates", "independent")) {
                double position = factionsById.get(factionId).getDouble("derived");
                assertTrue(archetypePositions.stream().anyMatch(archetypePosition -> Math.abs(archetypePosition - position) <= NpcElitePlan.TECH_REACH),
                        "No archetype is within reach of " + factionId + " at " + position);
            }
            assertTrue(factionsById.get("remnant").getBoolean("automated"), derived);
            assertTrue(factionsById.get("remnant").getInt("hulls") > 0, derived);
            assertTrue(factionsById.get("hegemony").getInt("hulls") > 0);
            assertFalse(factionsById.get("hegemony").has("mod"));
            assertFalse(factionsById.get("hegemony").getBoolean("nexerelin"));
        }
    }

    private static List<Double> archetypeTechPositions() throws Exception {
        List<Double> positions = new ArrayList<>();
        JSONArray planRows = ProjectFiles.csvRows(NpcElitePlans.DATA_PATH);
        for (int index = 0; index < planRows.length(); index++) {
            positions.add(planRows.getJSONObject(index).getDouble("tech"));
        }
        return positions;
    }

    @Test
    void slotHullsListTheHullsEachSlotTakesWithTheReasonTheBuildaroundTurnsTheRestAwayAndLockNodesBehindUnmetGates() throws Exception {
        assumeTrue(NpcSampleFleets.available());

        try (EditorSampleFleets sampleFleets = new EditorSampleFleets()) {
            JSONObject gaze = sampleFleets.slotHulls(new JSONObject("{\"plan\": \"gaze_battery\", \"faction\": \"sindrian_diktat\"}"));
            String stormRequest = "{\"plan\": \"experimental_research_flotilla\", \"faction\": \"tritachyon\", \"gates\": \"%s\"}";
            JSONObject stormUnmet = sampleFleets.slotHulls(new JSONObject(stormRequest.formatted(EditorSampleFleets.GATES_UNMET)));
            JSONObject stormMet = sampleFleets.slotHulls(new JSONObject(stormRequest.formatted("met")));

            assertFalse(gaze.has("error"), gaze.optString("error"));
            JSONObject beamAnchor = slotOf(gaze, "beam_anchor");
            assertTrue(beamAnchor.getJSONArray("qualifying").length() > 0, beamAnchor.toString());
            List<String> failReasons = new ArrayList<>();
            JSONArray gazeSlots = gaze.getJSONArray("slots");
            for (int slotIndex = 0; slotIndex < gazeSlots.length(); slotIndex++) {
                JSONObject slot = gazeSlots.getJSONObject(slotIndex);
                JSONArray failing = slot.getJSONArray("failing");
                assertEquals(slot.getInt("admitted"), slot.getJSONArray("qualifying").length() + failing.length(), slot.toString());
                for (int index = 0; index < failing.length(); index++) {
                    failReasons.add(failing.getJSONObject(index).getString("reason"));
                }
            }
            assertTrue(failReasons.stream().noneMatch(String::isEmpty), failReasons.toString());
            JSONObject gazeRules = beamAnchor.getJSONArray("buildarounds").getJSONObject(0);
            assertTrue(gazeRules.getBoolean("usable"));
            assertEquals("lions_gaze", gazeRules.getJSONArray("nodes").getJSONObject(0).getString("id"));
            assertEquals(4, slotOf(gaze, "objective_runner").getJSONArray("buildarounds").length());
            assertEquals(0, slotOf(gaze, "objective_runner").getJSONArray("failing").length());

            JSONObject lockedRules = slotOf(stormUnmet, "storm_skirmisher").getJSONArray("buildarounds").getJSONObject(0);
            JSONObject openRules = slotOf(stormMet, "storm_skirmisher").getJSONArray("buildarounds").getJSONObject(0);
            assertFalse(lockedRules.getBoolean("usable"), lockedRules.toString());
            assertFalse(lockedRules.isNull("unusableReason"));
            assertTrue(gatedNodes(lockedRules).contains("ion_spill"), lockedRules.toString());
            assertTrue(gatedNodes(openRules).isEmpty(), openRules.toString());
        }
    }

    @Test
    void aBuildaroundNodeOutsideTheCoreCountsWhenTheFactionGrantsItOrAnAnchorOpensItsVolume() throws Exception {
        assumeTrue(NpcSampleFleets.available());

        try (EditorSampleFleets sampleFleets = new EditorSampleFleets()) {
            JSONObject siegeLine = sampleFleets.fleet(new JSONObject("{\"plan\": \"siege_line\", \"faction\": \"hegemony\","
                    + " \"fleetType\": \"patrolMedium\", \"fleetPoints\": 200, \"level\": 50, \"seed\": 1}"));

            JSONArray ships = siegeLine.getJSONObject("fleet").getJSONArray("ships");
            List<String> anchorShips = new ArrayList<>();
            for (int index = 0; index < ships.length(); index++) {
                JSONObject ship = ships.getJSONObject(index);
                if ("artillery_anchor".equals(ship.optString("slot")) && "navy_heartbeat".equals(ship.getJSONObject("buildaround").getString("id"))) {
                    JSONObject navyHeartbeat = ship.getJSONObject("buildaround").getJSONArray("nodes").getJSONObject(0);
                    assertEquals("navy_heartbeat", navyHeartbeat.getString("id"));
                    assertTrue(navyHeartbeat.getBoolean("taken"), ship.toString());
                    anchorShips.add(ship.getString("hullId"));
                }
            }
            assertFalse(anchorShips.isEmpty(), siegeLine.toString());
        }
    }

    @Test
    void everyHangarRaiderFliesAWingFromItsConvertedHangar() throws Exception {
        assumeTrue(NpcSampleFleets.available());

        try (EditorSampleFleets sampleFleets = new EditorSampleFleets()) {
            List<String> hangarRaiders = new ArrayList<>();
            for (int seed = 1; seed <= HANGAR_RAIDER_FLEETS; seed++) {
                JSONObject raiderPack = sampleFleets.fleet(new JSONObject("{\"plan\": \"raider_pack\", \"faction\": \"pirates\","
                        + " \"fleetType\": \"patrolLarge\", \"fleetPoints\": 200}").put("seed", seed));
                JSONArray ships = raiderPack.getJSONObject("fleet").getJSONArray("ships");
                for (int index = 0; index < ships.length(); index++) {
                    JSONObject ship = ships.getJSONObject(index);
                    if ("hangar_raider".equals(ship.optString("slot"))) {
                        assertEquals(1, ship.getJSONArray("wings").length(), ship.toString());
                        hangarRaiders.add(ship.getString("name"));
                    }
                }
            }
            assertFalse(hangarRaiders.isEmpty());
        }
    }

    @Test
    void aHelperBuildsOnlyTheContentItServesAndTheModdedHelperAnswersNothingElse() throws Exception {
        try (EditorSampleFleets vanilla = new EditorSampleFleets(); EditorSampleFleets modded = EditorSampleFleets.modded(modFolder)) {
            assertEquals("This helper builds vanilla samples, not modded", vanilla.fleet(new JSONObject(GAZE_REQUEST).put("content", "modded")).getString("error"));
            assertEquals("This helper builds modded samples, not vanilla", modded.fleet(new JSONObject(GAZE_REQUEST)).getString("error"));
            assertThrows(IllegalArgumentException.class, () -> vanilla.fleet(new JSONObject(GAZE_REQUEST).put("content", "steam")));
            assertEquals(EditorDescriber.SAMPLES_ONLY,
                    new JSONObject(new EditorDescriber(modded).respond("{\"buildPlanFacts\": {\"plans\": []}}")).getString("error"));
        }
    }

    @Test
    void theModdedHelperLoadsTheEnabledModsOffersTheirFactionsAndNamesTheModOfModdedHullsAndScriptedWeapons() throws Exception {
        assumeTrue(NpcSampleFleets.available());
        writeTestMod();
        GameContent contentBefore = GameContent.current();

        try (EditorSampleFleets sampleFleets = EditorSampleFleets.modded(modFolder)) {
            JSONObject content = sampleFleets.content(new JSONObject().put("content", "modded"));
            JSONArray ships = new JSONArray();
            for (int seed = 1; seed <= FLEETS_FOR_SCRIPTED_WEAPONS; seed++) {
                JSONObject fleet = sampleFleets.fleet(new JSONObject("{\"plan\": \"siege_line\", \"faction\": \"test_faction\","
                        + " \"fleetType\": \"patrolMedium\", \"fleetPoints\": 120, \"content\": \"modded\"}").put("seed", seed));
                assertFalse(fleet.has("error"), fleet.optString("error"));
                JSONArray fleetShips = fleet.getJSONObject("fleet").getJSONArray("ships");
                for (int index = 0; index < fleetShips.length(); index++) {
                    ships.put(fleetShips.getJSONObject(index));
                }
            }

            assertFalse(content.has("error"), content.optString("error"));
            assertEquals("[{\"name\":\"Test Mod\",\"id\":\"test_mod\"}]", withoutFolders(content.getJSONArray("mods")).toString());
            assertEquals("[\"uninstalled_mod\"]", content.getJSONArray("missing").toString());
            assertEquals("superweapons", content.getJSONArray("skipped").getJSONObject(0).getString("id"));
            assertEquals("test_faction", content.getJSONArray("factions").getJSONObject(0).getString("id"));
            assertEquals("Test Faction", content.getJSONArray("factions").getJSONObject(0).getString("name"));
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
                assertEquals(MODDED_HULL_ID.equals(ship.getString("hullId")) ? "[\"" + SCRIPTED_HULL_MOD_NAME + "\"]" : null,
                        ship.has("unrunHullMods") ? ship.getJSONArray("unrunHullMods").toString() : null, ship.toString());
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
        JSONObject moddedHull = VanillaWeaponData.readLenientJson(VanillaWeaponData.GAME_DATA_FOLDER.resolve("hulls/" + MODDED_HULL_ID + ".ship"));
        write(data.resolve("hulls/" + MODDED_HULL_ID + ".ship"), moddedHull.put("builtInMods", new JSONArray().put("test_integration")).toString());
        Files.createDirectories(data.resolve("hullmods"));
        Files.write(data.resolve("hullmods/hull_mods.csv"), ("id,name,cost_frigate,cost_dest,cost_cruiser,cost_capital,script,desc\ntest_integration,"
                + SCRIPTED_HULL_MOD_NAME + ",0,0,0,0,testmod.TestIntegration,The crew\u0092s own wiring\n").getBytes(StandardCharsets.ISO_8859_1));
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
            assertFalse(ship.has("mod") || ship.has("scriptedWeapons") || ship.has("unrunHullMods"), ship.toString());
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
            if (ship.isNull("slot")) {
                assertNoSlotTakesTheHull(ship);
            } else {
                assertTrue(slotIds.contains(ship.getString("slot")), ship.getString("slot"));
            }
            assertFalse(ship.getString("hullName").isEmpty());
            assertTrue(ship.getDouble("dp") > 0d);
            JSONArray weapons = ship.getJSONArray("weapons");
            for (int weaponIndex = 0; weaponIndex < weapons.length(); weaponIndex++) {
                assertFalse(weapons.getJSONObject(weaponIndex).getString("name").isEmpty());
            }
        }
    }

    private static void assertNoSlotTakesTheHull(JSONObject ship) throws Exception {
        JSONArray reasons = ship.getJSONArray("unslottedReasons");
        for (int index = 0; index < reasons.length(); index++) {
            String reason = reasons.getJSONObject(index).getString("reason");
            assertTrue(Set.of(NpcSampleFleets.NO_BUILD_TAKES_THE_HULL, NpcSampleFleets.NO_MAIN_GROUP_IN_THE_VARIANT).contains(reason),
                    ship.getString("hullName") + " " + reasons);
        }
    }

    private static JSONObject slotOf(JSONObject slotHulls, String slotId) throws Exception {
        assertFalse(slotHulls.has("error"), slotHulls.optString("error"));
        JSONArray slots = slotHulls.getJSONArray("slots");
        for (int index = 0; index < slots.length(); index++) {
            if (slots.getJSONObject(index).getString("slot").equals(slotId)) {
                return slots.getJSONObject(index);
            }
        }
        throw new AssertionError("No slot " + slotId + " in " + slotHulls);
    }

    private static List<String> gatedNodes(JSONObject buildaroundRules) throws Exception {
        List<String> gatedTypeIds = new ArrayList<>();
        JSONArray nodes = buildaroundRules.getJSONArray("nodes");
        for (int index = 0; index < nodes.length(); index++) {
            if (!nodes.getJSONObject(index).isNull("gate")) {
                gatedTypeIds.add(nodes.getJSONObject(index).getString("id"));
            }
        }
        return gatedTypeIds;
    }

    private static List<String> hullIds(JSONArray ships) throws Exception {
        List<String> hullIds = new ArrayList<>();
        for (int index = 0; index < ships.length(); index++) {
            hullIds.add(ships.getJSONObject(index).getString("hullId"));
        }
        return hullIds;
    }
}
