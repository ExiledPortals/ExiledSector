package exiledsector.harness;

import exiledsector.skills.integration.IntegratedEffects;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerTreeAdoptionTest {

    private static final String TREE = NpcTreeTag.PREFIX + "generated|2|root,a,b,c|integrated:a|role:brawler";

    @BeforeEach
    void setUp() {
        node("root", SkillTier.ROOT);
        node("a", type("a_type", SkillTier.SMALL)
                .integratedEffects(new IntegratedEffects(List.of(new SkillTypeEffect(ShieldSkillEffect.SHIELD_UPKEEP_MULT, -20f)), List.of(), List.of()))
                .build(), "root");
        node("b", SkillTier.SMALL, "a");
        node("c", SkillTier.NOTABLE, "b");
        node("volume_grant", SkillTier.NOTABLE);
        node("socket_grant", SkillTier.SOCKET);
    }

    @Test
    void theNpcTreeKeepsItsLevelPaidNodesAndIntegrationsAndIsUnlocked() {
        ShipSkillData playerTree = PlayerTreeAdoption.of(TREE, List.of()).playerTree();

        assertEquals(2, playerTree.getLevel());
        assertEquals(List.of("root", "a", "b", "c"), List.copyOf(playerTree.getAllocatedNodeIds()));
        assertEquals(Set.of("a"), Set.copyOf(playerTree.getIntegratedNodeIds()));
        assertTrue(playerTree.isMasterSchematicd());
        assertFalse(playerTree.isNpcBuild());
        assertEquals(Set.of(), playerTree.getFleetGrantNodeIds());
    }

    @Test
    void treeNodeGrantsBecomeFleetGrantsAndTheRestAreListed() {
        PlayerTreeAdoption adoption = PlayerTreeAdoption.of(TREE, List.of("volume_grant", "a", "socket_grant", "unknown_node"));

        assertEquals(List.of("volume_grant"), adoption.grantedNodeIds());
        assertEquals(List.of("socket_grant", "unknown_node"), adoption.skippedGrantIds());
        assertTrue(adoption.playerTree().isAllocated("volume_grant"));
        assertEquals(Set.of("volume_grant"), adoption.playerTree().getFleetGrantNodeIds());
    }

    @Test
    void anUnreadableTagAdoptsNothing() {
        assertNull(PlayerTreeAdoption.of(NpcTreeTag.PREFIX + "generated|many|root", List.of()));
    }
}
