package exiledsector.charts.anomaly.forge;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ghosts.BaseSensorGhost;
import exiledsector.MockSector;
import exiledsector.ProjectFiles;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.content.ChartSites;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.i18n.Translation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static exiledsector.charts.anomaly.LiveAnomalyRuns.RUN_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConcordForgeTest {

    private MockSector mockSector;
    private MemoryAPI sectorMemory;
    private StarSystemAPI system;
    private final List<SectorEntityToken> added = new ArrayList<>();
    private final List<EveryFrameScript> scripts = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mockSector = new MockSector();
        sectorMemory = FakeChartContentEngine.memory();
        when(mockSector.sector.getMemoryWithoutUpdate()).thenReturn(sectorMemory);
        system = mock(StarSystemAPI.class);
        PlanetAPI star = mock(PlanetAPI.class);
        when(star.getLocation()).thenReturn(new Vector2f());
        when(system.getCenter()).thenReturn(star);
        when(system.getOptionalUniqueId()).thenReturn(ChartIds.systemId(RUN_ID));
        when(system.addCustomEntity(any(), any(), any(), any())).thenAnswer(invocation -> {
            SectorEntityToken entity = entity();
            added.add(entity);
            return entity;
        });
        doAnswer(invocation -> scripts.add(invocation.getArgument(0))).when(system).addScript(any());
        doAnswer(invocation -> scripts.remove(invocation.<EveryFrameScript>getArgument(0))).when(system).removeScript(any());
        when(system.getScripts()).thenAnswer(invocation -> new ArrayList<>(scripts));
    }

    @AfterEach
    void tearDown() {
        mockSector.close();
    }

    private SectorEntityToken entity() {
        Set<String> tags = new HashSet<>();
        CustomCampaignEntityAPI entity = mock(CustomCampaignEntityAPI.class);
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(entity).addTag(anyString());
        when(entity.hasTag(anyString())).thenAnswer(invocation -> tags.contains((String) invocation.getArgument(0)));
        MemoryAPI memory = FakeChartContentEngine.memory();
        when(entity.getMemoryWithoutUpdate()).thenReturn(memory);
        when(entity.getLocation()).thenReturn(new Vector2f(3000f, 0f));
        when(entity.getContainingLocation()).thenReturn(system);
        return entity;
    }

    private SectorEntityToken place() {
        AnomalyContentSite site = LiveAnomalyRuns.site(system, "pirates", ChartGenContext.none(), spot -> true);
        return ConcordForge.place(site, new ChartSites.Orbit(system.getCenter(), 0f, 3000f, 100f));
    }

    private List<BaseSensorGhost> ghosts() {
        return scripts.stream().filter(BaseSensorGhost.class::isInstance).map(BaseSensorGhost.class::cast).toList();
    }

    @Test
    void theForgeReplacesADerelictForgeOnlyWhenTheRollHitsAndTheEmitterCanBeFound() {
        Random hit = new Random() {
            @Override
            public float nextFloat() {
                return ConcordForge.CHANCE * 0.5f;
            }
        };
        Random miss = new Random() {
            @Override
            public float nextFloat() {
                return ConcordForge.CHANCE;
            }
        };

        assertTrue(ConcordForge.replaces(hit, false, () -> true));
        assertFalse(ConcordForge.replaces(hit, false, () -> false));
        assertFalse(ConcordForge.replaces(miss, false, () -> true));
        assertTrue(ConcordForge.replaces(miss, true, () -> true));
        assertFalse(ConcordForge.replaces(miss, true, () -> false));
    }

    @Test
    void theForgeIsNeverAvailableOnceTheEmitterWasFound() {
        sectorMemory.set(ConcordForge.FOUND_FLAG, true);

        assertTrue(ConcordForge.found());
        assertFalse(ConcordForge.available());
    }

    @Test
    void theForgeIsUnguardedAndSurroundedByDancingGhostsOfTheRun() {
        SectorEntityToken forge = place();

        assertTrue(ConcordForge.holds(forge));
        assertFalse(DerelictForge.STATION.holds(forge));
        assertEquals(ConcordForge.GHOST_COUNT, ghosts().size());
        for (BaseSensorGhost ghost : ghosts()) {
            assertTrue(ghost.getEntity().hasTag(ConcordForge.GHOST_TAG));
            assertTrue(ghost.getEntity().hasTag(ChartIds.runTag(RUN_ID)));
            assertEquals(ConcordForge.GHOST_NEVER_DESPAWNS, ghost.getDespawnRange());
            assertFalse(ghost.isDespawnOutsideSector());
            assertFalse(ghost.isDespawnInAbyss());
        }
    }

    @Test
    void theGhostsLeaveOnceTheEmitterIsTaken() {
        place();
        EveryFrameScript other = mock(EveryFrameScript.class);
        scripts.add(other);

        ConcordForge.dismissGhosts(system);

        assertTrue(ghosts().isEmpty());
        assertEquals(List.of(other), scripts);
    }

    @Test
    void theForgeIsAStationTypeOfItsOwnThatGlowsBelowItsSprite() throws Exception {
        place();

        verify(system).addCustomEntity(any(), any(), eq(ConcordForge.ENTITY_TYPE), any());
        String entities = Files.readString(ProjectFiles.projectRoot().resolve("data/config/custom_entities.json"), StandardCharsets.UTF_8);
        int spec = entities.indexOf("\"" + ConcordForge.ENTITY_TYPE + "\":{");
        assertTrue(spec >= 0);
        String body = entities.substring(spec, entities.indexOf('}', spec));
        assertTrue(body.contains("\"pluginClass\":\"" + ConcordForgePlugin.class.getName() + "\""), body);
        assertTrue(body.contains("BELOW_STATIONS"), body);
    }

    @Test
    void takingTheEmitterSilencesTheGlowAndSendsTheGhostsAway() {
        SectorEntityToken forge = place();
        ConcordForgePlugin glow = new ConcordForgePlugin();
        when(forge.getCustomPlugin()).thenReturn(glow);

        ConcordForge.silence(forge);

        assertTrue(glow.silenced());
        assertTrue(ghosts().isEmpty());
    }

    @Test
    void theDerelictForgeHandsTheConcordForgeItsOwnDialog() {
        SectorEntityToken forge = place();

        assertInstanceOf(ConcordForgeDialog.class, DerelictForge.INSTANCE.dialogFor(null, forge));
        assertNull(ForgeSite.of(forge));
    }

    @Test
    void everyStepOfTheDialogHasItsText() {
        for (ConcordForgeDialog.Step step : ConcordForgeDialog.Step.values()) {
            assertTrue(Translation.has(step.optionKey()), step.optionKey());
            assertTrue(Translation.has(step.textKey()), step.textKey());
        }
        for (String key : List.of("description", "request", "unanswered", "ghostsLeave", "farewell", "silent", "kindred", "kindredCapitalised")) {
            assertTrue(Translation.has(ConcordForgeDialog.KEY_PREFIX + key), key);
        }
    }
}
