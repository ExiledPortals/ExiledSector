package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.compat.NightcrossStardust;
import exiledsector.compat.StardustSwarm;
import exiledsector.compat.StardustSwarms;
import exiledsector.skills.skilleffect.StatMods;

import java.awt.Color;
import java.util.Random;

final class CosmicShuntListener extends StardustListener implements AdvanceableListener {

    static final String DISSIPATION_PER_MOTE_KEY = "exiledSector_cosmicShuntDissipationPerMote";
    private static final String MOD_ID_PREFIX = "exiledSector_cosmicShunt_";
    private static final float BASE_ARCS_PER_SECOND = 0.2f;
    private static final float FLUX_LEVEL_ARCS_PER_SECOND = 0.25f;
    private static final float FULL_SWARM_ARCS_PER_SECOND = 0.6f;
    private static final Color ARC_FRINGE = new Color(255, 132, 252, 50);
    private static final Color ARC_CORE = new Color(255, 185, 246, 150);

    private final Random random;

    CosmicShuntListener(ShipAPI ownerShip) {
        this(ownerShip, NightcrossStardust.SWARMS, new Random());
    }

    CosmicShuntListener(ShipAPI ownerShip, StardustSwarms swarms, Random random) {
        super(ownerShip, MOD_ID_PREFIX, swarms);
        this.random = random;
    }

    @Override
    public void advance(float amount) {
        StardustSwarm swarm = ownerIsAliveNotHulk() ? swarm() : null;
        int motes = swarm == null ? 0 : swarm.activeMotes();
        StatMods.setFlat(ownerShip.getMutableStats().getFluxDissipation(), modId, motes * magnitude(DISSIPATION_PER_MOTE_KEY));
        if (swarm != null) {
            float fullness = motes / (1f + swarm.maintainedMotes());
            float arcsPerSecond = BASE_ARCS_PER_SECOND + FLUX_LEVEL_ARCS_PER_SECOND * ownerShip.getFluxLevel() + FULL_SWARM_ARCS_PER_SECOND * fullness;
            StardustArcs.maybeBetweenMotes(ownerShip, swarm, arcsPerSecond, amount, random, ARC_FRINGE, ARC_CORE);
        }
    }
}
