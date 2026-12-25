package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.damage.HitSideEffectListener;
import exiledsector.skills.skilleffect.KillWatch;
import org.lwjgl.util.vector.Vector2f;

final class HelplessKillFrenzyListener extends HitSideEffectListener implements KillWatch.KillReaction {

    static final String STACKS_KEY = "exiledSector_helplessKillPirateFrenzyStacks";

    private final PirateFrenzy frenzy;

    HelplessKillFrenzyListener(ShipAPI ownerShip) {
        super(ownerShip);
        this.frenzy = PirateFrenzy.of(ownerShip);
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (target instanceof ShipAPI targetShip && HelplessShipDamageListener.isHelpless(targetShip)) {
            KillWatch.watch(ownerShip, targetShip);
        }
    }

    @Override
    public void onKill(ShipAPI victim) {
        if (!HelplessShipDamageListener.isHelpless(victim)) {
            return;
        }
        int stacks = Math.round(magnitude(STACKS_KEY));
        for (int i = 0; i < stacks; i++) {
            frenzy.gain();
        }
    }
}
