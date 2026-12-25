package exiledsector.ui.node;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.TestTrees;
import exiledsector.skills.template.SkillTreeTemplate;
import exiledsector.skills.template.TemplateStep;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import lunalib.lunaRefit.BaseRefitButton;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class PlannedNodeSlotsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SkillNode firstPlanned;
    private SkillNode offPlan;
    private ShipSkillData shipData;
    private TreeAllocationSession treeSession;

    @BeforeEach
    void setUp() {
        SkillNode root = TestTrees.node("root_1", SkillTier.ROOT, "planned_1", "planned_2", "off_plan_1");
        firstPlanned = TestTrees.node("planned_1", SkillTier.SMALL, "root_1");
        TestTrees.node("planned_2", SkillTier.SMALL, "root_1");
        offPlan = TestTrees.node("off_plan_1", SkillTier.SMALL, "root_1");
        FleetMemberAPI member = TestMember.member("ship-1").hullSize(HullSize.CRUISER).build();
        shipData = ShipSkillDataManager.get(member.getId());
        StartingRoots.choose(shipData, root);
        treeSession = new TreeAllocationSession(member, member.getVariant(), mock(BaseRefitButton.class), mock(NodeSearch.class));
        treeSession.setTemplate(new SkillTreeTemplate("template", "Build", "root_1", null,
                List.of(new TemplateStep("planned_1", null), new TemplateStep("planned_2", null)), Map.of(), Set.of()));
    }

    @Test
    void thePlannedCountFollowsEveryChangeToTheShipsTree() {
        int usedBefore = ShipTrees.usedNodeSlots(shipData);
        assertEquals(usedBefore + 2, treeSession.plannedNodeSlots());

        ShipTrees.allocate(shipData, offPlan, 1);
        assertEquals(usedBefore + 3, treeSession.plannedNodeSlots());

        ShipTrees.allocate(shipData, firstPlanned, 1);
        assertEquals(usedBefore + 3, treeSession.plannedNodeSlots());
    }

    @Test
    void thePlannedCountFollowsATemplateChange() {
        int used = ShipTrees.usedNodeSlots(shipData);
        assertEquals(used + 2, treeSession.plannedNodeSlots());

        treeSession.setTemplate(null);

        assertEquals(used, treeSession.plannedNodeSlots());
    }
}
