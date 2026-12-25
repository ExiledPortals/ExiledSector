package exiledsector.effectsource;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.compat.FirstFailureLog;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.skills.link.TreeLinks;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.SkillDataResolver;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.progression.SkillNodeOpCost;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class OpReserveHullMods {

    static final String ID_PREFIX = "exiledSector_opReserve_";
    static final int MAX_RESERVED_OP = 9999;
    private static final int[] PLACE_VALUES = {1000, 100, 10, 1};

    private static final FirstFailureLog CAP_REPORT = FirstFailureLog.errors(Logger.getLogger(OpReserveHullMods.class));

    private OpReserveHullMods() {
    }

    public static boolean isReserveHullMod(String hullModId) {
        return hullModId.startsWith(ID_PREFIX);
    }

    static List<String> reserveHullModsFor(int opSpent) {
        List<String> reserveIds = new ArrayList<>();
        int remainingOp = Math.max(0, Math.min(opSpent, MAX_RESERVED_OP));
        for (int placeValue : PLACE_VALUES) {
            int digit = remainingOp / placeValue;
            if (digit > 0) {
                reserveIds.add(ID_PREFIX + digit * placeValue);
            }
            remainingOp %= placeValue;
        }
        return reserveIds;
    }

    public static boolean sync(FleetMemberAPI member, ShipVariantAPI variant) {
        if (member == null || variant == null || SkillDataResolver.isNpcTree(variant)) return false;

        ShipSkillData shipData = TreeLinks.runningTree(member.getId());
        if (shipData == null) return false;

        int opSpent = SkillTreeSetting.enabled() && MasterSchematic.treeOpen(shipData) ? ShipTrees.getSpentOp(shipData, SkillNodeOpCost.perNode(member.getHullSpec())) : 0;
        reportIfCapped(member, opSpent);
        List<String> wantedReserveIds = reserveHullModsFor(opSpent);
        boolean changed = removeMatching(variant, hullModId -> isReserveHullMod(hullModId) && !wantedReserveIds.contains(hullModId));
        for (String reserveId : wantedReserveIds) {
            if (!variant.hasHullMod(reserveId) && Global.getSettings().getHullModSpec(reserveId) != null) {
                variant.addMod(reserveId);
                changed = true;
            }
        }
        return changed;
    }

    public static boolean removeAll(ShipVariantAPI variant) {
        return removeMatching(variant, OpReserveHullMods::isReserveHullMod);
    }

    private static boolean removeMatching(ShipVariantAPI variant, Predicate<String> filter) {
        List<String> removedIds = null;
        for (String hullModId : variant.getHullMods()) {
            if (filter.test(hullModId)) {
                if (removedIds == null) {
                    removedIds = new ArrayList<>();
                }
                removedIds.add(hullModId);
            }
        }
        if (removedIds == null) {
            return false;
        }
        removedIds.forEach(variant::removeMod);
        return true;
    }

    private static void reportIfCapped(FleetMemberAPI member, int opSpent) {
        if (opSpent <= MAX_RESERVED_OP) return;

        CAP_REPORT.report(ExiledSector.LOG_PREFIX + "Ship " + member.getId() + " has spent " + opSpent
                + " OP on paid nodes, more than the " + MAX_RESERVED_OP + " OP the reserve hull mods can hold.", null);
    }
}
