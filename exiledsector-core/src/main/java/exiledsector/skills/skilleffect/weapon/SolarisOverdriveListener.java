package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.Countdown;
import exiledsector.skills.skilleffect.PlayerStatus;
import exiledsector.skills.skilleffect.ScaledBonus;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.SystemActivation;

import java.awt.Color;
import java.util.EnumSet;

final class SolarisOverdriveListener extends ShipCombatListener implements AdvanceableListener {

    static final String SECONDS_KEY = "exiledSector_solarisOverdriveSeconds";
    static final String PROJECTILE_SPEED_PERCENT_KEY = "exiledSector_solarisOverdriveProjectileSpeedPercent";
    static final String RATE_OF_FIRE_PERCENT_KEY = "exiledSector_solarisOverdriveRateOfFirePercent";
    static final float COOLDOWN_SECONDS = 60f;
    private static final String MOD_ID_PREFIX = "exiledSector_solarisOverdrive_";
    private static final String STATUS_ICON = "graphics/icons/hullsys/ammo_feeder.png";
    private static final Color WEAPON_GLOW_COLOR = new Color(255, 170, 60, 200);
    private static final EnumSet<WeaponAPI.WeaponType> GLOWING_WEAPONS = EnumSet.of(WeaponAPI.WeaponType.BALLISTIC,
            WeaponAPI.WeaponType.ENERGY, WeaponAPI.WeaponType.MISSILE);
    private static final ScaledBonus OVERDRIVE_BONUS = new ScaledBonus(
            ScaledBonus.fixed(WeaponStatFamily.FLUX_COST.target(WeaponScope.ALL), StatMode.MULT, -100f),
            ScaledBonus.percent(WeaponStatFamily.PROJECTILE_SPEED.target(WeaponScope.ALL), PROJECTILE_SPEED_PERCENT_KEY),
            ScaledBonus.percent(WeaponStatFamily.RATE_OF_FIRE.target(WeaponScope.ALL), RATE_OF_FIRE_PERCENT_KEY));

    private final PlayerStatus status;
    private final SystemActivation systemActivation = new SystemActivation();
    private final Countdown overdrive = new Countdown();
    private final Countdown cooldown = new Countdown();

    SolarisOverdriveListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
        status = new PlayerStatus(modId, STATUS_ICON, "combat.solarisOverdrive");
    }

    boolean overdriven() {
        return overdrive.isRunning();
    }

    @Override
    public void advance(float amount) {
        if (!ownerIsAliveNotHulk()) {
            if (overdriven()) {
                end();
            }
            return;
        }
        cooldown.advance(amount);
        if (systemActivation.justActivated(ownerShip) && !cooldown.isRunning()) {
            start();
        }
        if (!overdriven()) {
            return;
        }
        overdrive.advance(amount);
        if (!overdriven()) {
            end();
            return;
        }
        ownerShip.setWeaponGlow(1f, WEAPON_GLOW_COLOR, GLOWING_WEAPONS);
        showStatus();
    }

    private void start() {
        float seconds = magnitude(SECONDS_KEY);
        if (seconds <= 0f) {
            return;
        }
        overdrive.start(seconds);
        cooldown.start(COOLDOWN_SECONDS);
        OVERDRIVE_BONUS.apply(ownerShip.getMutableStats(), modId, 1f);
    }

    private void end() {
        overdrive.stop();
        OVERDRIVE_BONUS.remove(ownerShip.getMutableStats(), modId);
        ownerShip.setWeaponGlow(0f, WEAPON_GLOW_COLOR, GLOWING_WEAPONS);
    }

    private void showStatus() {
        status.showIfPlayer(ownerShip, false, () -> Translation.text("combat.solarisOverdrive.status"));
    }
}
