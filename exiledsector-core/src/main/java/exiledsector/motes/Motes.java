package exiledsector.motes;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.ModSounds;
import exiledsector.persistence.CombatData;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class Motes {

    public static final int MAX_LIVE_MOTES_PER_SOURCE = 20;
    static final String LAUNCH_SOUND = "mote_attractor_launch_mote";
    private static final float LAUNCH_SOUND_VOLUME = 0.25f;
    private static final int EMP_IMMUNE_RESISTANCE = 10000;
    private static final float FLARE_PROOF_ECCM_CHANCE = 1f;
    private static final String CUSTOM_DATA_KEY = "exiledSector_liveMotesBySource";
    private static final Random SPIN_DIRECTION = new Random();

    private Motes() {
    }

    public record Launch(MoteKind kind, ShipAPI source, Vector2f from, float facing, CombatEntityAPI target,
                         float damage, float emp, float flightSeconds, int maxLiveMotes) {
    }

    public static MissileAPI launch(Launch launch) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || launch.source() == null || !launch.source().isAlive()) {
            return null;
        }
        List<MissileAPI> liveMotes = liveMotesOf(engine, launch.source());
        liveMotes.removeIf(mote -> !engine.isMissileAlive(mote));
        if (liveMotes.size() >= launch.maxLiveMotes()) {
            return null;
        }
        String weaponId = launch.kind().launcherWeaponId();
        if (!(engine.spawnProjectile(launch.source(), null, weaponId, new Vector2f(launch.from()), launch.facing(),
                launch.source().getVelocity()) instanceof MissileAPI mote)) {
            return null;
        }
        mote.setWeaponSpec(weaponId);
        mote.setMissileAI(new MoteHomingAI(mote, launch.target(), SPIN_DIRECTION.nextBoolean()));
        mote.getActiveLayers().remove(CombatEngineLayers.FF_INDICATORS_LAYER);
        mote.setEmpResistance(EMP_IMMUNE_RESISTANCE);
        mote.setEccmChanceOverride(FLARE_PROOF_ECCM_CHANCE);
        mote.setMaxFlightTime(launch.flightSeconds());
        mote.getDamage().setDamage(launch.damage());
        mote.getDamage().setFluxComponent(launch.emp());
        engine.applyDamageModifiersToSpawnedProjectileWithNullWeapon(launch.source(), WeaponAPI.WeaponType.ENERGY, false, mote.getDamage());
        liveMotes.add(mote);
        ModSounds.playAt(LAUNCH_SOUND, LAUNCH_SOUND_VOLUME, mote.getLocation(), mote.getVelocity());
        return mote;
    }

    /*
     * @sps motes.live-list
     * @what Retrieve the combat's mutable tracking list for one mote launcher.
     * @params engine - Combat engine that owns the per-ship tracking map.
     * @params source - Launching ship, keyed by identity in the map created here.
     * @sideEffects Installs a tracking map in engine custom data if absent or of the wrong type and creates an empty list for a new source.
     * @returns The stored list itself, including any expired motes the caller has yet to prune.
     */
    private static List<MissileAPI> liveMotesOf(CombatEngineAPI engine, ShipAPI source) {
        Map<ShipAPI, List<MissileAPI>> bySource = CombatData.getOrCreate(engine, CUSTOM_DATA_KEY, Map.class, IdentityHashMap::new);
        return bySource.computeIfAbsent(source, ignored -> new ArrayList<>());
    }
}
