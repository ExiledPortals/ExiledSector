package exiledsector.compat;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import data.kaysaar.aotd.vok.campaign.econ.megastructures.impl.scripts.CoronalHypershuntMegastructure;
import data.kaysaar.aotd.vok.scripts.research.AoTDFactionResearchManager;
import data.kaysaar.aotd.vok.scripts.research.AoTDMainResearchManager;
import data.kaysaar.aotd.vok.scripts.research.models.ResearchOption;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VaultsOfKnowledgeCompatTest {

    private static final List<String> GATEWAY_RESEARCH_IDS = List.of(VaultsOfKnowledgeCompat.GATEWAY_RESEARCH_ID,
            VaultsOfKnowledgeCompat.GATEWAY_ARRAY_RESEARCH_ID, VaultsOfKnowledgeCompat.GATEWAY_NEXUS_RESEARCH_ID);

    @RegisterExtension
    final TestGame game = new TestGame();

    private void vaultsInstalled(ClassLoader scriptLoader) {
        game.enableMods(VaultsOfKnowledgeCompat.MOD_ID);
        when(game.settings().getScriptClassLoader()).thenReturn(scriptLoader);
    }

    @Test
    void thePlayerResearchLookupResolvesAgainstVaultsOfKnowledge() {
        vaultsInstalled(VaultsOfKnowledgeCompatTest.class.getClassLoader());
        assertEquals(List.of(), VaultsOfKnowledgeCompat.missingFeatures());
    }

    @Test
    void aMissingPlayerResearchLookupIsListed() throws Exception {
        try (URLClassLoader empty = new URLClassLoader(new URL[0], null)) {
            vaultsInstalled(empty);
            assertTrue(VaultsOfKnowledgeCompat.missingFeatures().stream().anyMatch(feature -> feature.contains("isResearchedForPlayer")));
        }
    }

    @Test
    void thePlayerResearchIsReadFromTheResearchManager() {
        AoTDMainResearchManager.instance = new AoTDMainResearchManager();
        vaultsInstalled(VaultsOfKnowledgeCompatTest.class.getClassLoader());
        try {
            assertFalse(VaultsOfKnowledgeCompat.isResearchedForPlayer(VaultsOfKnowledgeCompat.GATEWAY_ARRAY_RESEARCH_ID));
            AoTDMainResearchManager.RESEARCHED.add(VaultsOfKnowledgeCompat.GATEWAY_ARRAY_RESEARCH_ID);
            assertTrue(VaultsOfKnowledgeCompat.isResearchedForPlayer(VaultsOfKnowledgeCompat.GATEWAY_ARRAY_RESEARCH_ID));
        } finally {
            AoTDMainResearchManager.instance = null;
            AoTDMainResearchManager.RESEARCHED.clear();
        }
    }

    @Test
    void aFailedPlayerResearchLookupCountsAsResearched() throws Exception {
        try (URLClassLoader empty = new URLClassLoader(new URL[0], null)) {
            vaultsInstalled(empty);
            assertTrue(VaultsOfKnowledgeCompat.isResearchedForPlayer(VaultsOfKnowledgeCompat.GATEWAY_NEXUS_RESEARCH_ID));
        }
    }

    @Test
    void theDefenceRollStaysInsideAoTDsRangeAndReachesBothEnds() {
        Random random = new Random(3L);
        Set<Integer> rolled = new HashSet<>();
        for (int roll = 0; roll < 2000; roll++) {
            int points = VaultsOfKnowledgeCompat.defenceFleetPoints(VaultsOfKnowledgeCompat.DEFAULT_DEFENCE_MIN,
                    VaultsOfKnowledgeCompat.DEFAULT_DEFENCE_MAX, random);
            assertTrue(points >= VaultsOfKnowledgeCompat.DEFAULT_DEFENCE_MIN && points <= VaultsOfKnowledgeCompat.DEFAULT_DEFENCE_MAX,
                    String.valueOf(points));
            rolled.add(points);
        }
        assertTrue(rolled.contains(VaultsOfKnowledgeCompat.DEFAULT_DEFENCE_MIN));
        assertTrue(rolled.contains(VaultsOfKnowledgeCompat.DEFAULT_DEFENCE_MAX));
    }

    private static AoTDFactionResearchManager factionWithGatewayResearch() {
        AoTDFactionResearchManager faction = new AoTDFactionResearchManager();
        faction.getResearchRepoOfFaction().add(new ResearchOption("aotd_tech_other"));
        for (String id : VaultsOfKnowledgeCompat.COLONY_RESEARCH_IDS) {
            ResearchOption option = new ResearchOption(id);
            faction.getResearchRepoOfFaction().add(option);
            faction.getQueueManager().queuedResearchOptions.add(option);
        }
        faction.setCurrentFocus(VaultsOfKnowledgeCompat.GATEWAY_RESEARCH_ID);
        return faction;
    }

    private static List<String> repoIds(AoTDFactionResearchManager faction) {
        return faction.getResearchRepoOfFaction().stream().map(option -> option.Id).toList();
    }

    @Test
    void theHypershuntRangeIsReadFromTheMegastructure() {
        SectorEntityToken inRange = mock(SectorEntityToken.class);
        when(inRange.getId()).thenReturn("near");
        SectorEntityToken outOfRange = mock(SectorEntityToken.class);
        when(outOfRange.getId()).thenReturn("far");
        CoronalHypershuntMegastructure.IN_RANGE_ENTITY_IDS.add("near");
        vaultsInstalled(VaultsOfKnowledgeCompatTest.class.getClassLoader());
        try {
            assertTrue(VaultsOfKnowledgeCompat.isWithinHypershuntRange(inRange));
            assertFalse(VaultsOfKnowledgeCompat.isWithinHypershuntRange(outOfRange));
            assertFalse(VaultsOfKnowledgeCompat.isWithinHypershuntRange(null));
        } finally {
            CoronalHypershuntMegastructure.IN_RANGE_ENTITY_IDS.clear();
        }
    }

    @Test
    void aMissingHypershuntLookupIsListedAndCountsAsOutOfRange() throws Exception {
        SectorEntityToken colony = mock(SectorEntityToken.class);
        try (URLClassLoader empty = new URLClassLoader(new URL[0], null)) {
            vaultsInstalled(empty);
            assertTrue(VaultsOfKnowledgeCompat.missingFeatures().stream().anyMatch(feature -> feature.contains("isWithinRangeOfAtLeastOneHypershunt")));
            assertFalse(VaultsOfKnowledgeCompat.isWithinHypershuntRange(colony));
        }
    }

    @Test
    void hidingTheGatewayResearchRemovesItFromEveryFactionTreeQueueAndFocus() {
        AoTDMainResearchManager.instance = new AoTDMainResearchManager();
        AoTDFactionResearchManager player = factionWithGatewayResearch();
        AoTDFactionResearchManager other = factionWithGatewayResearch();
        other.setCurrentFocus("aotd_tech_other");
        AoTDMainResearchManager.instance.factionResearchManagers.addAll(List.of(player, other));
        vaultsInstalled(VaultsOfKnowledgeCompatTest.class.getClassLoader());
        try {
            VaultsOfKnowledgeCompat.showGatewayResearch(false);

            for (AoTDFactionResearchManager faction : List.of(player, other)) {
                assertEquals(List.of("aotd_tech_other"), repoIds(faction));
                assertTrue(faction.getQueueManager().queuedResearchOptions.isEmpty());
            }
            assertNull(player.currentFocusId);
            assertEquals("aotd_tech_other", other.currentFocusId);
        } finally {
            AoTDMainResearchManager.instance = null;
        }
    }

    @Test
    void showingTheGatewayResearchRebuildsItFromTheSpecsOnlyWhenItIsMissing() {
        AoTDMainResearchManager.instance = new AoTDMainResearchManager();
        AoTDMainResearchManager.SPEC_IDS.addAll(GATEWAY_RESEARCH_IDS);
        AoTDFactionResearchManager player = factionWithGatewayResearch();
        AoTDMainResearchManager.instance.factionResearchManagers.add(player);
        vaultsInstalled(VaultsOfKnowledgeCompatTest.class.getClassLoader());
        try {
            VaultsOfKnowledgeCompat.showGatewayResearch(true);
            assertEquals(0, AoTDMainResearchManager.instance.specUpdates);

            VaultsOfKnowledgeCompat.showGatewayResearch(false);
            VaultsOfKnowledgeCompat.showGatewayResearch(true);
            assertEquals(1, AoTDMainResearchManager.instance.specUpdates);
            assertTrue(repoIds(player).containsAll(GATEWAY_RESEARCH_IDS));
        } finally {
            AoTDMainResearchManager.instance = null;
            AoTDMainResearchManager.SPEC_IDS.clear();
        }
    }

    @Test
    void aMissingResearchTreeEditIsListed() throws Exception {
        try (URLClassLoader empty = new URLClassLoader(new URL[0], null)) {
            vaultsInstalled(empty);
            assertTrue(VaultsOfKnowledgeCompat.missingFeatures().stream().anyMatch(feature -> feature.contains("ResearchQueueManager")));
        }
    }

    @Test
    void aSwappedOrNegativeRangeStillRolls() {
        int swapped = VaultsOfKnowledgeCompat.defenceFleetPoints(200, 100, new Random(1L));
        assertTrue(swapped >= 100 && swapped <= 200, String.valueOf(swapped));
        assertEquals(0, VaultsOfKnowledgeCompat.defenceFleetPoints(-5, -10, new Random(1L)));
    }
}
