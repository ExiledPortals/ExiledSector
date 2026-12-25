package exiledsector.skills.skilleffect.damage;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.lwjgl.util.vector.Vector2f;

public abstract class HitMixListener extends HitSideEffectListener implements HitMix.Resolver {

    protected HitMixListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    protected HitMixListener(ShipAPI ownerShip, ShipAPI magnitudeHolder, String modIdPrefix) {
        super(ownerShip, magnitudeHolder, modIdPrefix);
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        HitMix.resolve(ownerShip, this, param, target, damage, point, shieldHit);
    }
}
