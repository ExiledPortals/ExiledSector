package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.lwjgl.util.vector.Vector2f;

final class Refraction {

    private static final float EXIT_MARGIN = 10f;

    private Refraction() {
    }

    static Vector2f origin(ShipAPI hitShip, Vector2f impactPoint, Vector2f towards, Vector2f exit) {
        exit.set(impactPoint);
        float directionX = towards.x - impactPoint.x;
        float directionY = towards.y - impactPoint.y;
        float directionLength = (float) Math.sqrt(directionX * directionX + directionY * directionY);
        if (directionLength <= 0f) {
            return exit;
        }
        directionX /= directionLength;
        directionY /= directionLength;
        Vector2f center = hitShip.getShieldCenterEvenIfNoShield();
        float radius = blockingRadius(hitShip);
        float targetOffsetX = towards.x - center.x;
        float targetOffsetY = towards.y - center.y;
        if (targetOffsetX * targetOffsetX + targetOffsetY * targetOffsetY < radius * radius) {
            return exit;
        }
        float exitDistance = exitDistance(center, radius, impactPoint, directionX, directionY);
        if (exitDistance <= 0f) {
            return exit;
        }
        float travel = exitDistance + EXIT_MARGIN;
        exit.set(impactPoint.x + directionX * travel, impactPoint.y + directionY * travel);
        return exit;
    }

    static float exitDistance(Vector2f center, float radius, Vector2f point, Vector2f direction) {
        return exitDistance(center, radius, point, direction.x, direction.y);
    }

    private static float exitDistance(Vector2f center, float radius, Vector2f point, float directionX, float directionY) {
        float offsetX = point.x - center.x;
        float offsetY = point.y - center.y;
        float along = offsetX * directionX + offsetY * directionY;
        float discriminant = along * along - (offsetX * offsetX + offsetY * offsetY - radius * radius);
        return discriminant < 0f ? 0f : -along + (float) Math.sqrt(discriminant);
    }

    private static float blockingRadius(ShipAPI ship) {
        ShieldAPI shield = ship.getShield();
        return shield != null && shield.isOn() ? shield.getRadius() : ship.getCollisionRadius();
    }
}
