package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitSideEffectListener;
import org.lwjgl.util.vector.Vector2f;

final class SnareListener extends HitSideEffectListener {

    static final String SNARE_KEY = "exiledSector_unlockedSnareStacks";

    SnareListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        ShipAPI targetShip = CombatQueries.hostileLiveShip(ownerShip, target);
        if (targetShip != null && localMagnitude(SNARE_KEY, CombatQueries.weaponBehind(param)) > 0f) {
            SnareStacks.addTo(targetShip);
        }
    }
}
