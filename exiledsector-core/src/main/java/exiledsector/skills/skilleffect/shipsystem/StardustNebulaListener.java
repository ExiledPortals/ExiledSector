package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.util.Misc;
import exiledsector.compat.NightcrossStardust;
import exiledsector.compat.StardustSwarm;
import exiledsector.compat.StardustSwarms;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.PlayerStatus;

final class StardustNebulaListener extends StardustListener implements AdvanceableListener {

    static final String MOTES_KEY = "exiledSector_stardustNebulaMotes";
    static final String REGENERATION_PER_MINUTE_KEY = "exiledSector_stardustNebulaRegenerationPerMinute";
    static final float CREWED_REGENERATION_LESS_PERCENT = 50f;
    static final float PHASED_REGENERATION_LESS_PERCENT = 50f;
    private static final String MOD_ID_PREFIX = "exiledSector_stardustNebula_";

    private final PlayerStatus status;

    StardustNebulaListener(ShipAPI ownerShip) {
        this(ownerShip, NightcrossStardust.SWARMS);
    }

    StardustNebulaListener(ShipAPI ownerShip, StardustSwarms swarms) {
        super(ownerShip, MOD_ID_PREFIX, swarms);
        status = new PlayerStatus(modId, STATUS_ICON, "combat.stardustNebula");
    }

    static float regenerationMult(boolean crewed, boolean phased) {
        float mult = crewed ? 1f - CREWED_REGENERATION_LESS_PERCENT / 100f : 1f;
        return phased ? mult * (1f - PHASED_REGENERATION_LESS_PERCENT / 100f) : mult;
    }

    @Override
    public void advance(float amount) {
        if (amount <= 0f || !ownerIsAliveNotHulk()) {
            return;
        }
        StardustSwarm swarm = stardust.createdSwarm();
        if (swarm == null) {
            return;
        }
        MutableShipStatsAPI stats = ownerShip.getMutableStats();
        int motes = (int) (magnitude(MOTES_KEY) * stats.getDynamic().getValue(NightcrossStardust.CAPACITY_STAT));
        float regenerationPerSecond = magnitude(REGENERATION_PER_MINUTE_KEY) / 60f
                * stats.getDynamic().getValue(NightcrossStardust.REGENERATION_STAT)
                * regenerationMult(!Misc.isAutomated(ownerShip), ownerShip.isPhased());
        swarm.maintain(motes, regenerationPerSecond);
        int active = swarm.activeMotes();
        status.showIfPlayer(ownerShip, false, active, () -> Translation.msg("combat.stardustNebula.status").arg("count", active).text());
    }
}
