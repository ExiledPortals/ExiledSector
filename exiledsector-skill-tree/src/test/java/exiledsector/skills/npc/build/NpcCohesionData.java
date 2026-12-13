package exiledsector.skills.npc.build;

import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.scoring.NpcSynergies;
import exiledsector.skills.npc.weapon.NpcAxisTags;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponOverrides;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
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
            if (VanillaWeaponData.available()) {
                loadWeaponRoles(game);
            }
        }
    }

    private static void loadWeaponRoles(TestGame game) throws IOException, JSONException {
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, rows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, rows(NpcAxisTags.DATA_PATH));
        TestCsv.serve(game.settings(), NpcWeaponOverrides.WEAPON_COLUMN, NpcWeaponOverrides.DATA_PATH, rows(NpcWeaponOverrides.DATA_PATH));
        NpcJobs.load();
        NpcAxisTags.load();
        NpcWeaponOverrides.load();
        VanillaWeaponData.load().install(game);
        NpcWeaponProfiles.all();
    }

    public static JSONArray rows(String path) throws IOException, JSONException {
        String csv = Files.readString(ProjectFiles.projectRoot().resolve(path), StandardCharsets.UTF_8);
        return CDL.toJSONArray(csv.replace("\r\n", "\n"));
    }
}
