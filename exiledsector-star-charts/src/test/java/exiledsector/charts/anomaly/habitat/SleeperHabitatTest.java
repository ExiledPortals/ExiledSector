package exiledsector.charts.anomaly.habitat;

import com.fs.starfarer.api.campaign.CharacterDataAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.AnomalyState;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.testkit.RecordedKitMocks;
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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class SleeperHabitatTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private StarSystemAPI system;
    private PlanetAPI star;
    private final List<SectorEntityToken> added = new ArrayList<>();
    private final List<String> addedTypes = new ArrayList<>();
    private final List<String> addedFactions = new ArrayList<>();
    private ChartRun chartRun;

    @BeforeEach
    void setUp() {
        system = mock(StarSystemAPI.class);
        star = mock(PlanetAPI.class);
        when(star.getLocation()).thenReturn(new Vector2f());
        when(system.getCenter()).thenReturn(star);
        when(system.getId()).thenReturn("charted space");
        when(system.getOptionalUniqueId()).thenReturn(ChartIds.systemId(RUN_ID));
        when(system.addCustomEntity(anyString(), any(), anyString(), anyString())).thenAnswer(invocation -> {
            SectorEntityToken entity = entity(system);
            added.add(entity);
            addedTypes.add(invocation.getArgument(2));
            addedFactions.add(invocation.getArgument(3));
            return entity;
        });
    }

    private static SectorEntityToken entity(LocationAPI location) {
        Set<String> tags = new HashSet<>();
        CustomCampaignEntityAPI entity = mock(CustomCampaignEntityAPI.class);
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(entity).addTag(anyString());
        when(entity.hasTag(anyString())).thenAnswer(invocation -> tags.contains((String) invocation.getArgument(0)));
        when(entity.getTags()).thenReturn(tags);
        when(entity.getContainingLocation()).thenReturn(location);
        MemoryAPI memory = new Memory();
        when(entity.getMemoryWithoutUpdate()).thenReturn(memory);
        return entity;
    }

    private ChartRun generate() {
        ChartRun run = run();
        AnomalyContentSite site = LiveAnomalyRuns.site(system, "pirates", ChartGenContext.none(), spot -> true);
        SleeperHabitat.INSTANCE.generate(site);
        site.commitStates(run);
        return run;
    }

    @Test
    void theHabitatIsAnUnguardedNeutralEntityOnAClearOrbitWithThreeSleepingPods() {
        ChartRun run = generate();

        assertEquals(1, added.size());
        assertEquals(SleeperHabitat.ENTITY_TYPE, addedTypes.get(0));
        assertEquals(Factions.NEUTRAL, addedFactions.get(0));
        SectorEntityToken habitat = added.get(0);
        assertTrue(SleeperHabitat.holds(habitat));
        assertTrue(habitat.hasTag(ChartIds.runTag(RUN_ID)));
        verify(habitat).setCircularOrbitPointingDown(eq(star), anyFloat(), anyFloat(), anyFloat());
        AnomalyState state = AnomalyState.of(run, SleeperHabitat.ANOMALY_ID);
        assertEquals(SleeperPods.POD_COUNT, SleeperPods.seeds(state).size());
        assertEquals(-1, SleeperPods.woken(state));
    }

    @Test
    void thePodsAreRolledFromTheChartSeed() {
        List<Long> first = SleeperPods.seeds(AnomalyState.of(generate(), SleeperHabitat.ANOMALY_ID));
        List<Long> second = SleeperPods.seeds(AnomalyState.of(generate(), SleeperHabitat.ANOMALY_ID));

        assertEquals(first, second);
        assertEquals(SleeperPods.POD_COUNT, new HashSet<>(first).size());
    }

    @Test
    void onlyTheHabitatOfThisRunOpensTheDialog() {
        generate();
        AnomalyRun anomalyRun = AnomalyRun.of(run(), system);

        assertInstanceOf(SleeperHabitatDialog.class, SleeperHabitat.INSTANCE.dialogFor(anomalyRun, added.get(0)));
        assertNull(SleeperHabitat.INSTANCE.dialogFor(anomalyRun, entity(system)));
    }

    @Test
    void theIntelLineDisappearsOnceAnOfficerIsWoken() {
        ChartRun run = generate();
        AnomalyRun anomalyRun = AnomalyRun.of(run, system);
        assertNotNull(SleeperHabitat.INSTANCE.intelText(anomalyRun));

        assertTrue(SleeperPods.wake(AnomalyState.of(run, SleeperHabitat.ANOMALY_ID), 1));

        assertNull(SleeperHabitat.INSTANCE.intelText(anomalyRun));
    }

    @Test
    void onlyOnePodCanEverBeWoken() {
        AnomalyState state = AnomalyState.of(generate(), SleeperHabitat.ANOMALY_ID);

        assertFalse(SleeperPods.wake(state, SleeperPods.POD_COUNT));
        assertTrue(SleeperPods.wake(state, 2));
        assertFalse(SleeperPods.wake(state, 0));
        assertEquals(2, SleeperPods.woken(state));
    }

    private SleeperHabitatDialog openedDialog(InteractionDialogAPI dialog) {
        game.settings();
        game.playerFleetData();
        int[] created = {0};
        FactionAPI independents = mock(FactionAPI.class);
        when(independents.createRandomPerson(any(Random.class))).thenAnswer(invocation -> {
            PersonAPI person = mock(PersonAPI.class, RETURNS_DEEP_STUBS);
            when(person.getNameString()).thenReturn("Sleeper " + created[0]++);
            return person;
        });
        when(game.sector().getFaction(Factions.INDEPENDENT)).thenReturn(independents);
        chartRun = generate();
        SleeperHabitatDialog plugin = (SleeperHabitatDialog) SleeperHabitat.INSTANCE.dialogFor(AnomalyRun.of(chartRun, system), added.get(0));
        when(dialog.getInteractionTarget()).thenReturn(added.get(0));
        when(added.get(0).getFaction()).thenReturn(mock(FactionAPI.class));
        when(game.sector().getCharacterData()).thenReturn(mock(CharacterDataAPI.class));
        plugin.init(dialog);
        return plugin;
    }

    @Test
    void allThreeSleepersAreShownAtOnceWithARevivalOptionForEach() {
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class, RETURNS_DEEP_STUBS);

        openedDialog(dialog);

        verify(dialog.getTextPanel(), times(SleeperPods.POD_COUNT)).addSkillPanel(any(PersonAPI.class), eq(false));
        for (int pod = 0; pod < SleeperPods.POD_COUNT; pod++) {
            verify(dialog.getOptionPanel()).addOption(anyString(), eq(new SleeperHabitatDialog.WakeOption(pod)));
        }
    }

    @Test
    void revivingASleeperAddsThemToTheFleetAndRemovesTheOtherOptions() {
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class, RETURNS_DEEP_STUBS);
        SleeperHabitatDialog plugin = openedDialog(dialog);

        plugin.optionSelected("Revive", new SleeperHabitatDialog.WakeOption(1));

        verify(game.playerFleetData()).addOfficer(any(PersonAPI.class));
        assertEquals(1, SleeperPods.woken(AnomalyState.of(chartRun, SleeperHabitat.ANOMALY_ID)));
        verify(dialog.getOptionPanel(), times(1)).addOption(anyString(), eq(new SleeperHabitatDialog.WakeOption(0)));
        verify(dialog, never()).dismiss();
    }
}
