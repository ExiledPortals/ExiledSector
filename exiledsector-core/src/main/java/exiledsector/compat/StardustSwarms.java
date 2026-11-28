package exiledsector.compat;

import com.fs.starfarer.api.combat.ShipAPI;

public interface StardustSwarms {

    StardustSwarm of(ShipAPI ship);

    StardustSwarm createFor(ShipAPI ship);
}
