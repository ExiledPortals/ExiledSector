package exiledsector.items.blueprint;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import exiledsector.SectorMemory;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.SkillType;
import exiledsector.skills.unlock.BlueprintCategory;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.skills.unlock.UnlockConditionType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class NodeBlueprints {

    public static final String ITEM_ID = "exiledSector_node_blueprint";
    public static final String LISTING_ITEM_ID = "exiledSector_node_blueprint_listing";
    static final String KNOWN_KEY_PREFIX = "$exiledSector_nodeBlueprint_";

    private NodeBlueprints() {
    }

    public static SpecialItemData item(String blueprintId) {
        return new SpecialItemData(ITEM_ID, blueprintId);
    }

    public static SpecialItemData marketListing(String blueprintId) {
        return new SpecialItemData(LISTING_ITEM_ID, blueprintId);
    }

    public static boolean isMarketListing(SpecialItemData special) {
        return special != null && LISTING_ITEM_ID.equals(special.getId());
    }

    public static boolean isKnown(String blueprintId) {
        SectorAPI sector = Global.getSector();
        return blueprintId != null && SectorMemory.flag(sector, KNOWN_KEY_PREFIX + blueprintId);
    }

    public static void learn(String blueprintId) {
        SectorAPI sector = Global.getSector();
        if (blueprintId != null) {
            SectorMemory.raise(sector, KNOWN_KEY_PREFIX + blueprintId);
        }
    }

    public static String pickUnknown(Random random) {
        if (!SkillTreeSetting.enabled()) {
            return null;
        }
        List<String> unknownIds = new ArrayList<>();
        for (String blueprintId : blueprintIds(SkillTree.getAllNodes().values())) {
            if (!isKnown(blueprintId)) {
                unknownIds.add(blueprintId);
            }
        }
        return unknownIds.isEmpty() ? null : unknownIds.get(random.nextInt(unknownIds.size()));
    }

    static Set<String> blueprintIds(Collection<SkillNode> activeNodes) {
        Set<String> blueprintIds = new LinkedHashSet<>();
        for (SkillNode node : activeNodes) {
            blueprintIds.addAll(blueprintIds(node.getType()));
        }
        return blueprintIds;
    }

    public static List<String> blueprintIds(SkillType type) {
        List<String> blueprintIds = new ArrayList<>();
        for (UnlockCondition condition : type.getUnlockConditions()) {
            if (condition.getType() == UnlockConditionType.BLUEPRINT && condition.getBlueprintCategory() == BlueprintCategory.NODE
                    && condition.getKey() != null) {
                blueprintIds.add(condition.getKey());
            }
        }
        return blueprintIds;
    }
}
