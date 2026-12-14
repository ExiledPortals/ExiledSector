package exiledsector.skills.npc.officer;

import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import exiledsector.skills.npc.identity.NpcRangeBand;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.role.NpcRole;

import java.util.Set;

public final class NpcCaptainPersonality {

    static final String STRIKE_JOB = "strike";
    static final String DISTRACTION_JOB = "distraction";
    static final String ARTILLERY_JOB = "artillery";
    static final String SUPPORT_JOB = NpcShipJobs.SUPPORT;
    static final Set<String> AGGRESSIVE_JOBS = Set.of(STRIKE_JOB, DISTRACTION_JOB);
    static final Set<String> BACKLINE_JOBS = Set.of(ARTILLERY_JOB, SUPPORT_JOB, NpcShipJobs.PURE_CARRIER);
    static final Set<String> FRONT_JOBS = Set.of(NpcShipJobs.ANCHOR, NpcShipJobs.LINE);
    static final Set<String> TOO_TIMID_FOR_SAFETY_OVERRIDES = Set.of(Personalities.TIMID, Personalities.CAUTIOUS);

    private NpcCaptainPersonality() {
    }

    public static String forBuild(NpcRole role, String jobId, NpcRangeBand band, boolean safetyOverrides, boolean safetyOverridesPack) {
        if (safetyOverrides) {
            return safetyOverridesPack ? Personalities.RECKLESS : Personalities.AGGRESSIVE;
        }
        if (band == NpcRangeBand.CLOSE) {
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

    static boolean isIn(Set<String> ids, String id) {
        return id != null && ids.contains(id);
    }

    public static String officerPersonality(String ownPersonalityId, boolean safetyOverrides) {
        if (safetyOverrides && (ownPersonalityId == null || TOO_TIMID_FOR_SAFETY_OVERRIDES.contains(ownPersonalityId))) {
            return Personalities.AGGRESSIVE;
        }
        return ownPersonalityId;
    }
}
