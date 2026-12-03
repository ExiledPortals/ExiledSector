package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.EmpArcEntityAPI;
import com.fs.starfarer.api.combat.EmpArcEntityAPI.EmpArcParams;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ModSounds;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

final class EntropyProjectorArcs {

    static final Color ABYSSAL_FRINGE = Color.red;
    static final Color ADAPTIVE_FRINGE = new Color(70, 225, 225, 100);
    private static final Color CORE = Color.white;
    private static final String STRIKE_SOUND = "system_emp_emitter_impact";
    private static final float STRIKE_THICKNESS = 100f;
    private static final float STRIKE_CORE_WIDTH = 50f;
    private static final float STRIKE_EXTRA_RANGE = 500f;
    private static final float STRIKE_TRAVEL_SPEED = 7500f;
    private static final float MIN_STRIKE_TRAVEL_SECONDS = 0.05f;
    private static final float SPARK_THICKNESS = 26f;
    private static final float SPARK_RANGE = 100f;

    private EntropyProjectorArcs() {
    }

    static Color fringe(boolean abyssal) {
        return abyssal ? ABYSSAL_FRINGE : ADAPTIVE_FRINGE;
    }

    static void strike(ShipAPI ownerShip, ShipAPI target, ShipAPI chainTarget, float energyDamage, float empDamage, float range, boolean abyssal) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || target == null) {
            return;
        }
        EmpArcParams params = strikeParams(Misc.getDistance(ownerShip.getLocation(), target.getLocation()));
        spawnStrikeArc(engine, ownerShip, ownerShip.getLocation(), ownerShip, target, energyDamage, empDamage, range, abyssal, params);
        if (chainTarget != null) {
            spawnStrikeArc(engine, ownerShip, target.getLocation(), target, chainTarget, energyDamage, empDamage, range, abyssal, params);
        }
    }

    static void flash(ShipAPI ownerShip, boolean abyssal) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) {
            return;
        }
        engine.addHitParticle(ownerShip.getLocation(), new Vector2f(), 40f, 1f, 0.2f, CORE);
        engine.addHitParticle(ownerShip.getLocation(), new Vector2f(), 100f, 2f, 0.2f, fringe(abyssal));
    }

    static void sparkOverHull(ShipAPI ownerShip, boolean abyssal) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) {
            return;
        }
        engine.spawnEmpArcPierceShields(ownerShip, ownerShip.getLocation(), ownerShip, ownerShip, DamageType.ENERGY, 0f, 0f, SPARK_RANGE, null,
                SPARK_THICKNESS, fringe(abyssal), CORE);
    }

    private static EmpArcParams strikeParams(float distance) {
        EmpArcParams params = new EmpArcParams();
        params.segmentLengthMult = 8f;
        params.zigZagReductionFactor = 0.15f;
        params.fadeOutDist = 500f;
        params.minFadeOutMult = 2f;
        params.flickerRateMult = 0.7f;
        params.movementDurOverride = Math.max(MIN_STRIKE_TRAVEL_SECONDS, distance / STRIKE_TRAVEL_SPEED);
        return params;
    }

    private static void spawnStrikeArc(CombatEngineAPI engine, ShipAPI ownerShip, Vector2f from, ShipAPI fromShip, ShipAPI toShip, float energyDamage,
                                       float empDamage, float range, boolean abyssal, EmpArcParams params) {
        EmpArcEntityAPI arc = engine.spawnEmpArc(ownerShip, from, fromShip, toShip, DamageType.ENERGY, energyDamage, empDamage, range + STRIKE_EXTRA_RANGE,
                ModSounds.orSilent(STRIKE_SOUND), STRIKE_THICKNESS, fringe(abyssal), CORE, params);
        arc.setCoreWidthOverride(STRIKE_CORE_WIDTH);
        arc.setSingleFlickerMode(true);
    }
}
