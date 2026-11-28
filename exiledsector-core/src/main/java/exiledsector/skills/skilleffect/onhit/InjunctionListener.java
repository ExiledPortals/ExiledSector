package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitSideEffectListener;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import org.lwjgl.util.vector.Vector2f;

final class InjunctionListener extends HitSideEffectListener {

    static final String SLOWDOWN_PERCENT_KEY = "exiledSector_injunctionSlowdownPercent";
    static final String VENT_SLOWDOWN_PERCENT_KEY = "exiledSector_injunctionVentSlowdownPercent";

    InjunctionListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        ShipAPI targetShip = CombatQueries.hostileLiveShip(ownerShip, target);
        if (targetShip == null || targetShip.isFighter()) {
            return;
        }
        WeaponAPI weapon = CombatQueries.weaponBehind(param);
        if (weapon == null || weapon.getShip() != ownerShip || !WeaponScope.ENERGY.matches(weapon)) {
            return;
        }
        Injunction.Slowdown slowdown = new Injunction.Slowdown(magnitude(SLOWDOWN_PERCENT_KEY), magnitude(VENT_SLOWDOWN_PERCENT_KEY));
        if (slowdown.slowsAnything()) {
            Injunction.inflict(targetShip, slowdown);
        }
    }
}
