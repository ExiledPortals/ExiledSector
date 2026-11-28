package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.StardustSwarm;
import exiledsector.compat.StardustSwarms;
import exiledsector.skills.skilleffect.ShipCombatListener;

abstract class StardustListener extends ShipCombatListener {

    static final String STATUS_ICON = "graphics/icons/tactical/nebula_slowdown.png";

    protected final StardustLookup stardust;

    protected StardustListener(ShipAPI ownerShip, String modIdPrefix, StardustSwarms swarms) {
        super(ownerShip, modIdPrefix);
        stardust = new StardustLookup(ownerShip, swarms);
    }

    protected final StardustSwarm liveSwarm() {
        return ownerIsAliveNotHulk() ? stardust.swarm() : null;
    }
}
