package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import exiledsector.skills.skilleffect.FluxMoves;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;
import org.lwjgl.util.vector.Vector2f;

public final class BeamHardFluxListener implements DamageDealtModifier {

    static final String HARD_FLUX_PERCENT_KEY = "exiledSector_beamDamageHardFluxPercent";

    public static void grant(ShipAPI ship, String modId, float hardFluxPercent) {
        ship.getMutableStats().getDynamic().getMod(HARD_FLUX_PERCENT_KEY).modifyFlat(modId, hardFluxPercent);
        SkillEffectSupport.ensureListener(ship, BeamHardFluxListener.class, listenerShip -> new BeamHardFluxListener());
    }

    public static void revoke(ShipAPI ship, String modId) {
        ship.getMutableStats().getDynamic().getMod(HARD_FLUX_PERCENT_KEY).unmodifyFlat(modId);
    }

    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (shieldHit && param instanceof BeamAPI && target instanceof ShipAPI targetShip) {
            SkillEffectSupport.ensureListener(targetShip, BeamHardFluxConverter.class, BeamHardFluxConverter::new);
        }
        return null;
    }

    private static final class BeamHardFluxConverter implements DamageListener {

        private final ShipAPI shieldedShip;

        private BeamHardFluxConverter(ShipAPI shieldedShip) {
            this.shieldedShip = shieldedShip;
        }

        @Override
        public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
            float shieldFlux = result.getDamageToShields();
            if (shieldFlux <= 0f || LionsGazeListener.isApplyingSimulatedHit()
                    || !(shieldedShip.getParamAboutToApplyDamage() instanceof BeamAPI beam) || beam.getSource() == null
                    || beam.getDamage().isForceHardFlux()) return;

            FluxMoves.convertToHardFlux(shieldedShip.getFluxTracker(), shieldFlux,
                    beam.getSource().getMutableStats().getDynamic().getValue(HARD_FLUX_PERCENT_KEY, 0f)
                            + WeaponLocalMagnitudes.of(beam.getSource(), beam.getWeapon(), HARD_FLUX_PERCENT_KEY));
        }
    }
}
