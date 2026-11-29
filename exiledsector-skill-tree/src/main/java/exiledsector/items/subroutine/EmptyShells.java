package exiledsector.items.subroutine;

import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;

import java.util.ArrayList;
import java.util.List;

public final class EmptyShells {

    private EmptyShells() {
    }

    public static boolean isEmptyShell(Item item) {
        return item instanceof Subroutine && emptyShells(item.definition());
    }

    static boolean emptyShells(ItemDefinition definition) {
        return RadiusUniques.carries(definition, SpecialSkillEffect.EVERY_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE);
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
