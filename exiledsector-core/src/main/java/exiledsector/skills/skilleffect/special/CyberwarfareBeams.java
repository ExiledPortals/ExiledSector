package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.util.Misc;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.plugins.MagicFakeBeamPlugin;

import java.awt.Color;

final class CyberwarfareBeams {

    static final Color HACK_COLOR = new Color(85, 125, 255).brighter();
    static final float FULL_SECONDS = 0.25f;
    private static final float FADE_SECONDS = 0.5f;
    private static final float SPREAD_SHARE = 0.35f;

    private CyberwarfareBeams() {
    }

    static void draw(Vector2f from, Vector2f to, float fullSeconds, float width, Color fringe) {
        if (Global.getCombatEngine() == null || from == null || to == null) {
            return;
        }
        MagicFakeBeamPlugin.addBeam(fullSeconds, FADE_SECONDS, width, from, Misc.getAngleInDegrees(from, to), Misc.getDistance(from, to),
                Color.WHITE, fringe);
    }

    static void link(ShipAPI from, ShipAPI to, float fullSeconds, float width, Color fringe) {
        draw(spreadPoint(from), spreadPoint(to), fullSeconds, width, fringe);
    }

    static void strike(ShipAPI from, Vector2f point, float width, Color fringe) {
        draw(spreadPoint(from), point, FULL_SECONDS, width, fringe);
    }

    static void floaty(ShipAPI ship, String text, float seconds) {
        ship.getFluxTracker().showOverloadFloatyIfNeeded(text, HACK_COLOR, seconds, true);
    }

    static Vector2f spreadPoint(ShipAPI ship) {
        return Misc.getPointWithinRadius(ship.getShieldCenterEvenIfNoShield(), ship.getCollisionRadius() * SPREAD_SHARE);
    }

    static Vector2f shieldEdgePoint(ShipAPI target) {
        float halfArc = target.getShield().getActiveArc() * 0.5f;
        float angle = target.getShield().getFacing() + (Math.random() > 0.5 ? -halfArc : halfArc);
        Vector2f offset = Misc.getUnitVectorAtDegreeAngle(angle);
        offset.scale(target.getShieldRadiusEvenIfNoShield() - 5f);
        return Vector2f.add(target.getShieldCenterEvenIfNoShield(), offset, null);
    }
}
