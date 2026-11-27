package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitSideEffectListener;
import org.lwjgl.util.vector.Vector2f;

final class HexedWarheadsListener extends HitSideEffectListener {

    static final String DAMAGE_PERCENT_KEY = "exiledSector_hexedWarheadsDamagePercent";
    static final float EMP_PER_DAMAGE = 2f;
    static final float HEX_SECONDS = 7f;

    HexedWarheadsListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    static float hexDamage(float hitDamage, float damagePercent) {
        return Math.max(0f, hitDamage * damagePercent / 100f);
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        ShipAPI hexedShip = CombatQueries.hostileLiveShip(ownerShip, target);
        if (shieldHit || !(param instanceof MissileAPI) || hexedShip == null || hexedShip.isFighter() || point == null) {
            return;
        }
        float hexDamage = hexDamage(CombatQueries.hitDamage(damage), magnitude(DAMAGE_PERCENT_KEY));
        if (hexDamage > 0f) {
            Hex.on(hexedShip).queue(ownerShip, point, hexDamage, hexDamage * EMP_PER_DAMAGE, HEX_SECONDS);
        }
    }
}
