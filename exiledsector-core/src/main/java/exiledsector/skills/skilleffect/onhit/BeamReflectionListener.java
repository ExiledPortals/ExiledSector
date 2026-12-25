package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.LiveCombat;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

final class BeamReflectionListener extends ShipCombatListener implements DamageTakenModifier {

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
        private List<ShipAPI> claimedTargets = List.of();
        private float lastHitAt;

        private void aimAt(ShipAPI newTarget) {
            target = newTarget;
            claimedTargets = List.of(newTarget);
        }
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
        Reflection reflection = shieldHit || weapon == null || !reflects(beam) ? null : reflectionOf(beam, point);
        if (reflection == null) {
            drones.claim(beam, List.of());
            return null;
        }
        drones.claim(beam, reflection.claimedTargets);
        drones.refresh(weapon, ownerShip, reflection.target, point, REFLECTED_DAMAGE_SHARE);
        return null;
    }

    private boolean reflects(BeamAPI beam) {
        return magnitude(REFLECTION_KEY) > 0f && !WeaponDroneFactory.isWeaponDrone(beam.getSource())
                && WeaponDroneFactory.supportsBeam(beam.getWeapon());
    }

    private Reflection reflectionOf(BeamAPI beam, Vector2f point) {
        float now = LiveCombat.elapsedSeconds();
        forgetStaleBeams(now);
        float radius = beam.getWeapon().getRange() * SEARCH_RADIUS_MULT_OF_BEAM_RANGE;
        Reflection kept = reflectionsByBeam.get(beam);
        if (kept != null && CombatQueries.isAliveNotHulk(kept.target) && CombatQueries.withinRadius(kept.target.getLocation(), point, radius)) {
            kept.lastHitAt = now;
            return kept;
        }
        List<ShipAPI> candidates = CombatQueries.hostilesNear(ownerShip, point, radius, other -> other != ownerShip && !other.isFighter());
        if (candidates.isEmpty()) {
            reflectionsByBeam.remove(beam);
            return null;
        }
        Reflection chosen = reflectionsByBeam.computeIfAbsent(beam, key -> new Reflection());
        chosen.aimAt(candidates.get(random.nextInt(candidates.size())));
        chosen.lastHitAt = now;
        return chosen;
    }

    private void forgetStaleBeams(float now) {
        Iterator<Reflection> reflections = reflectionsByBeam.values().iterator();
        while (reflections.hasNext()) {
            float lastHitAt = reflections.next().lastHitAt;
            if (now < lastHitAt || now - lastHitAt > FORGOTTEN_BEAM_SECONDS) {
                reflections.remove();
            }
        }
    }
}
