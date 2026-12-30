package exiledsector.effects;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.StatBaseline;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ModuleTreeShareTest {

    private static final float SHARE = 0.5f;
    private static final String PREFIX = "exiledSector_moduleShare_parent_";

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private static SkillTypeEffect effect(String name, float magnitude) {
        return new SkillTypeEffect(SkillEffect.byName(name), magnitude);
    }

    private static SkillTreeEffectSource.NodeEffects node(SkillType.Builder type, SkillTypeEffect... resolvedEffects) {
        SkillType skillType = type.effects(List.of(resolvedEffects)).build();
        SkillNode skillNode = TestTrees.unregistered(skillType.getId(), skillType);
        return new SkillTreeEffectSource.NodeEffects(new AllocatedNode(skillNode, skillType), List.of(resolvedEffects));
    }

    private static SkillTreeEffectSource.NodeEffects node(SkillTypeEffect... resolvedEffects) {
        return node(type("node"), resolvedEffects);
    }

    private static SkillType.Builder type(String id) {
        return TestTrees.type(id, id, SkillTier.SMALL);
    }

    private static Map<SkillEffect, Float> totals(ShipVariantAPI moduleVariant, SkillTreeEffectSource.NodeEffects... nodes) {
        return ModuleTreeShare.sharedTotals(List.of(nodes), Set.of(), Map.of(), HullSize.CRUISER, moduleVariant, Map.of(), SHARE);
    }

    /*
     * @sps module-tree-share-test.mock-totals
     * @what Calculate shared effects for a cruiser and a mock module at the fixture's half-share rate.
     * @params nodes - Parent tree nodes with their resolved effects.
     * @pre The array and its node entries must be non-null.
     * @sideEffects none
     * @returns Magnitudes by shared effect with no integrated nodes, affinity bonuses or flat scale overrides.
     */
    private static Map<SkillEffect, Float> totals(SkillTreeEffectSource.NodeEffects... nodes) {
        return totals(mock(ShipVariantAPI.class), nodes);
    }

    private static void registerParent(boolean station, SkillTreeEffectSource.NodeEffects... nodes) {
        ShipVariantAPI parentVariant = TestVariant.variant().hullSize(HullSize.CRUISER).module("WS0001", TestVariant.of(HullSize.CRUISER)).build();
        TestMember parentMember = TestMember.member("parent");
        if (station) {
            parentMember.station();
        }
        ShipEffectContext parentContext = new ShipEffectContext(new ShipSkillData(), parentMember.build(), parentVariant, HullSize.CRUISER);
        List<EffectContribution> contributions = new ArrayList<>();
        for (SkillTreeEffectSource.NodeEffects node : nodes) {
            contributions.add(new EffectContribution(node.node(), "exiledSector_skill_" + node.node().node().getId() + "_", node.effects(),
                    null, null, true, true));
        }
        ShipEffectSource parentTree = new ShipEffectSource() {
            @Override
            public List<EffectContribution> contributions(ShipEffectContext context) {
                return contributions;
            }
        };
        ModuleParents.register(parentContext, ResolvedTree.of(parentContext, 1f, StatBaseline.NONE, DiminishingReturns.OFF, List.of(parentTree)));
    }

    private static MutableShipStatsAPI buildModule(ShipVariantAPI moduleVariant) {
        MutableShipStatsAPI stats = TestStats.create();
        FleetMemberAPI moduleMember = TestMember.create();
        when(stats.getFleetMember()).thenReturn(moduleMember);
        when(stats.getVariant()).thenReturn(moduleVariant);
        new ModuleHullMod().applyEffectsBeforeShipCreation(HullSize.CRUISER, stats, ModuleHullMod.ID);
        return stats;
    }

    private static TestVariant linkedModule() {
        return TestVariant.variant().hullSize(HullSize.CRUISER).tags(ModuleLinks.PARENT_TAG_PREFIX + "parent").permaMods(ModuleHullMod.ID);
    }

    private static MutableShipStatsAPI buildModule() {
        return buildModule(linkedModule().build());
    }

    @Test
    void aModuleBuildsWithTheWholeSharedTreeAndTheModuleBonuses() {
        registerParent(false, node(type("caps"), effect("FLUX_CAPACITY_PERCENT", 20f), effect("HULL_PERCENT", 10f)),
                node(type("bulkheads"), effect("MODULE_HULL_PERCENT", 20f), effect("MODULE_ARMOR_PERCENT", 10f)));

        MutableShipStatsAPI stats = buildModule();

        assertEquals(20f, stats.getFluxCapacity().getPercentStatMod(PREFIX + "FLUX_CAPACITY_PERCENT").getValue());
        assertEquals(30f, stats.getHullBonus().getPercentBonus(PREFIX + "HULL_PERCENT").getValue());
        assertEquals(10f, stats.getArmorBonus().getPercentBonus(PREFIX + "ARMOR_PERCENT").getValue());
    }
}
