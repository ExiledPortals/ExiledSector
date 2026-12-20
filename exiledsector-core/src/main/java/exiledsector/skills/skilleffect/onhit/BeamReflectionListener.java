package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.LiveCombat;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;
import org.lwjgl.util.vector.Vector2f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

final class BeamReflectionListener extends ShipCombatListener implements DamageTakenModifier, DamageDealtModifier {

    static final String REFLECTION_KEY = "exiledSector_armorBeamReflection";
    static final float REFLECTED_DAMAGE_LESS_PERCENT = 70f;

    private static final float REFLECTED_DAMAGE_SHARE = 1f - REFLECTED_DAMAGE_LESS_PERCENT / 100f;
    private static final float SEARCH_RADIUS_MULT_OF_BEAM_RANGE = 0.5f;
    private static final float FORGOTTEN_BEAM_SECONDS = 1f;

    private final LionsGazeDrones drones;
    private final Random random;
    private final Map<BeamAPI, Reflection> reflectionsByBeam = new HashMap<>();

    private static final class Reflection {
        private ShipAPI target;
        private float lastHitAt;
    }

    BeamReflectionListener(ShipAPI ownerShip) {
        this(ownerShip, new Random());
    }

    BeamReflectionListener(ShipAPI ownerShip, Random random) {
        super(ownerShip);
        this.drones = LionsGazeDrones.reflections(ownerShip);
        this.random = random;
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (!(param instanceof BeamAPI beam) || LionsGazeListener.isApplyingSimulatedHit()) {
            return null;
        }
        WeaponAPI weapon = beam.getWeapon();
        ShipAPI reflectionTarget = shieldHit || weapon == null || !reflects(beam) ? null : reflectionTarget(beam, point, ownerShip);
        if (reflectionTarget == null) {
            drones.claim(beam, List.of());
            return null;
        }
        drones.claim(beam, List.of(reflectionTarget));
        drones.refresh(weapon, ownerShip, reflectionTarget, point, REFLECTED_DAMAGE_SHARE);
        return null;
    }

    // java:S3516: the engine reads a null return as "leave the damage modifier unchanged"; the reflection is a side effect of the hit
    @SuppressWarnings("java:S3516")
    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (!(param instanceof BeamAPI beam) || shieldHit || beam.getSource() != ownerShip || LionsGazeListener.isApplyingSimulatedHit()
                || !(target instanceof ShipAPI hitShip) || !reflectsOwnBeam(beam) || !CombatQueries.isHostile(ownerShip, hitShip)) {
            return null;
        }
        ShipAPI reflectionTarget = reflectionTarget(beam, point, hitShip);
        drones.claim(beam, reflectionTarget == null ? List.of() : List.of(reflectionTarget));
        if (reflectionTarget != null) {
            drones.refresh(beam.getWeapon(), hitShip, reflectionTarget, point, REFLECTED_DAMAGE_SHARE);
        }
        return null;
    }

    private boolean reflectsOwnBeam(BeamAPI beam) {
        return WeaponLocalMagnitudes.of(ownerShip, beam.getWeapon(), REFLECTION_KEY) > 0f && WeaponDroneFactory.supportsBeam(beam.getWeapon());
    }

    private boolean reflects(BeamAPI beam) {
        return magnitude(REFLECTION_KEY) > 0f && !WeaponDroneFactory.isWeaponDrone(beam.getSource())
                && WeaponDroneFactory.supportsBeam(beam.getWeapon());
    }

    private ShipAPI reflectionTarget(BeamAPI beam, Vector2f point, ShipAPI hitShip) {
        float now = LiveCombat.elapsedSeconds();
        reflectionsByBeam.values().removeIf(reflection -> now < reflection.lastHitAt || now - reflection.lastHitAt > FORGOTTEN_BEAM_SECONDS);
        float radius = beam.getWeapon().getRange() * SEARCH_RADIUS_MULT_OF_BEAM_RANGE;
        Reflection kept = reflectionsByBeam.get(beam);
        if (kept != null && kept.target != hitShip && CombatQueries.isAliveNotHulk(kept.target)
                && CombatQueries.withinRadius(kept.target.getLocation(), point, radius)) {
            kept.lastHitAt = now;
            return kept.target;
        }
        List<ShipAPI> candidates = CombatQueries.hostilesNear(ownerShip, point, radius,
                other -> other != ownerShip && other != hitShip && !other.isFighter());
        if (candidates.isEmpty()) {
            reflectionsByBeam.remove(beam);
            return null;
        }
        Reflection chosen = reflectionsByBeam.computeIfAbsent(beam, key -> new Reflection());
        chosen.target = candidates.get(random.nextInt(candidates.size()));
        chosen.lastHitAt = now;
        return chosen.target;
    }
}
