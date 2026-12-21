package exiledsector.skills.npc.weapon;

import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class NpcJobsTest {

    private static final float TOLERANCE = 1e-6f;
    private static final List<String> PLAN_JOBS = List.of("line", "anchor", "escort", "support", "artillery", "strike", "distraction", "pure_carrier");

    private static void load(JSONArray rows) {
        TestCsv.load(NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, rows, NpcJobs::load);
    }

    @Test
    void shippedTableHasEveryPlannedJobWithTheAxesThePlanAsks() throws Exception {
        load(ProjectFiles.csvRows(NpcJobs.DATA_PATH));

        assertTrue(NpcJobs.ids().containsAll(PLAN_JOBS), "jobs: " + NpcJobs.ids());
        for (String jobId : List.of("line", "anchor")) {
            NpcRoleProfile wanted = NpcJobs.wantedBy(jobId);
            assertTrue(wanted.score(NpcWeaponAxis.SHIELD_PRESSURE) > 0f && wanted.score(NpcWeaponAxis.ARMOUR_CRACKING) > 0f
                    && wanted.score(NpcWeaponAxis.BURST) > 0f && wanted.score(NpcWeaponAxis.POINT_DEFENSE) > 0f, jobId + ": " + wanted);
        }
        NpcRoleProfile escort = NpcJobs.wantedBy("escort");
        assertTrue(escort.score(NpcWeaponAxis.SUSTAIN) > 0f && escort.score(NpcWeaponAxis.POINT_DEFENSE) > 0f, "escort: " + escort);
        for (String jobId : PLAN_JOBS) {
            assertTrue(NpcJobs.wantedBy(jobId).score(NpcWeaponAxis.BURST) > 0f, jobId + " wants some burst");
        }
        assertTrue(NpcJobs.wantedBy("strike").score(NpcWeaponAxis.BURST) > escort.score(NpcWeaponAxis.BURST), "strike: " + NpcJobs.wantedBy("strike"));
        NpcRoleProfile support = NpcJobs.wantedBy("support");
        assertTrue(support.score(NpcWeaponAxis.SUSTAIN) > 0f && support.score(NpcWeaponAxis.POINT_DEFENSE) > 0f
                && support.score(NpcWeaponAxis.RANGE) > 0f, "support: " + support);
        NpcRoleProfile artillery = NpcJobs.wantedBy("artillery");
        assertTrue(artillery.score(NpcWeaponAxis.RANGE) > 0f && artillery.score(NpcWeaponAxis.SUSTAIN) > 0f, "artillery: " + artillery);
        for (String jobId : List.of("strike", "distraction")) {
            NpcRoleProfile wanted = NpcJobs.wantedBy(jobId);
            assertTrue(wanted.score(NpcWeaponAxis.BURST) > 0f && wanted.score(NpcWeaponAxis.ARMOUR_CRACKING) > 0f, jobId + ": " + wanted);
        }
        assertTrue(NpcJobs.wantedBy("pure_carrier").score(NpcWeaponAxis.POINT_DEFENSE) > 0f);
    }

    @Test
    void gapIsWhatTheJobWantsThatTheShipDoesNotGive() throws Exception {
        load(new JSONArray("[{\"job\": \"line\", \"burst\": \"0.4\", \"shield_pressure\": \"0.7\", \"armour_cracking\": \"0.7\"}]"));
        NpcRoleProfile beamShip = new NpcRoleProfile(Map.of(NpcWeaponAxis.SHIELD_PRESSURE, 0.8f, NpcWeaponAxis.SUSTAIN, 0.9f,
                NpcWeaponAxis.ARMOUR_CRACKING, 0.2f));

        NpcRoleProfile gap = NpcJobs.gap("line", beamShip);

        assertEquals(0.4f, gap.score(NpcWeaponAxis.BURST), TOLERANCE);
        assertEquals(0.5f, gap.score(NpcWeaponAxis.ARMOUR_CRACKING), TOLERANCE);
        assertEquals(0f, gap.score(NpcWeaponAxis.SHIELD_PRESSURE));
        assertEquals(NpcRoleProfile.NONE, NpcJobs.gap("unknown", beamShip));
        assertEquals(NpcRoleProfile.NONE, NpcJobs.wantedBy(null));
    }

    @Test
    void phaseHullsWantAtLeastThePhaseBurstWhateverJobTheyRoll() throws Exception {
        load(ProjectFiles.csvRows(NpcJobs.DATA_PATH));

        assertEquals(NpcJobs.wantedBy("escort").score(NpcWeaponAxis.BURST), NpcJobs.burstWant("escort", false), TOLERANCE);
        assertTrue(NpcJobs.burstWant("escort", false) < NpcJobs.PHASE_BURST_WANT);
        assertEquals(NpcJobs.PHASE_BURST_WANT, NpcJobs.burstWant("escort", true), TOLERANCE);
        assertEquals(NpcJobs.PHASE_BURST_WANT, NpcJobs.burstWant(null, true), TOLERANCE);
        assertEquals(NpcJobs.wantedBy("line").score(NpcWeaponAxis.BURST), NpcJobs.burstWant("line", false), TOLERANCE);
        assertTrue(NpcJobs.burstWant("line", true) > NpcJobs.burstWant("line", false));
        assertEquals(NpcJobs.wantedBy("strike").score(NpcWeaponAxis.BURST), NpcJobs.burstWant("strike", true), TOLERANCE);
    }

    @Test
    void badValuesAreSkippedAndJobsWantingNothingAreIgnored() throws Exception {
        load(new JSONArray("[{\"job\": \"escort\", \"sustain\": \"0.7\", \"burst\": \"lots\", \"point_defense\": \"1.5\"},"
                + "{\"job\": \"idle\", \"burst\": \"\"},"
                + "{\"job\": \"\", \"burst\": \"0.5\"}]"));

        assertEquals(0.7f, NpcJobs.wantedBy("escort").score(NpcWeaponAxis.SUSTAIN), TOLERANCE);
        assertEquals(0f, NpcJobs.wantedBy("escort").score(NpcWeaponAxis.BURST));
        assertEquals(0f, NpcJobs.wantedBy("escort").score(NpcWeaponAxis.POINT_DEFENSE));
        assertFalse(NpcJobs.isJob("idle"));
        assertEquals(List.of("escort"), NpcJobs.ids());
    }

    @Test
    void unknownColumnsAreWarnedAboutOnceEach() throws Exception {
        Logger log = mock(Logger.class);
        JSONArray rows = new JSONArray("[{\"job\": \"escort\", \"sustian\": \"0.7\", \"note\": \"x\", \"fs_rowSource\": \"a\", \"range\": \"0.2\"},"
                + "{\"job\": \"line\", \"sustian\": \"0.5\", \"armor_cracking\": \"0.5\"}]");

        NpcAxisColumns.warnAboutUnknownColumns(rows, Set.of(NpcJobs.JOB_COLUMN), NpcJobs.DATA_PATH, log);

        verify(log, times(1)).warn(contains("'sustian'"));
        verify(log, times(1)).warn(contains("'armor_cracking'"));
        verify(log, times(2)).warn(anyString());
    }
}
