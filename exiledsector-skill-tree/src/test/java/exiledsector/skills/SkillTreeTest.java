package exiledsector.skills;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillTreeTest {

    @Test
    void curveKeyIsOrderIndependent() {
        assertEquals(SkillTree.curveKey("a", "b"), SkillTree.curveKey("b", "a"));
    }
}
