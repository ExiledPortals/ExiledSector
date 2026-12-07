package exiledsector.skills.progression;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillNodeOpCostTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void fallsBackToTheDocumentedDefaultsWhenNoSettingIsConfigured() {
        assertEquals(SkillNodeOpCost.DEFAULT_FRIGATE, SkillNodeOpCost.perNode(HullSize.FRIGATE));
        assertEquals(SkillNodeOpCost.DEFAULT_DESTROYER, SkillNodeOpCost.perNode(HullSize.DESTROYER));
        assertEquals(SkillNodeOpCost.DEFAULT_CRUISER, SkillNodeOpCost.perNode(HullSize.CRUISER));
        assertEquals(SkillNodeOpCost.DEFAULT_CAPITAL, SkillNodeOpCost.perNode(HullSize.CAPITAL_SHIP));
        assertEquals(SkillNodeOpCost.DEFAULT_UNDEFINED, SkillNodeOpCost.perNode(HullSize.FIGHTER));
        assertEquals(SkillNodeOpCost.DEFAULT_UNDEFINED, SkillNodeOpCost.perNode((HullSize) null));
    }

    @Test
    void usesTheConfiguredLunaLibSettingWhenPresent() {
        game.luna().set("exiledSector_opCostFrigate", 7).set("exiledSector_opCostCapital", 20);

        assertEquals(7, SkillNodeOpCost.perNode(HullSize.FRIGATE));
        assertEquals(20, SkillNodeOpCost.perNode(HullSize.CAPITAL_SHIP));
    }

    @Test
    void resolvesTheCostFromAHullSpecsHullSize() {
        assertEquals(SkillNodeOpCost.DEFAULT_CRUISER, SkillNodeOpCost.perNode(TestHullSpec.of(HullSize.CRUISER)));
    }
}
