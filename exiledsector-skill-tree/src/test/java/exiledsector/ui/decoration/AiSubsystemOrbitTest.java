package exiledsector.ui.decoration;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AiSubsystemOrbitTest {

    private static final float TOLERANCE = 0.01f;
    private static final SkillType INTEGRATION_TYPE = new SkillType.Builder("ai_subsystem_integration", "AI Subsystem Integration", "a.png", SkillTier.NOTABLE).build();
    private static final SkillNode INTEGRATION_NODE = new SkillNode("ai_subsystem_integration_1", INTEGRATION_TYPE, List.of(), 0f, 950f, SkillNodeDecoration.NONE, List.of());

    @Test
    void theOrbitStartsAtTheIntegrationNodesTreePositionAndCirclesTheCentralStar() {
        AiSubsystemOrbit orbit = new AiSubsystemOrbit(INTEGRATION_NODE, 0f);

        assertEquals(0f, orbit.x(), TOLERANCE);
        assertEquals(950f, orbit.y(), TOLERANCE);

        orbit.advance(AiSubsystemOrbit.ORBIT_SECONDS / 2f);

        assertEquals(0f, orbit.x(), TOLERANCE);
        assertEquals(-950f, orbit.y(), TOLERANCE);
    }

    @Test
    void aFullOrbitReturnsTheIntegrationNodeToItsStart() {
        AiSubsystemOrbit orbit = new AiSubsystemOrbit(INTEGRATION_NODE, 0f);
        orbit.advance(AiSubsystemOrbit.ORBIT_SECONDS);

        assertEquals(0f, orbit.x(), 0.05f);
        assertEquals(950f, orbit.y(), 0.05f);
    }

    @Test
    void anOrbitStartedPartWayAroundIsAlreadyThere() {
        AiSubsystemOrbit late = new AiSubsystemOrbit(INTEGRATION_NODE, AiSubsystemOrbit.ORBIT_SECONDS / 4f);
        AiSubsystemOrbit early = new AiSubsystemOrbit(INTEGRATION_NODE, 0f);
        early.advance(AiSubsystemOrbit.ORBIT_SECONDS / 4f);

        assertEquals(early.x(), late.x(), TOLERANCE);
        assertEquals(early.y(), late.y(), TOLERANCE);
    }

    @Test
    void withoutAnIntegrationNodeTheOrbitStaysAtTheCentre() {
        AiSubsystemOrbit orbit = new AiSubsystemOrbit(null, 10f);

        assertNull(orbit.integrationNode());
        assertEquals(0f, orbit.x());
        assertEquals(0f, orbit.y());
    }
}
