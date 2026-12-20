package exiledsector.officers;

import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.Ranks;
import exiledsector.ProjectFiles;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SleeperOfficersTest {

    private static final String TUNING = "exiledSector_component_tuning";

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void loadSkills() throws Exception {
        OfficerSkills.register(ProjectFiles.csvRows(OfficerSkills.DATA_PATH));
    }

    private static MutableCharacterStatsAPI stats(Map<String, Float> levels) {
        MutableCharacterStatsAPI stats = mock(MutableCharacterStatsAPI.class);
        when(stats.getSkillLevel(anyString())).thenAnswer(call -> levels.getOrDefault(call.<String>getArgument(0), 0f));
        return stats;
    }

    @Test
    void aFullSetOfChoicesSwapsItsLastPickForAnOfficerSkill() {
        List<String> picks = SleeperOfficers.withOfficerSkill(List.of("a", "b", "c"), stats(Map.of()), 3, new Random(1));

        assertEquals(List.of("a", "b"), picks.subList(0, 2));
        assertTrue(OfficerSkills.isOfficerSkill(picks.get(2)));
    }

    @Test
    void aShortSetOfChoicesGainsAnOfficerSkill() {
        List<String> picks = SleeperOfficers.withOfficerSkill(List.of("a"), stats(Map.of()), 5, new Random(1));

        assertEquals(2, picks.size());
        assertTrue(OfficerSkills.isOfficerSkill(picks.get(1)));
    }

    @Test
    void choicesThatAlreadyHoldAnUnlearnedOfficerSkillStayAsTheyAre() {
        List<String> picks = List.of("a", TUNING);

        assertSame(picks, SleeperOfficers.withOfficerSkill(picks, stats(Map.of()), 2, new Random(1)));
    }

    @Test
    void anOfficerWhoKnowsEveryOfficerSkillGetsVanillasChoices() {
        Map<String, Float> everything = new HashMap<>();
        OfficerSkills.all().forEach(skill -> everything.put(skill.id(), 1f));
        List<String> picks = List.of("a", "b");

        assertSame(picks, SleeperOfficers.withOfficerSkill(picks, stats(everything), 2, new Random(1)));
    }

    @Test
    void aLearnedOfficerSkillIsNeverOfferedAgain() {
        Map<String, Float> allButTuning = new HashMap<>();
        OfficerSkills.all().forEach(skill -> allButTuning.put(skill.id(), 1f));
        allButTuning.remove(TUNING);

        assertEquals(List.of("a", TUNING), SleeperOfficers.withOfficerSkill(List.of("a", "b"), stats(allButTuning), 2, new Random(1)));
    }

    @Test
    void theStartingSkillIsAnOfficerSkillFixedBySeed() {
        for (long seed = 0; seed < 50; seed++) {
            String skill = SleeperOfficers.startingSkill(seed);
            assertTrue(OfficerSkills.isOfficerSkill(skill));
            assertEquals(skill, SleeperOfficers.startingSkill(seed));
        }
    }

    @Test
    void aWokenSleeperIsALevelOneOfficerWithTheirStartingSkillAndTheSleeperFlag() {
        MemoryAPI memory = mock(MemoryAPI.class);
        MutableCharacterStatsAPI stats = mock(MutableCharacterStatsAPI.class);
        PersonAPI person = mock(PersonAPI.class);
        when(person.getStats()).thenReturn(stats);
        when(person.getMemoryWithoutUpdate()).thenReturn(memory);
        FactionAPI independents = mock(FactionAPI.class);
        when(independents.createRandomPerson(any(Random.class))).thenReturn(person);
        when(game.sector().getFaction(Factions.INDEPENDENT)).thenReturn(independents);

        PersonAPI sleeper = SleeperOfficers.create(7L);

        assertSame(person, sleeper);
        verify(memory).set(SleeperOfficers.SLEEPER_KEY, true);
        verify(person).setRankId(Ranks.SPACE_LIEUTENANT);
        verify(person).setPostId(Ranks.POST_OFFICER);
        verify(stats).setLevel(1);
        verify(stats).setSkillLevel(SleeperOfficers.startingSkill(7L), 1f);
        verify(stats).refreshCharacterStatsEffects();
    }
}
