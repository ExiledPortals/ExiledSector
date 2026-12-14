package exiledsector.skills.npc.flux;

import exiledsector.skills.npc.identity.NpcBuildIdentity;

import java.util.Set;

public record NpcFluxBand(float limit) {

    public static final NpcFluxBand NONE = new NpcFluxBand(Float.POSITIVE_INFINITY);
    static final float STEADY_LIMIT = 1.2f;
    static final float CLOSE_RANGE_LIMIT = 1.5f;
    static final float SAFETY_OVERRIDES_LIMIT = 1.5f;
    static final float PHASE_LIMIT = 1f;
    static final float BATTLECARRIER_LIMIT = 1f;
    static final float GROUP_SHARE = 2f / 3f;
    static final String BRAWLER_ROLE = "brawler";
    static final Set<String> CLOSE_RANGE_JOBS = Set.of("strike", "distraction");

    public static NpcFluxBand of(NpcBuildIdentity.Frame frame, boolean phase, boolean safetyOverrides, String jobId, String fitRoleId) {
        if (frame == NpcBuildIdentity.Frame.PURE_CARRIER) {
            return NONE;
        }
        if (phase) {
            return new NpcFluxBand(PHASE_LIMIT);
        }
        if (frame == NpcBuildIdentity.Frame.BATTLECARRIER) {
            return new NpcFluxBand(BATTLECARRIER_LIMIT);
        }
        if (safetyOverrides) {
            return new NpcFluxBand(SAFETY_OVERRIDES_LIMIT);
        }
        if (BRAWLER_ROLE.equals(fitRoleId) || jobId != null && CLOSE_RANGE_JOBS.contains(jobId)) {
            return new NpcFluxBand(CLOSE_RANGE_LIMIT);
        }
        return new NpcFluxBand(STEADY_LIMIT);
    }

    public boolean balances() {
        return Float.isFinite(limit);
    }

    boolean exceededBy(float weaponFlux, float dissipation) {
        return weaponFlux > limit * dissipation;
    }

    static boolean groupExceeds(float groupFlux, float dissipation) {
        return groupFlux > GROUP_SHARE * dissipation;
    }
}
