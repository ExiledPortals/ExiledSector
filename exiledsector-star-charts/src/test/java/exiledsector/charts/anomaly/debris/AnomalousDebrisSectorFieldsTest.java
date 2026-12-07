package exiledsector.charts.anomaly.debris;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.RepLevel;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.ai.CampaignFleetAIAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.SectorAnomalyHost;
import exiledsector.charts.anomaly.SectorHostSystems;
import exiledsector.charts.anomaly.breach.SpatialBreach;
import exiledsector.charts.anomaly.excavation.ExcavationSites;
import exiledsector.charts.anomaly.sector.SectorAnomalies;
import exiledsector.charts.anomaly.sector.SectorSystems;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.loot.ChartFleetFixtures;
import exiledsector.charts.loot.ChartFleetLoot;
import exiledsector.items.crafting.material.Engrams;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.loot.Loot;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AnomalousDebrisSectorFieldsTest {

    private static final String ENGRAM = "exiledSector_test_engram";

    private record Made(String runId, int tier, ChartGenContext context, CampaignFleetAPI fleet) {
    }

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        ItemModifiers.register(new JSONArray().put(new JSONObject().put("id", "HULL_PERCENT_ANOMALOUS_DEBRIS").put("affix", "prefix")
                .put("scopes", "hull_item").put("lines", "HULL_PERCENT:15:15").put("name", "Revenant")));
        Engrams.register(new JSONArray().put(new JSONObject().put("id", ENGRAM).put("name", "Engram")
                .put("modifier", "HULL_PERCENT_ANOMALOUS_DEBRIS").put("item_types", "hull_item").put("min_tier", "1").put("weight", "1")));
        for (String anomalyId : List.of(ExcavationSites.ANOMALY_ID, AnomalousDebris.ANOMALY_ID, SpatialBreach.ANOMALY_ID)) {
            game.luna().set(SectorAnomalies.byId(anomalyId).settingFieldId(), true);
        }
        SectorAnomalies.reloadSettings();
    }

    private static CampaignFleetAPI taggedFleet(String fleetId) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        Set<String> tags = new LinkedHashSet<>();
        when(fleet.getId()).thenReturn(fleetId);
        when(fleet.hasTag(anyString())).thenAnswer(invocation -> tags.contains((String) invocation.getArgument(0)));
        when(fleet.getTags()).thenReturn(tags);
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(fleet).addTag(anyString());
        return fleet;
    }

    private static List<SectorEntityToken> terrainsOf(StarSystemAPI system) {
        List<SectorEntityToken> terrains = new ArrayList<>();
        when(system.addTerrain(anyString(), any())).thenAnswer(invocation -> {
            SectorEntityToken terrain = SectorSystems.taggedEntity();
            terrains.add(terrain);
            return terrain;
        });
        return terrains;
    }

    @Test
    void eachChosenSystemGetsOneTierOneFieldWithItsDormantFleetAndASystemWithoutAFleetIsSkipped() {
        StarSystemAPI empty = SectorSystems.eligible("empty");
        StarSystemAPI first = SectorSystems.eligible("first");
        StarSystemAPI second = SectorSystems.eligible("second");
        List<SectorEntityToken> emptyTerrains = terrainsOf(empty);
        List<SectorEntityToken> firstTerrains = terrainsOf(first);
        List<SectorEntityToken> secondTerrains = terrainsOf(second);
        List<Made> made = new ArrayList<>();
        AnomalousDebrisSectorFields fields = new AnomalousDebrisSectorFields((runId, tier, context, seed) -> {
            CampaignFleetAPI fleet = runId.equals(ChartIds.sectorHostId(empty)) ? null : taggedFleet("dormant_" + runId);
            made.add(new Made(runId, tier, context, fleet));
            return fleet;
        });

        List<StarSystemAPI> hosts = fields.place(List.of(empty, first, second), 2, new Random(3L));

        assertEquals(Set.of(first, second), Set.copyOf(hosts));
        assertFalse(SectorAnomalyHost.isHost(empty));
        assertTrue(emptyTerrains.isEmpty());
        for (Made fleet : made) {
            assertEquals(SectorAnomalyHost.TIER, fleet.tier());
            assertSame(ChartGenContext.none(), fleet.context());
        }
        for (StarSystemAPI host : hosts) {
            assertTrue(SectorAnomalyHost.hosts(host, AnomalousDebris.ANOMALY_ID));
            CampaignFleetAPI fleet = made.stream().filter(maker -> maker.runId().equals(ChartIds.sectorHostId(host))).findFirst().orElseThrow().fleet();
            verify(host).addEntity(fleet);
            assertTrue(fleet.hasTag(SectorAnomalyHost.anomalyTag(AnomalousDebris.ANOMALY_ID)));
            List<SectorEntityToken> terrains = host == first ? firstTerrains : secondTerrains;
            assertEquals(1, terrains.size());
            assertTrue(terrains.get(0).hasTag(AnomalousDebris.FIELD_TAG));
            assertTrue(terrains.get(0).hasTag(SectorAnomalyHost.anomalyTag(AnomalousDebris.ANOMALY_ID)));
        }
        assertEquals(AnomalousDebris.ANOMALY_ID, fields.anomalyId());
    }

    @Test
    void loadingAGameWithSectorDebrisResetsTheDormantFactionToNeutral() {
        FactionAPI dormant = mock(FactionAPI.class);
        when(dormant.getId()).thenReturn(DormantFleets.FACTION_ID);
        FactionAPI pirates = mock(FactionAPI.class);
        when(pirates.getId()).thenReturn("pirates");
        when(game.sector().getFaction(DormantFleets.FACTION_ID)).thenReturn(dormant);
        when(game.sector().getAllFactions()).thenReturn(List.of(dormant, pirates));
        StarSystemAPI sitesOnly = SectorHostSystems.hosting("sites", ExcavationSites.ANOMALY_ID);
        when(game.sector().getStarSystems()).thenReturn(List.of(sitesOnly));

        SectorAnomalies.onGameLoad(game.sector(), false);
        verify(dormant, never()).setRelationship(anyString(), any(RepLevel.class));

        StarSystemAPI debris = SectorHostSystems.hosting("debris", AnomalousDebris.ANOMALY_ID);
        when(game.sector().getStarSystems()).thenReturn(List.of(sitesOnly, debris));
        SectorAnomalies.onGameLoad(game.sector(), false);

        verify(dormant).setRelationship("pirates", RepLevel.NEUTRAL);
        verify(dormant).setRelationship("player", RepLevel.NEUTRAL);
    }

    @Test
    void aWokenSectorFleetTurnsHostileAndOnceCorruptedDropsOneEngramOnce() {
        StarSystemAPI system = SectorHostSystems.hosting("corvus", AnomalousDebris.ANOMALY_ID);
        when(system.createToken(anyFloat(), anyFloat())).thenReturn(mock(SectorEntityToken.class));
        FactoryAPI factory = mock(FactoryAPI.class);
        game.global().when(Global::getFactory).thenReturn(factory);
        CampaignFleetAIAPI ai = mock(CampaignFleetAIAPI.class);
        CampaignFleetAPI fleet = ChartFleetFixtures.chartFleet("dormant", ChartIds.sectorHostId(system), 40f);
        when(factory.createFleetAI(fleet)).thenReturn(ai);
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        memory.set(DormantFleets.DORMANT_KEY, true);
        when(fleet.hasTag(DormantFleets.FLEET_TAG)).thenReturn(true);
        when(fleet.getLocation()).thenReturn(new Vector2f(100f, 200f));
        when(fleet.getContainingLocation()).thenReturn(system);
        when(fleet.getDetectedRangeMod()).thenReturn(new StatBonus());
        DormantFleets.hide(fleet);

        assertTrue(DormantFleets.wake(fleet));
        DormantFleets.markCorrupted(fleet, 1);

        assertTrue(memory.getBoolean(MemFlags.MEMORY_KEY_MAKE_HOSTILE));
        assertFalse(hidden(fleet));
        verify(fleet).setAI(ai);
        verify(fleet).addAssignment(eq(FleetAssignment.ORBIT_AGGRESSIVE), any(SectorEntityToken.class), anyFloat());
        Loot loot = ChartFleetLoot.roll(game.sector(), fleet, 40f, new ChartFleetLoot.Battle(40f, 1f, List.of(), 1f), new Random(1L));
        assertEquals(Map.of(ENGRAM, 1), loot.materials());
        assertTrue(loot.items().isEmpty());
        assertEquals(Loot.NONE, ChartFleetLoot.roll(game.sector(), fleet, 40f, new ChartFleetLoot.Battle(40f, 1f, List.of(), 1f), new Random(1L)));
    }

    private static boolean hidden(CampaignFleetAPI fleet) {
        return fleet.getDetectedRangeMod().computeEffective(1f) == 0f;
    }
}
