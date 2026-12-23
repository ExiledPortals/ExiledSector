package exiledsector.skills.link;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.persistence.ShipSkillDataManager;

public final class TreeLinkRules {

    public static final String FEEDSTOCK_ID = ItemDisassembly.FEEDSTOCK_ITEM_ID;

    public enum LinkBlock {NOT_LINKABLE, OTHER_HULL_TYPE, LINKED_ELSEWHERE, LEADS_LINKS, TREE_LOCKED, CANNOT_AFFORD}

    private TreeLinkRules() {
    }

    public static boolean linkable(FleetMemberAPI member) {
        return member != null && !member.isFighterWing() && !member.isStation() && member.getHullSpec() != null && HullTypes.of(member) != null;
    }

    public static boolean canLead(FleetMemberAPI parent) {
        return linkable(parent) && TreeLinks.parentOf(parent.getId()) == null;
    }

    public static int linkCost(FleetMemberAPI child) {
        return linkCost(child.getHullSpec().getHullSize());
    }

    public static int linkCost(HullSize hullSize) {
        return switch (hullSize) {
            case DESTROYER -> 2000;
            case CRUISER -> 3000;
            case CAPITAL_SHIP -> 5000;
            default -> 1000;
        };
    }

    public static LinkBlock linkBlock(FleetMemberAPI parent, FleetMemberAPI candidate, int feedstock) {
        if (!canLead(parent) || !linkable(candidate) || candidate.getId().equals(parent.getId())) {
            return LinkBlock.NOT_LINKABLE;
        }
        if (!HullTypes.of(parent).equals(HullTypes.of(candidate))) {
            return LinkBlock.OTHER_HULL_TYPE;
        }
        if (TreeLinks.parentOf(candidate.getId()) != null) {
            return LinkBlock.LINKED_ELSEWHERE;
        }
        if (TreeLinks.isParent(candidate.getId())) {
            return LinkBlock.LEADS_LINKS;
        }
        if (!MasterSchematic.treeOpen(ShipSkillDataManager.find(candidate.getId()))) {
            return LinkBlock.TREE_LOCKED;
        }
        return feedstock < linkCost(candidate) ? LinkBlock.CANNOT_AFFORD : null;
    }

    public static boolean link(FleetMemberAPI parent, FleetMemberAPI candidate, CraftingMaterials wallet) {
        if (linkBlock(parent, candidate, wallet.count(FEEDSTOCK_ID)) != null || !wallet.take(FEEDSTOCK_ID, linkCost(candidate))) {
            return false;
        }
        TreeLinks.link(parent.getId(), candidate.getId());
        return true;
    }

    public static boolean unlink(String childId) {
        return TreeLinks.unlink(childId);
    }
}
