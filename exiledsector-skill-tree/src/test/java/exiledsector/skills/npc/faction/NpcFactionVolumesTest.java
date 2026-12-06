package exiledsector.skills.npc.faction;

import org.json.JSONArray;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcFactionVolumesTest {

    @Test
    void factionsMapToTheirVanillaVolumes() throws Exception {
        TestFactionVolumes.load(new JSONArray("[{\"faction\": \"remnant\", \"volume\": \"REDACTED\"},"
                + "{\"faction\": \"lions_guard\", \"volume\": \"sindrian_dictat\"}]"));

        assertEquals("REDACTED", NpcFactionVolumes.volumeFor("remnant"));
        assertEquals("sindrian_dictat", NpcFactionVolumes.volumeFor("lions_guard"));
        assertNull(NpcFactionVolumes.volumeFor("independent"));
        assertNull(NpcFactionVolumes.volumeFor(null));
    }

    @Test
    void rowsPointingAtTheCoreModVolumesOrUnknownVolumesAreIgnored() throws Exception {
        TestFactionVolumes.load(new JSONArray("[{\"faction\": \"kesteven_navy\", \"volume\": \"kesteven\"},"
                + "{\"faction\": \"enigma_navy\", \"volume\": \"enigma\"},"
                + "{\"faction\": \"everyone\", \"volume\": \"core\"},"
                + "{\"faction\": \"typo\", \"volume\": \"hegmony\"},"
                + "{\"faction\": \"\", \"volume\": \"hegemony\"}]"));

        assertNull(NpcFactionVolumes.volumeFor("kesteven_navy"));
        assertNull(NpcFactionVolumes.volumeFor("enigma_navy"));
        assertNull(NpcFactionVolumes.volumeFor("everyone"));
        assertNull(NpcFactionVolumes.volumeFor("typo"));
    }
}
