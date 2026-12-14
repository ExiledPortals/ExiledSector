package exiledsector.officers;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.plugins.OfficerLevelupPlugin;
import exiledsector.ProjectFiles;
import exiledsector.testkit.TestGame;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SleeperOfficerLevelupTest {

    private static final String VANILLA_PLUGIN = "com.fs.starfarer.api.impl.campaign.OfficerLevelupPluginImpl";
    private static final List<String> VANILLA_PICKS = List.of("helmsmanship", "target_analysis", "field_modulation", "damage_control", "point_defense");

    @RegisterExtension
    final TestGame game = new TestGame();

    private JSONObject settings;
    private JSONObject plugins;
    private OfficerLevelupPlugin vanilla;

    @BeforeEach
    void setUp() throws Exception {
        OfficerSkills.register(ProjectFiles.csvRows(OfficerSkills.DATA_PATH));
        plugins = new JSONObject().put(SleeperOfficerLevelup.PLUGIN_KEY, VANILLA_PLUGIN);
        settings = new JSONObject().put("plugins", plugins).put("officerSkillChoicesBase", 5).put("officerSkillChoicesMentored", 8);
        when(game.settings().getSettingsJSON()).thenReturn(settings);
        when(game.settings().getPlugin(SleeperOfficerLevelup.PLUGIN_KEY)).thenAnswer(call -> new SleeperOfficerLevelup());
        vanilla = mock(OfficerLevelupPlugin.class);
        when(game.settings().getPlugin(SleeperOfficerLevelup.DELEGATE_KEY)).thenReturn(vanilla);
        when(vanilla.getMaxLevel(any())).thenReturn(5);
        when(vanilla.getMaxEliteSkills(any())).thenReturn(1);
        when(vanilla.getXPForLevel(3)).thenReturn(1234L);
        when(vanilla.pickLevelupSkills(any(), any())).thenReturn(VANILLA_PICKS);
    }

    private static PersonAPI officer(boolean sleeper, Map<String, Float> skillLevels) {
        MemoryAPI memory = mock(MemoryAPI.class);
        when(memory.getBoolean(SleeperOfficers.SLEEPER_KEY)).thenReturn(sleeper);
        MutableCharacterStatsAPI stats = mock(MutableCharacterStatsAPI.class);
        when(stats.getSkillLevel(anyString())).thenAnswer(call -> skillLevels.getOrDefault(call.<String>getArgument(0), 0f));
        PersonAPI person = mock(PersonAPI.class);
        when(person.getMemoryWithoutUpdate()).thenReturn(memory);
        when(person.getStats()).thenReturn(stats);
        return person;
    }

    @Test
    void installKeepsTheConfiguredPluginAndPointsTheKeyAtTheWrapper() throws Exception {
        SleeperOfficerLevelup.install();

        assertEquals(SleeperOfficerLevelup.class.getName(), plugins.getString(SleeperOfficerLevelup.PLUGIN_KEY));
        assertEquals(VANILLA_PLUGIN, plugins.getString(SleeperOfficerLevelup.DELEGATE_KEY));
    }

    @Test
    void installingTwiceNeverWrapsTheWrapper() throws Exception {
        SleeperOfficerLevelup.install();
        SleeperOfficerLevelup.install();

        assertEquals(VANILLA_PLUGIN, plugins.getString(SleeperOfficerLevelup.DELEGATE_KEY));
    }

    @Test
    void sleepersGoOneLevelAndOneEliteSkillPastOtherOfficers() {
        SleeperOfficerLevelup wrapper = new SleeperOfficerLevelup();
        PersonAPI sleeper = officer(true, Map.of());
        PersonAPI regular = officer(false, Map.of());

        assertEquals(6, wrapper.getMaxLevel(sleeper));
        assertEquals(2, wrapper.getMaxEliteSkills(sleeper));
        assertEquals(5, wrapper.getMaxLevel(regular));
        assertEquals(1, wrapper.getMaxEliteSkills(regular));
        assertEquals(1234L, wrapper.getXPForLevel(3));
    }

    @Test
    void otherOfficersGetVanillasPicksUntouched() {
        assertEquals(VANILLA_PICKS, new SleeperOfficerLevelup().pickLevelupSkills(officer(false, Map.of()), new Random(1)));
    }

    @Test
    void aSleepersPicksAlwaysHoldAnOfficerSkillTheyLack() {
        PersonAPI sleeper = officer(true, Map.of("exiledSector_component_tuning", 1f));

        List<String> picks = new SleeperOfficerLevelup().pickLevelupSkills(sleeper, new Random(1));

        assertEquals(VANILLA_PICKS.size(), picks.size());
        assertEquals(VANILLA_PICKS.subList(0, 4), picks.subList(0, 4));
        assertTrue(OfficerSkills.isOfficerSkill(picks.get(4)));
        assertNotEquals("exiledSector_component_tuning", picks.get(4));
    }

    @Test
    void theChoiceCountsComeFromTheSettings() {
        assertEquals(5, SleeperOfficerLevelup.choices(false));
        assertEquals(8, SleeperOfficerLevelup.choices(true));
    }

    @Test
    void gamesWithoutTheChoiceSettingsUseTheOldestGamesCounts() {
        settings.remove("officerSkillChoicesBase");
        settings.remove("officerSkillChoicesMentored");

        assertEquals(SleeperOfficerLevelup.OLDEST_CHOICES, SleeperOfficerLevelup.choices(false));
        assertEquals(SleeperOfficerLevelup.OLDEST_MENTORED_CHOICES, SleeperOfficerLevelup.choices(true));
    }
}
