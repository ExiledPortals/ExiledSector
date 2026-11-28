package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.compat.NightcrossStardust;
import exiledsector.compat.StardustSwarm;
import exiledsector.compat.StardustSwarms;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.KillWatch;
import exiledsector.skills.skilleffect.PlayerStatus;
import exiledsector.skills.skilleffect.StatMods;
import org.lwjgl.util.vector.Vector2f;

final class SoulStealerListener extends StardustListener implements AdvanceableListener, DamageDealtModifier, KillWatch.KillReaction {

    static final String DAMAGE_PERCENT_PER_MOTE_KEY = "exiledSector_soulStealerDamagePercentPerMote";
    static final String MOTES_PER_KILL_KEY = "exiledSector_soulStealerMotesPerKill";
    static final float MAX_DAMAGE_PERCENT = 30f;
    private static final String MOD_ID_PREFIX = "exiledSector_soulStealer_";
    private static final String STATUS_ICON = "graphics/icons/tactical/nebula_slowdown.png";

    private final PlayerStatus status;

    SoulStealerListener(ShipAPI ownerShip) {
        this(ownerShip, NightcrossStardust.SWARMS);
    }

    SoulStealerListener(ShipAPI ownerShip, StardustSwarms swarms) {
        super(ownerShip, MOD_ID_PREFIX, swarms);
        status = new PlayerStatus(modId, STATUS_ICON, "combat.soulStealer");
    }

    static int killMultiple(HullSize hullSize) {
        return switch (hullSize) {
            case FRIGATE -> 1;
            case DESTROYER -> 2;
            case CRUISER -> 3;
            case CAPITAL_SHIP -> 4;
            default -> 0;
        };
    }

    @Override
    public void advance(float amount) {
        StardustSwarm swarm = ownerIsAliveNotHulk() ? swarm() : null;
        int motes = swarm == null ? 0 : swarm.activeMotes();
        float damagePercent = Math.min(MAX_DAMAGE_PERCENT, motes * magnitude(DAMAGE_PERCENT_PER_MOTE_KEY));
        MutableShipStatsAPI stats = ownerShip.getMutableStats();
        StatMods.setPercent(stats.getEnergyWeaponDamageMult(), modId, damagePercent);
        StatMods.setPercent(stats.getMissileWeaponDamageMult(), modId, damagePercent);
        if (damagePercent > 0f) {
            int shownPercent = (int) damagePercent;
            status.showIfPlayer(ownerShip, false, shownPercent,
                    () -> Translation.msg("combat.soulStealer.status").arg("value", shownPercent).text());
        }
    }

    // java:S3516: the engine reads a null return as "leave the damage modifier unchanged"; hits only start watching for kills
    @SuppressWarnings("java:S3516")
    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        KillWatch.watch(ownerShip, target);
        return null;
    }

    @Override
    public void onKill(ShipAPI victim) {
        StardustSwarm swarm = ownerIsAliveNotHulk() ? swarm() : null;
        if (swarm == null) {
            return;
        }
        int motes = Math.round(magnitude(MOTES_PER_KILL_KEY) * killMultiple(victim.getHullSize()));
        if (motes > 0) {
            swarm.spawnMotes(motes, victim.getLocation(), victim.getCollisionRadius());
        }
        StardustSwarm victimSwarm = swarms.of(victim);
        if (victimSwarm != null) {
            swarm.takeAllMotesFrom(victimSwarm);
        }
    }
}
