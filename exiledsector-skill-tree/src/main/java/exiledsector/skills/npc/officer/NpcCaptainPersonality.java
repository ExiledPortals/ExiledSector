package exiledsector.skills.npc.officer;

import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.npc.build.NpcTreeBuild;
import exiledsector.skills.npc.identity.NpcRangeBand;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.role.NpcRole;

import java.util.List;
import java.util.Set;

public final class NpcCaptainPersonality {

    static final String STRIKE_JOB = "strike";
    static final String DISTRACTION_JOB = "distraction";
    static final String ARTILLERY_JOB = "artillery";
    static final String SUPPORT_JOB = NpcShipJobs.SUPPORT;
    static final Set<String> AGGRESSIVE_JOBS = Set.of(STRIKE_JOB, DISTRACTION_JOB);
    static final Set<String> BACKLINE_JOBS = Set.of(ARTILLERY_JOB, SUPPORT_JOB, NpcShipJobs.PURE_CARRIER);
    static final Set<String> FRONT_JOBS = Set.of(NpcShipJobs.ANCHOR, NpcShipJobs.LINE);
    static final String FLUX_GENERATOR_TYPE_ID = "flux_generator";
    static final Set<String> TOO_TIMID_FOR_BOLD_BUILDS = Set.of(Personalities.TIMID, Personalities.CAUTIOUS);
    static final List<String> BOLDNESS_ORDER = List.of(Personalities.TIMID, Personalities.CAUTIOUS, Personalities.STEADY, Personalities.AGGRESSIVE,
            Personalities.RECKLESS);
    static final int MAX_LEAN_STEPS = 1;
    private static final int CAUTIOUS_STEP = BOLDNESS_ORDER.indexOf(Personalities.CAUTIOUS);
    private static final int STEADY_STEP = BOLDNESS_ORDER.indexOf(Personalities.STEADY);
    private static final int AGGRESSIVE_STEP = BOLDNESS_ORDER.indexOf(Personalities.AGGRESSIVE);
    private static final int RECKLESS_STEP = BOLDNESS_ORDER.indexOf(Personalities.RECKLESS);

    private NpcCaptainPersonality() {
    }

    public static boolean needsBoldness(NpcTreeBuild treeBuild) {
        if (treeBuild.identity().safetyOverrides()) {
            return true;
        }
        if (treeBuild.shipData() == null) {
            return false;
        }
        for (AllocatedNode allocated : AllocatedNode.of(treeBuild.shipData())) {
            if (FLUX_GENERATOR_TYPE_ID.equals(allocated.skillTypeId())) {
                return true;
            }
        }
        return false;
    }

    public static String forBuild(String basePersonalityId, NpcRole role, String jobId, NpcRangeBand band, boolean needsBoldness) {
        int baseStep = stepOf(basePersonalityId);
        int leanSteps = Math.max(-MAX_LEAN_STEPS, Math.min(MAX_LEAN_STEPS, stepOf(leanFor(role, jobId, band, needsBoldness)) - STEADY_STEP));
        int step = baseStep + leanSteps;
        if (baseStep == RECKLESS_STEP) {
            step = RECKLESS_STEP;
        } else if (baseStep <= CAUTIOUS_STEP) {
            step = Math.min(step, AGGRESSIVE_STEP);
        }
        if (needsBoldness) {
            step = Math.max(step, AGGRESSIVE_STEP);
        }
        return BOLDNESS_ORDER.get(Math.max(0, step));
    }

    static String leanFor(NpcRole role, String jobId, NpcRangeBand band, boolean needsBoldness) {
        if (needsBoldness || band == NpcRangeBand.CLOSE) {
            return Personalities.AGGRESSIVE;
        }
        if (role == null) {
            return forJob(jobId);
        }
        if (isIn(AGGRESSIVE_JOBS, role.jobId())) {
            return Personalities.AGGRESSIVE;
        }
        if (isIn(BACKLINE_JOBS, role.jobId())) {
            return isIn(FRONT_JOBS, jobId) ? Personalities.STEADY : Personalities.CAUTIOUS;
        }
        return Personalities.STEADY;
    }

    static String forJob(String jobId) {
        if (isIn(AGGRESSIVE_JOBS, jobId)) {
            return Personalities.AGGRESSIVE;
        }
        return isIn(BACKLINE_JOBS, jobId) ? Personalities.CAUTIOUS : Personalities.STEADY;
    }

    private static int stepOf(String personalityId) {
        int step = personalityId == null ? -1 : BOLDNESS_ORDER.indexOf(personalityId);
        return step < 0 ? STEADY_STEP : step;
    }

    static boolean isIn(Set<String> ids, String id) {
        return id != null && ids.contains(id);
    }

    public static String officerPersonality(String ownPersonalityId, boolean needsBoldness) {
        if (needsBoldness && (ownPersonalityId == null || TOO_TIMID_FOR_BOLD_BUILDS.contains(ownPersonalityId))) {
            return Personalities.AGGRESSIVE;
        }
        return ownPersonalityId;
    }
}
