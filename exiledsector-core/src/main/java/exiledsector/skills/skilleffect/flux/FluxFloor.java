package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;

public final class FluxFloor {

    private static final float PERCENT = 100f;

    private FluxFloor() {
    }

    public static float heldFluxLevel(MutableShipStatsAPI stats) {
        return Math.min(1f, stats.getDynamic().getValue(FluxGeneratorListener.FLUX_LEVEL_PERCENT_KEY, 0f) / PERCENT);
    }

    public static float weaponFluxCostMultAt(MutableShipStatsAPI stats, float fluxLevel) {
        return 1f + stats.getDynamic().getValue(FluxOverdriveListener.FLUX_COST_PERCENT_KEY, 0f) / PERCENT * fluxLevel;
    }
}
