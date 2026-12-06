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
        assertEquals(1, SkillNodeOpCost.perNode(HullSize.FRIGATE));
        assertEquals(2, SkillNodeOpCost.perNode(HullSize.DESTROYER));
        assertEquals(3, SkillNodeOpCost.perNode(HullSize.CRUISER));
        assertEquals(5, SkillNodeOpCost.perNode(HullSize.CAPITAL_SHIP));
        assertEquals(5, SkillNodeOpCost.perNode(HullSize.FIGHTER));
        assertEquals(5, SkillNodeOpCost.perNode((HullSize) null));
    }

    @Test
    void usesTheConfiguredLunaLibSettingWhenPresent() {
        game.luna().set("exiledSector_opCostFrigate", 7).set("exiledSector_opCostCapital", 20);

        assertEquals(7, SkillNodeOpCost.perNode(HullSize.FRIGATE));
        assertEquals(20, SkillNodeOpCost.perNode(HullSize.CAPITAL_SHIP));
    }

    @Test
    void resolvesTheCostFromAHullSpecsHullSize() {
        assertEquals(3, SkillNodeOpCost.perNode(TestHullSpec.of(HullSize.CRUISER)));
    }
}
