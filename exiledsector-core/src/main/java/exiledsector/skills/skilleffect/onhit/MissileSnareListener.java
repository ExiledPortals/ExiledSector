package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitSideEffectListener;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import org.lwjgl.util.vector.Vector2f;

final class MissileSnareListener extends HitSideEffectListener {

    static final String TOP_SPEED_PERCENT_KEY = "exiledSector_missileSnareTopSpeedPercent";
    static final String SPEED_MOD_ID = "exiledSector_missileSnare";
    static final float SNARE_SECONDS = 2f;
    static final float MAX_SNARE_PERCENT = 90f;
    static final TimedTargetDebuff.Spec SNARE = new TimedTargetDebuff.Spec(SPEED_MOD_ID, SNARE_SECONDS, MutableShipStatsAPI::getMaxSpeed,
            SkillEffectSupport::reductionMult);

    MissileSnareListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (param instanceof MissileAPI missile && target instanceof ShipAPI targetShip && !targetShip.isHulk() && CombatQueries.isHostile(ownerShip, targetShip)) {
            float percent = Math.min(MAX_SNARE_PERCENT, magnitude(TOP_SPEED_PERCENT_KEY, missile.getWeapon()));
            if (percent > 0f) {
                TimedTargetDebuff.refresh(targetShip, SNARE, percent);
            }
        }
    }
}
