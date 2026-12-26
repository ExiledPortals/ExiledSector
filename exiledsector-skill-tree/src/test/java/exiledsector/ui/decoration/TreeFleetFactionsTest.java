package exiledsector.ui.decoration;

import exiledsector.TestCsv;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.tags.SkillTags;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TreeFleetFactionsTest {

    private static void loadFleetFactions(JSONArray rows) {
        TestCsv.load("faction", TreeFleetFactions.DATA_PATH, rows, TreeFleetFactions::load);
    }

    @Test
    void fleetsRoamTheVanillaVolumesAndEveryVolumeGivenAFleetFaction() throws Exception {
        loadFleetFactions(new JSONArray("[{\"faction\": \"enigma\", \"volume\": \"enigma\"},"
                + "{\"faction\": \"kesteven\", \"volume\": \"kesteven\"}]"));

        List<String> volumes = TreeFleetFactions.volumes();

        assertTrue(volumes.containsAll(SkillTags.FACTION_VOLUMES));
        assertTrue(volumes.contains("enigma"));
        assertTrue(volumes.contains("kesteven"));
        assertEquals(SkillTags.FACTION_VOLUMES.size() + 2, volumes.size());
    }

    @Test
    void aVolumesFleetsComeFromBothItsNpcFactionsAndItsFleetOnlyFactions() throws Exception {
        TestFactionVolumes.load(new JSONArray("[{\"faction\": \"pirates\", \"volume\": \"pirate\"}]"));
        loadFleetFactions(new JSONArray("[{\"faction\": \"scavengers\", \"volume\": \"pirate\"},"
                + "{\"faction\": \"pirates\", \"volume\": \"pirate\"}]"));

        assertEquals(List.of("pirates", "scavengers"), TreeFleetFactions.factionsIn("pirate"));
    }

    @Test
    void rowsPointingAtTheCoreOrUnknownVolumesAreIgnored() throws Exception {
        loadFleetFactions(new JSONArray("[{\"faction\": \"everyone\", \"volume\": \"core\"},"
                + "{\"faction\": \"typo\", \"volume\": \"thret\"}]"));

        assertEquals(SkillTags.FACTION_VOLUMES.size(), TreeFleetFactions.volumes().size());
        assertEquals(List.of(), TreeFleetFactions.factionsIn("core"));
    }

    @Test
    void theAiSubsystemsAreAHomeForFleetsWithoutBeingAVolume() throws Exception {
        loadFleetFactions(new JSONArray("[{\"faction\": \"diamond_nexus\", \"volume\": \"ai_subsystem_integration\"}]"));

        assertTrue(TreeFleetFactions.aiSubsystemHomeHasFleets());
        assertEquals(List.of("diamond_nexus"), TreeFleetFactions.factionsIn(TreeFleetFactions.AI_SUBSYSTEM_HOME));
        assertFalse(TreeFleetFactions.volumes().contains(TreeFleetFactions.AI_SUBSYSTEM_HOME));
    }
}
