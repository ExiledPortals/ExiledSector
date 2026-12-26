package exiledsector.ui;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.tags.SkillTags;
import exiledsector.ui.decoration.AiSubsystemOrbit;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiSubsystemViewTest {

    private static final float INTEGRATION_Y = 950f;
    private static final float RING_RADIUS = 260f;
    private static final float TOLERANCE = 0.01f;
    private static final float FULL_SPIRAL = AiSubsystemView.SPIRAL_SECONDS * 2f;
    private static final float HALF_SPIRAL = AiSubsystemView.SPIRAL_SECONDS / 2f;

    private static final SkillType INTEGRATION_TYPE = new SkillType.Builder("ai_subsystem_integration", "AI Subsystem Integration", "a.png", SkillTier.NOTABLE).build();
    private static final SkillType SUBSYSTEM_TYPE = new SkillType.Builder("subsystem", "Subsystem", "a.png", SkillTier.NOTABLE).build();
    private static final SkillType RING_TYPE = new SkillType.Builder("ring_subsystem", "Subsystem", "a.png", SkillTier.NOTABLE)
            .tags(List.of(SkillTags.AI_SUBSYSTEM)).build();
    private static final SkillNode INTEGRATION_NODE = new SkillNode("ai_subsystem_integration_1", INTEGRATION_TYPE, List.of(), 0f, INTEGRATION_Y, SkillNodeDecoration.NONE, List.of());
    private static final SkillNode EAST = subsystem("east", RING_RADIUS, 0f);
    private static final SkillNode NORTH = subsystem("north", 0f, RING_RADIUS);
    private static final SkillNode WEST = subsystem("west", -RING_RADIUS, 0f);
    private static final SkillNode OUTSIDE = new SkillNode("outside", SUBSYSTEM_TYPE, List.of(), 5000f, 0f, SkillNodeDecoration.NONE, List.of());
    private static final TreeViewport VIEWPORT = new TreeViewport(800f, 450f, 0.5f, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY,
            Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY);

    private static SkillNode subsystem(String id, float offsetX, float offsetY) {
        return new SkillNode(id, RING_TYPE, List.of(), offsetX, INTEGRATION_Y + offsetY, SkillNodeDecoration.NONE, List.of());
    }

    private static AiSubsystemView view() {
        List.of(INTEGRATION_NODE, EAST, NORTH, WEST).forEach(SkillTree::register);
        return new AiSubsystemView(new AiSubsystemOrbit(INTEGRATION_NODE, 0f));
    }

    private static void assertDrawnAt(AiSubsystemView view, SkillNode node, float treeX, float treeY) {
        TreeViewport shifted = view.layer().viewportFor(node, VIEWPORT);
        assertEquals(VIEWPORT.screenX(treeX), shifted.screenX(node.getX()), TOLERANCE, node.getId() + " x");
        assertEquals(VIEWPORT.screenY(treeY), shifted.screenY(node.getY()), TOLERANCE, node.getId() + " y");
    }

    @Test
    void outsideTheViewTheSubsystemsHideInsideTheIntegrationNode() {
        AiSubsystemView view = view();
        view.advance(FULL_SPIRAL, null);
        AiSubsystemLayer layer = view.layer();

        assertDrawnAt(view, INTEGRATION_NODE, view.focusX(), view.focusY());
        assertDrawnAt(view, EAST, view.focusX(), view.focusY());
        assertEquals(0f, layer.alphaFor(EAST));
        assertFalse(layer.isInteractive(EAST));
        assertTrue(layer.isInteractive(INTEGRATION_NODE));
        assertTrue(layer.isInteractive(OUTSIDE));
        assertEquals(1f, layer.alphaFor(OUTSIDE));
    }

    @Test
    void enteringSpiralsTheSubsystemsOutToAnEvenRingAroundTheOrbitingIntegrationNode() {
        AiSubsystemView view = view();
        view.enter();
        view.advance(FULL_SPIRAL, null);
        AiSubsystemLayer layer = view.layer();

        assertDrawnAt(view, EAST, view.focusX() + RING_RADIUS, view.focusY());
        assertDrawnAt(view, NORTH, view.focusX(), view.focusY() + RING_RADIUS);
        assertDrawnAt(view, WEST, view.focusX() - RING_RADIUS, view.focusY());
        assertEquals(1f, layer.alphaFor(NORTH));
        assertTrue(layer.isInteractive(NORTH));
        assertTrue(layer.isInteractive(INTEGRATION_NODE));
        assertFalse(layer.isInteractive(OUTSIDE));
        assertEquals(1f - AiSubsystemView.SURROUNDING_DIM, layer.alphaFor(OUTSIDE), TOLERANCE);
    }

    @Test
    void thePickedSubsystemRestsAtTheIntegrationNodeCentreWhileTheOthersVanish() {
        AiSubsystemView view = view();
        view.enter();
        view.advance(FULL_SPIRAL, null);
        view.advance(FULL_SPIRAL, NORTH);
        AiSubsystemLayer layer = view.layer();

        assertDrawnAt(view, NORTH, view.focusX(), view.focusY());
        assertEquals(1f, layer.alphaFor(NORTH));
        assertTrue(layer.isInteractive(NORTH));
        assertEquals(0f, layer.alphaFor(EAST));
        assertFalse(layer.isInteractive(EAST));
        assertEquals(0f, layer.alphaFor(INTEGRATION_NODE));
    }

    @Test
    void nothingInTheRingTakesInputMidSpiral() {
        AiSubsystemView view = view();
        view.enter();
        view.advance(HALF_SPIRAL, null);
        AiSubsystemLayer layer = view.layer();

        assertTrue(view.isSpiralling());
        assertFalse(layer.isInteractive(INTEGRATION_NODE));
        assertFalse(layer.isInteractive(EAST));
        assertFalse(layer.isInteractive(NORTH));
    }

    @Test
    void releasingThePickSpiralsTheRingBackOut() {
        AiSubsystemView view = view();
        view.enter();
        view.advance(FULL_SPIRAL, NORTH);
        view.advance(FULL_SPIRAL, null);

        assertDrawnAt(view, NORTH, view.focusX(), view.focusY() + RING_RADIUS);
        assertEquals(1f, view.layer().alphaFor(INTEGRATION_NODE));
    }

    @Test
    void theIntegrationNodeHitBoxScalesWithZoomButNeverShrinksBelowAFewPixels() {
        AiSubsystemView view = view();
        view.advance(0f, null);
        AiSubsystemLayer layer = view.layer();

        assertEquals(AiSubsystemView.INTEGRATION_NODE_SIZE * AiSubsystemView.HIT_SHARE, layer.integrationHitHalfSize(1f), TOLERANCE);
        assertEquals(AiSubsystemLayer.MIN_HIT_PIXELS, layer.integrationHitHalfSize(0.001f), TOLERANCE);
        assertTrue(layer.isIntegrationNode(INTEGRATION_NODE));
        assertFalse(layer.isIntegrationNode(EAST));
    }
    @Test
    void theHoldFillsTheIntegrationNodeFromItsHubOutToBothEndsOfItsSpine() {
        assertEquals(AiSubsystemView.HUB_FRACTION, AiSubsystemView.holdFillBottom(0f), TOLERANCE);
        assertEquals(AiSubsystemView.HUB_FRACTION, AiSubsystemView.holdFillTop(0f), TOLERANCE);
        assertEquals(AiSubsystemView.SPINE_BOTTOM_FRACTION, AiSubsystemView.holdFillBottom(1f), TOLERANCE);
        assertEquals(AiSubsystemView.SPINE_TOP_FRACTION, AiSubsystemView.holdFillTop(1f), TOLERANCE);
    }

    @Test
    void theIntegrationNodeKeepsOrbitingWhileTheViewAdvances() {
        AiSubsystemView view = view();
        view.advance(0f, null);
        float startX = view.focusX();
        float startY = view.focusY();
        view.advance(AiSubsystemOrbit.ORBIT_SECONDS / 4f, null);

        assertEquals(INTEGRATION_Y, (float) Math.hypot(view.focusX(), view.focusY()), TOLERANCE);
        assertEquals(INTEGRATION_Y * (float) Math.sqrt(2), (float) Math.hypot(view.focusX() - startX, view.focusY() - startY), 0.1f);
    }
}
