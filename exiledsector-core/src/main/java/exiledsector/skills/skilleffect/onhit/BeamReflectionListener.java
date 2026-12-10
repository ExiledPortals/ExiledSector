package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

final class BeamReflectionListener extends ShipCombatListener implements DamageTakenModifier {

    static final String REFLECTION_KEY = "exiledSector_armorBeamReflection";
    static final float REFLECTED_DAMAGE_LESS_PERCENT = 70f;

    private static final float REFLECTED_DAMAGE_SHARE = 1f - REFLECTED_DAMAGE_LESS_PERCENT / 100f;
    private static final float SEARCH_RADIUS_MULT_OF_BEAM_RANGE = 0.5f;

    private final LionsGazeDrones drones;

    BeamReflectionListener(ShipAPI ownerShip) {
        super(ownerShip);
        this.drones = new LionsGazeDrones(ownerShip);
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (!(param instanceof BeamAPI beam) || LionsGazeListener.isApplyingSimulatedHit()) {
            return null;
        }
        WeaponAPI weapon = beam.getWeapon();
        ShipAPI reflectionTarget = shieldHit || weapon == null || !reflects(beam) ? null : nearestOtherEnemy(beam, point);
        if (reflectionTarget == null) {
            drones.claim(beam, List.of());
            return null;
        }
        drones.claim(beam, List.of(reflectionTarget));
        drones.refresh(weapon, ownerShip, reflectionTarget, point, REFLECTED_DAMAGE_SHARE);
        return null;
    }

    private boolean reflects(BeamAPI beam) {
        return magnitude(REFLECTION_KEY) > 0f && !WeaponDroneFactory.isWeaponDrone(beam.getSource())
                && WeaponDroneFactory.supportsBeam(beam.getWeapon());
    }

    private ShipAPI nearestOtherEnemy(BeamAPI beam, Vector2f point) {
        CombatEntityAPI firingShip = beam.getSource();
        float radius = beam.getWeapon().getRange() * SEARCH_RADIUS_MULT_OF_BEAM_RANGE;
        List<ShipAPI> candidates = CombatQueries.hostilesNear(ownerShip, point, radius,
                other -> other != ownerShip && other != firingShip && !other.isFighter());
        List<ShipAPI> nearest = CombatQueries.nearestFirst(candidates, point, 1);
        return nearest.isEmpty() ? null : nearest.get(0);
    }
}
