package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import exiledsector.combat.LiveCombat;
import exiledsector.skills.skilleffect.SkillEffectSupport;

import java.util.IdentityHashMap;
import java.util.Map;

final class CriticalHitStrength implements DamageListener {

    static final String MOD_ID = "exiledSector_criticalHitStrength";

    private final Map<MutableShipStatsAPI, CombatEntityAPI> heldTargets = new IdentityHashMap<>();

    static CriticalHitStrength inCombat() {
        if (LiveCombat.engineOrNull() == null) {
            return null;
        }
        return SkillEffectSupport.ensureEngineListener(CriticalHitStrength.class, CriticalHitStrength::new);
    }

    void hold(MutableShipStatsAPI dealerStats, CombatEntityAPI target, float damageMult) {
        dealerStats.getHitStrengthBonus().modifyMult(MOD_ID, CriticalHits.hitStrengthMult(damageMult));
        heldTargets.put(dealerStats, target);
    }

    void release(MutableShipStatsAPI dealerStats) {
        if (heldTargets.containsKey(dealerStats)) {
            heldTargets.remove(dealerStats);
            dealerStats.getHitStrengthBonus().unmodifyMult(MOD_ID);
        }
    }

    @Override
    public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
        if (heldTargets.isEmpty() || !(source instanceof ShipAPI dealer)) {
            return;
        }
        MutableShipStatsAPI dealerStats = dealer.getMutableStats();
        if (heldTargets.containsKey(dealerStats) && heldTargets.get(dealerStats) == target) {
            release(dealerStats);
        }
    }
}
