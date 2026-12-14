package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.elite.NpcEliteModifiers;
import exiledsector.skills.npc.elite.TestEliteAuras;
import exiledsector.skills.npc.identity.NpcBuildIdentity.Frame;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcEliteBuildRulesTest {

    private static final ShipProfile CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).baseArmor(500f).build();
    private static final NpcEliteModifiers CRITICAL_STRIKE_SHIP = new NpcEliteModifiers(List.of(), true);

    @RegisterExtension
    final TestGame game = new TestGame();

    private NpcBuildContext auraShipContext(List<String> auraHullItemIds, SkillNode root, SkillNode... allocatedNodes) {
        NpcBuildRequest request = NpcBuildRequestFixture.of(CRUISER, 20).build().withEliteModifiers(new NpcEliteModifiers(auraHullItemIds, false));
        return new NpcBuildContext(request, TestTrees.allocated(root, allocatedNodes), new Random(1L));
    }

    @Test
    void aLowReservationAuraPlusReservationEfficiencyLetsATreeAuraThrough() throws Exception {
        TestEliteAuras.register();
        SkillNode root = TestTrees.root("root_1", "Root");
        SkillNode efficiency = TestTrees.node("efficiency_node", TestTrees.registered(TestTrees.typeWithEffect("efficiency", "Efficiency",
                SkillTier.NOTABLE, AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT, 50f)), "root_1");
        SkillType treeAura = TestTrees.registered(TestTrees.typeWithEffect("tree_gravity_drag", "Gravity Drag", SkillTier.NOTABLE,
                AuraSkillEffect.GRAVITY_DRAG_TIMEFLOW_MULT, 10f));

        assertTrue(auraShipContext(List.of(TestEliteAuras.NETWORKED_FIRE_CONTROL), root).neverTaken(treeAura));
        assertFalse(auraShipContext(List.of(TestEliteAuras.NETWORKED_FIRE_CONTROL), root, efficiency).neverTaken(treeAura));
        assertTrue(auraShipContext(List.of(TestEliteAuras.DISCIPLINE), root, efficiency).neverTaken(treeAura));
    }

    @Test
    void criticalStrikeShipsLeadWithACriticalStrikePayoffOnlyInRolesThatAllowItAndNeverAsPureCarriers() throws Exception {
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        NpcRoles.load();
        NpcRole brawler = NpcRoles.byId("brawler");

        assertTrue(NpcGoalPursuit.leadsWithCriticalStrikes(CRITICAL_STRIKE_SHIP, brawler, Frame.GUNSHIP));
        assertTrue(NpcGoalPursuit.leadsWithCriticalStrikes(CRITICAL_STRIKE_SHIP, NpcRoles.byId("artillery"), Frame.BATTLECARRIER));
        assertFalse(NpcGoalPursuit.leadsWithCriticalStrikes(CRITICAL_STRIKE_SHIP, NpcRoles.byId("support"), Frame.GUNSHIP));
        assertFalse(NpcGoalPursuit.leadsWithCriticalStrikes(CRITICAL_STRIKE_SHIP, NpcRoles.byId("carrier"), Frame.BATTLECARRIER));
        assertFalse(NpcGoalPursuit.leadsWithCriticalStrikes(CRITICAL_STRIKE_SHIP, brawler, Frame.PURE_CARRIER));
        assertFalse(NpcGoalPursuit.leadsWithCriticalStrikes(NpcEliteModifiers.NONE, brawler, Frame.GUNSHIP));
    }
}
