package exiledsector.charts.content;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.charts.atlas.AtlasRunNode;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.ChartIds;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.skirmish.FactionSkirmish;
import exiledsector.charts.anomaly.skirmish.SkirmishFight;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.officer.OfficerRanks;
import exiledsector.charts.officer.turn.Intent;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChartContentGeneratorTest {

    private static final String RUN_ID = "run1";
    private static final Vector2f WORMHOLE = new Vector2f(6000f, 0f);

    @RegisterExtension
    final TestGame game = new TestGame();

    private SectorAPI sector;
    private StarSystemAPI system;
    private PlanetAPI star;
    private final List<SectorEntityToken> inSystem = new ArrayList<>();
    private FakeChartContentEngine engine;

    @BeforeEach
    void setUp() throws Exception {
        ChartTables.loadShipped();
        sector = mock(SectorAPI.class);
        when(sector.getFaction(anyString())).thenReturn(mock(FactionAPI.class));
        system = mock(StarSystemAPI.class);
        star = mock(PlanetAPI.class);
        when(star.isStar()).thenReturn(true);
        when(star.getRadius()).thenReturn(500f);
        when(star.getLocation()).thenReturn(new Vector2f());
        when(system.getPlanets()).thenReturn(List.of(star));
        when(system.getCenter()).thenReturn(star);
        when(system.getStar()).thenReturn(star);
        when(system.createToken(anyFloat(), anyFloat())).thenAnswer(invocation -> {
            SectorEntityToken token = mock(SectorEntityToken.class);
            when(token.getLocation()).thenReturn(new Vector2f(invocation.<Float>getArgument(0), invocation.<Float>getArgument(1)));
            return token;
        });
        doAnswer(invocation -> inSystem.add(invocation.getArgument(0))).when(system).addEntity(any());
        doAnswer(invocation -> inSystem.remove(invocation.<SectorEntityToken>getArgument(0))).when(system).removeEntity(any());
        engine = FakeChartContentEngine.install(new FakeChartContentEngine().offering(-4000f, 0f, 0f, 5000f, 0f, -5000f, 6500f, 0f));
    }

    private ChartContent generate(long seed, int tier) {
        return generate(seed, tier, ChartGenContext.none());
    }

    private ChartContent generate(long seed, int tier, ChartGenContext context) {
        return ChartContentGenerator.generate(sector, system, RUN_ID, seed, tier, WORMHOLE, context, null, ChartAnomalies.planned(context));
    }

    private void useStationBosses() {
        TestBosses.use(game.settings(), List.of(new ChartBosses.Definition(ChartBossType.STATION, 1f, 1, 15, 0.5f)),
                List.of(new ChartBosses.Station("station2_Standard", Set.of(), 1, 15, 1f)));
    }

    private ChartContent skirmish() {
        return skirmish(skirmishContext());
    }

    private ChartContent skirmish(ChartGenContext context) {
        game.sector();
        ChartRuns.store(new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1));
        return ChartContentGenerator.generate(sector, system, RUN_ID, 11L, 8, WORMHOLE, context, null, List.of(FactionSkirmish.ANOMALY_ID));
    }

    private static ChartGenContext skirmishContext() {
        String rankId = OfficerRanks.lowest().id();
        return ChartGenContext.none().withAtlasNode(new AtlasRunNode(1L, "hegemony", List.of(), List.of(FactionSkirmish.ANOMALY_ID))
                .withAnomalyData(FactionSkirmish.ANOMALY_ID, new SkirmishFight("tritachyon", rankId, rankId, Intent.challenge(1, 2)).encode()));
    }

    private String factionOf(CampaignFleetAPI fleet) {
        return engine.fleetParams.get(engine.fleets.indexOf(fleet)).factionId;
    }

    @Test
    void aTwinnedBossTwinsOnlyTheStationGuardAndNeverAnOfficerFleet() {
        useStationBosses();
        skirmish();
        int skirmishFleets = engine.fleets.size();
        engine = FakeChartContentEngine.install(new FakeChartContentEngine().offering(-4000f, 0f, 0f, 5000f, 0f, -5000f, 6500f, 0f));
        skirmish(skirmishContext().withEffects(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_TWINNED_BOSS, 1f))));

        assertEquals(skirmishFleets + 1, engine.fleets.size());
        assertEquals(1, engine.fleets.stream().filter(fleet -> factionOf(fleet).equals("tritachyon")).count());
    }
}
