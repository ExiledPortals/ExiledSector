package exiledsector.charts.anomaly.stormfront;

import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignClockAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignTerrainAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.PluginPickerAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.MutableFleetStatsAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.ShipRoles;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.SalvageGenFromSeed.SDMParams;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.ChartIds;
import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.anomaly.StarAnomalies;
import exiledsector.charts.anomaly.stellarflares.StellarFlares;
import exiledsector.charts.anomaly.debris.DormantFleets;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.loot.ChartFleetLedger;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.run.cleanup.ChartDefenderTallies;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StormFrontTest {

    private static final String FRIGATE_VARIANT = "glimmer_Assault";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private StarSystemAPI system;
    private float elapsedDays;
    private final List<CampaignTerrainAPI> terrain = new ArrayList<>();
    private final List<String> joinedVariants = new ArrayList<>();

    @BeforeEach
    void setUp() {
        CampaignClockAPI clock = game.clock();
        when(clock.getTimestamp()).thenReturn(100L);
        when(clock.getElapsedDaysSince(anyLong())).thenAnswer(invocation -> elapsedDays);
        system = mock(StarSystemAPI.class);
        when(system.getTerrainCopy()).thenReturn(terrain);
    }

    private PlanetAPI planet(String id, float x, float y) {
        PlanetAPI planet = mock(PlanetAPI.class);
        when(planet.getId()).thenReturn(id);
        when(planet.getName()).thenReturn(id);
        when(planet.getLocation()).thenReturn(new Vector2f(x, y));
        when(planet.getRadius()).thenReturn(100f);
        return planet;
    }

    private StormFrontTerrainPlugin front(StormCourse path) {
        return front(new StormFrontTerrainPlugin.Params("run1", path, List.of("inner"), 100L, 3L, false, 0f));
    }

    private StormFrontTerrainPlugin front(StormFrontTerrainPlugin.Params params) {
        CampaignTerrainAPI entity = mock(CampaignTerrainAPI.class);
        Vector2f location = new Vector2f();
        when(entity.getLocation()).thenReturn(location);
        when(entity.getContainingLocation()).thenReturn(system);
        doAnswer(invocation -> {
            location.set(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(entity).setFixedLocation(anyFloat(), anyFloat());
        StormFrontTerrainPlugin front = new StormFrontTerrainPlugin();
        front.init(StormFront.TERRAIN_ID, entity, params);
        when(entity.getPlugin()).thenReturn(front);
        terrain.add(entity);
        return front;
    }

    @Test
    void generationAddsOneTaggedFrontReachingPastTheOutermostWorld() {
        PlanetAPI star = planet("star", 0f, 0f);
        when(star.isStar()).thenReturn(true);
        PlanetAPI inner = planet("inner", 3000f, 0f);
        PlanetAPI outer = planet("outer", 0f, 9000f);
        when(system.getPlanets()).thenReturn(List.of(star, inner, outer));
        CampaignTerrainAPI added = mock(CampaignTerrainAPI.class);
        when(system.addTerrain(anyString(), any())).thenReturn(added);
        AnomalyContentSite site = new AnomalyContentSite(system, "run1", 4, "pirates", ChartGenContext.none(), List.of(), new Vector2f(),
                spot -> true, salt -> new Random(salt));

        StormFront.INSTANCE.generate(site);

        ArgumentCaptor<Object> params = ArgumentCaptor.forClass(Object.class);
        verify(system).addTerrain(eq(StormFront.TERRAIN_ID), params.capture());
        StormFrontTerrainPlugin.Params front = (StormFrontTerrainPlugin.Params) params.getValue();
        assertEquals("run1", front.runId());
        assertEquals(List.of("inner", "outer"), front.markIds());
        StormPath path = assertInstanceOf(StormPath.class, front.course());
        assertEquals(9100f + StormRules.EDGE_MARGIN, path.edgeRadius(), 0.01f);
        assertEquals(StormRules.BAND_WIDTH, path.bandWidth());
        assertEquals(StormRules.CROSSING_DAYS, path.crossingDays());
        assertEquals(100L, front.startTimestamp());
        assertFalse(front.solar());
        assertEquals(0f, front.heldSlowShare());
        verify(added).addTag(StormFront.FRONT_TAG);
        assertTrue(site.placed().contains(added));
    }

    private StormFrontTerrainPlugin.Params generated(ChartGenContext context) {
        CampaignTerrainAPI added = mock(CampaignTerrainAPI.class);
        when(system.addTerrain(anyString(), any())).thenReturn(added);
        StormFront.INSTANCE.generate(new AnomalyContentSite(system, "run1", 4, "pirates", context, List.of(), new Vector2f(), spot -> true,
                salt -> new Random(salt)));
        ArgumentCaptor<Object> params = ArgumentCaptor.forClass(Object.class);
        verify(system).addTerrain(eq(StormFront.TERRAIN_ID), params.capture());
        return (StormFrontTerrainPlugin.Params) params.getValue();
    }

    private static ChartGenContext withLine(ChartModifier line, float value, String... anomalyIds) {
        return ChartGenContext.of(List.of(new ChartGenContext.AppliedEffect(line, value))).withAnomalies(List.of(anomalyIds));
    }

    @Test
    void aCapturedFrontCirclesTheBlackHoleThroughItsDerelicts() throws Exception {
        ChartTables.loadAnomalies();
        PlanetAPI hole = planet("hole", 0f, 0f);
        when(hole.isStar()).thenReturn(true);
        when(system.getPlanets()).thenReturn(List.of(hole));
        when(system.getStar()).thenReturn(hole);

        StormFrontTerrainPlugin.Params front = generated(withLine(ChartModifier.CHART_STORM_FRONT_CAPTURED, 1f, StarAnomalies.BLACK_HOLE.id(),
                StormFront.ANOMALY_ID));

        StormOrbit orbit = assertInstanceOf(StormOrbit.class, front.course());
        assertEquals(100f + StormRules.CAPTURED_INNER_GAP, orbit.innerRadius());
        assertEquals(StarAnomalies.DERELICT_REACH + StormRules.CAPTURED_OUTER_MARGIN, orbit.outerRadius());
        assertEquals(StormRules.BAND_WIDTH, orbit.bandWidth());
    }

    @Test
    void aCapturedFrontWithoutABlackHoleStillCrossesTheSystem() throws Exception {
        ChartTables.loadAnomalies();
        PlanetAPI inner = planet("inner", 3000f, 0f);
        when(system.getPlanets()).thenReturn(List.of(inner));

        StormFrontTerrainPlugin.Params front = generated(withLine(ChartModifier.CHART_STORM_FRONT_CAPTURED, 1f, StormFront.ANOMALY_ID));

        assertInstanceOf(StormPath.class, front.course());
    }

    @Test
    void aSolarFrontNeedsStellarFlaresInTheSystem() throws Exception {
        ChartTables.loadAnomalies();
        PlanetAPI inner = planet("inner", 3000f, 0f);
        when(system.getPlanets()).thenReturn(List.of(inner));

        assertTrue(generated(withLine(ChartModifier.CHART_STORM_FRONT_LUCKY_BIOME_MODIFIERS, 1f, StellarFlares.ANOMALY_ID, StormFront.ANOMALY_ID))
                .solar());
    }

    @Test
    void aFrontWithoutStellarFlaresKeepsItsIonColours() throws Exception {
        ChartTables.loadAnomalies();
        PlanetAPI inner = planet("inner", 3000f, 0f);
        when(system.getPlanets()).thenReturn(List.of(inner));

        assertFalse(generated(withLine(ChartModifier.CHART_STORM_FRONT_LUCKY_BIOME_MODIFIERS, 1f, StormFront.ANOMALY_ID)).solar());
    }

    @Test
    void theEyeOfTheStormLineSetsTheHeldSlowShare() {
        PlanetAPI inner = planet("inner", 3000f, 0f);
        when(system.getPlanets()).thenReturn(List.of(inner));

        assertEquals(0.8f, generated(withLine(ChartModifier.CHART_STORM_FRONT_HELD_SPEED_PERCENT, 80f)).heldSlowShare(), 1e-6f);
    }

    @Test
    void theFrontSlowsWhileThePlayerFleetIsInside() {
        StormPath path = new StormPath(0f, 10000f, 3000f, 30f);
        StormFrontTerrainPlugin front = front(new StormFrontTerrainPlugin.Params("run1", path, List.of(), 100L, 3L, false, 0.8f));
        CampaignFleetAPI player = mock(CampaignFleetAPI.class);
        when(player.isPlayerFleet()).thenReturn(true);
        MutableFleetStatsAPI stats = mock(MutableFleetStatsAPI.class);
        when(stats.getSensorRangeMod()).thenReturn(new StatBonus());
        when(player.getStats()).thenReturn(stats);
        CampaignFleetAPI other = mock(CampaignFleetAPI.class);
        when(other.getStats()).thenReturn(stats);

        front.applyEffect(player, 10f);
        front.applyEffect(other, 10f);
        elapsedDays = 15f;
        front.advance(0.1f);

        assertEquals(path.centre(7f).x, front.getEntity().getLocation().x, 0.01f);
        elapsedDays = 30f;
        assertFalse(front.isDone());
        elapsedDays = 38f;
        assertTrue(front.isDone());
    }

    @Test
    void aCapturedFrontNeverLeaves() {
        StormFrontTerrainPlugin front = front(new StormOrbit(0f, 0f, 600f, 8000f, 3000f, 0f, 30f));

        elapsedDays = 1000f;
        front.advance(0.1f);

        assertFalse(front.isDone());
        assertTrue(front.captured());
        assertNotNull(StormFront.INSTANCE.intelText(new AnomalyRun(null, system)));
    }

    @Test
    void theFrontFollowsItsPathThenDissipates() {
        StormFrontTerrainPlugin front = front(new StormPath(0f, 10000f, 3000f, 30f));
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.getLocation()).thenReturn(new Vector2f(0f, 0f));
        when(fleet.getContainingLocation()).thenReturn(system);

        elapsedDays = 15f;
        front.advance(0.1f);
        assertEquals(0f, front.getEntity().getLocation().x, 0.01f);
        assertSame(front, StormFront.frontHolding(fleet));
        AnomalyRun anomalyRun = new AnomalyRun(null, system);
        assertNotNull(StormFront.INSTANCE.intelText(anomalyRun));

        elapsedDays = 30f;
        assertTrue(front.isDone());
        assertNull(StormFront.frontHolding(fleet));
        assertNull(StormFront.INSTANCE.intelText(anomalyRun));
    }

    @Test
    void fleetsInsideLoseSensorRange() {
        StormFrontTerrainPlugin front = front(new StormPath(0f, 10000f, 3000f, 30f));
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        MutableFleetStatsAPI stats = mock(MutableFleetStatsAPI.class);
        StatBonus sensorRange = new StatBonus();
        when(stats.getSensorRangeMod()).thenReturn(sensorRange);
        when(fleet.getStats()).thenReturn(stats);

        front.applyEffect(fleet, 0.1f);

        verify(stats).addTemporaryModMult(eq(StormFrontTerrainPlugin.SENSOR_MOD_DAYS), eq(StormFrontTerrainPlugin.SENSOR_MOD_ID), any(),
                eq(StormRules.SENSOR_RANGE_MULT), eq(sensorRange));
    }

    @Test
    void leavingTheChartLiftsTheSensorPenaltyAndTheTerrainKey() {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        MutableFleetStatsAPI stats = mock(MutableFleetStatsAPI.class);
        StatBonus sensorRange = new StatBonus();
        sensorRange.modifyMult(StormFrontTerrainPlugin.SENSOR_MOD_ID, StormRules.SENSOR_RANGE_MULT);
        when(stats.getSensorRangeMod()).thenReturn(sensorRange);
        when(fleet.getStats()).thenReturn(stats);
        MemoryAPI fleetMemory = mock(MemoryAPI.class);
        when(fleet.getMemoryWithoutUpdate()).thenReturn(fleetMemory);

        StormFront.INSTANCE.clearFrom(fleet);
        StormFront.INSTANCE.clearFrom(null);

        verify(stats).removeTemporaryMod(StormFrontTerrainPlugin.SENSOR_MOD_ID);
        assertNull(sensorRange.getMultBonus(StormFrontTerrainPlugin.SENSOR_MOD_ID));
        verify(fleetMemory).unset("$terrain_" + StormFront.TERRAIN_ID);
    }

    @Test
    void puffsFillTheBandWithinTheirCaps() {
        StormPath path = new StormPath(0f, 10000f, 3000f, 30f);
        List<StormFrontTerrainPlugin.Puff> puffs = StormFrontTerrainPlugin.puffs(path, 1L);

        assertTrue(puffs.size() >= StormFrontTerrainPlugin.MIN_PUFFS && puffs.size() <= StormFrontTerrainPlugin.MAX_PUFFS);
        for (StormFrontTerrainPlugin.Puff puff : puffs) {
            assertTrue(Math.abs(puff.along()) <= path.bandWidth() / 2f);
            assertTrue(Math.abs(puff.across()) <= path.bandLength() / 2f);
        }
        assertEquals(1f, StormFrontTerrainPlugin.endFade(0f, path.bandLength()));
        assertEquals(0f, StormFrontTerrainPlugin.endFade(path.bandLength() / 2f, path.bandLength()));
    }

    @Test
    void theRedactedFrigatesCountTowardTheLootOfAFleetThatKeepsItsOwnLedger() {
        CampaignFleetAPI ledgered = fleetFightingInTheFront();
        frigateJoining(ledgered);
        MemoryAPI memory = ledgered.getMemoryWithoutUpdate();
        memory.set(ChartIds.START_FP_MEMORY_KEY, 40f);
        memory.set(ChartIds.START_DP_MEMORY_KEY, 60f);

        StormFront.reinforce(ledgered);

        assertEquals(45f, ChartFleetLedger.recordedStartFleetPoints(memory));
        assertEquals(67f, memory.getFloat(ChartIds.START_DP_MEMORY_KEY));
    }

    @Test
    void aFleetWithoutItsOwnLedgerGetsNoneFromTheRedactedFrigates() {
        CampaignFleetAPI unledgered = fleetFightingInTheFront();
        frigateJoining(unledgered);

        StormFront.reinforce(unledgered);

        assertFalse(ChartFleetLedger.recordedOwnStart(unledgered.getMemoryWithoutUpdate()));
    }

    private void frigateJoining(CampaignFleetAPI engaged) {
        when(game.sector().getPluginPicker()).thenReturn(mock(PluginPickerAPI.class));
        FleetMemberAPI frigate = TestMember.member().hullSize(HullSize.FRIGATE).fleetPoints(5).deploymentPoints(7f).build();
        when(engaged.getFleetData().addFleetMember(anyString())).thenReturn(frigate);
    }

    private CampaignFleetAPI fleetFightingInTheFront(String... tags) {
        ChartRun run = LiveAnomalyRuns.run(LiveAnomalyRuns.SITE_TIER, StormFront.ANOMALY_ID);
        run.recordAtlasTreeLines(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_STORM_FRONT_REDACTED_FRIGATES, 1f)));
        ChartRuns.replace(run);
        when(system.getOptionalUniqueId()).thenReturn(ChartIds.systemId(LiveAnomalyRuns.RUN_ID));
        StormFrontTerrainPlugin front = front(new StormPath(0f, 10000f, 3000f, 30f));
        CampaignFleetAPI playerFleet = game.playerFleet();
        when(playerFleet.getLocation()).thenReturn(new Vector2f(0f, 0f));
        when(playerFleet.getContainingLocation()).thenReturn(system);
        elapsedDays = 15f;
        front.advance(0.1f);
        FactionAPI remnant = mock(FactionAPI.class);
        when(remnant.getVariantsForRole(ShipRoles.COMBAT_SMALL)).thenReturn(Set.of(FRIGATE_VARIANT));
        when(game.sector().getFaction(RedactedFront.FACTION_ID)).thenReturn(remnant);
        ShipVariantAPI frigate = TestVariant.of(HullSize.FRIGATE);
        when(game.settings().doesVariantExist(FRIGATE_VARIANT)).thenReturn(true);
        when(game.settings().getVariant(FRIGATE_VARIANT)).thenReturn(frigate);
        CampaignFleetAPI engaged = TestFleet.fleet().build();
        when(engaged.getId()).thenReturn("engaged");
        when(engaged.getContainingLocation()).thenReturn(system);
        when(engaged.isHostileTo(playerFleet)).thenReturn(true);
        when(engaged.getFleetData().addFleetMember(anyString())).thenAnswer(call -> {
            joinedVariants.add(call.getArgument(0));
            return null;
        });
        for (String tag : tags) {
            when(engaged.hasTag(tag)).thenReturn(true);
        }
        return engaged;
    }

    @Test
    void everyFightInsideTheFrontDrawsTheRedactedFrigatesOnlyOnce() {
        CampaignFleetAPI engaged = fleetFightingInTheFront();

        StormFront.reinforce(engaged);
        StormFront.INSTANCE.dialogFor(AnomalyRun.in(system), engaged);
        StormFront.reinforce(engaged);

        assertEquals(List.of(FRIGATE_VARIANT), joinedVariants);
        assertTrue(engaged.hasTag(RedactedFront.JOINED_TAG));
    }

    @Test
    void enemyFleetsPulledIntoTheBattleDrawTheRedactedFrigatesTooBeforeTheFightIsBuilt() {
        CampaignFleetAPI engaged = fleetFightingInTheFront();
        StormFront.INSTANCE.dialogFor(AnomalyRun.in(system), engaged);
        CampaignFleetAPI pulledIn = TestFleet.fleet().build();
        when(pulledIn.getId()).thenReturn("pulledIn");
        when(pulledIn.getContainingLocation()).thenReturn(system);
        when(pulledIn.isHostileTo(game.playerFleet())).thenReturn(true);
        List<String> pulledInVariants = new ArrayList<>();
        when(pulledIn.getFleetData().addFleetMember(anyString())).thenAnswer(call -> {
            pulledInVariants.add(call.getArgument(0));
            return null;
        });
        BattleAPI battle = mock(BattleAPI.class);
        when(battle.isPlayerInvolved()).thenReturn(true);
        when(battle.getNonPlayerSide()).thenReturn(List.of(engaged, pulledIn));
        CampaignFleetAPI combinedEnemy = TestFleet.fleet().build();
        when(combinedEnemy.getBattle()).thenReturn(battle);

        StormFront.reinforceBattleOf(combinedEnemy);
        StormFront.reinforceBattleOf(combinedEnemy);

        assertEquals(List.of(FRIGATE_VARIANT), joinedVariants);
        assertEquals(List.of(FRIGATE_VARIANT), pulledInVariants);
        verify(battle, times(1)).genCombined(true);
    }

    @Test
    void aDormantFleetWaitsForItsCorruptionBeforeTheFrigatesJoin() {
        CampaignFleetAPI dormant = fleetFightingInTheFront(DormantFleets.FLEET_TAG);
        dormant.getMemoryWithoutUpdate().set(DormantFleets.DORMANT_KEY, true);

        StormFront.INSTANCE.dialogFor(AnomalyRun.in(system), dormant);
        assertTrue(joinedVariants.isEmpty());

        dormant.getMemoryWithoutUpdate().unset(DormantFleets.DORMANT_KEY);
        StormFront.reinforce(dormant);
        assertEquals(List.of(FRIGATE_VARIANT), joinedVariants);
    }

    @Test
    void salvageDefendersBuiltAtASiteInsideTheFrontDrawTheRedactedFrigatesOnlyOnce() {
        CampaignFleetAPI defenders = fleetFightingInTheFront();
        when(defenders.getContainingLocation()).thenReturn(null);
        when(defenders.isHostileTo(game.playerFleet())).thenAnswer(call -> defenders.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_MAKE_HOSTILE));
        SectorEntityToken site = mock(SectorEntityToken.class);
        when(site.getContainingLocation()).thenReturn(system);
        when(site.hasTag(ChartIds.runTag(LiveAnomalyRuns.RUN_ID))).thenReturn(true);
        when(site.getMemoryWithoutUpdate()).thenReturn(new Memory());
        SDMParams params = new SDMParams();
        params.entity = site;
        params.factionId = Factions.DERELICT;
        ChartDefenderTallies tallies = new ChartDefenderTallies();

        tallies.modifyFleet(params, defenders, new Random(1L), false);
        tallies.modifyFleet(params, defenders, new Random(1L), false);
        site.getMemoryWithoutUpdate().set(ChartIds.VANILLA_DEFENDER_FLEET_MEMORY_KEY, defenders);
        defenders.getMemoryWithoutUpdate().clear();
        ChartDefenderTallies.prepareStoredDefenders(site);

        assertEquals(List.of(FRIGATE_VARIANT), joinedVariants);
    }
}
