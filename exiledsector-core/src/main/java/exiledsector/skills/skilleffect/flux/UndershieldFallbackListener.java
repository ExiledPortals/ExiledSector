package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

final class UndershieldFallbackListener extends ShipCombatListener implements DamageTakenModifier, AdvanceableListener {

    static final String ABSORBED_DAMAGE_KEY = "exiledSector_undershieldFallbackDamage";
    private static final String MOD_ID = "exiledSector_undershieldFallback";
    private static final Color FALLBACK_JITTER = new Color(60, 200, 60, 90);
    private static final float JITTER_RANGE = 4f;

    private boolean wasOverloaded;
    private float poolLeft;

    UndershieldFallbackListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    float poolLeft() {
        return poolLeft;
    }

    @Override
    public void advance(float amount) {
        boolean overloaded = ownerShip.getFluxTracker() != null && ownerShip.getFluxTracker().isOverloaded();
        if (overloaded && !wasOverloaded) {
            poolLeft = Math.max(0f, magnitude(ABSORBED_DAMAGE_KEY));
        } else if (!overloaded) {
            poolLeft = 0f;
        }
        wasOverloaded = overloaded;
        if (overloaded && poolLeft > 0f && ownerIsAliveNotHulk()) {
            ownerShip.setJitterUnder(MOD_ID, jitterColour(), 1f, 3, 0f, JITTER_RANGE);
        }
    }

    private Color jitterColour() {
        ShieldAPI shield = ownerShip.getShield();
        return shield == null ? FALLBACK_JITTER : shield.getInnerColor();
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (target != ownerShip || poolLeft <= 0f || ownerShip.getFluxTracker() == null || !ownerShip.getFluxTracker().isOverloaded()) {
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
