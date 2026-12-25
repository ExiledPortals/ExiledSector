package exiledsector.items.subroutine;

import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class EmptyShells {

    private static final Map<SkillEffect, SkillEffect> AFFINITY_BY_EMPTY_SHELL_EFFECT = Map.of(
            SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE, SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT,
            SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE, SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT,
            SpecialSkillEffect.MIDLINE_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE, SpecialSkillEffect.MIDLINE_AFFINITY_FLAT);

    private EmptyShells() {
    }

    public static boolean isEmptyShell(Item item) {
        return item instanceof Subroutine && emptyShells(item.definition());
    }

    static boolean emptyShells(ItemDefinition definition) {
        return AFFINITY_BY_EMPTY_SHELL_EFFECT.keySet().stream().anyMatch(effect -> RadiusUniques.carries(definition, effect));
    }

    public static SkillEffect affinityOf(SkillEffect emptyShellEffect) {
        return AFFINITY_BY_EMPTY_SHELL_EFFECT.get(emptyShellEffect);
    }

    public static List<String> radiusNodeIds(Item item, String socketId) {
        if (!isEmptyShell(item)) {
            return List.of();
        }
        List<String> nodeIds = new ArrayList<>();
        for (SkillNode node : RadiusUniques.radiusNodes(item, socketId)) {
            if (node.getType().getTier() == SkillTier.SMALL) {
                nodeIds.add(node.getId());
            }
        }
        return nodeIds;
    }

    public static int emptyShellCount(ShipSkillData data, String socketId) {
        return radiusNodeIds(ItemStore.lookup(data.getSocketedItem(socketId)), socketId).size();
    }
}
