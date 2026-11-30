package exiledsector.skills.npc.scoring;

import exiledsector.skills.ClearedSkillTreeExtension;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import org.json.JSONArray;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(ClearedSkillTreeExtension.class)
class NpcMomentumTest {

    private static final float TOLERANCE = 1e-4f;

    @AfterEach
    void tearDown() {
        NpcSynergies.clear();
        NpcNodeTags.clear();
    }

    private static SkillType tagged(String id, String... tags) {
        SkillType skillType = registered(type(id, SkillTier.NOTABLE).tags(List.of(tags)).build());
        node(id + "_node", skillType);
        return skillType;
    }

    private static NpcMomentum momentum() {
        return NpcMomentum.over(SkillTree.topology());
    }

    @Test
    void takingANodeRaisesTheNodesThatShareItsTags() {
        SkillType empLance = tagged("emp_lance", "emp");
        SkillType empSpill = tagged("emp_spill", "emp");
        SkillType plating = tagged("plating", "hull");
        NpcMomentum momentum = momentum();

        momentum.record(empLance);

        assertEquals(1f + NpcMomentum.LINK_STEP, momentum.multiplier(empSpill), TOLERANCE);
        assertEquals(1f, momentum.multiplier(plating), TOLERANCE);
    }

    @Test
    void aRequirementTagLinksToItsTheme() {
        SkillType rack = tagged("rack", "missile");
        SkillType torpedoes = tagged("torpedoes", "req_missile");
        NpcMomentum momentum = momentum();

        momentum.record(rack);

        assertTrue(momentum.multiplier(torpedoes) > 1f);
    }

    @Test
    void aCommonTagRaisesLessThanARareOne() {
        SkillType rareFirst = tagged("rare_first", "emp");
        SkillType rareSecond = tagged("rare_second", "emp");
        for (int i = 0; i < 2 * NpcMomentum.RARE_KEY_NODE_COUNT; i++) {
            tagged("common_" + i, "damage");
        }
        NpcMomentum momentum = momentum();

        momentum.record(rareFirst);
        momentum.record(SkillTree.getType("common_0"));

        assertEquals(1f + NpcMomentum.LINK_STEP, momentum.multiplier(rareSecond), TOLERANCE);
        assertEquals(1f + NpcMomentum.LINK_STEP / 2f, momentum.multiplier(SkillTree.getType("common_1")), TOLERANCE);
    }

    @Test
    void handWrittenSynergiesMultiplyTheirTargetEitherWay() throws Exception {
        SkillType sensors = tagged("sensors_node", "sensors");
        SkillType picket = tagged("picket", "energy");
        SkillType rival = tagged("rival", "high_tech");
        NpcSynergies.register(new JSONArray("[{\"from\": \"sensors_node\", \"to\": \"picket\", \"weight\": \"2\"},"
                + " {\"from\": \"sensors_node\", \"to\": \"rival\", \"weight\": \"0.5\"}]"));
        NpcMomentum momentum = momentum();

        momentum.record(sensors);

        assertEquals(2f, momentum.multiplier(picket), TOLERANCE);
        assertEquals(0.5f, momentum.multiplier(rival), TOLERANCE);
        assertTrue(momentum.linksTo(picket, 1.2f));
        assertFalse(momentum.linksTo(rival, 1.2f));
    }

    @Test
    void npcTagsLinkLikeThemeTags() throws Exception {
        SkillType charge = tagged("charge", "mobility");
        SkillType prow = tagged("prow", "hull");
        NpcNodeTags.register(new JSONArray("[{\"type\": \"charge\", \"tags\": \"close_range\"}, {\"type\": \"prow\", \"tags\": \"close_range:0.5\"}]"));
        NpcMomentum momentum = momentum();

        momentum.record(charge);

        assertTrue(momentum.multiplier(prow) > 1f);
        assertTrue(momentum.sharesKey(prow, Set.of("close_range")));
    }

    @Test
    void untouchedThemesDropOnceTheBuildIsHalfway() {
        SkillType empLance = tagged("emp_lance", "emp");
        SkillType empSpill = tagged("emp_spill", "emp");
        SkillType plating = tagged("plating", "hull");
        NpcMomentum momentum = momentum();

        momentum.record(empLance);
        momentum.passHalfway();

        assertEquals(NpcMomentum.UNTOUCHED_AFTER_HALFWAY, momentum.multiplier(plating), TOLERANCE);
        assertEquals(1f + NpcMomentum.LINK_STEP, momentum.multiplier(empSpill), TOLERANCE);
    }

    @Test
    void campaignAndPlayerOnlyNodesDoNothingInBattleAndLinkNothing() {
        SkillType cargo = tagged("cargo", "cargo", "campaign_only");
        SkillType shroud = tagged("shroud", "phase", "player_only");

        assertTrue(NpcMomentum.doesNothingInBattle(cargo));
        assertTrue(NpcMomentum.doesNothingInBattle(shroud));
        assertEquals(Set.of("cargo"), NpcMomentum.linkKeys(cargo));
    }
}
