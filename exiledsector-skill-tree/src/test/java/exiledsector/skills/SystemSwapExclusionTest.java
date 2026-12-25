package exiledsector.skills;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectNames;
import exiledsector.skills.skilleffect.shipsystem.SystemSwapBacking;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemSwapExclusionTest {

    private static final ShipFacts FRIGATE = ShipFactsFixture.of(HullSize.FRIGATE, ShieldType.FRONT).baseArmor(100f).hullMods(Set.<String>of()::contains).build();

    private static List<SkillEffect> systemSwaps() {
        return SkillEffectNames.all().stream().sorted().map(SkillEffect::byName).filter(effect -> SystemSwapBacking.systemOf(effect) != null).toList();
    }

    private static SkillNode swapNode(String id, SkillEffect swap) {
        return TestTrees.node(id, registered(type(id + "_type", SkillTier.NOTABLE).effects(List.of(new SkillTypeEffect(swap, 1f))).build()), "root");
    }

    private static ShipSkillData shipWithRoot() {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, TestTrees.node("root", type("root_type", SkillTier.ROOT).build()));
        return data;
    }

    @Test
    void everySystemSwapRefusesEveryOtherOnOneShip() {
        List<SkillEffect> swaps = systemSwaps();
        assertTrue(swaps.size() >= 2, "expected the registered system swaps, found " + swaps);
        List<String> allowedPairs = new ArrayList<>();
        for (SkillEffect allocatedSwap : swaps) {
            for (SkillEffect candidateSwap : swaps) {
                ShipSkillData data = shipWithRoot();
                ShipTrees.allocate(data, swapNode("first", allocatedSwap), 0);
                SkillNode second = swapNode("second", candidateSwap);

                NodeEligibility.Block block = NodeEligibility.check(second, null, NodeEligibility.Context.of(data, FRIGATE, null, null));

                if (block == null || block.kind() != NodeEligibility.Kind.EFFECT_BLOCK) {
                    allowedPairs.add(allocatedSwap.name() + " + " + candidateSwap.name());
                }
            }
        }
        assertEquals(List.of(), allowedPairs);
    }

    @Test
    void aSystemSwapIsAllowedOnAShipWithoutOne() {
        for (SkillEffect swap : systemSwaps()) {
            assertNull(NodeEligibility.check(swapNode("only", swap), null, NodeEligibility.Context.of(shipWithRoot(), FRIGATE, null, null)), swap.name());
        }
    }
}
