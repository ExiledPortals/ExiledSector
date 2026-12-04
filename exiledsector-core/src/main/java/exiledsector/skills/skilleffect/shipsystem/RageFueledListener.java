package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.compat.NightcrossStardust;
import exiledsector.compat.StardustSwarm;
import exiledsector.compat.StardustSwarms;
import exiledsector.skills.skilleffect.StatMods;
import exiledsector.skills.skilleffect.render.Fade;

import java.awt.Color;
import java.util.Random;

final class RageFueledListener extends StardustListener implements AdvanceableListener {

    static final String FLUX_LEVEL_REGENERATION_PERCENT_KEY = "exiledSector_rageFueledFluxLevelRegenerationPercent";
    static final String MISSING_HULL_REGENERATION_PERCENT_KEY = "exiledSector_rageFueledMissingHullRegenerationPercent";
    static final float FULL_EFFECT_HULL_LEVEL_PERCENT = 30f;
    private static final String MOD_ID_PREFIX = "exiledSector_rageFueled_";
    private static final float BASE_ARCS_PER_SECOND = 0.2f;
    private static final float FLUX_LEVEL_ARCS_PER_SECOND = 0.4f;
    private static final float MISSING_HULL_ARCS_PER_SECOND = 0.6f;
    private static final Color ARC_FRINGE = new Color(132, 0, 255, 50);
    private static final Color ARC_CORE = new Color(255, 222, 234, 150);

    private final Random random;
    private final String fluxLevelModId;
    private final String missingHullModId;

    RageFueledListener(ShipAPI ownerShip) {
        this(ownerShip, NightcrossStardust.SWARMS, new Random());
    }

    RageFueledListener(ShipAPI ownerShip, StardustSwarms swarms, Random random) {
        super(ownerShip, MOD_ID_PREFIX, swarms);
        this.random = random;
        fluxLevelModId = modId + "_fluxLevel";
        missingHullModId = modId + "_missingHull";
    }

    static float missingHullShare(float hullLevel) {
        return Fade.unit((1f - hullLevel) / (1f - FULL_EFFECT_HULL_LEVEL_PERCENT / 100f));
    }

    @Override
    public void advance(float amount) {
        MutableStat regeneration = ownerShip.getMutableStats().getDynamic().getStat(NightcrossStardust.REGENERATION_STAT);
        boolean alive = ownerIsAliveNotHulk();
        float fluxLevel = alive ? ownerShip.getFluxLevel() : 0f;
        float missingHull = alive ? missingHullShare(ownerShip.getHullLevel()) : 0f;
        StatMods.setPercent(regeneration, fluxLevelModId, magnitude(FLUX_LEVEL_REGENERATION_PERCENT_KEY) * fluxLevel);
        StatMods.setPercent(regeneration, missingHullModId, magnitude(MISSING_HULL_REGENERATION_PERCENT_KEY) * missingHull);
        StardustSwarm swarm = alive ? stardust.swarm() : null;
        if (swarm != null) {
            float arcsPerSecond = BASE_ARCS_PER_SECOND + FLUX_LEVEL_ARCS_PER_SECOND * fluxLevel
                    + MISSING_HULL_ARCS_PER_SECOND * (1f - ownerShip.getHullLevel());
            StardustArcs.maybeBetweenMotes(ownerShip, swarm, arcsPerSecond, amount, random, ARC_FRINGE, ARC_CORE);
        }
    }
}
