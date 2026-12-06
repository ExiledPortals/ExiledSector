package exiledsector.skills.npc.build;

import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.scoring.NpcSynergies;
import exiledsector.testkit.TestGame;
import org.json.CDL;
import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public final class NpcCohesionData {

    private NpcCohesionData() {
    }

    public static void load() throws IOException, JSONException {
        try (TestGame game = TestGame.open()) {
            TestCsv.serve(game.settings(), "type", NpcNodeTags.DATA_PATH, rows(NpcNodeTags.DATA_PATH));
            TestCsv.serve(game.settings(), "from", NpcSynergies.DATA_PATH, rows(NpcSynergies.DATA_PATH));
            TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, rows(NpcRoles.DATA_PATH));
            TestCsv.serve(game.settings(), "personality", NpcFocus.PERSONALITY_PATH, rows(NpcFocus.PERSONALITY_PATH));
            NpcNodeTags.load();
            NpcSynergies.load();
            NpcRoles.load();
            NpcFocus.load();
        }
    }

    public static JSONArray rows(String path) throws IOException, JSONException {
        String csv = Files.readString(ProjectFiles.projectRoot().resolve(path), StandardCharsets.UTF_8);
        return CDL.toJSONArray(csv.replace("\r\n", "\n"));
    }
}
