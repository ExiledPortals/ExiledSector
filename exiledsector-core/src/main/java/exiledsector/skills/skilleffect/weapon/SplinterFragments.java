package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.GuidedMissileAI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.impl.combat.threat.RoilingSwarmEffect;
import com.fs.starfarer.api.impl.combat.threat.UnstableFragmentMissileEffect;
import com.fs.starfarer.api.util.Misc;
import exiledsector.skills.skilleffect.shipsystem.FragmentSwarms;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

final class SplinterFragments {

    static final String WEAPON_ID = "unstable_fragment";
    private static final String FIRE_SOUND = "unstable_fragment_fire";
    private static final Color ARC_COLOR = new Color(255, 80, 80, 255);
    private static final String SPEED_MOD_ID = "exiledSector_splinterFragment";
    static final float TRAVEL_SECONDS = 1.5f;

    private SplinterFragments() {
    }

    static float damage(float weaponBaseDamage, float criticalBonusPercent) {
        return Math.max(0f, weaponBaseDamage) * Math.max(0f, criticalBonusPercent) / 100f;
    }

    static float speedMult(float baseSpeed, float distance) {
        return baseSpeed <= 0f ? 1f : Math.max(1f, distance / TRAVEL_SECONDS / baseSpeed);
    }

    static void launch(ShipAPI source, WeaponAPI weapon, ShipAPI target, float damage) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || damage <= 0f || !FragmentSwarms.hasFragments(FragmentSwarms.swarmOf(source), 1)) {
            return;
        }
        float facing = Misc.getAngleInDegrees(source.getLocation(), target.getLocation());
        if (!(engine.spawnProjectile(source, null, WEAPON_ID, new Vector2f(source.getLocation()), facing,
                new Vector2f(source.getVelocity())) instanceof MissileAPI missile)) {
            return;
        }
        if (missile.getAI() instanceof GuidedMissileAI guided) {
            guided.setTarget(target);
        }
        missile.getDamage().setDamage(damage);
        reach(missile, Misc.getDistance(source.getLocation(), target.getLocation()));
        new SplinterFragmentEffect().onFire(missile, weapon, engine);
        if (RoilingSwarmEffect.getSwarmFor(missile) != null) {
            Global.getSoundPlayer().playSound(FIRE_SOUND, 1f, 1f, missile.getLocation(), missile.getVelocity());
        }
    }

    private static void reach(MissileAPI missile, float distance) {
        float mult = speedMult(missile.getMaxSpeed(), distance);
        MutableShipStatsAPI engineStats = missile.getEngineStats();
        if (mult > 1f && engineStats != null) {
            engineStats.getMaxSpeed().modifyMult(SPEED_MOD_ID, mult);
            engineStats.getAcceleration().modifyMult(SPEED_MOD_ID, mult);
            missile.updateMaxSpeed();
        }
        missile.setMaxRange(Math.max(missile.getMaxRange(), distance));
    }

    private static final class SplinterFragmentEffect extends UnstableFragmentMissileEffect {

        @Override
        protected Color getEMPFringeColor() {
            return ARC_COLOR;
        }
    }
}
