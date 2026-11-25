package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SoundPlayerAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.util.Misc;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

final class FluxShuntCouplingListener extends ShipCombatListener implements AdvanceableListener {

    static final String SOFT_FLUX_VENTED_PERCENT_KEY = "exiledSector_fluxShuntSoftFluxPercent";
    static final String HARD_FLUX_VENTED_PERCENT_KEY = "exiledSector_fluxShuntHardFluxPercent";
    static final float COOLDOWN_SECONDS = 10f;
    static final float VENT_SECONDS = 3f;
    private static final String VENT_SOUND_ID = "vent_flux";
    private static final float PLUME_INTERVAL_SECONDS = 0.05f;
    private static final float PLUME_SCATTER_SHARE = 0.5f;
    private static final float PLUME_SIZE_SHARE = 0.35f;
    private static final float PLUME_CORE_SIZE_SHARE = 0.5f;
    private static final float PLUME_END_SIZE_MULT = 1.5f;
    private static final float PLUME_SECONDS = 0.8f;

    private boolean systemWasActive;
    private float cooldownRemaining;
    private float ventRemaining;
    private float softFluxPerSecond;
    private float hardFluxPerSecond;
    private float plumeTimer;

    FluxShuntCouplingListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    float cooldownRemaining() {
        return cooldownRemaining;
    }

    float ventRemaining() {
        return ventRemaining;
    }

    @Override
    public void advance(float amount) {
        cooldownRemaining = Math.max(0f, cooldownRemaining - amount);
        boolean systemActive = systemActive(ownerShip.getSystem());
        boolean activated = systemActive && !systemWasActive;
        systemWasActive = systemActive;
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        if (flux == null || !ownerIsAliveNotHulk()) {
            ventRemaining = 0f;
            return;
        }
        if (activated && cooldownRemaining <= 0f) {
            beginVent(flux);
        }
        if (ventRemaining > 0f) {
            continueVent(flux, amount);
        }
    }

    private void beginVent(FluxTrackerAPI flux) {
        float hardFlux = flux.getHardFlux();
        float softFlux = flux.getCurrFlux() - hardFlux;
        float hardTotal = share(hardFlux, magnitude(HARD_FLUX_VENTED_PERCENT_KEY));
        float softTotal = share(softFlux, magnitude(SOFT_FLUX_VENTED_PERCENT_KEY));
        if (hardTotal + softTotal <= 0f) {
            return;
        }
        hardFluxPerSecond = hardTotal / VENT_SECONDS;
        softFluxPerSecond = softTotal / VENT_SECONDS;
        ventRemaining = VENT_SECONDS;
        cooldownRemaining = COOLDOWN_SECONDS;
        plumeTimer = 0f;
        SoundPlayerAPI sounds = Global.getSoundPlayer();
        if (sounds != null) {
            sounds.playSound(VENT_SOUND_ID, 1f, 1f, ownerShip.getLocation(), ownerShip.getVelocity());
        }
    }

    private void continueVent(FluxTrackerAPI flux, float amount) {
        float step = Math.min(amount, ventRemaining);
        ventRemaining -= step;
        EmpHardFluxVentListener.ventHardFlux(flux, hardFluxPerSecond * step);
        ventSoftFlux(flux, softFluxPerSecond * step);
        plumeTimer -= amount;
        while (plumeTimer <= 0f) {
            plumeTimer += PLUME_INTERVAL_SECONDS;
            addVentPlume();
        }
    }

    private void addVentPlume() {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || ownerShip.isDoNotRenderVentingAnimation()) {
            return;
        }
        float radius = ownerShip.getCollisionRadius();
        Vector2f point = Misc.getPointWithinRadius(ownerShip.getLocation(), radius * PLUME_SCATTER_SHARE);
        Vector2f velocity = new Vector2f(ownerShip.getVelocity());
        float size = radius * PLUME_SIZE_SHARE * (0.5f + (float) Math.random() * 0.5f);
        engine.addNebulaParticle(point, velocity, size, PLUME_END_SIZE_MULT, 0.1f, 0.3f, PLUME_SECONDS,
                plumeColor(ownerShip.getVentFringeColor()));
        engine.addNebulaParticle(point, velocity, size * PLUME_CORE_SIZE_SHARE, PLUME_END_SIZE_MULT, 0.1f, 0.3f,
                PLUME_SECONDS * PLUME_CORE_SIZE_SHARE, plumeColor(ownerShip.getVentCoreColor()));
    }

    private static Color plumeColor(Color color) {
        return color == null ? Color.WHITE : color;
    }

    static boolean systemActive(ShipSystemAPI system) {
        return system != null && system.isActive();
    }

    static float share(float flux, float percent) {
        if (!(percent > 0f) || !(flux > 0f)) {
            return 0f;
        }
        return flux * Math.min(percent, 100f) / 100f;
    }

    static float ventSoftFlux(FluxTrackerAPI flux, float amount) {
        float vented = Math.min(flux.getCurrFlux() - flux.getHardFlux(), amount);
        if (!(vented > 0f)) {
            return 0f;
        }
        flux.setCurrFlux(flux.getCurrFlux() - vented);
        return vented;
    }
}
