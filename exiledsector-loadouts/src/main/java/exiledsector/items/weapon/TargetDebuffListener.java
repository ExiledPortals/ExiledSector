package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitSideEffectListener;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.onhit.TimedTargetDebuff;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

final class TargetDebuffListener extends HitSideEffectListener {

    static final String SHIELD_DAMAGE_TAKEN_KEY = "exiledSector_unlockedHitShieldDamageTakenPercent";
    static final String DAMAGE_DEALT_KEY = "exiledSector_unlockedHitDamageDealtPercent";
    static final float DEBUFF_SECONDS = 3f;
    static final TimedTargetDebuff.Spec SHIELD_DISRUPTION = new TimedTargetDebuff.Spec("exiledSector_unlockedShieldDisruption", DEBUFF_SECONDS,
            MutableShipStatsAPI::getShieldDamageTakenMult, SkillEffectSupport::multFrom);
    static final List<TimedTargetDebuff.Spec> DAMAGE_SUPPRESSION = List.of(
            new TimedTargetDebuff.Spec("exiledSector_unlockedBallisticSuppression", DEBUFF_SECONDS, MutableShipStatsAPI::getBallisticWeaponDamageMult,
                    SkillEffectSupport::reductionMult),
            new TimedTargetDebuff.Spec("exiledSector_unlockedEnergySuppression", DEBUFF_SECONDS, MutableShipStatsAPI::getEnergyWeaponDamageMult,
                    SkillEffectSupport::reductionMult),
            new TimedTargetDebuff.Spec("exiledSector_unlockedMissileSuppression", DEBUFF_SECONDS, MutableShipStatsAPI::getMissileWeaponDamageMult,
                    SkillEffectSupport::reductionMult));

    TargetDebuffListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        ShipAPI targetShip = CombatQueries.hostileLiveShip(ownerShip, target);
        if (targetShip == null) {
            return;
        }
        String magnitudeKey = shieldHit ? SHIELD_DAMAGE_TAKEN_KEY : DAMAGE_DEALT_KEY;
        float percent = localMagnitude(magnitudeKey, CombatQueries.weaponBehind(param));
        if (percent <= 0f) {
            return;
        }
        if (shieldHit) {
            TimedTargetDebuff.refresh(targetShip, SHIELD_DISRUPTION, percent);
        } else {
            DAMAGE_SUPPRESSION.forEach(suppression -> TimedTargetDebuff.refresh(targetShip, suppression, percent));
        }
    }
}
