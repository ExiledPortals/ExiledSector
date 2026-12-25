package exiledsector.effectsource;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.items.HullItem;
import exiledsector.items.HullItemOrigin;
import exiledsector.items.subroutine.RadiusLineOrigin;
import exiledsector.persistence.ShipRecords;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class SkillTreeEffectSourceTest {

    private static AllocatedNode allocated(String id) {
        SkillNode node = TestTrees.unregistered(id, TestTrees.type(id, id, SkillTier.SMALL).build());
        return new AllocatedNode(node, node.getType());
    }

    private static EffectContribution contribution(Object origin, float hullPercent) {
        return new EffectContribution(origin, "prefix_", List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, hullPercent)), null, null, true, true);
    }

    @Test
    void aModuleRecordsNodesCountOnlyWhileItsModuleCarriesItsTree() {
        String moduleRecordId = ShipRecords.moduleRecordId("parent", "WS0001");
        ShipVariantAPI treeModule = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + moduleRecordId).build();

        assertTrue(SkillTreeEffectSource.moduleTreeDormant(context(moduleRecordId, TestVariant.create())));
        assertFalse(SkillTreeEffectSource.moduleTreeDormant(context(moduleRecordId, treeModule)));
        assertFalse(SkillTreeEffectSource.moduleTreeDormant(context("parent", TestVariant.create())));
    }

    private static ShipEffectContext context(String memberId, ShipVariantAPI variant) {
        return new ShipEffectContext(new ShipSkillData(), TestMember.member(memberId).variant(variant).build(), variant, HullSize.CRUISER);
    }

    @Test
    void subroutineAndRadiusLinesFoldBackIntoTheirNode() {
        AllocatedNode socket = allocated("socket");
        AllocatedNode covered = allocated("covered");

        List<SkillTreeEffectSource.NodeEffects> nodeEffects = SkillTreeEffectSource.nodeEffectsOf(List.of(
                contribution(socket, 1f),
                contribution(covered, 2f),
                contribution(new HullItemOrigin(socket, mock(HullItem.class)), 10f),
                contribution(new RadiusLineOrigin(covered, "socket"), 20f)));

        assertEquals(List.of(socket, covered), nodeEffects.stream().map(SkillTreeEffectSource.NodeEffects::node).toList());
        assertEquals(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 1f), new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f)),
                nodeEffects.get(0).effects());
        assertEquals(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 2f), new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 20f)),
                nodeEffects.get(1).effects());
        assertEquals(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f)), nodeEffects.get(0).socketedEffects());
        assertEquals(List.of(), nodeEffects.get(1).socketedEffects());
    }
}
