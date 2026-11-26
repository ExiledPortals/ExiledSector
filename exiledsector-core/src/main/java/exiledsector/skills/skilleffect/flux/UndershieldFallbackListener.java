package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

final class UndershieldFallbackListener extends ShipCombatListener implements DamageTakenModifier, AdvanceableListener {

    static final String ABSORBED_DAMAGE_KEY = "exiledSector_undershieldFallbackDamage";
    private static final String MOD_ID = "exiledSector_undershieldFallback";

    private boolean poolFilled;
    private float poolSize;
    private float poolLeft;
    private UndershieldBubble bubble;

    UndershieldFallbackListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    float poolLeft() {
        return poolLeft;
    }

    float poolShare() {
        return poolSize <= 0f ? 0f : poolLeft / poolSize;
    }

    boolean bubbleRaised() {
        return poolLeft > 0f && overloaded() && ownerIsAliveNotHulk();
    }

    private boolean overloaded() {
        return ownerShip.getFluxTracker() != null && ownerShip.getFluxTracker().isOverloaded();
    }

    @Override
    public void advance(float amount) {
        if (!poolFilled) {
            poolFilled = true;
            poolSize = Math.max(0f, magnitude(ABSORBED_DAMAGE_KEY));
            poolLeft = poolSize;
        }
        if (bubble == null && bubbleRaised()) {
            CombatEngineAPI engine = Global.getCombatEngine();
            if (engine != null) {
                bubble = new UndershieldBubble(ownerShip, this);
                engine.addLayeredRenderingPlugin(bubble);
            }
        }
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (target != ownerShip || poolLeft <= 0f || !overloaded()) {
            return null;
        }
        float hitDamage = CombatQueries.hitDamage(damage);
        if (hitDamage <= 0f) {
            return null;
        }
        float absorbed = Math.min(poolLeft, hitDamage);
        poolLeft -= absorbed;
        damage.getModifier().modifyMult(MOD_ID, 1f - absorbed / hitDamage);
        return MOD_ID;
    }
}
