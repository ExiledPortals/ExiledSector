package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.EmpArcEntityAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.CombatGlow;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitSideEffectListener;
import exiledsector.skills.skilleffect.SideArcs;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

final class FocalLensListener extends HitSideEffectListener {

    static final String SHARE_PERCENT_KEY = "exiledSector_focalLensSharePercent";
    static final float RANGE = 600f;
    private static final Color BURST_FRINGE = new Color(60, 200, 60, 255);
    private static final SideArcs.Style BURST = new SideArcs.Style(100000f, "tachyon_lance_emp_impact", 12f, BURST_FRINGE,
            new Color(220, 255, 220, 255));
    private static final float BURST_LIGHT_SIZE = 80f;
    private static final float BURST_LIGHT_INTENSITY = 1f;
    private static final float BURST_LIGHT_SECONDS = 0.3f;

    FocalLensListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    static float burstDamage(float missileDamage, float sharePercent) {
        return Math.max(0f, missileDamage * sharePercent / 100f);
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        ShipAPI hitShip = CombatQueries.hostileShip(ownerShip, target);
        if (!(param instanceof MissileAPI missile) || hitShip == null || !ownerIsAliveNotHulk()) {
            return;
        }
        float burst = burstDamage(CombatQueries.hitDamage(damage), magnitude(SHARE_PERCENT_KEY, missile.getWeapon()));
        if (burst <= 0f) {
            return;
        }
        ShipAPI next = CombatQueries.nearestShip(point, RANGE,
                candidate -> candidate != hitShip && CombatQueries.isHostile(ownerShip, candidate) && CombatQueries.isAliveNotHulk(candidate));
        if (next != null) {
            fire(new Vector2f(point), next, burst);
        }
    }

    private void fire(Vector2f from, ShipAPI next, float burst) {
        EmpArcEntityAPI arc = SideArcs.strike(ownerShip, from, null, next, burst, 0f, BURST);
        Vector2f arcEnd = arc == null ? null : arc.getTargetLocation();
        if (arcEnd != null) {
            CombatGlow.arc(from, arcEnd, BURST_FRINGE, BURST_LIGHT_SIZE, BURST_LIGHT_INTENSITY, BURST_LIGHT_SECONDS);
        }
    }
}
