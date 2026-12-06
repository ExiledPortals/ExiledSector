package exiledsector.skills;

import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import org.junit.jupiter.api.Test;

import static exiledsector.skills.TestTrees.typeWithEffect;
import static exiledsector.skills.TestTrees.unregistered;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillTreeTest {

    private static final SkillType TYPE = typeWithEffect("hull", "Hull", SkillTier.SMALL, DefenseSkillEffect.HULL_PERCENT, 1f);

    @Test
    void getReturnsNullForAnUnregisteredNode() {
        assertNull(SkillTree.get("does_not_exist"));
    }

    @Test
    void registerMakesANodeRetrievableById() {
        SkillNode node = unregistered("hull_1", TYPE);

        SkillTree.register(node);

        assertSame(node, SkillTree.get("hull_1"));
    }

    @Test
    void registeringANodeWithAnExistingIdReplacesIt() {
        SkillNode original = unregistered("hull_1", TYPE);
        SkillNode replacement = unregistered("hull_1", TYPE);
        SkillTree.register(original);

        SkillTree.register(replacement);

        assertSame(replacement, SkillTree.get("hull_1"));
        assertEquals(1, SkillTree.getAllNodes().size());
    }

    @Test
    void getAllNodesReflectsEveryRegisteredNode() {
        SkillTree.register(unregistered("hull_1", TYPE));
        SkillTree.register(unregistered("hull_2", TYPE));

        assertEquals(2, SkillTree.getAllNodes().size());
        assertTrue(SkillTree.getAllNodes().containsKey("hull_1"));
        assertTrue(SkillTree.getAllNodes().containsKey("hull_2"));
    }

    @Test
    void curveKeyIsOrderIndependent() {
        assertEquals(SkillTree.curveKey("a", "b"), SkillTree.curveKey("b", "a"));
    }

    @Test
    void getCurveReturnsNullWhenConnectorIsNotCurved() {
        assertNull(SkillTree.getCurve("hull_1", "hull_2"));
    }

    @Test
    void connectorsAreVisibleByDefault() {
        assertTrue(SkillTree.isConnectorVisible("hull_1", "hull_2"));
    }
}
