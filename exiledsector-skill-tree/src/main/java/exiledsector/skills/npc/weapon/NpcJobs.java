package exiledsector.skills.npc.weapon;

import exiledsector.ExiledSector;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcJobs {

    public static final String DATA_PATH = ExiledSector.configPath("npc_jobs.csv");
    public static final String JOB_COLUMN = "job";
    public static final float PHASE_BURST_WANT = 0.8f;
    private static final Logger LOG = Logger.getLogger(NpcJobs.class);
    private static final CsvTable<Map<String, NpcRoleProfile>> WANTED_BY_JOB = new CsvTable<>(DATA_PATH, JOB_COLUMN, LOG, Map.of(),
            (csv, rows) -> parseTable(rows));

    private NpcJobs() {
    }

    public static void load() {
        WANTED_BY_JOB.load();
    }

    private static Map<String, NpcRoleProfile> parseTable(JSONArray rows) throws JSONException {
        Map<String, NpcRoleProfile> wantedByJob = new LinkedHashMap<>();
        NpcAxisColumns.warnAboutUnknownColumns(rows, Set.of(JOB_COLUMN), DATA_PATH, LOG);
        CsvRows.forEachIdRow(rows, JOB_COLUMN, (jobId, row) -> {
            NpcRoleProfile wanted = new NpcRoleProfile(NpcAxisColumns.scores(row, jobId, DATA_PATH, LOG));
            if (wanted.isEmpty()) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring job " + jobId + " in " + DATA_PATH + ": it wants none of the axes " + NpcWeaponAxis.ids());
                return;
            }
            wantedByJob.put(jobId, wanted);
        });
        return Collections.unmodifiableMap(wantedByJob);
    }

    public static List<String> ids() {
        return List.copyOf(WANTED_BY_JOB.get().keySet());
    }

    public static boolean isJob(String jobId) {
        return jobId != null && WANTED_BY_JOB.get().containsKey(jobId);
    }

    public static String ofRole(String roleId) {
        NpcRole role = roleId == null ? null : NpcRoles.byId(roleId);
        if (role != null && role.jobId() != null) {
            return role.jobId();
        }
        return isJob(roleId) ? roleId : null;
    }

    public static NpcRoleProfile wantedBy(String jobId) {
        return jobId == null ? NpcRoleProfile.NONE : WANTED_BY_JOB.get().getOrDefault(jobId, NpcRoleProfile.NONE);
    }

    public static float burstWant(String jobId, boolean phase) {
        float jobBurstWant = wantedBy(jobId).score(NpcWeaponAxis.BURST);
        return phase ? Math.max(jobBurstWant, PHASE_BURST_WANT) : jobBurstWant;
    }

    public static NpcRoleProfile gap(String jobId, NpcRoleProfile shipProfile) {
        return wantedBy(jobId).gapLeftBy(shipProfile == null ? NpcRoleProfile.NONE : shipProfile);
    }
}
