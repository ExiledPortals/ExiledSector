package exiledsector.ui;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TreeLayersFocusTest {

    private static SkillNode node(String id) {
        return new SkillNode(id, new SkillType.Builder("socket_type", "Socket", "", SkillTier.SOCKET).build(), List.of(), 0f, 0f);
    }

    @Test
    void noFocusLeavesEveryNodeAtFullAlpha() {
        assertEquals(1f, TreeLayers.Focus.NONE.alphaFor(node("any")));
    }

    @Test
    void theFocusedNodeStaysBrightWhileTheRestDims() {
        SkillNode socket = node("socket");
        TreeLayers.Focus focus = new TreeLayers.Focus(socket, 0.4f);

        assertEquals(1f, focus.alphaFor(socket));
        assertEquals(0.4f, focus.alphaFor(node("other")));
    }
}
