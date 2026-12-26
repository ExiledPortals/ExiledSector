package exiledsector.ui.decoration;

import exiledsector.skills.shiptree.AiSubsystemNodes;
import exiledsector.skills.SkillNode;
import exiledsector.skills.decoration.Orbit;

import java.util.Random;

public final class AiSubsystemOrbit {

    public static final float ORBIT_SECONDS = 180f;

    private final SkillNode integrationNode;
    private final Orbit orbit;
    private float elapsedSeconds;

    public AiSubsystemOrbit(SkillNode integrationNode, float elapsedSeconds) {
        this.integrationNode = integrationNode;
        this.orbit = integrationNode == null ? null : orbitOf(integrationNode);
        this.elapsedSeconds = elapsedSeconds;
    }

    public static AiSubsystemOrbit atRandomPoint(Random random) {
        return new AiSubsystemOrbit(AiSubsystemNodes.integrationNode(), random.nextFloat() * ORBIT_SECONDS);
    }

    private static Orbit orbitOf(SkillNode integrationNode) {
        float radius = (float) Math.hypot(integrationNode.getX(), integrationNode.getY());
        float startAngle = (float) Math.toDegrees(Math.atan2(integrationNode.getY(), integrationNode.getX()));
        return new Orbit(radius, ORBIT_SECONDS, false, startAngle);
    }

    public SkillNode integrationNode() {
        return integrationNode;
    }

    public void advance(float amount) {
        elapsedSeconds += amount;
    }

    public float angleDeg() {
        return orbit == null ? 0f : orbit.angleDegAt(elapsedSeconds);
    }

    public float x() {
        return orbit == null ? 0f : orbit.radius() * (float) Math.cos(Math.toRadians(angleDeg()));
    }

    public float y() {
        return orbit == null ? 0f : orbit.radius() * (float) Math.sin(Math.toRadians(angleDeg()));
    }
}
