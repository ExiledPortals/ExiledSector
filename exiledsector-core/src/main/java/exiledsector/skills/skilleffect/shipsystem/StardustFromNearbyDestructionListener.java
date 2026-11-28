package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.NightcrossStardust;
import exiledsector.compat.StardustSwarm;
import exiledsector.compat.StardustSwarms;
import exiledsector.skills.skilleffect.NearbyDestructionListener;

import java.util.List;

final class StardustFromNearbyDestructionListener extends NearbyDestructionListener {

    static final String MOTES_KEY = "exiledSector_stardustMotesOnNearbyDestruction";
    static final float RANGE = 1000f;

    private final StardustSwarms swarms;

    StardustFromNearbyDestructionListener(ShipAPI ownerShip) {
        this(ownerShip, NightcrossStardust.SWARMS);
    }

    StardustFromNearbyDestructionListener(ShipAPI ownerShip, StardustSwarms swarms) {
        super(ownerShip, destroyed -> destroyed.wasEnemyShipOf(ownerShip));
        this.swarms = swarms;
    }

    @Override
    protected float activeRange() {
        return magnitude(MOTES_KEY) > 0f ? RANGE : 0f;
    }

    @Override
    protected void onDestroyed(List<ShipAPI> wrecks) {
        int motes = Math.round(magnitude(MOTES_KEY));
        StardustSwarm swarm = motes > 0 ? swarms.of(ownerShip) : null;
        if (swarm == null) {
            return;
        }
        for (ShipAPI wreck : wrecks) {
            swarm.spawnMotes(motes, wreck.getLocation(), wreck.getCollisionRadius());
        }
    }
}
