package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.combat.LiveCombat;
import exiledsector.combat.CombatQueries;
import exiledsector.skills.skilleffect.FluxMoves;
import exiledsector.skills.skilleffect.damage.HitDamageRestorer;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.plugins.MagicFakeBeamPlugin;
import org.magiclib.util.MagicFakeBeam;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class LionsGazeListener extends ShipCombatListener implements DamageDealtModifier, DroneSpawner {

    static final String TARGETS_KEY = "exiledSector_beamSplitTargets";
    static final String FULL_DAMAGE_TARGETS_KEY = "exiledSector_beamFullDamageSplitTargets";

    private static final String DAMAGE_SHARE_MOD_ID = "exiledSector_beamSplitShare";
    private static final float SPLIT_RADIUS_MULT_OF_BEAM_RANGE = 0.5f;
    private static final float SIMULATED_BEAM_FULL_DURATION = 0.05f;
    private static final float SIMULATED_BEAM_FADE_DURATION = 0.15f;
    private static final float TARGET_REFRESH_SECONDS = 0.2f;
    private static final float FORGOTTEN_BEAM_SECONDS = 1f;

    private static boolean applyingSimulatedHit;

    private final LionsGazeDrones drones;
    private final Map<BeamAPI, SplitTargets> targetsByBeam = new HashMap<>();
    private boolean processingSplit;

    private static final class SplitTargets {
        private ShipAPI primaryTarget;
        private int count;
        private float foundAt;
        private List<ShipAPI> ships = List.of();
    }

    record DamageShares(int fullDamageSplits, float sharedDamage) {

        static DamageShares of(int splitTargetCount, int fullDamageSplitCount) {
            int fullDamageSplits = Math.min(fullDamageSplitCount, splitTargetCount);
            return new DamageShares(fullDamageSplits, 1f / (1 + splitTargetCount - fullDamageSplits));
        }

        float ofSplit(int splitIndex) {
            return splitIndex < fullDamageSplits ? 1f : sharedDamage;
        }
    }

    static boolean isApplyingSimulatedHit() {
        return applyingSimulatedHit;
    }

    static void beginSimulatedHit() {
        applyingSimulatedHit = true;
    }

    static void endSimulatedHit() {
        applyingSimulatedHit = false;
    }

    LionsGazeListener(ShipAPI ownerShip) {
        super(ownerShip);
        this.drones = new LionsGazeDrones(ownerShip);
    }

    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (processingSplit || !(param instanceof BeamAPI beam)) {
            return null;
        }
        WeaponAPI weapon = beam.getWeapon();
        if (!(target instanceof ShipAPI primaryTarget) || !isLiveEnemyShip(primaryTarget)) {
            drones.claim(beam, List.of());
            return null;
        }
        int sharedSplitCount = Math.max(0, Math.round(magnitude(TARGETS_KEY, weapon)));
        int fullDamageSplitCount = Math.max(0, Math.round(magnitude(FULL_DAMAGE_TARGETS_KEY)));
        int splitCount = sharedSplitCount + fullDamageSplitCount;
        List<ShipAPI> splitTargets = splitCount <= 0 ? List.of()
                : splitTargets(beam, primaryTarget, point, splitCount);
        if (splitTargets.isEmpty()) {
            drones.claim(beam, splitTargets);
            return null;
        }

        DamageShares shares = DamageShares.of(splitTargets.size(), fullDamageSplitCount);
        if (WeaponDroneFactory.supportsBeam(weapon)) {
            drones.claim(beam, splitTargets);
            for (int index = 0; index < splitTargets.size(); index++) {
                drones.refresh(weapon, primaryTarget, splitTargets.get(index), point, shares.ofSplit(index));
            }
        } else {
            simulateSplit(beam, damage, point, splitTargets, shares);
        }
        if (shares.sharedDamage() >= 1f) {
            return null;
        }
        damage.getModifier().modifyMult(DAMAGE_SHARE_MOD_ID, shares.sharedDamage());
        return DAMAGE_SHARE_MOD_ID;
    }

    private boolean isLiveEnemyShip(ShipAPI ship) {
        return !ship.isFighter() && CombatQueries.isAliveNotHulk(ship) && CombatQueries.isHostile(ownerShip, ship);
    }

    private void simulateSplit(BeamAPI beam, DamageAPI damage, Vector2f point, List<ShipAPI> splitTargets, DamageShares shares) {
        float originalDamage = HitDamageRestorer.originalHitDamage(damage);
        float empToDamageRatio = empToDamageRatio(beam.getWeapon());
        CombatEngineAPI engine = Global.getCombatEngine();
        processingSplit = true;
        try {
            for (int index = 0; index < splitTargets.size(); index++) {
                float perTargetDamage = originalDamage * shares.ofSplit(index);
                spawnSimulatedBeam(engine, point, splitTargets.get(index), beam, perTargetDamage, perTargetDamage * empToDamageRatio, damage);
            }
        } finally {
            processingSplit = false;
        }
    }

    private static float empToDamageRatio(WeaponAPI weapon) {
        WeaponAPI.DerivedWeaponStatsAPI stats = weapon.getDerivedStats();
        float dps = stats.getDps();
        return dps > 0f ? stats.getEmpPerSecond() / dps : 0f;
    }

    private List<ShipAPI> splitTargets(BeamAPI beam, ShipAPI primaryTarget, Vector2f point, int count) {
        float now = LiveCombat.elapsedSeconds();
        SplitTargets cached = targetsByBeam.get(beam);
        if (cached != null && cached.primaryTarget == primaryTarget && cached.count == count && now >= cached.foundAt
                && now - cached.foundAt < TARGET_REFRESH_SECONDS && allAlive(cached.ships)) {
            return cached.ships;
        }
        targetsByBeam.values().removeIf(entry -> now < entry.foundAt || now - entry.foundAt > FORGOTTEN_BEAM_SECONDS);
        cached = targetsByBeam.computeIfAbsent(beam, key -> new SplitTargets());
        cached.primaryTarget = primaryTarget;
        cached.count = count;
        cached.foundAt = now;
        cached.ships = List.copyOf(findNearbyEnemies(primaryTarget, point, beam.getWeapon().getRange() * SPLIT_RADIUS_MULT_OF_BEAM_RANGE, count));
        return cached.ships;
    }

    private static boolean allAlive(List<ShipAPI> ships) {
        for (ShipAPI ship : ships) {
            if (!CombatQueries.isAliveNotHulk(ship)) {
                return false;
            }
        }
        return true;
    }

    private List<ShipAPI> findNearbyEnemies(ShipAPI primaryTarget, Vector2f point, float radius, int count) {
        boolean stationTarget = rootShip(primaryTarget).isStation();
        List<ShipAPI> candidates = CombatQueries.hostilesNear(ownerShip, point, radius,
                other -> other != ownerShip && other != primaryTarget && !other.isFighter()
                        && (stationTarget || !CombatQueries.isSameStation(primaryTarget, other)));
        return CombatQueries.nearestFirst(candidates, point, count);
    }

    private static ShipAPI rootShip(ShipAPI ship) {
        ShipAPI parent = ship.getParentStation();
        return parent != null ? parent : ship;
    }

    private void spawnSimulatedBeam(CombatEngineAPI engine, Vector2f from, ShipAPI splitTarget,
                                    BeamAPI sourceBeam, float damageAmount, float empAmount, DamageAPI hitDamage) {
        float angle = VectorUtils.getAngle(from, splitTarget.getLocation());
        float range = MathUtils.getDistance(from, splitTarget.getLocation()) + 50f;
        Vector2f segEnd = MathUtils.getPoint(from, range, angle);
        Vector2f impactPoint = MagicFakeBeam.getShipCollisionPoint(from, segEnd, splitTarget, angle);
        if (impactPoint == null) {
            impactPoint = splitTarget.getLocation();
        }

        FluxTrackerAPI flux = splitTarget.getFluxTracker();
        float fluxBefore = flux.getCurrFlux();
        beginSimulatedHit();
        try {
            engine.applyDamage(sourceBeam, splitTarget, impactPoint, damageAmount, sourceBeam.getWeapon().getDamageType(), empAmount,
                    false, !hitDamage.isForceHardFlux(), ownerShip, false);
        } finally {
            endSimulatedHit();
        }
        if (!hitDamage.isForceHardFlux()) {
            FluxMoves.convertToHardFlux(flux, flux.getCurrFlux() - fluxBefore,
                    magnitude(BeamHardFluxListener.HARD_FLUX_PERCENT_KEY, sourceBeam.getWeapon()));
        }

        float impactSize = sourceBeam.getWidth() * 2f;
        engine.addHitParticle(impactPoint, new Vector2f(), impactSize, 1f,
                SIMULATED_BEAM_FULL_DURATION + SIMULATED_BEAM_FADE_DURATION, sourceBeam.getFringeColor());
        MagicFakeBeamPlugin.addBeam(SIMULATED_BEAM_FULL_DURATION, SIMULATED_BEAM_FADE_DURATION, sourceBeam.getWidth(),
                from, angle, MathUtils.getDistance(from, impactPoint) + 10f,
                sourceBeam.getCoreColor(), sourceBeam.getFringeColor());
    }
}
