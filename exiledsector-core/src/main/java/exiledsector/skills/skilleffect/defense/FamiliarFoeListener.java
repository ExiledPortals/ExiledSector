package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.LiveCombat;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.DamageTakenReductionListener;

import java.util.IdentityHashMap;
import java.util.Map;

final class FamiliarFoeListener extends DamageTakenReductionListener {

    static final String PERCENT_PER_HIT_KEY = "exiledSector_familiarFoePercentPerHit";
    static final float MAX_REDUCTION_PERCENT = 20f;
    static final float BEAM_COUNT_SECONDS = 1f;
    private static final String MOD_ID_PREFIX = "exiledSector_familiarFoe_";

    private final Map<ShipAPI, Integer> hitsByAttacker = new IdentityHashMap<>();
    private final Map<ShipAPI, Float> lastBeamCountSeconds = new IdentityHashMap<>();

    FamiliarFoeListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX, PERCENT_PER_HIT_KEY);
    }

    static float reductionAfterHits(int hitsLanded, float percentPerHit) {
        return Math.max(0f, Math.min(MAX_REDUCTION_PERCENT, hitsLanded * percentPerHit));
    }

    static boolean beamCountDue(Float lastCountSeconds, float nowSeconds) {
        return lastCountSeconds == null || nowSeconds - lastCountSeconds >= BEAM_COUNT_SECONDS;
    }

    int hitsLandedBy(ShipAPI attacker) {
        return hitsByAttacker.getOrDefault(attacker, 0);
    }

    @Override
    protected boolean isReducedHit(Object param, DamageAPI damage, boolean shieldHit) {
        ShipAPI attacker = attackerOf(param);
        return attacker != null && CombatQueries.isHostile(ownerShip, attacker);
    }

    @Override
    protected float reductionPercent(Object param, float percentPerHit) {
        ShipAPI attacker = attackerOf(param);
        float reduction = reductionAfterHits(hitsLandedBy(attacker), percentPerHit);
        count(attacker, param instanceof BeamAPI);
        return reduction;
    }

    private static ShipAPI attackerOf(Object param) {
        return CombatQueries.owningShip(CombatQueries.attackingShip(null, param));
    }

    private void count(ShipAPI attacker, boolean beam) {
        if (beam) {
            float now = LiveCombat.elapsedSeconds();
            if (!beamCountDue(lastBeamCountSeconds.get(attacker), now)) {
                return;
            }
            lastBeamCountSeconds.put(attacker, now);
        }
        hitsByAttacker.merge(attacker, 1, Integer::sum);
    }
}
