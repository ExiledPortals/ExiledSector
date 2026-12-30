package exiledsector.ui;

import exiledsector.skills.ExoshipNodes;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.tags.SkillTags;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExoshipViewTest {

    private static final SkillType SMALL = new SkillType.Builder("small", "Small", "a.png", SkillTier.SMALL).build();
    private static final SkillType NOTABLE = new SkillType.Builder("notable", "Notable", "a.png", SkillTier.NOTABLE).build();
    private static final SkillType EXOSHIP = new SkillType.Builder(ExoshipNodes.EXOSHIP_TYPE_ID, "Exoship", "", SkillTier.WORMHOLE).build();
    private static final SkillType SUBSYSTEM = new SkillType.Builder("subsystem", "Subsystem", "a.png", SkillTier.NOTABLE)
            .tags(List.of(SkillTags.STATION_SUBSYSTEM)).build();

    private static final SkillNode EXOSHIP_NODE = node("exoship", EXOSHIP, -8000f, -15000f, SkillTags.EXOTECH_VOLUME);
    private static final SkillNode CARRIED_NODE = node("carried", SMALL, -7000f, -15000f, SkillTags.EXOTECH_VOLUME);
    private static final SkillNode CARRIED_NOTABLE = node("carried_notable", NOTABLE, -8000f, -14500f, SkillTags.EXOTECH_VOLUME);
    private static final SkillNode CORE_NOTABLE = node("core_notable", NOTABLE, 0f, 0f, SkillTags.CORE_VOLUME);
    private static final SkillNode FAR_NOTABLE = node("far_notable", NOTABLE, 9000f, 0f, "pirate");
    private static final SkillNode ABYSS_NOTABLE = node("abyss_notable", NOTABLE, -45000f, 27000f, SkillTags.ABYSS_VOLUME);
    private static final SkillNode BLACK_HOLE_NOTABLE = node("black_hole_notable", NOTABLE, 10164f, -8105f, SkillTags.REDACTED_VOLUME);
    private static final SkillNode CORE_SMALL = node("core_small", SMALL, 100f, 100f, SkillTags.CORE_VOLUME);
    private static final SkillNode SUBSYSTEM_NOTABLE = node("subsystem_notable", SUBSYSTEM, 4000f, 4000f, SkillTags.CORE_VOLUME);
    private static final List<SkillNode> NODES = List.of(EXOSHIP_NODE, CARRIED_NODE, CARRIED_NOTABLE, CORE_NOTABLE, FAR_NOTABLE,
            ABYSS_NOTABLE, BLACK_HOLE_NOTABLE, CORE_SMALL, SUBSYSTEM_NOTABLE);

    private static SkillNode node(String id, SkillType type, float treeX, float treeY, String volume) {
        return new SkillNode(id, type, List.of(), treeX, treeY, SkillNodeDecoration.NONE, List.of(volume));
    }

    private static ExoshipView view() {
        return new ExoshipView(EXOSHIP_NODE, NODES, new Random(11));
    }

    @Test
    void untilTheBeaconIsUnlockedTheExoshipRoamsButCannotBeClickedOrBoarded() {
        ExoshipView view = view();
        TreeViewport viewport = unboundedView(800f, 450f, 1f);
        view.render(viewport, 1f);
        view.enter();
        view.advance(ExoshipView.VIEW_FADE_SECONDS, false);

        view.setBoardable(false);
        view.enter();

        assertTrue(view.isAvailable());
        assertFalse(view.isBoardable());
        assertFalse(view.isActive());
        assertEquals(0f, view.viewLevel());
        assertFalse(view.shipContains(viewport, viewport.screenX(view.focusX()), viewport.screenY(view.focusY())));
        assertEquals(0f, view.layers(viewport, 1f).carriedAlpha());
    }

    private static TreeViewport unboundedView(float centerX, float centerY, float zoom) {
        return new TreeViewport(centerX, centerY, zoom, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY);
    }
}
