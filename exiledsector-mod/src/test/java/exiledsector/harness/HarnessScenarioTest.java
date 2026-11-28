package exiledsector.harness;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HarnessScenarioTest {

    @Test
    void everyKnownStepParsesIntoItsStepInOrder() throws JSONException {
        HarnessScenario scenario = HarnessScenario.parse("""
                {"steps": [
                  {"step": "wait", "frames": 5, "seconds": 1.5},
                  {"step": "mark", "text": "before"},
                  {"step": "openAtlas"},
                  {"step": "openAtlasTree"},
                  {"step": "openSkillTree", "ship": "2"},
                  {"step": "closeScreen"},
                  {"step": "zoom", "to": 0.25},
                  {"step": "screenshot", "name": "atlas tree"},
                  {"step": "expectScreen", "name": "atlasTree"},
                  {"step": "expectNoErrors"},
                  {"step": "ignoreErrorsSoFar"},
                  {"step": "expectLog", "contains": "[perf]"}
                ]}""");

        List<String> names = scenario.steps().stream().map(HarnessStep::name).toList();
        assertEquals(List.of("wait 5 frames and 1.5 s", "mark before", "openAtlas", "openAtlasTree", "openSkillTree 2", "closeScreen", "zoom 0.25",
                "screenshot atlas_tree", "expectScreen AtlasTreeScreen", "expectNoErrors", "ignoreErrorsSoFar", "expectLog \"[perf]\""), names);
        assertTrue(scenario.quitWhenDone());
        assertEquals(HarnessScenario.DEFAULT_LOG_WAIT_SECONDS + HarnessStep.DEFAULT_TIMEOUT_SECONDS, scenario.steps().get(11).timeoutSeconds());
    }

    @Test
    void simulatorStepsParseWithTheirDefaults() throws JSONException {
        HarnessScenario scenario = HarnessScenario.parse("""
                {"steps": [
                  {"step": "simulate"},
                  {"step": "spawn", "variant": "hound_Standard"},
                  {"step": "spawn", "variant": "wolf_CS", "side": "ally", "count": 2, "distance": 800},
                  {"step": "autopilot"},
                  {"step": "speed", "mult": 3},
                  {"step": "recordStats"},
                  {"step": "recordStats", "ship": "enemy", "name": "target"},
                  {"step": "recordDamage", "seconds": 10, "untilNoEnemies": true},
                  {"step": "endSimulation"}
                ]}""");

        List<String> names = scenario.steps().stream().map(HarnessStep::name).toList();
        assertEquals(List.of("simulate flagship", "spawn 1 hound_Standard for the enemy side", "spawn 2 wolf_CS for the player side", "autopilot on",
                "speed x3.0", "recordStats player as stats_player", "recordStats enemy as target",
                "recordDamage damage for 10.0 combat s or until no enemies are left", "endSimulation"), names);
        assertEquals(SimulateStep.TIMEOUT_SECONDS, scenario.steps().get(0).timeoutSeconds());
        assertEquals(10f * 2f + HarnessStep.DEFAULT_TIMEOUT_SECONDS, scenario.steps().get(7).timeoutSeconds());
    }

    @Test
    void simulatorStepsRejectImpossibleSettings() {
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"spawn\", \"variant\": \"x\", \"side\": \"neutral\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"spawn\", \"variant\": \"x\", \"count\": 0}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"speed\", \"mult\": 0}]}"));
        assertThrows(JSONException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"spawn\"}]}"));
    }

    @Test
    void openSkillTreeDefaultsToTheFlagshipAndTheRunCanStayOpen() throws JSONException {
        HarnessScenario scenario = HarnessScenario.parse("{\"quitWhenDone\": false, \"steps\": [{\"step\": \"openSkillTree\"}]}");

        assertEquals("openSkillTree " + OpenSkillTreeStep.FLAGSHIP, scenario.steps().get(0).name());
        assertFalse(scenario.quitWhenDone());
    }

    @Test
    void aNewGameScenarioKeepsItsChoicesAndSetupSteps() throws JSONException {
        HarnessScenario scenario = HarnessScenario.parse("""
                {"newGame": {"choices": ["nex_NGCDevStart"], "characterName": "Tester"},
                 "steps": [{"step": "addShip", "variant": "eagle_Assault", "count": 2}, {"step": "saveGame"}]}
                """);

        assertEquals(new NewGameSetup(List.of("nex_NGCDevStart"), "Tester"), scenario.newGame());
        assertEquals(List.of("addShip 2 eagle_Assault", "saveGame"), scenario.steps().stream().map(HarnessStep::name).toList());
    }

    @Test
    void fleetSetupStepsParseTheirLoadoutsAndDefaults() throws JSONException {
        HarnessScenario scenario = HarnessScenario.parse("""
                {"steps": [
                  {"step": "addShip", "variant": "astral_Elite", "name": "ISS Aldebaran Rising", "weapons": {"WS 001": "harpoon"},
                   "wings": ["dagger_wing"], "hullMods": ["eccm"], "flagship": true, "replaceFleet": true},
                  {"step": "levelShip", "ship": "0", "level": 15},
                  {"step": "buildTree", "root": "root_midline", "goals": ["expanded_deck_crew", "armor"]},
                  {"step": "readyFleet"},
                  {"step": "readyFleet", "clearCargo": true},
                  {"step": "clearFleets"},
                  {"step": "clearFleets", "radius": 2000}
                ]}""");

        List<String> names = scenario.steps().stream().map(HarnessStep::name).toList();
        assertEquals(List.of("addShip 1 astral_Elite as ISS Aldebaran Rising (flagship)", "levelShip 0 to 15", "buildTree from root_midline toward 2 goals",
                "readyFleet", "readyFleet with cleared cargo", "clearFleets", "clearFleets within 2000"), names);
        AddShipStep.Fitting fitting = new AddShipStep.Fitting(true, Map.of("WS 001", "harpoon"), List.of("dagger_wing"), List.of("eccm"), 44, 0);
        assertEquals(new AddShipStep.Loadout("ISS Aldebaran Rising", fitting, true, true, null), AddShipStep.Loadout.parse(new JSONObject("""
                {"name": "ISS Aldebaran Rising", "strip": true, "weapons": {"WS 001": "harpoon"}, "wings": ["dagger_wing"], "hullMods": ["eccm"],
                 "vents": 44, "capacitors": 0, "flagship": true, "replaceFleet": true}""")));
        assertEquals(AddShipStep.Loadout.STOCK, AddShipStep.Loadout.parse(new JSONObject("{}")));
        assertEquals("sotf_sierra", AddShipStep.Loadout.parse(new JSONObject("{\"captain\": \"sotf_sierra\"}")).captainId());
        assertEquals("addShip 1 sotf_pledge_Base as Voidwretch captained by sotf_sierra", HarnessScenario.parse(
                "{\"steps\": [{\"step\": \"addShip\", \"variant\": \"sotf_pledge_Base\", \"name\": \"Voidwretch\", \"captain\": \"sotf_sierra\"}]}")
                .steps().get(0).name());
        assertFalse(AddShipStep.Fitting.STOCK.customisesVariant());
        assertTrue(AddShipStep.Fitting.parse(new JSONObject("{\"strip\": true}")).customisesVariant());
        assertTrue(AddShipStep.Fitting.parse(new JSONObject("{\"vents\": 0}")).customisesVariant());
    }

    @Test
    void fleetSetupStepsRejectImpossibleSettings() {
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addShip\", \"variant\": \"x\", \"count\": 2, \"flagship\": true}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addShip\", \"variant\": \"x\", \"count\": 2, \"captain\": \"c\"}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addShip\", \"variant\": \"x\", \"flagship\": true, \"captain\": \"c\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"levelShip\", \"level\": 0}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"buildTree\", \"root\": \"r\", \"goals\": []}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"buildTree\", \"root\": \"r\", \"goals\": [\"g\"], \"nodes\": -1}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addItem\", \"item\": \" \"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addSchematic\", \"tier\": \"golden\"}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addSchematic\", \"tier\": \"standard\", \"count\": 0}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"readyFleet\", \"suppliesShare\": 2}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"clearFleets\", \"radius\": -1}]}"));
    }

    @Test
    void showcaseSetupStepsParseTheirOptionsAndDefaults() throws JSONException {
        HarnessScenario scenario = HarnessScenario.parse("""
                {"steps": [
                  {"step": "addItem", "item": "armor_plate"},
                  {"step": "addItem", "item": "star_chart", "count": 3, "seed": 7, "modifiers": 4},
                  {"step": "addSpecial", "item": "exiledSector_reforge_cipher"},
                  {"step": "addSpecial", "item": "exiledSector_augmentation_nanoswarm", "count": 5},
                  {"step": "growAtlas", "systems": 40, "identifyOfficers": true},
                  {"step": "growAtlas", "tier": 3},
                  {"step": "visitColony"},
                  {"step": "visitNearest", "type": "equipment_cache"},
                  {"step": "console", "command": "  ExiledSectorShowcaseLoot   spawn "},
                  {"step": "console", "command": "ExiledSectorShowcaseLoot"},
                  {"step": "aimAtlas"},
                  {"step": "officerTurns", "turns": 3, "moves": 3, "skirmish": true},
                  {"step": "officerTurns"},
                  {"step": "dressOfficers", "scars": [3, 5], "rewards": 4},
                  {"step": "dumpUi"}
                ]}""");

        List<String> names = scenario.steps().stream().map(HarnessStep::name).toList();
        assertEquals(List.of("addItem armor_plate", "addItem star_chart x3 with 4 modifiers", "addSpecial exiledSector_reforge_cipher x1",
                "addSpecial exiledSector_augmentation_nanoswarm x5", "growAtlas by 40 systems at tier 1, identifying every officer", "growAtlas by 0 systems at tier 3",
                "visitColony", "visitNearest entity:equipment_cache", "console ExiledSectorShowcaseLoot spawn", "console ExiledSectorShowcaseLoot", "aimAtlas at the frontier",
                "officerTurns 3, the last moving at least 3 officers, ending with a declared skirmish", "officerTurns 1", "dressOfficers with 3-5 scars and 4 rewards", "dumpUi"), names);
    }

    @Test
    void aCountBelowOneNamesTheStepAndTheValueItGot() {
        IllegalArgumentException noCargo = assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addCargo\", \"commodity\": \"metals\", \"amount\": 0}]}"));
        IllegalArgumentException noLevel = assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"levelShip\", \"level\": -2}]}"));

        assertEquals("addCargo needs an amount of at least 1, not 0", noCargo.getMessage());
        assertEquals("levelShip needs a level of at least 1, not -2", noLevel.getMessage());
    }

    @Test
    void showcaseSetupStepsRejectImpossibleSettings() {
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addItem\", \"item\": \"star_chart\", \"modifiers\": -2}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addItem\", \"item\": \"star_chart\", \"count\": 0}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addSpecial\", \"item\": \" \"}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addSpecial\", \"item\": \"exiledSector_reforge_cipher\", \"count\": 0}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"growAtlas\", \"systems\": -1}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"visitNearest\", \"type\": \" \"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"console\", \"command\": \" \"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"growAtlas\", \"tier\": 0}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"officerTurns\", \"turns\": 0}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"officerTurns\", \"moves\": -1}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"dressOfficers\", \"scars\": [5, 3], \"rewards\": 3}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"dressOfficers\", \"scars\": [3], \"rewards\": 3}]}"));
    }

    @Test
    void campaignMovementStepsParseTheirTargets() throws JSONException {
        HarnessScenario scenario = HarnessScenario.parse("""
                {"steps": [
                  {"step": "moveFleet", "to": "picketGap:outside", "teleport": true},
                  {"step": "moveFleet", "to": "entity:exiledSector_chart_listening_post", "slow": true, "seconds": 4, "arrive": false},
                  {"step": "transponder", "on": false},
                  {"step": "destroyFleet", "target": "fleet:Supply Convoy"},
                  {"step": "surveyPlanets"},
                  {"step": "closeDialog"},
                  {"step": "campaignZoom"},
                  {"step": "campaignZoom", "to": 1.5},
                  {"step": "openCoreTab", "tab": "outposts"},
                  {"step": "visitNearest", "target": "boltHole"},
                  {"step": "moveMouse", "to": "fleet:Supply Convoy"}
                ]}""");

        List<String> names = scenario.steps().stream().map(HarnessStep::name).toList();
        assertEquals(List.of("moveFleet to picketGap:outside", "moveFleet flying to entity:exiledSector_chart_listening_post for 4.0 s", "transponder off",
                "destroyFleet fleet:Supply Convoy", "surveyPlanets", "closeDialog", "campaignZoom to the farthest", "campaignZoom to 1.5", "openCoreTab outposts", "visitNearest boltHole", "moveMouse to fleet:Supply Convoy over 0.0 s"), names);
    }

    @Test
    void ruleDialogStepsParseTheirTriggerKeyAndValue() throws JSONException {
        HarnessScenario scenario = HarnessScenario.parse("""
                {"steps": [
                  {"step": "openRuleDialog", "trigger": "SierraConvOpen"},
                  {"step": "setMemory", "key": "$global.sotf_timeWithSierra", "value": 200},
                  {"step": "setMemory", "key": "$global.exiledSector_sierraTinkeredPledge", "value": false}
                ]}""");

        List<String> names = scenario.steps().stream().map(HarnessStep::name).toList();
        assertEquals(List.of("openRuleDialog SierraConvOpen", "setMemory $sotf_timeWithSierra = 200.0", "setMemory $exiledSector_sierraTinkeredPledge = false"), names);
    }

    @Test
    void ruleDialogStepsRejectMissingTriggersAndNonGlobalKeys() {
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"openRuleDialog\", \"trigger\": \" \"}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"setMemory\", \"key\": \"$player.flag\", \"value\": true}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"setMemory\", \"key\": \"$global.flag\", \"value\": [1]}]}"));
    }

    @Test
    void dialogOptionNumbersAreIgnoredWhenMatchingButtonText() {
        assertEquals("Anything on your mind?", ScreenTargets.unnumbered("2. Anything on your mind?"));
        assertEquals("Close", ScreenTargets.unnumbered("Close"));
    }

    @Test
    void campaignMovementStepsRejectUnknownTargets() {
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveFleet\", \"to\": \"somewhere\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveFleet\", \"to\": \"fleet: \"}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveFleet\", \"to\": \"boltHole\", \"distance\": -1}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"destroyFleet\", \"target\": \"entity:cargo_pods\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"visitNearest\", \"target\": \"nowhere\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"campaignZoom\", \"to\": -1}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"openCoreTab\", \"tab\": \"command\"}]}"));
    }

    @Test
    void mouseStepsParseTheirTargetsAndDefaults() throws JSONException {
        HarnessScenario scenario = HarnessScenario.parse("""
                {"steps": [
                  {"step": "openRefit", "ship": "ISS Tereshkova III"},
                  {"step": "moveMouse", "to": "skillTreeButton", "seconds": 0.8},
                  {"step": "moveMouse", "to": "node:root_high_tech"},
                  {"step": "moveMouse", "to": "1250, 420.5", "seconds": 1},
                  {"step": "click"},
                  {"step": "click", "ctrl": true},
                  {"step": "click", "button": "right"},
                  {"step": "click", "ctrl": true, "shift": true},
                  {"step": "moveMouse", "to": "item:wormhole_anchor_hegemony"},
                  {"step": "moveMouse", "to": "hullItemsButton"},
                  {"step": "moveMouse", "to": "section:armor_plating"},
                  {"step": "moveMouse", "to": "schematic:standard"},
                  {"step": "moveMouse", "to": "button:Apply"},
                  {"step": "moveMouse", "to": "panel:IconTileCell#2"},
                  {"step": "moveMouse", "to": "atlasSystem:1"},
                  {"step": "moveMouse", "to": "atlasTerritory:3"},
                  {"step": "moveMouse", "to": "officer:2"},
                  {"step": "moveMouse", "to": "battleMark:1"},
                  {"step": "moveMouse", "to": "atlasNode:12"},
                  {"step": "moveMouse", "to": "volume:melodic"},
                  {"step": "drag", "to": "300,500", "seconds": 1.5},
                  {"step": "drag", "to": "centre", "button": "right"},
                  {"step": "scroll", "notches": 12, "seconds": 3},
                  {"step": "scroll", "direction": "in"}
                ]}""");

        List<String> names = scenario.steps().stream().map(HarnessStep::name).toList();
        assertEquals(List.of("openRefit ISS Tereshkova III", "moveMouse to skillTreeButton over 0.8 s", "moveMouse to node:root_high_tech over 0.0 s",
                "moveMouse to 1250, 420.5 over 1.0 s", "click", "ctrl-click", "click right", "ctrl-shift-click",
                "moveMouse to item:wormhole_anchor_hegemony over 0.0 s", "moveMouse to hullItemsButton over 0.0 s",
                "moveMouse to section:armor_plating over 0.0 s", "moveMouse to schematic:standard over 0.0 s", "moveMouse to button:Apply over 0.0 s",
                "moveMouse to panel:IconTileCell#2 over 0.0 s", "moveMouse to atlasSystem:1 over 0.0 s", "moveMouse to atlasTerritory:3 over 0.0 s", "moveMouse to officer:2 over 0.0 s", "moveMouse to battleMark:1 over 0.0 s", "moveMouse to atlasNode:12 over 0.0 s", "moveMouse to volume:melodic over 0.0 s", "drag to 300,500 over 1.5 s", "right-drag to centre over 0.0 s","scroll out 12 notches over 3.0 s", "scroll in 1 notches over 0.0 s"), names);
    }

    @Test
    void mouseStepsRejectUnknownTargetsAndDirections() {
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"somewhere\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"12,ab\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"schematic:golden\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"button:\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"panel:IconTileCell#0\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"atlasSystem:0\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"atlasTerritory:x\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"officer:0\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"battleMark:\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"atlasNode:first\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"volume:\"}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"moveMouse\", \"to\": \"centre\", \"seconds\": -1}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"scroll\", \"direction\": \"up\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"scroll\", \"notches\": 0}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"click\", \"button\": \"middle\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"key\", \"key\": \"F13\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"key\", \"key\": \"ctrl\"}]}"));
    }

    @Test
    void expectPhasedNamesItsShipStateAndWindow() throws JSONException {
        HarnessScenario scenario = HarnessScenario.parse("""
                {"steps": [{"step": "expectPhased"}, {"step": "expectPhased", "ship": "afflictor", "phased": false, "seconds": 1}]}""");

        assertEquals(List.of("expectPhased player phased for 2.0 s", "expectPhased afflictor not phased for 1.0 s"),
                scenario.steps().stream().map(HarnessStep::name).toList());
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"expectPhased\", \"seconds\": 0}]}"));
    }

    @Test
    void keyStepsNameFunctionKeysLettersAndNamedKeys() throws JSONException {
        assertEquals("key F1", HarnessScenario.parse("{\"steps\": [{\"step\": \"key\", \"key\": \"f1\"}]}").steps().get(0).name());
        assertEquals(112, KeyStep.keyCode("F1"));
        assertEquals(123, KeyStep.keyCode("F12"));
        assertEquals(65, KeyStep.keyCode("A"));
        assertEquals(27, KeyStep.keyCode("ESCAPE"));
    }

    @Test
    void theMouseCalibrationMapsRobotPointsOntoWindowPixels() {
        HarnessMouse.Calibration calibration = HarnessMouse.Calibration.between(1000, 600, 300f, 200f, 1200, 800, 600f, 500f);

        assertEquals(1.5f, calibration.scaleX());
        assertEquals(1000, calibration.robotX(300f));
        assertEquals(1100, calibration.robotX(450f));
        assertEquals(700, calibration.robotY(350f));
        assertNull(HarnessMouse.Calibration.between(1000, 600, 300f, 200f, 1200, 800, 300f, 500f));
    }

    @Test
    void aNewGameDefaultsToTheVanillaDevStartAndASaveScenarioHasNone() throws JSONException {
        HarnessScenario newGame = HarnessScenario.parse("{\"newGame\": {}, \"steps\": []}");
        HarnessScenario loadSave = HarnessScenario.parse("{\"steps\": []}");

        assertEquals(new NewGameSetup(NewGameSetup.DEFAULT_CHOICES, NewGameSetup.DEFAULT_CHARACTER_NAME), newGame.newGame());
        assertNull(loadSave.newGame());
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"newGame\": {\"choices\": []}, \"steps\": []}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"addShip\", \"variant\": \"x\", \"count\": 0}]}"));
    }

    @Test
    void thePhasePullStepsParseWithTheirDefaults() throws JSONException {
        HarnessScenario scenario = HarnessScenario.parse("""
                {"steps": [
                  {"step": "foundColony", "nearHypershunt": true, "industries": ["exiledSector_phase_displacement_gate"], "supply": {"volatiles": 10}},
                  {"step": "foundColony", "size": 6},
                  {"step": "addCargo", "commodity": "fuel", "amount": 1500},
                  {"step": "openChart"},
                  {"step": "openChart", "seed": 7},
                  {"step": "lockPhasePlanet"},
                  {"step": "defeatChartBoss"},
                  {"step": "leaveChart"},
                  {"step": "passDays", "days": 60},
                  {"step": "passDays", "days": 2.5, "speed": 10},
                  {"step": "expectPhasePull"},
                  {"step": "expectPhasePull", "name": "halfway"},
                  {"step": "expectPhasedPlanet"}
                ]}""");

        assertEquals(List.of("foundColony size 4 near a hypershunt", "foundColony size 6", "addCargo 1500 fuel", "openChart seed 1", "openChart seed 7", "lockPhasePlanet",
                "defeatChartBoss", "leaveChart", "passDays 60.0 at x50", "passDays 2.5 at x10", "expectPhasePull phasePull", "expectPhasePull halfway",
                "expectPhasedPlanet"), scenario.steps().stream().map(HarnessStep::name).toList());
        assertTrue(scenario.steps().get(8).timeoutSeconds() > HarnessStep.DEFAULT_TIMEOUT_SECONDS);
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"foundColony\", \"size\": 2}]}"));
        assertThrows(IllegalArgumentException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"passDays\", \"days\": 0}]}"));
        assertThrows(JSONException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"passDays\"}]}"));
    }

    @Test
    void anUnknownStepNamesTheKnownOnes() {
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"openEverything\"}]}"));

        assertTrue(thrown.getMessage().contains("openEverything"));
        assertTrue(thrown.getMessage().contains(HarnessScenario.KNOWN_STEPS));
    }

    @Test
    void aStepMissingItsRequiredFieldIsRejected() {
        assertThrows(JSONException.class, () -> HarnessScenario.parse("{\"steps\": [{\"step\": \"zoom\"}]}"));
        assertThrows(JSONException.class, () -> HarnessScenario.parse("{\"steps\": [{\"wait\": 3}]}"));
    }

    @Test
    void errorChecksInOneScenarioShareTheirCursor() throws Throwable {
        HarnessScenario scenario = HarnessScenario.parse("{\"steps\": [{\"step\": \"ignoreErrorsSoFar\"}, {\"step\": \"expectNoErrors\"}]}");
        HarnessLog log = new HarnessLog();
        log.doAppend(HarnessLogTest.event(org.apache.log4j.Level.ERROR, "loading broke"));
        StepContext context = HarnessStepsTest.context(log, 0, 0f);

        assertTrue(scenario.steps().get(0).advance(context).passed());
        StepOutcome afterIgnoring = scenario.steps().get(1).advance(context);

        assertInstanceOf(ErrorCheckStep.class, scenario.steps().get(1));
        assertTrue(afterIgnoring.passed(), afterIgnoring.detail());
    }
}
