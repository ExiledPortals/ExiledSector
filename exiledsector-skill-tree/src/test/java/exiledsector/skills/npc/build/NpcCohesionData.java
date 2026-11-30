package exiledsector.skills.npc.build;

import exiledsector.ProjectFiles;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.scoring.NpcSynergies;
import org.json.CDL;
import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

final class NpcCohesionData {

    private NpcCohesionData() {
    }

    static void load() throws IOException, JSONException {
        NpcNodeTags.register(rows(NpcNodeTags.DATA_PATH));
        NpcSynergies.register(rows(NpcSynergies.DATA_PATH));
        NpcRoles.register(rows(NpcRoles.DATA_PATH));
        NpcFocus.registerPersonalities(rows(NpcFocus.PERSONALITY_PATH));
    }

    static void clear() {
        NpcNodeTags.clear();
        NpcSynergies.clear();
        NpcRoles.clear();
        NpcFocus.clear();
    }

    static JSONArray rows(String path) throws IOException, JSONException {
        String csv = Files.readString(ProjectFiles.projectRoot().resolve(path), StandardCharsets.UTF_8);
        return CDL.toJSONArray(csv.replace("\r\n", "\n"));
    }
}
