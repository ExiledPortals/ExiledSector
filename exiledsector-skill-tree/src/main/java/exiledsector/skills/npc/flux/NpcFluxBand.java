package exiledsector.skills.npc.flux;

import exiledsector.skills.npc.identity.NpcBuildIdentity;

import java.util.Set;

public record NpcFluxBand(float limit, float firingWindowSeconds, float cloakReserve) {

    public static final NpcFluxBand NONE = new NpcFluxBand(Float.POSITIVE_INFINITY);
    static final float STEADY_LIMIT = 1.2f;
    static final float CLOSE_RANGE_LIMIT = 1.5f;
    static final float SAFETY_OVERRIDES_LIMIT = 1.5f;
    static final float PHASE_LIMIT = 1f;
    static final float PHASE_FIRING_WINDOW_SECONDS = 15f;
    static final float CLOAK_UPKEEP_RESERVE_SECONDS = 2f;
    static final float BATTLECARRIER_LIMIT = 1f;
    static final NpcFluxBand UNBALANCED_REFILL = new NpcFluxBand(BATTLECARRIER_LIMIT);
    static final float GROUP_SHARE = 2f / 3f;
    static final String BRAWLER_ROLE = "brawler";
    static final Set<String> CLOSE_RANGE_JOBS = Set.of("strike", "distraction");

    public NpcFluxBand(float limit) {
        this(limit, Float.POSITIVE_INFINITY, 0f);
    }

    public static NpcFluxBand of(NpcBuildIdentity.Frame frame, NpcPhaseCloak phaseCloak, boolean safetyOverrides, String jobId, String fitRoleId) {
        if (frame == NpcBuildIdentity.Frame.PURE_CARRIER) {
            return NONE;
        }
        if (phaseCloak != null) {
            float cloakReserve = phaseCloak.activationCost() + phaseCloak.upkeepPerSecond() * CLOAK_UPKEEP_RESERVE_SECONDS;
            return new NpcFluxBand(PHASE_LIMIT, PHASE_FIRING_WINDOW_SECONDS, cloakReserve);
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

    NpcFluxBand heldAtFluxFloor(float heldFluxLevel, float weaponFluxCostMult) {
        if (heldFluxLevel <= 0f || !balances()) {
            return this;
        }
        return new NpcFluxBand(Math.min(limit, 1f / Math.max(1f, weaponFluxCostMult)));
    }

    public boolean balances() {
        return Float.isFinite(limit);
    }

    float allowedFlux(float dissipation, float capacity) {
        return limit * dissipation + burstFlux(capacity);
    }

    float groupBudget(float dissipation, float capacity) {
        return GROUP_SHARE * (dissipation + burstFlux(capacity));
    }

    private float burstFlux(float capacity) {
        return Math.max(0f, capacity - cloakReserve) / firingWindowSeconds;
    }
}
