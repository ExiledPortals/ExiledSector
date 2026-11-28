package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import exiledsector.compat.NightcrossStardust;
import exiledsector.compat.StardustSwarm;
import exiledsector.compat.StardustSwarms;

final class StardustFromHullDamageListener extends StardustListener implements DamageListener {

    static final String MOTES_KEY = "exiledSector_stardustMotesPerHullLost";
    static final float HULL_PERCENT_PER_STEP = 4f;
    private static final String MOD_ID_PREFIX = "exiledSector_stardustFromHullDamage_";

    private float hullPercentLost;

    StardustFromHullDamageListener(ShipAPI ownerShip) {
        this(ownerShip, NightcrossStardust.SWARMS);
    }

    StardustFromHullDamageListener(ShipAPI ownerShip, StardustSwarms swarms) {
        super(ownerShip, MOD_ID_PREFIX, swarms);
    }

    @Override
    public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
        float maxHull = ownerShip.getMaxHitpoints();
        if (target != ownerShip || result == null || result.getDamageToHull() <= 0f || maxHull <= 0f || !ownerIsAliveNotHulk()) {
            return;
        }
        StardustSwarm swarm = swarm();
        if (swarm == null) {
            return;
        }
        hullPercentLost += result.getDamageToHull() / maxHull * 100f;
        int steps = (int) (hullPercentLost / HULL_PERCENT_PER_STEP);
        if (steps <= 0) {
            return;
        }
        hullPercentLost -= steps * HULL_PERCENT_PER_STEP;
        int motes = Math.round(steps * magnitude(MOTES_KEY));
        if (motes > 0) {
            swarm.spawnMotes(motes, ownerShip.getLocation(), ownerShip.getCollisionRadius());
        }
    }
}
