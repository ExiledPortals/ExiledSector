package exiledsector.harness;

import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HarnessScenarioTest {

    /*
     * @sps harness.named
     * @what Build an independent check of a valid step and its displayed name.
     * @params json - One step object in scenario JSON.
     * @params expected - Exact name including resolved defaults.
     * @returns A check that reports the original input on parse or name failure.
     * @sideEffects none
     */
    private static Executable named(String json, String expected) {
        return () -> assertEquals(expected, assertDoesNotThrow(() -> step(json).name(), json), json);
    }

    /*
     * @sps harness.invalid
     * @what Check that a complete step with invalid values fails argument validation.
     * @params json - One invalid step object.
     * @returns A deferred assertion that identifies the offending input.
     * @sideEffects none
     */
    private static Executable invalid(String json) {
        return () -> assertThrows(IllegalArgumentException.class, () -> step(json), json);
    }

    /*
     * @sps harness.screens
     * @what Check overlay, screenshot, console and log step names and reject blank commands.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void screenAndLogStepsNameTheirTargets() {
        assertAll(
                named("{\"step\": \"wait\", \"frames\": 5, \"seconds\": 1.5}", "wait 5 frames and 1.5 s"),
                named("{\"step\": \"mark\", \"text\": \"before\"}", "mark before"),
                named("{\"step\": \"openAtlas\"}", "openAtlas"),
                named("{\"step\": \"openAtlasTree\"}", "openAtlasTree"),
                named("{\"step\": \"openSkillTree\", \"ship\": \"2\"}", "openSkillTree 2"),
                named("{\"step\": \"closeScreen\"}", "closeScreen"),
                named("{\"step\": \"zoom\", \"to\": 0.25}", "zoom 0.25"),
                named("{\"step\": \"screenshot\", \"name\": \"atlas tree\"}", "screenshot atlas_tree"),
                named("{\"step\": \"expectScreen\", \"name\": \"atlasTree\"}", "expectScreen AtlasTreeScreen"),
                named("{\"step\": \"expectNoErrors\"}", "expectNoErrors"),
                named("{\"step\": \"ignoreErrorsSoFar\"}", "ignoreErrorsSoFar"),
                named("{\"step\": \"expectLog\", \"contains\": \"[perf]\"}", "expectLog \"[perf]\""),
                named("{\"step\": \"console\", \"command\": \"  ExiledSectorShowcaseLoot   spawn \"}", "console ExiledSectorShowcaseLoot spawn"),
                named("{\"step\": \"console\", \"command\": \"ExiledSectorShowcaseLoot\"}", "console ExiledSectorShowcaseLoot"),
                named("{\"step\": \"dumpUi\"}", "dumpUi"),
                named("{\"step\": \"openRefit\", \"ship\": \"ISS Tereshkova III\"}", "openRefit ISS Tereshkova III"),
                named("{\"step\": \"openSkillTree\"}", "openSkillTree " + ShipSelector.FLAGSHIP),
                invalid("{\"step\": \"console\", \"command\": \" \"}"));
    }

    /*
     * @sps harness.combat
     * @what Verify combat defaults and overrides and reject invalid sides, counts and durations.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void combatStepsDescribeShipsAndRecordingWindows() {
        assertAll(
                named("{\"step\": \"simulate\"}", "simulate flagship"),
                named("{\"step\": \"spawn\", \"variant\": \"hound_Standard\"}", "spawn 1 hound_Standard for the enemy side"),
                named("{\"step\": \"spawn\", \"variant\": \"wolf_CS\", \"side\": \"ally\", \"count\": 2, \"distance\": 800}", "spawn 2 wolf_CS for the player side"),
                named("{\"step\": \"autopilot\"}", "autopilot on"),
                named("{\"step\": \"speed\", \"mult\": 3}", "speed x3.0"),
                named("{\"step\": \"recordStats\"}", "recordStats player as stats_player"),
                named("{\"step\": \"recordStats\", \"ship\": \"enemy\", \"name\": \"target\"}", "recordStats enemy as target"),
                named("{\"step\": \"recordDamage\", \"seconds\": 10, \"untilNoEnemies\": true}", "recordDamage damage for 10.0 combat s or until no enemies are left"),
                named("{\"step\": \"endSimulation\"}", "endSimulation"),
                named("{\"step\": \"expectPhased\"}", "expectPhased player phased for 2.0 s"),
                named("{\"step\": \"expectPhased\", \"ship\": \"afflictor\", \"phased\": false, \"seconds\": 1}", "expectPhased afflictor not phased for 1.0 s"),
                named("{\"step\": \"recordHelixBeams\"}", "recordHelixBeams helixBeams on player for 20.0 combat s"),
                named("{\"step\": \"recordHelixBeams\", \"ship\": \"enemy\", \"name\": \"burst\", \"seconds\": 8, \"splitDrones\": 2}", "recordHelixBeams burst on enemy for 8.0 combat s"),
                invalid("{\"step\": \"spawn\", \"variant\": \"x\", \"side\": \"neutral\"}"),
                invalid("{\"step\": \"spawn\", \"variant\": \"x\", \"count\": 0}"),
                invalid("{\"step\": \"speed\", \"mult\": 0}"),
                invalid("{\"step\": \"expectPhased\", \"seconds\": 0}"),
                invalid("{\"step\": \"recordHelixBeams\", \"seconds\": 0}"));
    }

    /*
     * @sps harness.fleet
     * @what Verify ship selection, loadouts and tree goals, including mutually exclusive addShip options.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void fleetSetupChecksShipsAndTreeGoals() {
        assertAll(
                named("{\"step\": \"addShip\", \"variant\": \"astral_Elite\", \"name\": \"ISS Aldebaran Rising\", \"weapons\": {\"WS 001\": \"harpoon\"}, \"wings\": [\"dagger_wing\"], \"hullMods\": [\"eccm\"], \"flagship\": true, \"replaceFleet\": true}", "addShip 1 astral_Elite as ISS Aldebaran Rising (flagship)"),
                named("{\"step\": \"levelShip\", \"ship\": \"0\", \"level\": 15}", "levelShip 0 to 15"),
                named("{\"step\": \"buildTree\", \"root\": \"root_midline\", \"goals\": [\"expanded_deck_crew\", \"armor\"]}", "buildTree from root_midline toward 2 goals"),
                named("{\"step\": \"readyFleet\"}", "readyFleet"),
                named("{\"step\": \"readyFleet\", \"clearCargo\": true}", "readyFleet with cleared cargo"),
                named("{\"step\": \"clearFleets\"}", "clearFleets"),
                named("{\"step\": \"clearFleets\", \"radius\": 2000}", "clearFleets within 2000"),
                named("{\"step\": \"addShip\", \"variant\": \"sotf_pledge_Base\", \"name\": \"Voidwretch\", \"captain\": \"sotf_sierra\"}", "addShip 1 sotf_pledge_Base as Voidwretch captained by sotf_sierra"),
                named("{\"step\": \"grantNodes\", \"nodes\": [\"split_optics_1\", \"lions_gaze_1\"]}", "grantNodes [split_optics_1, lions_gaze_1] to " + ShipSelector.FLAGSHIP),
                invalid("{\"step\": \"addShip\", \"variant\": \"x\", \"count\": 2, \"flagship\": true}"),
                invalid("{\"step\": \"addShip\", \"variant\": \"x\", \"count\": 2, \"captain\": \"c\"}"),
                invalid("{\"step\": \"addShip\", \"variant\": \"x\", \"flagship\": true, \"captain\": \"c\"}"),
                invalid("{\"step\": \"levelShip\", \"level\": 0}"),
                invalid("{\"step\": \"buildTree\", \"root\": \"r\", \"goals\": []}"),
                invalid("{\"step\": \"buildTree\", \"root\": \"r\", \"goals\": [\"g\"], \"nodes\": -1}"),
                invalid("{\"step\": \"readyFleet\", \"suppliesShare\": 2}"),
                invalid("{\"step\": \"clearFleets\", \"radius\": -1}"),
                invalid("{\"step\": \"grantNodes\", \"nodes\": []}"),
                invalid("{\"step\": \"addShip\", \"variant\": \"x\", \"count\": 0}"));
    }

    /*
     * @sps harness.cargo
     * @what Check cargo defaults and reject invalid item identifiers, modifier counts and schematic tiers.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void cargoStepsCheckItemsCountsAndTiers() {
        assertAll(
                named("{\"step\": \"addItem\", \"item\": \"armor_plate\"}", "addItem armor_plate"),
                named("{\"step\": \"addItem\", \"item\": \"star_chart\", \"count\": 3, \"seed\": 7, \"modifiers\": 4}", "addItem star_chart x3 with 4 modifiers"),
                named("{\"step\": \"addSpecial\", \"item\": \"exiledSector_reforge_cipher\"}", "addSpecial exiledSector_reforge_cipher x1"),
                named("{\"step\": \"addSpecial\", \"item\": \"exiledSector_augmentation_nanoswarm\", \"count\": 5}", "addSpecial exiledSector_augmentation_nanoswarm x5"),
                named("{\"step\": \"addCargo\", \"commodity\": \"fuel\", \"amount\": 1500}", "addCargo 1500 fuel"),
                invalid("{\"step\": \"addItem\", \"item\": \" \"}"),
                invalid("{\"step\": \"addSchematic\", \"tier\": \"golden\"}"),
                invalid("{\"step\": \"addSchematic\", \"tier\": \"standard\", \"count\": 0}"),
                invalid("{\"step\": \"addItem\", \"item\": \"star_chart\", \"modifiers\": -2}"),
                invalid("{\"step\": \"addItem\", \"item\": \"star_chart\", \"count\": 0}"),
                invalid("{\"step\": \"addSpecial\", \"item\": \" \"}"),
                invalid("{\"step\": \"addSpecial\", \"item\": \"exiledSector_reforge_cipher\", \"count\": 0}"));
    }

    /*
     * @sps harness.officers
     * @what Check Atlas growth and officer actions with default, explicit and invalid bounds.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void atlasStepsCheckGrowthAndOfficerRanges() {
        assertAll(
                named("{\"step\": \"growAtlas\", \"systems\": 40, \"identifyOfficers\": true}", "growAtlas by 40 systems at tier 1, identifying every officer"),
                named("{\"step\": \"growAtlas\", \"tier\": 3}", "growAtlas by 0 systems at tier 3"),
                named("{\"step\": \"aimAtlas\"}", "aimAtlas at the frontier"),
                named("{\"step\": \"officerTurns\", \"turns\": 3, \"moves\": 3, \"skirmish\": true}", "officerTurns 3, the last moving at least 3 officers, ending with a declared skirmish"),
                named("{\"step\": \"officerTurns\"}", "officerTurns 1"),
                named("{\"step\": \"dressOfficers\", \"scars\": [3, 5], \"rewards\": 4}", "dressOfficers with 3-5 scars and 4 rewards"),
                invalid("{\"step\": \"growAtlas\", \"systems\": -1}"),
                invalid("{\"step\": \"growAtlas\", \"tier\": 0}"),
                invalid("{\"step\": \"officerTurns\", \"turns\": 0}"),
                invalid("{\"step\": \"officerTurns\", \"moves\": -1}"),
                invalid("{\"step\": \"dressOfficers\", \"scars\": [5, 3], \"rewards\": 3}"),
                invalid("{\"step\": \"dressOfficers\", \"scars\": [3], \"rewards\": 3}"));
    }

    /*
     * @sps harness.campaign
     * @what Check destinations, interaction targets and travel options for campaign navigation.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void fleetStepsCheckDestinationsAndTravelOptions() {
        assertAll(
                named("{\"step\": \"visitNearest\", \"type\": \"equipment_cache\"}", "visitNearest entity:equipment_cache"),
                named("{\"step\": \"moveFleet\", \"to\": \"picketGap:outside\", \"teleport\": true}", "moveFleet to picketGap:outside"),
                named("{\"step\": \"moveFleet\", \"to\": \"entity:exiledSector_chart_listening_post\", \"slow\": true, \"seconds\": 4, \"arrive\": false}", "moveFleet flying to entity:exiledSector_chart_listening_post for 4.0 s"),
                named("{\"step\": \"transponder\", \"on\": false}", "transponder off"),
                named("{\"step\": \"destroyFleet\", \"target\": \"fleet:Supply Convoy\"}", "destroyFleet fleet:Supply Convoy"),
                named("{\"step\": \"surveyPlanets\"}", "surveyPlanets"),
                named("{\"step\": \"campaignZoom\"}", "campaignZoom to the farthest"),
                named("{\"step\": \"campaignZoom\", \"to\": 1.5}", "campaignZoom to 1.5"),
                named("{\"step\": \"visitNearest\", \"target\": \"boltHole\"}", "visitNearest boltHole"),
                invalid("{\"step\": \"visitNearest\", \"type\": \" \"}"),
                invalid("{\"step\": \"moveFleet\", \"to\": \"somewhere\"}"),
                invalid("{\"step\": \"moveFleet\", \"to\": \"fleet: \"}"),
                invalid("{\"step\": \"moveFleet\", \"to\": \"boltHole\", \"distance\": -1}"),
                invalid("{\"step\": \"destroyFleet\", \"target\": \"entity:cargo_pods\"}"),
                invalid("{\"step\": \"visitNearest\", \"target\": \"nowhere\"}"),
                invalid("{\"step\": \"campaignZoom\", \"to\": -1}"));
    }

    /*
     * @sps harness.interaction
     * @what Check colony parameters, tab selection, rule dialog triggers and memory writes.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void interactionStepsCheckColonySettingsDialogsAndMemoryScope() {
        assertAll(
                named("{\"step\": \"visitColony\"}", "visitColony"),
                named("{\"step\": \"closeDialog\"}", "closeDialog"),
                named("{\"step\": \"openCoreTab\", \"tab\": \"outposts\"}", "openCoreTab outposts"),
                named("{\"step\": \"openRuleDialog\", \"trigger\": \"SierraConvOpen\"}", "openRuleDialog SierraConvOpen"),
                named("{\"step\": \"setMemory\", \"key\": \"$global.sotf_timeWithSierra\", \"value\": 200}", "setMemory $sotf_timeWithSierra = 200.0"),
                named("{\"step\": \"setMemory\", \"key\": \"$global.exiledSector_sierraTinkeredPledge\", \"value\": false}", "setMemory $exiledSector_sierraTinkeredPledge = false"),
                named("{\"step\": \"foundColony\", \"nearHypershunt\": true, \"industries\": [\"exiledSector_phase_displacement_gate\"], \"supply\": {\"volatiles\": 10}}", "foundColony size 4 near a hypershunt"),
                named("{\"step\": \"foundColony\", \"size\": 6}", "foundColony size 6"),
                invalid("{\"step\": \"openCoreTab\", \"tab\": \"command\"}"),
                invalid("{\"step\": \"openRuleDialog\", \"trigger\": \" \"}"),
                invalid("{\"step\": \"setMemory\", \"key\": \"$player.flag\", \"value\": true}"),
                invalid("{\"step\": \"setMemory\", \"key\": \"$global.flag\", \"value\": [1]}"),
                invalid("{\"step\": \"foundColony\", \"size\": 2}"));
    }

    /*
     * @sps harness.controls
     * @what Check pointer timing, click modifiers, dragging, scrolling and keyboard shortcuts.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void inputStepsCheckButtonsKeysAndTiming() {
        assertAll(
                named("{\"step\": \"moveMouse\", \"to\": \"skillTreeButton\", \"seconds\": 0.8}", "moveMouse to skillTreeButton over 0.8 s"),
                named("{\"step\": \"moveMouse\", \"to\": \"1250, 420.5\", \"seconds\": 1}", "moveMouse to 1250, 420.5 over 1.0 s"),
                named("{\"step\": \"click\"}", "click"),
                named("{\"step\": \"click\", \"ctrl\": true}", "ctrl-click"),
                named("{\"step\": \"click\", \"button\": \"right\"}", "click right"),
                named("{\"step\": \"click\", \"ctrl\": true, \"shift\": true}", "ctrl-shift-click"),
                named("{\"step\": \"drag\", \"to\": \"300,500\", \"seconds\": 1.5}", "drag to 300,500 over 1.5 s"),
                named("{\"step\": \"drag\", \"to\": \"centre\", \"button\": \"right\"}", "right-drag to centre over 0.0 s"),
                named("{\"step\": \"scroll\", \"notches\": 12, \"seconds\": 3}", "scroll out 12 notches over 3.0 s"),
                named("{\"step\": \"scroll\", \"direction\": \"in\"}", "scroll in 1 notches over 0.0 s"),
                named("{\"step\": \"key\", \"key\": \"f1\"}", "key F1"),
                invalid("{\"step\": \"moveMouse\", \"to\": \"centre\", \"seconds\": -1}"),
                invalid("{\"step\": \"scroll\", \"direction\": \"up\"}"),
                invalid("{\"step\": \"scroll\", \"notches\": 0}"),
                invalid("{\"step\": \"click\", \"button\": \"middle\"}"),
                invalid("{\"step\": \"key\", \"key\": \"F13\"}"),
                invalid("{\"step\": \"key\", \"key\": \"ctrl\"}"));
    }

    /*
     * @sps harness.charts
     * @what Check chart commands, day advancement and phase expectations, including their defaults.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void chartStepsDescribeSeedTimeAndPhaseExpectations() {
        assertAll(
                named("{\"step\": \"openChart\"}", "openChart seed 1"),
                named("{\"step\": \"openChart\", \"seed\": 7}", "openChart seed 7"),
                named("{\"step\": \"lockPhasePlanet\"}", "lockPhasePlanet"),
                named("{\"step\": \"defeatChartBoss\"}", "defeatChartBoss"),
                named("{\"step\": \"leaveChart\"}", "leaveChart"),
                named("{\"step\": \"passDays\", \"days\": 60}", "passDays 60.0 at x50"),
                named("{\"step\": \"passDays\", \"days\": 2.5, \"speed\": 10}", "passDays 2.5 at x10"),
                named("{\"step\": \"expectPhasePull\"}", "expectPhasePull phasePull"),
                named("{\"step\": \"expectPhasePull\", \"name\": \"halfway\"}", "expectPhasePull halfway"),
                named("{\"step\": \"expectPhasedPlanet\"}", "expectPhasedPlanet"),
                invalid("{\"step\": \"passDays\", \"days\": 0}"));
    }

    /*
     * @sps harness.targets
     * @what Check representative named targets and the default movement duration.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void mouseTargetsKeepTheirNamesAndDefaultToInstantMovement() {
        assertAll(Stream.of(
                "fleet:Supply Convoy", "node:root_high_tech", "item:wormhole_anchor_hegemony", "hullItemsButton",
                "section:armor_plating", "schematic:standard", "button:Apply", "panel:IconTileCell#2",
                "atlasSystem:1", "atlasTerritory:3", "officer:2", "battleMark:1",
                "atlasNode:12", "volume:melodic")
                .map(to -> named("{\"step\": \"moveMouse\", \"to\": \"" + to + "\"}", "moveMouse to " + to + " over 0.0 s")));
    }

    /*
     * @sps harness.invalid-targets
     * @what Reject invalid coordinates, selectors, indices and empty selector arguments.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void mouseTargetsRejectUnknownNamesAndMalformedSelectors() {
        assertAll(Stream.of(
                "somewhere", "12,ab", "schematic:golden", "button:", "panel:IconTileCell#0",
                "atlasSystem:0", "atlasTerritory:x", "officer:0", "battleMark:", "atlasNode:first",
                "volume:")
                .map(to -> invalid("{\"step\": \"moveMouse\", \"to\": \"" + to + "\"}")));
    }

    /*
     * @sps harness.missing-fields
     * @what Distinguish missing JSON fields from invalid values of present fields.
     * @params none
     * @sideEffects Parses isolated in-memory scenarios.
     */
    @Test
    void missingRequiredStepFieldsAreJsonErrors() {
        assertAll(Stream.of(
                "{\"step\": \"spawn\"}",
                "{\"step\": \"grantNodes\"}",
                "{\"step\": \"passDays\"}",
                "{\"step\": \"zoom\"}",
                "{\"wait\": 3}")
                .map(json -> () -> assertThrows(JSONException.class, () -> step(json), json)));
    }

    private static HarnessStep step(String stepJson) throws JSONException {
        return parse("{\"steps\": [" + stepJson + "]}").steps().get(0);
    }

    private static HarnessScenario parse(String scenarioText) throws JSONException {
        return HarnessScenario.parse(scenarioText, new SuiteCase.Filter(null, null, null, null), modId -> true);
    }
}
