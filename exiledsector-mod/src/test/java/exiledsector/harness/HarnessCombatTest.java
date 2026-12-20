package exiledsector.harness;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestCombat;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestShip;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HarnessCombatTest {

    private static final int PLAYER_SIDE = 0;

    @RegisterExtension
    final TestGame game = new TestGame();

    private static ShipAPI ship(String name, String hullId, int owner, boolean fighter) {
        return (fighter ? TestShip.fighter() : TestShip.ship()).name(name).hullId(hullId).owner(owner).build();
    }

    private static ApplyDamageResultAPI damage(float hull, float armor, float shields, float emp) {
        ApplyDamageResultAPI result = mock(ApplyDamageResultAPI.class);
        when(result.getDamageToHull()).thenReturn(hull);
        when(result.getTotalDamageToArmor()).thenReturn(armor);
        when(result.getDamageToShields()).thenReturn(shields);
        when(result.getEmpDamage()).thenReturn(emp);
        return result;
    }

    @Test
    void shipSelectorsFindThePlayerTheFirstFightingEnemyOrAHull() {
        ShipAPI player = ship("ISS Hope", "eagle", PLAYER_SIDE, false);
        ShipAPI enemyFighter = ship("Talon", "talon", CombatShips.ENEMY_SIDE, true);
        ShipAPI wreck = ship("Wreck", "hound", CombatShips.ENEMY_SIDE, false);
        when(wreck.isHulk()).thenReturn(true);
        ShipAPI enemy = ship("Hound", "hound", CombatShips.ENEMY_SIDE, false);
        CombatEngineAPI engine = game.combat().add(player, enemyFighter, wreck, enemy).playerShip(player).engine();

        assertSame(player, CombatShips.find(engine, CombatShips.PLAYER));
        assertSame(enemy, CombatShips.find(engine, CombatShips.ENEMY));
        assertSame(enemy, CombatShips.find(engine, "hound"));
        assertSame(player, CombatShips.find(engine, "iss hope"));
        assertNull(CombatShips.find(engine, "onslaught"));
        assertTrue(CombatShips.anyEnemyFighting(engine));
        when(enemy.isAlive()).thenReturn(false);
        assertFalse(CombatShips.anyEnemyFighting(engine));
    }

    @Test
    void theAllySelectorSkipsThePlayerShipAndASidelinedPlayerEndsNoBattle() {
        ShipAPI player = ship("ISS Hope", "eagle", PLAYER_SIDE, false);
        ShipAPI ally = ship("HSS Bulwark", "dominator", PLAYER_SIDE, false);
        ShipAPI enemy = ship("Hound", "hound", CombatShips.ENEMY_SIDE, false);
        CombatEngineAPI engine = game.combat().add(player, ally, enemy).playerShip(player).engine();
        player.setCustomData(SpawnFleetStep.SIDELINED_KEY, true);

        assertSame(ally, CombatShips.find(engine, CombatShips.ALLY));
        assertNull(RecordDamageStep.EndCondition.ONE_SIDE_LEFT.sideGone(engine));
        when(ally.isAlive()).thenReturn(false);
        assertNull(CombatShips.find(engine, CombatShips.ALLY));
        assertEquals("no player-side ships left", RecordDamageStep.EndCondition.ONE_SIDE_LEFT.sideGone(engine));
        assertNull(RecordDamageStep.EndCondition.NO_ENEMIES.sideGone(engine));
        when(enemy.isAlive()).thenReturn(false);
        assertEquals("no enemies left", RecordDamageStep.EndCondition.NO_ENEMIES.sideGone(engine));
        assertNull(RecordDamageStep.EndCondition.TIME_ONLY.sideGone(engine));
    }

    @Test
    void battleLinesFaceEachOtherAcrossTheMiddleOfTheMap() {
        assertEquals(new Vector2f(-SpawnStep.SPACING, -1250f), SpawnFleetStep.battleLineLocation(false, 2500f, 0, 3));
        assertEquals(new Vector2f(SpawnStep.SPACING, -1250f), SpawnFleetStep.battleLineLocation(false, 2500f, 2, 3));
        assertEquals(new Vector2f(0f, 1250f), SpawnFleetStep.battleLineLocation(true, 2500f, 0, 1));
    }

    @Test
    void damageIsSummedPerSideAndPerShipWithFightersOnlyInTheSideTotals() throws Exception {
        DamageTally tally = new DamageTally();
        ShipAPI hound = ship("Hound", "hound", CombatShips.ENEMY_SIDE, false);
        ShipAPI talon = ship("Talon", "talon", CombatShips.ENEMY_SIDE, true);
        ShipAPI eagle = ship("ISS Hope", "eagle", PLAYER_SIDE, false);

        tally.record(CombatShips.ENEMY_SIDE, hound, damage(100f, 50f, 0f, 20f));
        tally.record(CombatShips.ENEMY_SIDE, hound, damage(0f, 0f, 200f, 0f));
        tally.record(CombatShips.ENEMY_SIDE, talon, damage(30f, 0f, 0f, 0f));
        tally.record(PLAYER_SIDE, eagle, damage(0f, 10f, 40f, 0f));

        assertEquals(380f, tally.enemySideTotal());
        assertEquals(50f, tally.playerSideTotal());
        JSONObject json = tally.toJson(10f);
        assertEquals(38.0, json.getJSONObject("enemySideTook").getDouble("totalPerSecond"), 1e-4);
        assertEquals(20.0, json.getJSONObject("enemySideTook").getDouble("emp"), 1e-4);
        assertEquals(350.0, json.getJSONObject("enemySideShipsTook").getJSONObject("Hound (hound)").getDouble("total"), 1e-4);
        assertEquals(1, json.getJSONObject("enemySideShipsTook").length());
        assertEquals(1, json.getJSONObject("playerSideShipsTook").length());
    }

    @Test
    void sameNamedShipsStaySeparateAndTheSidelinedPlayerShipCountsNowhere() throws Exception {
        ShipAPI player = ship("ISS Hope", "eagle", PLAYER_SIDE, false);
        player.setCustomData(SpawnFleetStep.SIDELINED_KEY, true);
        ShipAPI ally = ship("HSS Bulwark", "dominator", PLAYER_SIDE, false);
        ShipAPI enemy = ship("HSS Bulwark", "dominator", CombatShips.ENEMY_SIDE, false);
        ShipAPI enemyTwin = ship("HSS Bulwark", "dominator", CombatShips.ENEMY_SIDE, false);
        CombatEngineAPI engine = game.combat().add(player, ally, enemy, enemyTwin).playerShip(player).engine();
        DamageTally tally = new DamageTally();
        tally.watch(engine);

        tally.reportDamageApplied(null, player, damage(7_000_000f, 0f, 0f, 0f));
        tally.reportDamageApplied(null, ally, damage(100f, 0f, 0f, 0f));
        tally.reportDamageApplied(null, enemy, damage(200f, 0f, 0f, 0f));
        tally.reportDamageApplied(null, enemyTwin, damage(300f, 0f, 0f, 0f));

        assertEquals(100f, tally.playerSideTotal());
        JSONObject json = tally.toJson(10f);
        assertEquals(1, json.getJSONObject("playerSideShipsTook").length());
        assertEquals(100.0, json.getJSONObject("playerSideShipsTook").getJSONObject("HSS Bulwark (dominator)").getDouble("total"), 1e-4);
        assertEquals(200.0, json.getJSONObject("enemySideShipsTook").getJSONObject("HSS Bulwark (dominator)").getDouble("total"), 1e-4);
        assertEquals(300.0, json.getJSONObject("enemySideShipsTook").getJSONObject("HSS Bulwark (dominator) #2").getDouble("total"), 1e-4);
    }

    @Test
    void theBattleRecordCountsLossesDeploymentPointsAndHullLeftPerSide() throws Exception {
        FleetMemberAPI allyMember = TestMember.member().hullId("dominator").deploymentPoints(20f).build();
        FleetMemberAPI enemyMember = TestMember.member().hullId("dominator").deploymentPoints(12f).build();
        FleetMemberAPI fleeingMember = TestMember.member().hullId("hound").deploymentPoints(8f).build();
        ShipAPI player = ship("ISS Hope", "eagle", PLAYER_SIDE, false);
        player.setCustomData(SpawnFleetStep.SIDELINED_KEY, true);
        ShipAPI ally = TestShip.ship().name("HSS Bulwark").owner(PLAYER_SIDE).member(allyMember).hitpoints(600f, 1000f).build();
        ShipAPI enemy = TestShip.ship().name("V-HSS Bulwark").owner(CombatShips.ENEMY_SIDE).member(enemyMember).build();
        ShipAPI fleeing = TestShip.ship().name("V-Hound").owner(CombatShips.ENEMY_SIDE).member(fleeingMember).hitpoints(250f, 500f).build();
        TestCombat combat = game.combat().add(player, ally, enemy, fleeing).playerShip(player);
        CombatEngineAPI engine = combat.engine();
        BattleTally battleTally = new BattleTally();
        battleTally.watch(engine);

        assertNull(RecordBattleStep.winner(battleTally));
        when(enemy.isHulk()).thenReturn(true);
        combat.ships().remove(fleeing);
        battleTally.watch(engine);

        assertEquals(RecordBattleStep.PLAYER_SIDE_WON, RecordBattleStep.winner(battleTally));
        JSONObject enemySide = battleTally.sideJson(CombatShips.ENEMY_SIDE, 10f, null);
        assertEquals(2, enemySide.getInt("shipsDeployed"));
        assertEquals(1, enemySide.getInt("shipsDestroyed"));
        assertEquals(1, enemySide.getInt("shipsRetreated"));
        assertEquals(12.0, enemySide.getDouble("deploymentPointsLost"), 1e-4);
        assertEquals(8.0, enemySide.getDouble("deploymentPointsRetreated"), 1e-4);
        assertEquals(250.0 / 1500.0, enemySide.getDouble("hullFractionRemaining"), 1e-4);
        assertEquals("retreated", enemySide.getJSONObject("ships").getJSONObject("V-Hound (hound)").getString("outcome"));
        JSONObject playerSide = battleTally.sideJson(PLAYER_SIDE, 10f, null);
        assertEquals(1, playerSide.getInt("shipsDeployed"));
        assertEquals(0.6, playerSide.getDouble("hullFractionRemaining"), 1e-4);
    }

    @Test
    void theVanillaTwinsShipsGetADistinctNamePrefix() {
        FleetMemberAPI twin = TestMember.member().shipName("HSS Bulwark").build();

        PipelineFleetStep.markVanillaNames(TestFleet.of(twin));

        assertEquals("V-HSS Bulwark", twin.getShipName());
    }

    @Test
    void shotsAreCountedPerWeaponAndSideAgainstTheMountsThatSideFields() throws Exception {
        WeaponAPI vulcan = mock(WeaponAPI.class);
        when(vulcan.getId()).thenReturn("vulcan");
        WeaponAPI tachyonLance = mock(WeaponAPI.class);
        when(tachyonLance.getId()).thenReturn("tachyonlance");
        when(tachyonLance.isBeam()).thenReturn(true);
        ShipAPI ally = ship("HSS Bulwark", "dominator", PLAYER_SIDE, false);
        when(ally.getAllWeapons()).thenReturn(List.of(vulcan, vulcan, tachyonLance));
        ShipAPI enemy = ship("V-Hound", "hound", CombatShips.ENEMY_SIDE, false);
        ShipAPI sidelined = ship("ISS Hope", "eagle", PLAYER_SIDE, false);
        sidelined.setCustomData(SpawnFleetStep.SIDELINED_KEY, true);
        BattleTally battleTally = new BattleTally();
        battleTally.arm(ally);
        battleTally.arm(enemy);

        for (int shot = 0; shot < 40; shot++) {
            battleTally.countShot(ally, "vulcan");
        }
        battleTally.countShot(enemy, "vulcan");
        battleTally.countShot(sidelined, "vulcan");

        JSONObject allyWeapons = battleTally.sideJson(PLAYER_SIDE, 10f, null).getJSONObject("weapons");
        assertEquals(2, allyWeapons.getJSONObject("vulcan").getInt("mounts"));
        assertEquals(2.0, allyWeapons.getJSONObject("vulcan").getDouble("shotsPerMountPerSecond"), 1e-4);
        assertFalse(allyWeapons.has("tachyonlance"));
        JSONObject enemyVulcan = battleTally.sideJson(CombatShips.ENEMY_SIDE, 10f, null).getJSONObject("weapons").getJSONObject("vulcan");
        assertEquals(1, enemyVulcan.getInt("shots"));
        assertFalse(enemyVulcan.has("shotsPerMountPerSecond"));
    }

    @Test
    void aWreckStillCountsForTheSideItStartedOn() {
        ShipAPI enemy = ship("Lasher", "lasher", CombatShips.ENEMY_SIDE, false);
        CombatEngineAPI engine = game.combat().add(enemy).engine();
        DamageTally tally = new DamageTally();
        tally.watch(engine);

        when(enemy.getOwner()).thenReturn(100);
        tally.reportDamageApplied(null, enemy, damage(500f, 0f, 0f, 0f));

        assertEquals(500f, tally.enemySideTotal());
        assertEquals(0f, tally.playerSideTotal());
    }

    @Test
    void statsAreWrittenWithTheirModsBySource() throws Exception {
        MutableStat speed = new MutableStat(100f);
        speed.modifyPercent("exiledSector_tree", 20f, "Engine tuning");
        speed.modifyMult("hullmod_safety", 1.5f);
        StatBonus range = new StatBonus();
        range.modifyFlat("exiledSector_tree", 100f);

        JSONObject speedJson = ShipStatsDump.statJson(speed);
        JSONObject rangeJson = ShipStatsDump.bonusJson(range);

        assertEquals("maxSpeed", ShipStatsDump.statName("getMaxSpeed"));
        assertEquals(180.0, speedJson.getDouble("modified"), 1e-4);
        assertEquals("Engine tuning", speedJson.getJSONObject("percent").getJSONObject("exiledSector_tree").getString("desc"));
        assertEquals(1.5, speedJson.getJSONObject("mult").getDouble("hullmod_safety"), 1e-4);
        assertEquals(100.0, rangeJson.getDouble("flatTotal"), 1e-4);
    }

    @Test
    void enemiesSpawnInARowAheadAndAlliesBeside() {
        Vector2f centre = new Vector2f(0f, -1500f);

        Vector2f lone = SpawnStep.spawnLocation(centre, true, 2500f, 0, 1);
        Vector2f leftOfTwo = SpawnStep.spawnLocation(centre, true, 2500f, 0, 2);
        Vector2f ally = SpawnStep.spawnLocation(centre, false, 800f, 0, 1);

        assertEquals(List.of(0f, 1000f), List.of(lone.x, lone.y));
        assertEquals(List.of(-SpawnStep.SPACING / 2f, 1000f), List.of(leftOfTwo.x, leftOfTwo.y));
        assertEquals(List.of(800f, -1500f), List.of(ally.x, ally.y));
    }

    @Test
    void combatStepsFailOutsideCombat() throws Throwable {
        game.global().when(Global::getCurrentState).thenReturn(GameState.CAMPAIGN);
        StepContext context = HarnessStepsTest.context(new HarnessLog(), 0, 0f);

        for (HarnessStep step : List.of(new SpawnStep("hound_Standard", SpawnStep.side("enemy"), 1000f, 1), new AutopilotStep(true),
                new SpeedStep(2f), new RecordStatsStep(CombatShips.PLAYER, "stats"), new RecordDamageStep("damage", 5f, RecordDamageStep.EndCondition.TIME_ONLY, 0f),
                new RecordBattleStep("battle", 5f), new EndSimulationStep())) {
            StepOutcome outcome = step.advance(context);
            assertTrue(outcome.finished() && !outcome.passed(), step.name() + ": " + outcome.detail());
        }
    }

    @Test
    void campaignSetupStepsFailOutsideTheCampaign() throws Throwable {
        game.global().when(Global::getCurrentState).thenReturn(GameState.COMBAT);
        StepContext context = HarnessStepsTest.context(new HarnessLog(), 0, 0f);

        for (HarnessStep step : List.of(new AddShipStep("eagle_Assault", 1, AddShipStep.Loadout.parse(new JSONObject())), new SaveGameStep(),
                new AddCargoStep("fuel", 10), new FoundColonyStep(4, List.of(), Map.of(), true), new OpenChartStep(OpenChartStep.Options.parse(new JSONObject(), 1L)), new LockPhasePlanetStep(null), new DefeatChartBossStep(),
                new LeaveChartStep(), new PassDaysStep(10f, 50), new ExpectPhasePullStep("pull"), new ExpectPhasedPlanetStep())) {
            StepOutcome outcome = step.advance(context);
            assertTrue(outcome.finished() && !outcome.passed(), step.name() + ": " + outcome.detail());
        }
    }
}
