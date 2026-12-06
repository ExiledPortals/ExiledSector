package exiledsector.charts.anomaly.excavation;

import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI.SurveyLevel;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.StateFields;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static exiledsector.charts.anomaly.LiveAnomalyRuns.RUN_ID;
import static exiledsector.charts.anomaly.LiveAnomalyRuns.run;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExcavationSitesTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private StarSystemAPI system;
    private final List<PlanetAPI> planets = new ArrayList<>();

    @BeforeEach
    void setUp() {
        system = mock(StarSystemAPI.class);
        when(system.getPlanets()).thenReturn(planets);
        when(system.getId()).thenReturn("charted space");
        when(system.getOptionalUniqueId()).thenReturn(ChartIds.systemId(RUN_ID));
    }

    private PlanetAPI planet(String id, boolean star, boolean gasGiant) {
        PlanetAPI planet = mock(PlanetAPI.class);
        when(planet.getId()).thenReturn(id);
        when(planet.getName()).thenReturn("Planet " + id);
        when(planet.isStar()).thenReturn(star);
        when(planet.isGasGiant()).thenReturn(gasGiant);
        when(system.getEntityById(id)).thenReturn(planet);
        planets.add(planet);
        return planet;
    }

    private static PlanetAPI surveyed(PlanetAPI planet, SurveyLevel surveyLevel) {
        MarketAPI market = mock(MarketAPI.class);
        when(market.getSurveyLevel()).thenReturn(surveyLevel);
        when(planet.getMarket()).thenReturn(market);
        return planet;
    }

    private AnomalyContentSite site(ChartGenContext context, long seed) {
        return new AnomalyContentSite(system, RUN_ID, 4, "pirates", context, List.of(), new Vector2f(), spot -> true,
                salt -> new Random(seed ^ salt));
    }

    private List<ExcavationSite> placeIn(ChartRun run, AnomalyContentSite site) {
        List<ExcavationSite> placed = ExcavationSites.place(site);
        site.commitStates(run);
        return placed;
    }

    @Test
    void theAnomalyIsBuiltIn() {
        assertSame(ExcavationSites.INSTANCE, ChartAnomalies.byId(ExcavationSites.ANOMALY_ID));
    }

    @Test
    void sitesGoOnSolidPlanetsAndAreKeptInTheRun() {
        planet("sun", true, false);
        planet("giant", false, true);
        planet("rock1", false, false);
        planet("rock2", false, false);
        planet("rock3", false, false);
        planet("rock4", false, false);
        for (long seed = 0; seed < 30; seed++) {
            ChartRun run = run();
            List<ExcavationSite> placed = placeIn(run, site(ChartGenContext.none(), seed));

            assertTrue(placed.size() >= ExcavationRules.MIN_SITES && placed.size() <= ExcavationRules.MAX_SITES, String.valueOf(placed.size()));
            assertEquals(placed, ExcavationStates.all(ExcavationStates.of(run)));
            Set<String> planetIds = new HashSet<>();
            for (ExcavationSite site : placed) {
                assertTrue(site.planetId().startsWith("rock"), site.planetId());
                assertTrue(planetIds.add(site.planetId()));
                assertFalse(site.cleared());
            }
        }
    }

    @Test
    void sitesSkipPlanetsAnotherAnomalyHoldsAndClaimTheirOwn() {
        PlanetAPI facility = planet("facility", false, false);
        PlanetAPI rock = planet("rock", false, false);
        for (long seed = 0; seed < 20; seed++) {
            AnomalyContentSite site = site(ChartGenContext.none(), seed);
            site.claim(facility);

            List<ExcavationSite> placed = ExcavationSites.place(site);

            assertEquals(List.of("rock"), placed.stream().map(ExcavationSite::planetId).toList());
            assertTrue(site.isClaimed(rock));
        }
    }

    @Test
    void halfTheSitesHaveAnOpenShaft() {
        Random random = new Random(7L);
        int open = 0;
        for (int roll = 0; roll < 2000; roll++) {
            open += ExcavationRules.access(random, ExcavationTuning.NONE) == ExcavationSite.Access.OPEN ? 1 : 0;
        }
        assertTrue(open > 900 && open < 1100, String.valueOf(open));
    }

    @Test
    void theExtraSitesLineAddsSitesUpToThePlanetsThereAre() {
        for (int index = 0; index < 8; index++) {
            planet("rock" + index, false, false);
        }
        ChartGenContext context = ChartGenContext.of(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_EXTRA_EXCAVATION_SITES, 2f)));
        ChartRun run = run();

        List<ExcavationSite> placed = placeIn(run, site(context, 3L));

        assertTrue(placed.size() >= ExcavationRules.MIN_SITES + 2 && placed.size() <= ExcavationRules.MAX_SITES + 2);
        planets.clear();
        planet("only", false, false);
        assertEquals(1, ExcavationSites.place(site(context, 3L)).size());
    }

    @Test
    void gasGiantsHoldSitesOnlyWhenNoSolidPlanetIsLeft() {
        planet("sun", true, false);
        planet("giant", false, true);

        assertEquals(List.of("giant"), site(ChartGenContext.none(), 1L).freePlanets(true).stream().map(PlanetAPI::getId).toList());
        planet("rock", false, false);
        assertEquals(List.of("rock"), site(ChartGenContext.none(), 1L).freePlanets(true).stream().map(PlanetAPI::getId).toList());
    }

    @Test
    void theSitesCannotBeCommittedWithoutTheirRun() {
        planet("rock", false, false);
        AnomalyContentSite site = site(ChartGenContext.none(), 1L);
        ExcavationSites.INSTANCE.generate(site);

        assertThrows(IllegalStateException.class, () -> site.commitStates(null));
    }

    @Test
    void generatingRecordsTheSitesInTheCurrentRun() {
        surveyed(planet("rock", false, false), SurveyLevel.FULL);
        ChartRun run = run();
        AnomalyContentSite site = site(ChartGenContext.none(), 1L);

        ExcavationSites.INSTANCE.generate(site);
        site.commitStates(run);

        assertEquals("rock", ExcavationStates.all(ExcavationStates.of(run)).get(0).planetId());
        assertNotNull(ExcavationSites.INSTANCE.intelText(new AnomalyRun(run, system)));
    }

    @Test
    void aClearedSiteStaysRecordedButNoLongerStands() {
        ChartRun run = run();
        ExcavationSite site = new ExcavationSite(0, "rock", ExcavationSite.Access.COLLAPSED, 42L, false);
        ExcavationStates.record(ExcavationStates.of(run), site);
        ExcavationStates.record(ExcavationStates.of(run), new ExcavationSite(1, "stone", ExcavationSite.Access.OPEN, -9L, false));

        assertTrue(ExcavationStates.clearShaft(ExcavationStates.of(run), site, ExcavationSite.Access.COLLAPSED));
        assertFalse(ExcavationStates.clearShaft(ExcavationStates.of(run), site, ExcavationSite.Access.COLLAPSED));

        assertTrue(ExcavationStates.at(ExcavationStates.of(run), "rock").cleared());
        assertNull(ExcavationStates.standingAt(run, "rock"));
        assertEquals(List.of("stone"), ExcavationStates.standing(run).stream().map(ExcavationSite::planetId).toList());
        assertEquals(-9L, ExcavationStates.standingAt(run, "stone").seed());
    }

    @Test
    void twinShaftsGiveEverySiteBothShaftsAndEachClosesOnItsOwn() {
        for (int index = 0; index < 4; index++) {
            planet("rock" + index, false, false);
        }
        ChartGenContext twin = ChartGenContext.of(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_EXCAVATION_TWIN_SHAFTS, 1f)));
        assertTrue(ExcavationSites.place(site(twin, 5L)).stream().allMatch(placed -> placed.access() == ExcavationSite.Access.BOTH));

        ChartRun run = run();
        ExcavationSite site = new ExcavationSite(0, "rock", ExcavationSite.Access.BOTH, 42L, false);
        ExcavationStates.record(ExcavationStates.of(run), site);
        assertTrue(site.hasOpenShaft() && site.hasCollapsedShaft());

        assertTrue(ExcavationStates.clearShaft(ExcavationStates.of(run), site, ExcavationSite.Access.OPEN));
        assertFalse(ExcavationStates.clearShaft(ExcavationStates.of(run), site, ExcavationSite.Access.OPEN));
        ExcavationSite raidLeft = ExcavationStates.at(ExcavationStates.of(run), "rock");
        assertEquals(ExcavationSite.Access.COLLAPSED, raidLeft.access());
        assertFalse(raidLeft.hasOpenShaft());
        assertTrue(raidLeft.hasCollapsedShaft());
        assertNotNull(ExcavationStates.standingAt(run, "rock"));

        assertTrue(ExcavationStates.clearShaft(ExcavationStates.of(run), site, ExcavationSite.Access.COLLAPSED));
        assertTrue(ExcavationStates.at(ExcavationStates.of(run), "rock").cleared());
        assertNull(ExcavationStates.standingAt(run, "rock"));
        assertFalse(ExcavationStates.clearShaft(ExcavationStates.of(run), site, ExcavationSite.Access.COLLAPSED));

        assertEquals(site.asCleared(), site.withoutShaft(ExcavationSite.Access.BOTH));
        ExcavationSite open = new ExcavationSite(1, "stone", ExcavationSite.Access.OPEN, 1L, false);
        assertSame(open, open.withoutShaft(ExcavationSite.Access.COLLAPSED));
        assertFalse(open.asCleared().hasOpenShaft());
        assertEquals(site, ExcavationSite.decode(0, site.encode()));
    }

    @Test
    void aSiteSurvivesEncodingAndRejectsBrokenText() {
        ExcavationSite site = new ExcavationSite(2, "planet_7", ExcavationSite.Access.OPEN, Long.MIN_VALUE, true);

        assertEquals(site, ExcavationSite.decode(2, site.encode()));
        assertNull(ExcavationSite.decode(0, "planet,SIDEWAYS,1,0"));
        assertNull(ExcavationSite.decode(0, "planet,OPEN,WEAPON"));
        assertFalse(StateFields.fits("a,b"));
        assertFalse(StateFields.fits("a=b"));
    }

    @Test
    void theIntelNamesTheSurveyedPlanetsWhoseSitesStillStand() {
        surveyed(planet("rock", false, false), SurveyLevel.FULL);
        PlanetAPI stone = surveyed(planet("stone", false, false), SurveyLevel.PRELIMINARY);
        ChartRun run = run();
        ExcavationSite rock = new ExcavationSite(0, "rock", ExcavationSite.Access.OPEN, 1L, false);
        ExcavationStates.record(ExcavationStates.of(run), rock);
        ExcavationStates.record(ExcavationStates.of(run), new ExcavationSite(1, "stone", ExcavationSite.Access.COLLAPSED, 2L, false));

        String surveyedOnly = ExcavationSites.INSTANCE.intelText(new AnomalyRun(run, system));
        assertTrue(surveyedOnly.contains("Planet rock") && !surveyedOnly.contains("Planet stone"), surveyedOnly);
        when(stone.getMarket().getSurveyLevel()).thenReturn(SurveyLevel.FULL);
        String both = ExcavationSites.INSTANCE.intelText(new AnomalyRun(run, system));
        assertTrue(both.contains("Planet rock") && both.contains("Planet stone"), both);
        ExcavationStates.clearShaft(ExcavationStates.of(run), rock, ExcavationSite.Access.OPEN);
        String one = ExcavationSites.INSTANCE.intelText(new AnomalyRun(run, system));
        assertFalse(one.contains("Planet rock"), one);
        assertTrue(one.contains("Planet stone"), one);
        ExcavationStates.clearShaft(ExcavationStates.of(run), ExcavationStates.at(ExcavationStates.of(run), "stone"), ExcavationSite.Access.COLLAPSED);
        assertNull(ExcavationSites.INSTANCE.intelText(new AnomalyRun(run, system)));
    }
}
