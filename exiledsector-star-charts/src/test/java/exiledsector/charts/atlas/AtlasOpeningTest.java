package exiledsector.charts.atlas;

import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.MagneticStorm;
import exiledsector.charts.anomaly.breach.SpatialBreach;
import exiledsector.charts.wormhole.GatewayTierLimit;
import exiledsector.items.starchart.StarChart;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AtlasOpeningTest {

    private static final long SEED = 0x0b5e55L;

    private static AtlasRules rules() {
        List<AtlasRegion> regions = List.of(TestAtlasRules.region(AtlasRegion.NORMAL, 1f));
        List<AtlasSpecial> specials = List.of(
                new AtlasSpecial("nexus", AtlasSpecial.Kind.INFESTATION, AtlasSpecial.Placement.CHUNK, 1f, 3f, 2.5f, 1, 1f, "", "", "remnant"),
                new AtlasSpecial("bastion", AtlasSpecial.Kind.BASTION, AtlasSpecial.Placement.FIXED, 0f, 1f, 0f, 3, 25f, "", "", ""));
        return TestAtlasRules.over(regions).voidRule(new AtlasAnomalyChance(0.3f, 0f, 0.3f)).anomalyRule(new AtlasAnomalyChance(1f, 0f, 1f)).specials(specials)
                .anomalies(List.of(new AtlasAnomalyCandidate(SpatialBreach.ANOMALY_ID, 1f, "", false, Set.of(), null, null, Set.of()), new AtlasAnomalyCandidate(MagneticStorm.ANOMALY_ID, 1f, "", false, Set.of(), null, null, Set.of())))
                .build();
    }

    @BeforeEach
    void setUp() throws Exception {
        ChartTables.loadAnomalies();
        TestAtlasData.loadNodeEffects(new JSONArray()
                .put(new JSONObject().put("id", AtlasOpening.INFESTED).put("effects", "CHART_FLEET_SIZE_PERCENT:25"))
                .put(new JSONObject().put("id", AtlasOpening.INFESTATION_EFFECTS_ID).put("effects", "CHART_BOSS_SIZE_PERCENT:100; CHART_FLEET_SIZE_PERCENT:-10")));
    }

    private static AtlasCell findInfested(AtlasGenerator generator, boolean nexus) {
        for (AtlasCell cell : AtlasCell.ORIGIN.around(20)) {
            AtlasNode node = generator.node(cell);
            AtlasSpecial special = generator.specialAt(cell);
            boolean isNexus = special != null && special.infests();
            if (!node.isVoid() && node.infestationId() != null && isNexus == nexus) {
                return cell;
            }
        }
        throw new AssertionError("no infested cell");
    }

    @Test
    void clearingANexusEndsItsInfestationAndGrantsAPoint() {
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator generator = new AtlasGenerator(SEED, rules(), TestAtlasRules.NO_UNLOCKS, AtlasEffects.NONE, state);
        AtlasCell nexus = findInfested(generator, true);
        AtlasCell infested = null;
        for (AtlasCell cell : nexus.around(3)) {
            if (!cell.equals(nexus) && nexus.equals(generator.infestationSource(cell))) {
                infested = cell;
            }
        }
        assertNotNull(infested);

        AtlasProgress.complete(generator, state, nexus, 7);

        assertTrue(state.isCompleted(nexus));
        assertTrue(state.has(infested, AtlasState.INFESTATION_CLEARED));
        assertEquals(1, state.earnedAtlasPoints());
        AtlasProgress.complete(generator, state, nexus, 7);
        assertEquals(1, state.earnedAtlasPoints());
    }

    @Test
    void aBastionGivesAKeyFragmentAndANexusNeedsFourModifiers() {
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator generator = new AtlasGenerator(SEED, rules(), TestAtlasRules.NO_UNLOCKS, AtlasEffects.NONE, state);
        AtlasCell bastion = AtlasCell.nearest(0f, 25f);

        AtlasProgress.complete(generator, state, bastion, 15);

        assertEquals(1, state.keyFragments());
        assertEquals(AtlasOpening.Blocker.NOT_REACHABLE, AtlasOpening.check(generator, state, findInfested(generator, true), null));
        assertEquals(0, AtlasOpening.explicitModifiers(null));
    }

    private static AtlasCell reachablePlainCell(AtlasGenerator generator, AtlasState state) {
        for (AtlasCell start : AtlasCell.ORIGIN.around(10)) {
            if (generator.isVoid(start)) {
                continue;
            }
            for (AtlasCell neighbour : generator.lanes(start)) {
                if (!generator.isVoid(neighbour) && generator.specialAt(neighbour) == null) {
                    state.add(start, AtlasState.COMPLETED);
                    return neighbour;
                }
            }
        }
        throw new AssertionError("no reachable plain cell");
    }

    private static StarChart chartOfTier(int tier) {
        StarChart chart = mock(StarChart.class);
        when(chart.tier()).thenReturn(tier);
        when(chart.rolls()).thenReturn(List.of());
        return chart;
    }

    @Test
    void theGatewayTierLimitBlocksChartsAboveIt() {
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator generator = new AtlasGenerator(SEED, rules(), TestAtlasRules.NO_UNLOCKS, AtlasEffects.NONE, state);
        AtlasCell cell = reachablePlainCell(generator, state);

        assertEquals(AtlasOpening.Blocker.GATEWAY_TIER_LIMIT,
                AtlasOpening.check(generator, state, cell, chartOfTier(6), GatewayTierLimit.BASE_MAX_TIER));
        assertEquals(AtlasOpening.Blocker.NONE, AtlasOpening.check(generator, state, cell, chartOfTier(5), GatewayTierLimit.BASE_MAX_TIER));
        assertEquals(AtlasOpening.Blocker.NONE, AtlasOpening.check(generator, state, cell, null, GatewayTierLimit.BASE_MAX_TIER));
        assertEquals(AtlasOpening.Blocker.NONE, AtlasOpening.check(generator, state, cell, chartOfTier(16)));
        assertTrue(AtlasOpening.Blocker.GATEWAY_TIER_LIMIT.reasonKey().startsWith("chart.atlas.blocked.gateway_tier_limit."));
    }
}
