package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.FluxTrackerAPI;

public final class FluxMoves {

    private FluxMoves() {
    }

    public static float ventHardFlux(FluxTrackerAPI flux, float amount) {
        float vented = Math.min(flux.getHardFlux(), amount);
        if (!(vented > 0f)) {
            return 0f;
        }
        flux.setHardFlux(flux.getHardFlux() - vented);
        flux.setCurrFlux(flux.getCurrFlux() - vented);
        return vented;
    }

    public static float ventSoftFlux(FluxTrackerAPI flux, float amount) {
        float vented = Math.min(flux.getCurrFlux() - flux.getHardFlux(), amount);
        if (!(vented > 0f)) {
            return 0f;
        }
        flux.setCurrFlux(flux.getCurrFlux() - vented);
        return vented;
    }

    public static void convertToHardFlux(FluxTrackerAPI flux, float shieldFlux, float percent) {
        float converted = shieldFlux * Math.min(percent, 100f) / 100f;
        if (converted <= 0f) {
            return;
        }
        flux.setHardFlux(Math.min(flux.getCurrFlux(), flux.getHardFlux() + converted));
    }

    public static void softenHardFlux(FluxTrackerAPI flux, float percent) {
        float hardFlux = flux.getHardFlux();
        if (percent > 0f && hardFlux > 0f) {
            flux.setHardFlux(hardFlux * SkillEffectSupport.reductionMult(percent));
        }
    }
}
