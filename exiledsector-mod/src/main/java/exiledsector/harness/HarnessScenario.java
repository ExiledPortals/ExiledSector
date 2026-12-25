package exiledsector.harness;

import exiledsector.ui.atlas.AtlasScreen;
import exiledsector.ui.atlas.tree.AtlasTreeScreen;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

record HarnessScenario(List<HarnessStep> steps, boolean quitWhenDone, NewGameSetup newGame, List<String> skippedCases) {

    static final String KNOWN_STEPS = "wait, mark, startClip, endClip, showcase, openAtlas, openAtlasTree, openSkillTree, openRefit, closeScreen, zoom, focusAtlasSystem, screenshot, expectScreen, "
            + "expectNoErrors, ignoreErrorsSoFar, expectLog, simulate, spawn, npcFleet, pipelineFleet, spawnFleet, campaignBattle, autopilot, followShip, watchBattle, expectPhased, speed, recordStats, recordDamage, recordBattle, recordModules, recordHelixBeams, recordPhaseReactions, endSimulation, endBattle, "
            + "moveMouse, drag, click, key, scroll, dumpUi, growAtlas, aimAtlas, officerTurns, dressOfficers, addShip, levelShip, buildTree, grantNodes, clearFleets, readyFleet, saveGame, addItem, installHullItem, addSpecial, addCargo, foundColony, visitColony, visitNearest, openRuleDialog, setMemory, moveFleet, transponder, destroyFleet, surveyPlanets, closeDialog, campaignZoom, openCoreTab, console, openChart, lockPhasePlanet, defeatChartBoss, leaveChart, passDays, expectPhasePull, advancePhasePull, "
            + "expectPhasedPlanet, recordPicker, recordTooltipPreview";
    static final int DEFAULT_COLONY_SIZE = 4;
    static final long DEFAULT_CHART_SEED = 1L;
    static final float DEFAULT_LOG_WAIT_SECONDS = 10f;
    static final double READY_SUPPLIES_SHARE = 0.6d;

    static HarnessScenario parse(String scenarioText, SuiteCase.Filter filter, Predicate<String> modEnabled) throws JSONException {
        JSONObject scenario = new JSONObject(scenarioText);
        if (HarnessSuite.isSuite(scenario)) {
            return HarnessSuite.parse(scenario, filter, modEnabled);
        }
        JSONArray stepArray = scenario.getJSONArray("steps");
        ErrorCheckStep.Cursor errorCursor = new ErrorCheckStep.Cursor();
        List<HarnessStep> steps = new ArrayList<>();
        for (int index = 0; index < stepArray.length(); index++) {
            steps.add(step(stepArray.getJSONObject(index), errorCursor, DEFAULT_CHART_SEED));
        }
        JSONObject newGame = scenario.optJSONObject("newGame");
        return new HarnessScenario(List.copyOf(steps), scenario.optBoolean("quitWhenDone", true), newGame == null ? null : NewGameSetup.parse(newGame), List.of());
    }

