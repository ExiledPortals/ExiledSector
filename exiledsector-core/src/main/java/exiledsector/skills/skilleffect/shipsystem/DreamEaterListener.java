package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.compat.NightcrossStardust;
import exiledsector.compat.StardustSwarm;
import exiledsector.compat.StardustSwarms;

import java.awt.Color;

final class DreamEaterListener extends StardustListener implements AdvanceableListener {

    static final String HULL_PER_MOTE_KEY = "exiledSector_dreamEaterHullPerMote";
    private static final String MOD_ID_PREFIX = "exiledSector_dreamEater_";
    private static final Color ARC_FRINGE = new Color(255, 11, 32, 50);
    private static final Color ARC_CORE = new Color(236, 54, 131, 150);

    private int previousMotes = -1;

    DreamEaterListener(ShipAPI ownerShip) {
        this(ownerShip, NightcrossStardust.SWARMS);
    }

    DreamEaterListener(ShipAPI ownerShip, StardustSwarms swarms) {
        super(ownerShip, MOD_ID_PREFIX, swarms);
    }

    static int spentMotes(int previousMotes, int motes, int moteCeiling) {
        return previousMotes < 0 ? 0 : Math.max(0, Math.min(previousMotes, moteCeiling) - motes);
    }

    @Override
    public void advance(float amount) {
        StardustSwarm swarm = liveSwarm();
        if (swarm == null) {
            previousMotes = -1;
            return;
        }
        int motes = swarm.activeMotes();
        int spent = spentMotes(previousMotes, motes, swarm.moteCeiling());
        previousMotes = motes;
        if (spent <= 0) {
            return;
        }
        float hitpoints = ownerShip.getHitpoints();
        ownerShip.setHitpoints(Math.min(ownerShip.getMaxHitpoints(), hitpoints + spent * magnitude(HULL_PER_MOTE_KEY)));
        StardustArcs.fromMotesToShip(ownerShip, swarm, spent, ARC_FRINGE, ARC_CORE);
    }
}
