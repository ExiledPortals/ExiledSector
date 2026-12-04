package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.EmpArcEntityAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.skills.skilleffect.ScaledBonus;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.TimedBonus;
import org.lwjgl.util.vector.Vector2f;

import static exiledsector.skills.skilleffect.ScaledBonus.percent;
import static exiledsector.skills.skilleffect.StatTarget.liveStat;

final class ArcStrikeSpeedListener extends ShipCombatListener implements DamageTakenModifier, AdvanceableListener {

    static final String SPEED_PERCENT_KEY = "exiledSector_empArcStrikeSpeedPercent";
    static final float BURST_SECONDS = 3f;
    private static final String MOD_ID_PREFIX = "exiledSector_empArcStrikeSpeed_";
    private static final ScaledBonus SPEED_BURST = new ScaledBonus(
            percent(liveStat(MutableShipStatsAPI::getMaxSpeed), SPEED_PERCENT_KEY),
            percent(Maneuverability.target(), SPEED_PERCENT_KEY));

    private final TimedBonus speedBurst;

    ArcStrikeSpeedListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
        speedBurst = new TimedBonus(SPEED_BURST, ownerShip.getMutableStats(), modId);
    }

    boolean bursting() {
        return speedBurst.isRunning();
    }

    // java:S3516: the engine reads a null return as "leave the damage unchanged"; the burst starts as a side effect instead
    @SuppressWarnings("java:S3516")
    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (param instanceof EmpArcEntityAPI && target == ownerShip && !dealtByOwner(damage) && !cosmetic(damage) && ownerIsAliveNotHulk()) {
            speedBurst.start(BURST_SECONDS);
        }
        return null;
    }

    private boolean dealtByOwner(DamageAPI damage) {
        return damage.getStats() != null && damage.getStats() == ownerShip.getMutableStats();
    }

    private static boolean cosmetic(DamageAPI damage) {
        return damage.getDamage() <= 0f && damage.getFluxComponent() <= 0f;
    }

    @Override
    public void advance(float amount) {
        if (!bursting()) {
            return;
        }
        if (ownerIsAliveNotHulk()) {
            speedBurst.advance(amount);
        } else {
            speedBurst.stop();
        }
    }
}