    static HarnessStep step(JSONObject step, ErrorCheckStep.Cursor errorCursor, long defaultSeed) throws JSONException {
        String stepType = step.getString("step");
        return switch (stepType) {
            case "wait" -> new WaitStep(step.optInt("frames", 0), (float) step.optDouble("seconds", 0d));
            case "mark" -> new MarkStep(step.optString("text", ""));
            case "startClip" -> ClipStep.start(step.getString("name"));
            case "endClip" -> ClipStep.end();
            case "showcase" -> new ShowcaseStep(step.optBoolean("hideUI", false), step.optBoolean("paused", false));
            case "openAtlas" -> new OpenOverlayStep(stepType, "AtlasScreen", AtlasScreen::open);
            case "openAtlasTree" -> new OpenOverlayStep(stepType, "AtlasTreeScreen", AtlasTreeScreen::open);
            case "openSkillTree" -> new OpenSkillTreeStep(step.optString("ship", ShipSelector.FLAGSHIP));
            case "openRefit" -> new OpenSkillTreeStep(step.optString("ship", ShipSelector.FLAGSHIP), false);
            case "moveMouse" -> new MoveMouseStep(step.getString("to"), (float) step.optDouble("seconds", 0d));
            case "drag" -> new DragStep(step.getString("to"), (float) step.optDouble("seconds", 0d), step.optString("button", ClickStep.LEFT));
            case "click" -> new ClickStep(step.optString("button", ClickStep.LEFT), step.optBoolean("ctrl", false), step.optBoolean("shift", false),
                    (float) step.optDouble("seconds", 0d));
            case "key" -> new KeyStep(step.getString("key"));
            case "scroll" -> new ScrollStep(ScrollStep.scrollsOut(step.optString("direction", "out")), step.optInt("notches", 1), (float) step.optDouble("seconds", 0d));
            case "closeScreen" -> new CloseScreenStep();
            case "zoom" -> new ZoomStep((float) step.getDouble("to"));
            case "focusAtlasSystem" -> new FocusAtlasSystemStep(step.optInt("system", 0), strings(step.optJSONArray("anomalies")),
                    strings(step.optJSONArray("catalysts")));
            case "screenshot" -> new ScreenshotStep(step.getString("name"));
            case "expectScreen" -> new ExpectScreenStep(step.getString("name"));
            case "expectNoErrors" -> ErrorCheckStep.expectNoErrors(errorCursor);
            case "ignoreErrorsSoFar" -> ErrorCheckStep.ignoreErrorsSoFar(errorCursor);
            case "expectLog" -> new ExpectLogStep(step.getString("contains"), (float) step.optDouble("withinSeconds", DEFAULT_LOG_WAIT_SECONDS));
            case "simulate" -> new SimulateStep(step.optString("ship", ShipSelector.FLAGSHIP));
            case "spawn" -> new SpawnStep(step.getString("variant"), SpawnStep.side(step.optString("side", CombatShips.ENEMY)),
                    (float) step.optDouble("distance", SpawnStep.DEFAULT_DISTANCE), step.optInt("count", 1));
            case "npcFleet" -> new NpcFleetStep(NpcFleetStep.Options.parse(step, defaultSeed));
            case "pipelineFleet" -> new PipelineFleetStep(PipelineFleetStep.Options.parse(step, defaultSeed));
            case "spawnFleet" -> new SpawnFleetStep(SpawnStep.side(step.optString("side", CombatShips.ENEMY)),
                    (float) step.optDouble("distance", SpawnStep.DEFAULT_DISTANCE), HarnessNpcFleet.Kind.named(step.optString("fleet", HarnessNpcFleet.Kind.NPC.scenarioName())),
                    step.optBoolean("sidelinePlayer", false));
            case "campaignBattle" -> new CampaignBattleStep(CampaignBattleStep.Options.parse(step, defaultSeed));
            case "expectPhased" -> new ExpectPhasedStep(step.optString("ship", CombatShips.PLAYER), step.optBoolean("phased", true),
                    (float) step.optDouble("seconds", ExpectPhasedStep.DEFAULT_SECONDS));
            case "autopilot" -> new AutopilotStep(step.optBoolean("on", true));
            case "invincible" -> new InvincibleStep(step.optString("ship", CombatShips.PLAYER));
            case "speed" -> new SpeedStep((float) step.getDouble("mult"), SpeedStep.Mode.parse(step.optString("mode", null)));
            case "followShip" -> new FollowShipStep(step.optString("ship", CombatShips.PLAYER), (float) step.optDouble("zoom", FollowShipStep.KEEP_ZOOM));
            case "watchBattle" -> new WatchBattleStep((float) step.optDouble("minZoom", WatchBattleStep.ENGINE_ZOOM_LIMIT),
                    (float) step.optDouble("maxZoom", WatchBattleStep.ENGINE_ZOOM_LIMIT), (float) step.optDouble("margin", WatchBattleStep.DEFAULT_MARGIN),
                    (float) step.optDouble("easeSeconds", WatchBattleStep.DEFAULT_EASE_SECONDS), step.optBoolean("manual", true));
            case "recordStats" -> {
                String shipSelector = step.optString("ship", CombatShips.PLAYER);
                yield new RecordStatsStep(shipSelector, step.optString("name", "stats_" + shipSelector));
            }
            case "expectStatMod" -> new ExpectStatModStep(step.optString("ship", CombatShips.PLAYER), step.getString("source"),
                    step.optString("stat", null), step.optBoolean("present", true));
            case "recordDamage" -> new RecordDamageStep(step.optString("name", "damage"), (float) step.optDouble("seconds", RecordDamageStep.DEFAULT_COMBAT_SECONDS),
                    RecordDamageStep.EndCondition.parse(step), (float) step.optDouble("minEnemyDamage", 0d));
            case "recordBattle" -> new RecordBattleStep(step.optString("name", "battle"), (float) step.optDouble("seconds", RecordBattleStep.DEFAULT_COMBAT_SECONDS));
            case "recordModules" -> new RecordModulesStep(step.optString("name", "modules"),
                    (float) step.optDouble("seconds", RecordModulesStep.DEFAULT_COMBAT_SECONDS), (float) step.optDouble("maxShake", RecordModulesStep.NO_LIMIT));
            case "recordHelixBeams" -> new RecordHelixBeamsStep(step.optString("ship", CombatShips.PLAYER), step.optString("name", "helixBeams"),
                    (float) step.optDouble("seconds", RecordHelixBeamsStep.DEFAULT_COMBAT_SECONDS), new RecordHelixBeamsStep.Expectations(
                    (float) step.optDouble("minSweepDegrees", RecordHelixBeamsStep.DEFAULT_MIN_SWEEP_DEGREES), step.optInt("minArmorCells", 0),
                    step.optInt("splitDrones", RecordHelixBeamsStep.NO_DRONE_CHECK), step.optInt("splitDroneBeams", RecordHelixBeamsStep.NO_DRONE_CHECK)));
            case "recordPhaseReactions" -> new RecordPhaseReactionsStep(step.getString("ship"), step.optString("name", "phaseReactions"),
                    (float) step.optDouble("seconds", RecordPhaseReactionsStep.DEFAULT_COMBAT_SECONDS), new RecordPhaseReactionsStep.Expectations(
                    RecordPhaseReactionsStep.BeamSource.parse(step.optString("beams", "split")), step.optInt("minHits", 1),
                    (float) step.optDouble("minReactionShare", 0d), (float) step.optDouble("reactionSeconds", RecordPhaseReactionsStep.DEFAULT_REACTION_SECONDS)));
            case "recordFighters" -> new RecordFightersStep(step.optString("wing", RecordFightersStep.DEFAULT_WING_PREFIX), step.optString("name", "fighters"),
                    step.optBoolean("target", true));
            case "recordMissiles" -> new RecordMissilesStep(step.optString("weapon", RecordMissilesStep.DEFAULT_WEAPON_PREFIX), step.optString("name", "missiles"));
            case "recordFighterSystem" -> new RecordFighterSystemStep(step.optString("wing", RecordFightersStep.DEFAULT_WING_PREFIX), step.optString("name", "fighterSystem"),
                    (float) step.optDouble("seconds", 30));
            case "engageFighters" -> new EngageFightersStep(step.optString("ship", CombatShips.PLAYER));
            case "endSimulation" -> new EndSimulationStep();
            case "endBattle" -> new EndBattleStep();
            case "addShip" -> new AddShipStep(step.getString("variant"), step.optInt("count", 1), AddShipStep.Loadout.parse(step));
            case "levelShip" -> new LevelShipStep(step.optString("ship", ShipSelector.FLAGSHIP), step.getInt("level"));
            case "buildTree" -> new BuildTreeStep(step.getString("root"), strings(step.getJSONArray("goals")), step.optInt("nodes", 0),
                    step.optBoolean("fill", true));
            case "grantNodes" -> new GrantNodesStep(step.optString("ship", ShipSelector.FLAGSHIP), strings(step.getJSONArray("nodes")));
            case "clearFleets" -> new ClearFleetsStep((float) step.optDouble("radius", 0d));
            case "readyFleet" -> new ReadyFleetStep((float) step.optDouble("suppliesShare", READY_SUPPLIES_SHARE), step.optBoolean("clearCargo", false));
            case "saveGame" -> new SaveGameStep();
            case "addItem" -> new AddItemStep(step.getString("item"), step.optInt("count", 1), step.optLong("seed", AddItemStep.ROLL_SEED),
                    step.optInt("modifiers", AddItemStep.RANDOM_MODIFIERS));
            case "addUnlockedWeapon" -> new AddUnlockedWeaponStep(step.optString("weapon", null), step.optString("rarity", "rare"), step.optString("unique", null),
                    strings(step.optJSONArray("modifiers")), step.optLong("seed", AddItemStep.ROLL_SEED), step.optString("ship", null), step.optString("slot", null));
            case "addUnlockedLpc" -> new AddUnlockedLpcStep(step.optString("wing", null), step.optString("rarity", "rare"), step.optString("unique", null),
                    strings(step.optJSONArray("modifiers")), step.optLong("seed", AddItemStep.ROLL_SEED), step.optString("ship", null), step.optInt("bay", AddUnlockedLpcStep.NO_BAY));
            case "openCraftingBench" -> new OpenCraftingBenchStep(step.optString("weapon", null));
            case "installHullItem" -> new InstallHullItemStep(step.optString("ship", ShipSelector.FLAGSHIP), step.getString("item"),
                    step.optLong("seed", AddItemStep.ROLL_SEED), step.optString("module", null));
            case "setSetting" -> new SetSettingStep(step.getString("setting"), step.get("value"));
            case "addSpecial" -> new AddSpecialStep(step.getString("item"), step.optString("data", ""), step.optInt("count", 1));
            case "dumpUi" -> new DumpUiStep();
            case "recordPicker" -> new RecordPickerStep(step.optString("name", "picker"), RecordPickerStep.Expectations.parse(step));
            case "recordTooltipPreview" -> new RecordTooltipPreviewStep(step.optString("name", "tooltipPreview"), step.optInt("minNodes", 0));
            case "visitColony" -> new VisitColonyStep();
            case "aimAtlas" -> new AimAtlasStep();
            case "openRuleDialog" -> new OpenRuleDialogStep(step.getString("trigger"));
            case "setMemory" -> new SetMemoryStep(step.getString("key"), step.get("value"));
            case "visitNearest" -> step.has("target") ? new VisitNearestStep(step.getString("target")) : VisitNearestStep.ofType(step.getString("type"));
            case "moveFleet" -> new MoveFleetStep(step.getString("to"), step.optBoolean("teleport", false),
                    (float) step.optDouble("distance", MoveFleetStep.DEFAULT_ARRIVAL_DISTANCE), step.optBoolean("slow", false),
                    (float) step.optDouble("seconds", MoveFleetStep.DEFAULT_FLIGHT_SECONDS), step.optBoolean("arrive", true));
            case "transponder" -> new TransponderStep(step.optBoolean("on", true));
            case "destroyFleet" -> new DestroyFleetStep(step.getString("target"));
            case "surveyPlanets" -> new SurveyPlanetsStep();
            case "closeDialog" -> new CloseDialogStep();
            case "campaignZoom" -> new CampaignZoomStep((float) step.optDouble("to", CampaignZoomStep.FARTHEST));
            case "openCoreTab" -> new OpenCoreTabStep(step.getString("tab"));
            case "console" -> new ConsoleStep(step.getString("command"));
            case "officerTurns" -> new OfficerTurnsStep(step.optInt("turns", OfficerTurnsStep.DEFAULT_TURNS), step.optInt("moves", 0), step.optBoolean("skirmish", false));
            case "dressOfficers" -> new DressOfficersStep(range(step, "scars"), range(step, "rewards"), step.optLong("seed", DressOfficersStep.DRESS_SEED));
            case "growAtlas" -> new GrowAtlasStep(step.optInt("systems", 0), step.optInt("tier", GrowAtlasStep.DEFAULT_TIER), step.optBoolean("identifyOfficers", false));
            case "addCargo" -> new AddCargoStep(step.getString("commodity"), step.getInt("amount"));
            case "foundColony" -> new FoundColonyStep(step.optInt("size", DEFAULT_COLONY_SIZE), strings(step.optJSONArray("industries")),
                    amounts(step.optJSONObject("supply")), step.optBoolean("nearHypershunt", false));
            case "openChart" -> new OpenChartStep(OpenChartStep.Options.parse(step, defaultSeed));
            case "lockPhasePlanet" -> new LockPhasePlanetStep(step.optString("type", null));
            case "defeatChartBoss" -> new DefeatChartBossStep();
            case "leaveChart" -> new LeaveChartStep();
            case "passDays" -> new PassDaysStep((float) step.getDouble("days"), step.optInt("speed", PassDaysStep.DEFAULT_SPEED));
            case "expectPhasePull" -> new ExpectPhasePullStep(step.optString("name", "phasePull"));
            case "advancePhasePull" -> new AdvancePhasePullStep((float) step.optDouble("days", 0));
            case "expectPhasedPlanet" -> new ExpectPhasedPlanetStep();
            default -> throw new IllegalArgumentException("unknown step \"" + stepType + "\"; known steps: " + KNOWN_STEPS);
        };
    }

    static List<String> strings(JSONArray array) throws JSONException {
        List<String> values = new ArrayList<>();
        for (int index = 0; array != null && index < array.length(); index++) {
            values.add(array.getString(index));
        }
        return values;
    }

    static void requirePositive(String requirement, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(requirement + " of at least 1, not " + value);
        }
    }

    private static DressOfficersStep.Range range(JSONObject step, String key) throws JSONException {
        JSONArray bounds = step.optJSONArray(key);
        if (bounds == null) {
            int exact = step.getInt(key);
            return new DressOfficersStep.Range(exact, exact);
        }
        if (bounds.length() != 2) {
            throw new IllegalArgumentException(key + " needs a count or a range like [3, 5]");
        }
        return new DressOfficersStep.Range(bounds.getInt(0), bounds.getInt(1));
    }

    private static Map<String, Integer> amounts(JSONObject object) throws JSONException {
        Map<String, Integer> values = new LinkedHashMap<>();
        String[] keys = object == null ? null : JSONObject.getNames(object);
        for (int index = 0; keys != null && index < keys.length; index++) {
            values.put(keys[index], object.getInt(keys[index]));
        }
        return values;
    }
}
