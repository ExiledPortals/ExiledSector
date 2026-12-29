package exiledsector.harness;

import exiledsector.ProjectFiles;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HarnessScenarioTest {

    static Stream<Arguments> parsedSteps() {
        return Stream.of(
                Arguments.of("{\"step\": \"wait\", \"frames\": 5, \"seconds\": 1.5}", "wait 5 frames and 1.5 s"),
                Arguments.of("{\"step\": \"mark\", \"text\": \"before\"}", "mark before"),
                Arguments.of("{\"step\": \"openAtlas\"}", "openAtlas"),
                Arguments.of("{\"step\": \"openAtlasTree\"}", "openAtlasTree"),
                Arguments.of("{\"step\": \"openSkillTree\", \"ship\": \"2\"}", "openSkillTree 2"),
                Arguments.of("{\"step\": \"closeScreen\"}", "closeScreen"),
                Arguments.of("{\"step\": \"zoom\", \"to\": 0.25}", "zoom 0.25"),
                Arguments.of("{\"step\": \"screenshot\", \"name\": \"atlas tree\"}", "screenshot atlas_tree"),
                Arguments.of("{\"step\": \"expectScreen\", \"name\": \"atlasTree\"}", "expectScreen AtlasTreeScreen"),
                Arguments.of("{\"step\": \"expectNoErrors\"}", "expectNoErrors"),
                Arguments.of("{\"step\": \"ignoreErrorsSoFar\"}", "ignoreErrorsSoFar"),
                Arguments.of("{\"step\": \"expectLog\", \"contains\": \"[perf]\"}", "expectLog \"[perf]\""),
                Arguments.of("{\"step\": \"simulate\"}", "simulate flagship"),
                Arguments.of("{\"step\": \"spawn\", \"variant\": \"hound_Standard\"}", "spawn 1 hound_Standard for the enemy side"),
                Arguments.of("{\"step\": \"spawn\", \"variant\": \"wolf_CS\", \"side\": \"ally\", \"count\": 2, \"distance\": 800}", "spawn 2 wolf_CS for the player side"),
                Arguments.of("{\"step\": \"autopilot\"}", "autopilot on"),
                Arguments.of("{\"step\": \"speed\", \"mult\": 3}", "speed x3.0"),
                Arguments.of("{\"step\": \"speed\", \"mult\": 4, \"mode\": \"steps\"}", "speed x4.0 in engine steps per frame"),
                Arguments.of("{\"step\": \"recordStats\"}", "recordStats player as stats_player"),
                Arguments.of("{\"step\": \"recordStats\", \"ship\": \"enemy\", \"name\": \"target\"}", "recordStats enemy as target"),
                Arguments.of("{\"step\": \"recordDamage\", \"seconds\": 10, \"untilNoEnemies\": true}", "recordDamage damage for 10.0 combat s or until no enemies are left"),
                Arguments.of("{\"step\": \"pipelineFleet\", \"faction\": \"hegemony\"}", "pipelineFleet of 150 FP hegemony patrolLarge with seed 1"),
                Arguments.of("{\"step\": \"pipelineFleet\", \"faction\": \"pirates\", \"quality\": \"ELITE\", \"level\": 15, \"asPlayerFleet\": true, \"seed\": 9}", "pipelineFleet of 150 FP pirates patrolLarge at uncapped quality at level 15 as the player fleet with seed 9"),
                Arguments.of("{\"step\": \"pipelineFleet\", \"faction\": \"tritachyon\", \"fleetPoints\": 80, \"fleetType\": \"taskForce\", \"vanilla\": true, \"hostile\": true}", "pipelineFleet of 80 FP tritachyon taskForce with vanilla autofit hostile with seed 1"),
                Arguments.of("{\"step\": \"pipelineFleet\", \"faction\": \"persean\", \"byCampaign\": true}", "pipelineFleet of 150 FP persean patrolLarge with seed 1 through the campaign"),
                Arguments.of("{\"step\": \"spawnFleet\"}", "spawnFleet npc for the enemy side"),
                Arguments.of("{\"step\": \"spawnFleet\", \"fleet\": \"pipeline\", \"side\": \"ally\", \"sidelinePlayer\": true}", "spawnFleet pipeline for the player side with the player ship sidelined"),
                Arguments.of("{\"step\": \"spawnFleet\", \"fleet\": \"Vanilla\"}", "spawnFleet vanilla for the enemy side"),
                Arguments.of("{\"step\": \"campaignBattle\"}", "campaignBattle with the pipeline fleet as the ally against its vanilla twin on map seed 1"),
                Arguments.of("{\"step\": \"campaignBattle\", \"pipeline\": \"Enemy\", \"mapSeed\": 42, \"forceObjectives\": true, \"aiRetreat\": false}",
                        "campaignBattle with the pipeline fleet as the enemy against its vanilla twin on map seed 42 with objectives forced without AI retreats"),
                Arguments.of("{\"step\": \"endBattle\"}", "endBattle"),
                Arguments.of("{\"step\": \"recordDamage\", \"name\": \"battle\", \"seconds\": 300, \"untilOneSideLeft\": true}", "recordDamage battle for 300.0 combat s or until one side has no ships left"),
                Arguments.of("{\"step\": \"followShip\", \"ship\": \"ally\", \"zoom\": 3}", "followShip ally at zoom 3.0"),
                Arguments.of("{\"step\": \"watchBattle\"}", "watchBattle"),
                Arguments.of("{\"step\": \"watchBattle\", \"minZoom\": 1, \"maxZoom\": 3, \"margin\": 400}", "watchBattle from zoom 1.0 up to zoom 3.0"),
                Arguments.of("{\"step\": \"endSimulation\"}", "endSimulation"),
                Arguments.of("{\"step\": \"addShip\", \"variant\": \"astral_Elite\", \"name\": \"ISS Aldebaran Rising\", \"weapons\": {\"WS 001\": \"harpoon\"}, \"wings\": [\"dagger_wing\"], \"hullMods\": [\"eccm\"], \"flagship\": true, \"replaceFleet\": true}", "addShip 1 astral_Elite as ISS Aldebaran Rising (flagship)"),
                Arguments.of("{\"step\": \"levelShip\", \"ship\": \"0\", \"level\": 15}", "levelShip 0 to 15"),
                Arguments.of("{\"step\": \"buildTree\", \"root\": \"root_midline\", \"goals\": [\"expanded_deck_crew\", \"armor\"]}", "buildTree from root_midline toward 2 goals"),
                Arguments.of("{\"step\": \"readyFleet\"}", "readyFleet"),
                Arguments.of("{\"step\": \"readyFleet\", \"clearCargo\": true}", "readyFleet with cleared cargo"),
                Arguments.of("{\"step\": \"clearFleets\"}", "clearFleets"),
                Arguments.of("{\"step\": \"clearFleets\", \"radius\": 2000}", "clearFleets within 2000"),
                Arguments.of("{\"step\": \"addItem\", \"item\": \"armor_plate\"}", "addItem armor_plate"),
                Arguments.of("{\"step\": \"addItem\", \"item\": \"star_chart\", \"count\": 3, \"seed\": 7, \"modifiers\": 4}", "addItem star_chart x3 with 4 modifiers"),
                Arguments.of("{\"step\": \"addSpecial\", \"item\": \"exiledSector_reforge_cipher\"}", "addSpecial exiledSector_reforge_cipher x1"),
                Arguments.of("{\"step\": \"addSpecial\", \"item\": \"exiledSector_augmentation_nanoswarm\", \"count\": 5}", "addSpecial exiledSector_augmentation_nanoswarm x5"),
                Arguments.of("{\"step\": \"growAtlas\", \"systems\": 40, \"identifyOfficers\": true}", "growAtlas by 40 systems at tier 1, identifying every officer"),
                Arguments.of("{\"step\": \"growAtlas\", \"tier\": 3}", "growAtlas by 0 systems at tier 3"),
                Arguments.of("{\"step\": \"visitColony\"}", "visitColony"),
                Arguments.of("{\"step\": \"visitNearest\", \"type\": \"equipment_cache\"}", "visitNearest entity:equipment_cache"),
                Arguments.of("{\"step\": \"console\", \"command\": \"  ExiledSectorShowcaseLoot   spawn \"}", "console ExiledSectorShowcaseLoot spawn"),
                Arguments.of("{\"step\": \"console\", \"command\": \"ExiledSectorShowcaseLoot\"}", "console ExiledSectorShowcaseLoot"),
                Arguments.of("{\"step\": \"aimAtlas\"}", "aimAtlas at the frontier"),
                Arguments.of("{\"step\": \"officerTurns\", \"turns\": 3, \"moves\": 3, \"skirmish\": true}", "officerTurns 3, the last moving at least 3 officers, ending with a declared skirmish"),
                Arguments.of("{\"step\": \"officerTurns\"}", "officerTurns 1"),
                Arguments.of("{\"step\": \"dressOfficers\", \"scars\": [3, 5], \"rewards\": 4}", "dressOfficers with 3-5 scars and 4 rewards"),
                Arguments.of("{\"step\": \"dumpUi\"}", "dumpUi"),
                Arguments.of("{\"step\": \"moveFleet\", \"to\": \"lookoutGap:outside\", \"teleport\": true}", "moveFleet to lookoutGap:outside"),
                Arguments.of("{\"step\": \"moveFleet\", \"to\": \"entity:exiledSector_chart_listening_post\", \"slow\": true, \"seconds\": 4, \"arrive\": false}", "moveFleet flying to entity:exiledSector_chart_listening_post for 4.0 s"),
                Arguments.of("{\"step\": \"transponder\", \"on\": false}", "transponder off"),
                Arguments.of("{\"step\": \"destroyFleet\", \"target\": \"fleet:Supply Convoy\"}", "destroyFleet fleet:Supply Convoy"),
                Arguments.of("{\"step\": \"surveyPlanets\"}", "surveyPlanets"),
                Arguments.of("{\"step\": \"closeDialog\"}", "closeDialog"),
                Arguments.of("{\"step\": \"campaignZoom\"}", "campaignZoom to the farthest"),
                Arguments.of("{\"step\": \"campaignZoom\", \"to\": 1.5}", "campaignZoom to 1.5"),
                Arguments.of("{\"step\": \"openCoreTab\", \"tab\": \"outposts\"}", "openCoreTab outposts"),
                Arguments.of("{\"step\": \"visitNearest\", \"target\": \"boltHole\"}", "visitNearest boltHole"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"fleet:Supply Convoy\"}", "moveMouse to fleet:Supply Convoy over 0.0 s"),
                Arguments.of("{\"step\": \"openRuleDialog\", \"trigger\": \"SierraConvOpen\"}", "openRuleDialog SierraConvOpen"),
                Arguments.of("{\"step\": \"setMemory\", \"key\": \"$global.sotf_timeWithSierra\", \"value\": 200}", "setMemory $sotf_timeWithSierra = 200.0"),
                Arguments.of("{\"step\": \"setMemory\", \"key\": \"$global.exiledSector_sierraTinkeredPledge\", \"value\": false}", "setMemory $exiledSector_sierraTinkeredPledge = false"),
                Arguments.of("{\"step\": \"openRefit\", \"ship\": \"ISS Tereshkova III\"}", "openRefit ISS Tereshkova III"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"skillTreeButton\", \"seconds\": 0.8}", "moveMouse to skillTreeButton over 0.8 s"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"node:root_high_tech\"}", "moveMouse to node:root_high_tech over 0.0 s"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"1250, 420.5\", \"seconds\": 1}", "moveMouse to 1250, 420.5 over 1.0 s"),
                Arguments.of("{\"step\": \"click\"}", "click"),
                Arguments.of("{\"step\": \"click\", \"ctrl\": true}", "ctrl-click"),
                Arguments.of("{\"step\": \"click\", \"button\": \"right\"}", "click right"),
                Arguments.of("{\"step\": \"click\", \"ctrl\": true, \"shift\": true}", "ctrl-shift-click"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"item:wormhole_anchor_hegemony\"}", "moveMouse to item:wormhole_anchor_hegemony over 0.0 s"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"anchorFan:wormhole_anchor_hegemony\"}", "moveMouse to anchorFan:wormhole_anchor_hegemony over 0.0 s"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"button:Apply\"}", "moveMouse to button:Apply over 0.0 s"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"panel:IconTileCell#2\"}", "moveMouse to panel:IconTileCell#2 over 0.0 s"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"atlasSystem:1\"}", "moveMouse to atlasSystem:1 over 0.0 s"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"atlasTerritory:3\"}", "moveMouse to atlasTerritory:3 over 0.0 s"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"officer:2\"}", "moveMouse to officer:2 over 0.0 s"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"battleMark:1\"}", "moveMouse to battleMark:1 over 0.0 s"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"atlasNode:12\"}", "moveMouse to atlasNode:12 over 0.0 s"),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"volume:melodic\"}", "moveMouse to volume:melodic over 0.0 s"),
                Arguments.of("{\"step\": \"drag\", \"to\": \"300,500\", \"seconds\": 1.5}", "drag to 300,500 over 1.5 s"),
                Arguments.of("{\"step\": \"drag\", \"to\": \"centre\", \"button\": \"right\"}", "right-drag to centre over 0.0 s"),
                Arguments.of("{\"step\": \"scroll\", \"notches\": 12, \"seconds\": 3}", "scroll out 12 notches over 3.0 s"),
                Arguments.of("{\"step\": \"scroll\", \"direction\": \"in\"}", "scroll in 1 notches over 0.0 s"),
                Arguments.of("{\"step\": \"expectPhased\"}", "expectPhased player phased for 2.0 s"),
                Arguments.of("{\"step\": \"expectPhased\", \"ship\": \"afflictor\", \"phased\": false, \"seconds\": 1}", "expectPhased afflictor not phased for 1.0 s"),
                Arguments.of("{\"step\": \"foundColony\", \"nearHypershunt\": true, \"industries\": [\"exiledSector_phase_displacement_gate\"], \"supply\": {\"volatiles\": 10}}", "foundColony size 4 near a hypershunt"),
                Arguments.of("{\"step\": \"foundColony\", \"size\": 6}", "foundColony size 6"),
                Arguments.of("{\"step\": \"addCargo\", \"commodity\": \"fuel\", \"amount\": 1500}", "addCargo 1500 fuel"),
                Arguments.of("{\"step\": \"openChart\"}", "openChart seed 1"),
                Arguments.of("{\"step\": \"openChart\", \"seed\": 7}", "openChart seed 7"),
                Arguments.of("{\"step\": \"lockPhasePlanet\"}", "lockPhasePlanet"),
                Arguments.of("{\"step\": \"defeatChartBoss\"}", "defeatChartBoss"),
                Arguments.of("{\"step\": \"leaveChart\"}", "leaveChart"),
                Arguments.of("{\"step\": \"passDays\", \"days\": 60}", "passDays 60.0 at x50"),
                Arguments.of("{\"step\": \"passDays\", \"days\": 2.5, \"speed\": 10}", "passDays 2.5 at x10"),
                Arguments.of("{\"step\": \"expectPhasePull\"}", "expectPhasePull phasePull"),
                Arguments.of("{\"step\": \"expectPhasePull\", \"name\": \"halfway\"}", "expectPhasePull halfway"),
                Arguments.of("{\"step\": \"expectPhasedPlanet\"}", "expectPhasedPlanet"),
                Arguments.of("{\"step\": \"openSkillTree\"}", "openSkillTree " + ShipSelector.FLAGSHIP),
                Arguments.of("{\"step\": \"addShip\", \"variant\": \"sotf_pledge_Base\", \"name\": \"Voidwretch\", \"captain\": \"sotf_sierra\"}", "addShip 1 sotf_pledge_Base as Voidwretch captained by sotf_sierra"),
                Arguments.of("{\"step\": \"key\", \"key\": \"f1\"}", "key F1"),
                Arguments.of("{\"step\": \"grantNodes\", \"nodes\": [\"split_optics_1\", \"lions_gaze_1\"]}", "grantNodes [split_optics_1, lions_gaze_1] to " + ShipSelector.FLAGSHIP),
                Arguments.of("{\"step\": \"recordHelixBeams\"}", "recordHelixBeams helixBeams on player for 20.0 combat s"),
                Arguments.of("{\"step\": \"recordHelixBeams\", \"ship\": \"enemy\", \"name\": \"burst\", \"seconds\": 8, \"splitDrones\": 2}", "recordHelixBeams burst on enemy for 8.0 combat s"),
                Arguments.of("{\"step\": \"recordPhaseReactions\", \"ship\": \"harbinger\"}", "recordPhaseReactions phaseReactions of harbinger to split beams for 30.0 combat s"),
                Arguments.of("{\"step\": \"recordPhaseReactions\", \"ship\": \"doom\", \"name\": \"control\", \"beams\": \"direct\", \"seconds\": 12}", "recordPhaseReactions control of doom to direct beams for 12.0 combat s")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("parsedSteps")
    void aStepParsesIntoItsName(String stepJson, String expectedName) throws JSONException {
        assertEquals(expectedName, step(stepJson).name());
    }

    static Stream<Arguments> rejectedSteps() {
        return Stream.of(
                Arguments.of("{\"step\": \"spawn\", \"variant\": \"x\", \"side\": \"neutral\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"spawn\", \"variant\": \"x\", \"count\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"speed\", \"mult\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"speed\", \"mult\": 2.5, \"mode\": \"steps\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"speed\", \"mult\": 2, \"mode\": \"warp\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"spawn\"}", JSONException.class),
                Arguments.of("{\"step\": \"addShip\", \"variant\": \"x\", \"count\": 2, \"flagship\": true}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"addShip\", \"variant\": \"x\", \"count\": 2, \"captain\": \"c\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"addShip\", \"variant\": \"x\", \"flagship\": true, \"captain\": \"c\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"levelShip\", \"level\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"buildTree\", \"root\": \"r\", \"goals\": []}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"buildTree\", \"root\": \"r\", \"goals\": [\"g\"], \"nodes\": -1}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"addItem\", \"item\": \" \"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"readyFleet\", \"suppliesShare\": 2}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"clearFleets\", \"radius\": -1}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"campaignBattle\", \"pipeline\": \"neutral\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"campaignBattle\", \"mapSeed\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"campaignBattle\", \"seconds\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"addItem\", \"item\": \"star_chart\", \"modifiers\": -2}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"addItem\", \"item\": \"star_chart\", \"count\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"addSpecial\", \"item\": \" \"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"addSpecial\", \"item\": \"exiledSector_reforge_cipher\", \"count\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"growAtlas\", \"systems\": -1}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"visitNearest\", \"type\": \" \"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"console\", \"command\": \" \"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"growAtlas\", \"tier\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"officerTurns\", \"turns\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"officerTurns\", \"moves\": -1}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"dressOfficers\", \"scars\": [5, 3], \"rewards\": 3}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"dressOfficers\", \"scars\": [3], \"rewards\": 3}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveFleet\", \"to\": \"somewhere\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveFleet\", \"to\": \"fleet: \"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveFleet\", \"to\": \"boltHole\", \"distance\": -1}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"destroyFleet\", \"target\": \"entity:cargo_pods\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"visitNearest\", \"target\": \"nowhere\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"campaignZoom\", \"to\": -1}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"openCoreTab\", \"tab\": \"command\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"openRuleDialog\", \"trigger\": \" \"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"setMemory\", \"key\": \"$player.flag\", \"value\": true}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"setMemory\", \"key\": \"$global.flag\", \"value\": [1]}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"somewhere\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"12,ab\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"button:\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"panel:IconTileCell#0\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"atlasSystem:0\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"atlasTerritory:x\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"officer:0\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"battleMark:\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"atlasNode:first\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"volume:\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"moveMouse\", \"to\": \"centre\", \"seconds\": -1}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"scroll\", \"direction\": \"up\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"scroll\", \"notches\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"click\", \"button\": \"middle\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"key\", \"key\": \"F13\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"key\", \"key\": \"ctrl\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"expectPhased\", \"seconds\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"grantNodes\", \"nodes\": []}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"grantNodes\"}", JSONException.class),
                Arguments.of("{\"step\": \"recordHelixBeams\", \"seconds\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"recordPhaseReactions\"}", JSONException.class),
                Arguments.of("{\"step\": \"recordPhaseReactions\", \"ship\": \"doom\", \"beams\": \"missile\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"recordPhaseReactions\", \"ship\": \"doom\", \"minReactionShare\": 1.5}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"recordPhaseReactions\", \"ship\": \"doom\", \"reactionSeconds\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"foundColony\", \"size\": 2}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"passDays\", \"days\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"passDays\"}", JSONException.class),
                Arguments.of("{\"step\": \"pipelineFleet\"}", JSONException.class),
                Arguments.of("{\"step\": \"pipelineFleet\", \"faction\": \"hegemony\", \"quality\": \"golden\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"pipelineFleet\", \"faction\": \"hegemony\", \"fleetPoints\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"pipelineFleet\", \"faction\": \"hegemony\", \"level\": 0}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"pipelineFleet\", \"faction\": \"hegemony\", \"asPlayerFleet\": true, \"hostile\": true}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"pipelineFleet\", \"faction\": \"hegemony\", \"vanilla\": true, \"byCampaign\": true}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"spawnFleet\", \"fleet\": \"remnant\"}", IllegalArgumentException.class),
                Arguments.of("{\"step\": \"zoom\"}", JSONException.class),
                Arguments.of("{\"wait\": 3}", JSONException.class),
                Arguments.of("{\"step\": \"addShip\", \"variant\": \"x\", \"count\": 0}", IllegalArgumentException.class)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rejectedSteps")
    void anImpossibleStepIsRejected(String stepJson, Class<? extends Exception> expected) {
        assertThrows(expected, () -> step(stepJson));
    }

    @Test
    void aScenarioQuitsWhenDoneUnlessToldToStayOpen() throws JSONException {
        assertTrue(parse("{\"steps\": []}").quitWhenDone());
        assertFalse(parse("{\"quitWhenDone\": false, \"steps\": []}").quitWhenDone());
    }

    @Test
    void longStepsWaitLongerThanTheDefaultTimeout() throws JSONException {
        assertEquals(HarnessScenario.DEFAULT_LOG_WAIT_SECONDS + HarnessStep.DEFAULT_TIMEOUT_SECONDS,
                step("{\"step\": \"expectLog\", \"contains\": \"[perf]\"}").timeoutSeconds());
        assertEquals(SimulateStep.TIMEOUT_SECONDS, step("{\"step\": \"simulate\"}").timeoutSeconds());
        assertEquals(10f * 2f + HarnessStep.DEFAULT_TIMEOUT_SECONDS,
                step("{\"step\": \"recordDamage\", \"seconds\": 10, \"untilNoEnemies\": true}").timeoutSeconds());
        assertTrue(step("{\"step\": \"passDays\", \"days\": 60}").timeoutSeconds() > HarnessStep.DEFAULT_TIMEOUT_SECONDS);
    }

    @Test
    void aNewGameScenarioKeepsItsChoicesAndSetupSteps() throws JSONException {
        HarnessScenario scenario = parse("""
                {"newGame": {"choices": ["nex_NGCDevStart"], "characterName": "Tester"},
                 "steps": [{"step": "addShip", "variant": "eagle_Assault", "count": 2}, {"step": "saveGame"}]}
                """);

        assertEquals(new NewGameSetup(List.of("nex_NGCDevStart"), "Tester"), scenario.newGame());
        assertEquals(List.of("addShip 2 eagle_Assault", "saveGame"), scenario.steps().stream().map(HarnessStep::name).toList());
    }

    @Test
    void addShipLoadoutsParseTheirFittingAndDefaults() throws JSONException {
        AddShipStep.Fitting fitting = new AddShipStep.Fitting(true, Map.of("WS 001", "harpoon"), List.of("dagger_wing"), List.of("eccm"), 44, 0);
        assertEquals(new AddShipStep.Loadout("ISS Aldebaran Rising", fitting, true, true, null, Map.of()), AddShipStep.Loadout.parse(new JSONObject("""
                {"name": "ISS Aldebaran Rising", "strip": true, "weapons": {"WS 001": "harpoon"}, "wings": ["dagger_wing"], "hullMods": ["eccm"],
                 "vents": 44, "capacitors": 0, "flagship": true, "replaceFleet": true}""")));
        AddShipStep.Fitting stock = new AddShipStep.Fitting(false, Map.of(), List.of(), List.of(), null, null);
        assertEquals(new AddShipStep.Loadout(null, stock, false, false, null, Map.of()), AddShipStep.Loadout.parse(new JSONObject("{}")));
        assertEquals("sotf_sierra", AddShipStep.Loadout.parse(new JSONObject("{\"captain\": \"sotf_sierra\"}")).captainId());
        assertEquals(Map.of("exiledSector_component_tuning", 2f), AddShipStep.Loadout.parse(
                new JSONObject("{\"officer\": {\"exiledSector_component_tuning\": 2}}")).officerSkills());
        assertFalse(stock.customisesVariant());
        assertTrue(AddShipStep.Fitting.parse(new JSONObject("{\"strip\": true}")).customisesVariant());
        assertTrue(AddShipStep.Fitting.parse(new JSONObject("{\"vents\": 0}")).customisesVariant());
    }

    @Test
    void aCountBelowOneNamesTheStepAndTheValueItGot() {
        IllegalArgumentException noCargo = assertThrows(IllegalArgumentException.class,
                () -> parse("{\"steps\": [{\"step\": \"addCargo\", \"commodity\": \"metals\", \"amount\": 0}]}"));
        IllegalArgumentException noLevel = assertThrows(IllegalArgumentException.class,
                () -> parse("{\"steps\": [{\"step\": \"levelShip\", \"level\": -2}]}"));

        assertEquals("addCargo needs an amount of at least 1, not 0", noCargo.getMessage());
        assertEquals("levelShip needs a level of at least 1, not -2", noLevel.getMessage());
    }

    @Test
    void dialogOptionNumbersAreIgnoredWhenMatchingButtonText() {
        assertEquals("Anything on your mind?", ScreenTargets.unnumbered("2. Anything on your mind?"));
        assertEquals("Close", ScreenTargets.unnumbered("Close"));
    }

    @Test
    void keyStepsMapFunctionKeysLettersAndNamedKeysToKeyCodes() {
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
        HarnessScenario newGame = parse("{\"newGame\": {}, \"steps\": []}");
        HarnessScenario loadSave = parse("{\"steps\": []}");

        assertEquals(new NewGameSetup(NewGameSetup.DEFAULT_CHOICES, NewGameSetup.DEFAULT_CHARACTER_NAME), newGame.newGame());
        assertNull(loadSave.newGame());
        assertThrows(IllegalArgumentException.class, () -> parse("{\"newGame\": {\"choices\": []}, \"steps\": []}"));
    }

    @Test
    void anUnknownStepNamesTheKnownOnes() {
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> parse("{\"steps\": [{\"step\": \"openEverything\"}]}"));

        assertTrue(thrown.getMessage().contains("openEverything"));
        assertTrue(thrown.getMessage().contains(HarnessScenario.KNOWN_STEPS));
    }

    @Test
    void errorChecksInOneScenarioShareTheirCursor() throws Throwable {
        HarnessScenario scenario = parse("{\"steps\": [{\"step\": \"ignoreErrorsSoFar\"}, {\"step\": \"expectNoErrors\"}]}");
        HarnessLog log = new HarnessLog();
        log.doAppend(HarnessLogTest.event(org.apache.log4j.Level.ERROR, "loading broke"));
        StepContext context = HarnessStepsTest.context(log, 0, 0f);

        assertTrue(scenario.steps().get(0).advance(context).passed());
        StepOutcome afterIgnoring = scenario.steps().get(1).advance(context);

        assertInstanceOf(ErrorCheckStep.class, scenario.steps().get(1));
        assertTrue(afterIgnoring.passed(), afterIgnoring.detail());
    }

    @Test
    void aPipelineFleetIsBuiltInPlaceUnlessToldToGoThroughTheCampaign() throws JSONException {
        assertFalse(PipelineFleetStep.Options.parse(new JSONObject("{\"faction\": \"hegemony\"}"), 1L).byCampaign());
        assertTrue(PipelineFleetStep.Options.parse(new JSONObject("{\"faction\": \"hegemony\", \"byCampaign\": true}"), 1L).byCampaign());
    }

    @Test
    void theNpcFleetSavesAndBattleSuiteParse() throws IOException, JSONException {
        Path examples = ProjectFiles.projectRoot().resolve("tools/harness/examples");
        for (String factionId : List.of("hegemony", "tritachyon", "luddic_church", "sindrian_diktat", "persean", "independent", "pirates")) {
            HarnessScenario saveScenario = parse(Files.readString(examples.resolve("npc-fleet-save-" + factionId + ".json")));

            assertTrue(saveScenario.steps().stream().anyMatch(PipelineFleetStep.class::isInstance), factionId);
            assertTrue(pipelineFleetSteps(saveScenario).allMatch(HarnessScenarioTest::goesThroughTheCampaign), factionId);
            assertNotNull(saveScenario.newGame(), factionId);
        }
        for (String suiteName : List.of("npc-fleet-battles.json", "npc-fleet-battles-wide.json", "npc-fleet-speed-check.json", "npc-fleet-real-battles.json")) {
            HarnessScenario suite = parse(Files.readString(examples.resolve(suiteName)));

            assertTrue(pipelineFleetSteps(suite).findAny().isPresent(), suiteName);
            assertTrue(pipelineFleetSteps(suite).noneMatch(HarnessScenarioTest::goesThroughTheCampaign), suiteName);
        }
        HarnessScenario battles = parse(Files.readString(examples.resolve("npc-fleet-battles.json")));

        assertEquals(14, battles.steps().stream().filter(PipelineFleetStep.class::isInstance).count());
        assertEquals(14, battles.steps().stream().filter(SpawnFleetStep.class::isInstance).count());
        assertEquals(7, battles.steps().stream().filter(RecordBattleStep.class::isInstance).count());
        HarnessScenario wideBattles = parse(Files.readString(examples.resolve("npc-fleet-battles-wide.json")));

        assertEquals(2, wideBattles.steps().stream().filter(RecordBattleStep.class::isInstance).count());
        HarnessScenario speedCheck = parse(Files.readString(examples.resolve("npc-fleet-speed-check.json")));

        assertEquals(20, speedCheck.steps().stream().filter(RecordBattleStep.class::isInstance).count());
        assertEquals(20, speedCheck.steps().stream().filter(WatchBattleStep.class::isInstance).count());
        assertEquals(4, speedCheck.steps().stream().filter(step -> step.name().endsWith("in engine steps per frame")).count());
        assertTrue(battles.steps().stream().filter(SpeedStep.class::isInstance).allMatch(step -> step.name().endsWith("in engine steps per frame")));
    }

    @Test
    void theRealBattleSuiteFightsEachSimulatorCaseOnThreeMapsFromBothSides() throws IOException, JSONException {
        String suiteText = Files.readString(ProjectFiles.projectRoot().resolve("tools/harness/examples/npc-fleet-real-battles.json"));
        JSONArray groups = new JSONObject(suiteText).getJSONArray("groups");
        HarnessScenario suite = parse(suiteText);

        assertEquals(2, groups.length());
        for (int groupIndex = 0; groupIndex < groups.length(); groupIndex++) {
            JSONArray cases = groups.getJSONObject(groupIndex).getJSONArray("cases");
            assertEquals(21, cases.length());
            for (int caseIndex = 0; caseIndex < cases.length(); caseIndex++) {
                JSONObject suiteCase = cases.getJSONObject(caseIndex);
                String factionId = suiteCase.getJSONArray("tags").getString(0);
                assertEquals(SuiteCase.defaultSeed(SuiteCase.fullId("npc_fleet_battles", factionId)), suiteCase.getLong("seed"), suiteCase.getString("id"));
            }
        }
        List<HarnessStep> steps = suite.steps();
        assertEquals(84, steps.stream().filter(PipelineFleetStep.class::isInstance).count());
        assertEquals(42, steps.stream().filter(RecordBattleStep.class::isInstance).count());
        assertEquals(0, steps.stream().filter(step -> step instanceof SimulateStep || step instanceof SpawnFleetStep).count());
        assertEquals(21, steps.stream().filter(step -> step.name().startsWith("campaignBattle with the pipeline fleet as the ally ")).count());
        assertEquals(21, steps.stream().filter(step -> step.name().startsWith("campaignBattle with the pipeline fleet as the enemy ")).count());
        for (int index = 0; index < steps.size(); index++) {
            if (steps.get(index) instanceof RecordBattleStep) {
                assertInstanceOf(EndBattleStep.class, steps.get(index + 1));
            }
        }
    }

    private static Stream<HarnessStep> pipelineFleetSteps(HarnessScenario scenario) {
        return scenario.steps().stream().filter(PipelineFleetStep.class::isInstance);
    }

    private static boolean goesThroughTheCampaign(HarnessStep pipelineStep) {
        return pipelineStep.name().endsWith(" through the campaign");
    }

    private static HarnessStep step(String stepJson) throws JSONException {
        return parse("{\"steps\": [" + stepJson + "]}").steps().get(0);
    }

    private static HarnessScenario parse(String scenarioText) throws JSONException {
        return HarnessScenario.parse(scenarioText, new SuiteCase.Filter(null, null, null, null), modId -> true);
    }
}
