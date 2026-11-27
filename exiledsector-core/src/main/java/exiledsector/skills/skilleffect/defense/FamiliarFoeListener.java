package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import org.lwjgl.util.vector.Vector2f;

import java.util.IdentityHashMap;
import java.util.Map;

final class FamiliarFoeListener extends ShipCombatListener implements DamageTakenModifier {

    static final String PERCENT_PER_HIT_KEY = "exiledSector_familiarFoePercentPerHit";
    static final float MAX_REDUCTION_PERCENT = 30f;
    static final float BEAM_COUNT_SECONDS = 1f;
    private static final String MOD_ID_PREFIX = "exiledSector_familiarFoe_";

    private final Map<ShipAPI, Integer> hitsByAttacker = new IdentityHashMap<>();
    private final Map<ShipAPI, Float> lastBeamCountSeconds = new IdentityHashMap<>();

    FamiliarFoeListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
    }

    static float reductionPercent(int hitsLanded, float percentPerHit) {
        return Math.max(0f, Math.min(MAX_REDUCTION_PERCENT, hitsLanded * percentPerHit));
    }

    static boolean beamCountDue(Float lastCountSeconds, float nowSeconds) {
        return lastCountSeconds == null || nowSeconds - lastCountSeconds >= BEAM_COUNT_SECONDS;
    }

    int hitsLandedBy(ShipAPI attacker) {
        return hitsByAttacker.getOrDefault(attacker, 0);
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (target != ownerShip) {
            return null;
        }
        ShipAPI attacker = CombatQueries.owningShip(CombatQueries.attackingShip(null, param));
        float percentPerHit = magnitude(PERCENT_PER_HIT_KEY);
        if (attacker == null || percentPerHit <= 0f || !CombatQueries.isHostile(ownerShip, attacker)) {
            return null;
        }
        float reduction = reductionPercent(hitsLandedBy(attacker), percentPerHit);
        count(attacker, param instanceof BeamAPI);
        if (reduction <= 0f) {
            return null;
        }
        damage.getModifier().modifyMult(modId, SkillEffectSupport.reductionMult(reduction));
        return modId;
    }

    private void count(ShipAPI attacker, boolean beam) {
        if (beam) {
            CombatEngineAPI engine = Global.getCombatEngine();
            float now = engine == null ? 0f : engine.getTotalElapsedTime(false);
            if (!beamCountDue(lastBeamCountSeconds.get(attacker), now)) {
                return;
            }
            lastBeamCountSeconds.put(attacker, now);
        }
        hitsByAttacker.merge(attacker, 1, Integer::sum);
    }
}
