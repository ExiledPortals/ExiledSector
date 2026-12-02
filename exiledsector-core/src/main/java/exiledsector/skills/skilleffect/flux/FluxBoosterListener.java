package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.PlayerStatus;
import exiledsector.skills.skilleffect.ShipCombatListener;

import java.awt.Color;

final class FluxBoosterListener extends ShipCombatListener implements AdvanceableListener {

    static final String MANEUVERABILITY_PERCENT_KEY = "exiledSector_fluxBoosterManeuverabilityPercent";
    static final String SECONDS_KEY = "exiledSector_fluxBoosterSeconds";
    static final float ACCELERATION_SHARE = 2f;
    static final float BASE_BOOST_PERCENT = 1f;
    private static final String MOD_ID_PREFIX = "exiledSector_fluxBooster_";
    private static final String STATUS_ICON = "graphics/icons/hullsys/flare_launcher.png";
    private static final Color ENGINE_COLOR = new Color(153, 12, 184, 255);

    private final PlayerStatus status;
    private float ventStartFluxLevel;
    private float secondsLeft;
    private float appliedFluxLevel = Float.NaN;

    FluxBoosterListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
        status = new PlayerStatus(modId, STATUS_ICON, "combat.fluxBooster");
    }

    boolean boosting() {
        return !Float.isNaN(appliedFluxLevel);
    }

    @Override
    public void advance(float amount) {
        if (!ownerIsAliveNotHulk()) {
            removeBoost();
            return;
        }
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        if (!flux.isVenting()) {
            ventStartFluxLevel = flux.getFluxLevel();
            secondsLeft = magnitude(SECONDS_KEY);
            removeBoost();
            return;
        }
        if (flux.getCurrFlux() <= 0f || secondsLeft <= 0f) {
            removeBoost();
            return;
        }
        secondsLeft -= amount;
        applyBoost(ventStartFluxLevel);
        ownerShip.getEngineController().fadeToOtherColor(this, ENGINE_COLOR, null, 0.75f, 0.75f);
        ownerShip.getEngineController().extendFlame(this, 1f, 0f, 0.2f);
        showStatus();
    }

    private void applyBoost(float fluxLevel) {
        if (fluxLevel == appliedFluxLevel) {
            return;
        }
        appliedFluxLevel = fluxLevel;
        MutableShipStatsAPI stats = ownerShip.getMutableStats();
        float maneuverabilityPercent = magnitude(MANEUVERABILITY_PERCENT_KEY);
        float speedPercent = BASE_BOOST_PERCENT + maneuverabilityPercent * fluxLevel;
        float accelerationPercent = BASE_BOOST_PERCENT + maneuverabilityPercent * ACCELERATION_SHARE * fluxLevel;
        stats.getMaxSpeed().modifyPercent(modId, speedPercent);
        stats.getMaxTurnRate().modifyPercent(modId, speedPercent);
        stats.getAcceleration().modifyPercent(modId, accelerationPercent);
        stats.getDeceleration().modifyPercent(modId, accelerationPercent);
        stats.getTurnAcceleration().modifyPercent(modId, accelerationPercent);
    }

    private void removeBoost() {
        if (Float.isNaN(appliedFluxLevel)) {
            return;
        }
        appliedFluxLevel = Float.NaN;
        MutableShipStatsAPI stats = ownerShip.getMutableStats();
        stats.getMaxSpeed().unmodify(modId);
        stats.getMaxTurnRate().unmodify(modId);
        stats.getAcceleration().unmodify(modId);
        stats.getDeceleration().unmodify(modId);
        stats.getTurnAcceleration().unmodify(modId);
    }

    private void showStatus() {
        int seconds = (int) Math.ceil(Math.max(0f, secondsLeft));
        status.showIfPlayer(ownerShip, false, seconds, () -> Translation.msg("combat.fluxBooster.status").arg("seconds", seconds).text());
    }
}
