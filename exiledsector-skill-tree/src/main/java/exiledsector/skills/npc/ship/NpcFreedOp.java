package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import exiledsector.skills.ShipHullSizes;
import exiledsector.skills.npc.build.NpcSkillTreeBuilder;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.progression.SkillNodeOpCost;

import java.util.HashMap;
import java.util.Map;

public record NpcFreedOp(int opCostPerNode, Map<String, Integer> hullModOpCosts, Map<String, Integer> hullModFighterBays,
                         int maxNodeCount, int spareOp) {

    public static final float PAID_NODE_OP_SHARE = 0.6f;
    private static final float NODE_ROUNDING = 0.001f;

    public static final NpcFreedOp NONE = new NpcFreedOp(1, Map.of(), NpcSkillTreeBuilder.MAX_NODE_COUNT);

    public NpcFreedOp {
        opCostPerNode = Math.max(1, opCostPerNode);
        hullModOpCosts = hullModOpCosts == null ? Map.of() : Map.copyOf(hullModOpCosts);
        hullModFighterBays = hullModFighterBays == null ? Map.of() : Map.copyOf(hullModFighterBays);
        spareOp = Math.max(0, spareOp);
    }

    public NpcFreedOp(int opCostPerNode, Map<String, Integer> hullModOpCosts, Map<String, Integer> hullModFighterBays, int maxNodeCount) {
        this(opCostPerNode, hullModOpCosts, hullModFighterBays, maxNodeCount, 0);
    }

    public NpcFreedOp(int opCostPerNode, Map<String, Integer> hullModOpCosts, int maxNodeCount) {
        this(opCostPerNode, hullModOpCosts, Map.of(), maxNodeCount);
    }

    public int paidNodesWith(int convertedOp) {
        return (int) Math.floor(paidNodeOpShare() * (spareOp + convertedOp) / opCostPerNode + NODE_ROUNDING);
    }

    public static float paidNodeOpShare() {
        return PAID_NODE_OP_SHARE;
    }

    public static NpcFreedOp of(FleetMemberAPI member, NpcHullMods hullMods) {
        return of(member, hullMods, ShipLevelConfig.maxAllocatedNodesBesidesRoot());
    }

    public static NpcFreedOp of(FleetMemberAPI member, NpcHullMods hullMods, int maxNodeCount) {
        HullSize hullSize = ShipHullSizes.of(member);
        SettingsAPI settings = Global.getSettings();
        MutableStat fighterBayStat = member.getStats() == null ? null : member.getStats().getNumFighterBays();
        Map<String, Integer> opCostsByHullMod = new HashMap<>();
        Map<String, Integer> fighterBays = new HashMap<>();
        for (String hullModId : hullMods.removable()) {
            HullModSpecAPI hullModSpec = settings == null || hullSize == null ? null : settings.getHullModSpec(hullModId);
            if (hullModSpec != null) {
                opCostsByHullMod.put(hullModId, hullModSpec.getCostFor(hullSize));
            }
            MutableStat.StatMod addedBays = fighterBayStat == null ? null : fighterBayStat.getFlatStatMod(hullModId);
            if (addedBays != null && addedBays.getValue() > 0f) {
                fighterBays.put(hullModId, Math.round(addedBays.getValue()));
            }
        }
        return new NpcFreedOp(SkillNodeOpCost.perNode(member.getHullSpec()), opCostsByHullMod, fighterBays, maxNodeCount, spareOpOf(member.getVariant()));
    }

    private static int spareOpOf(ShipVariantAPI variant) {
        if (variant == null || variant.getHullSpec() == null) {
            return 0;
        }
        return variant.getHullSpec().getOrdnancePoints(null) - variant.computeOPCost(null) + variant.getNumFluxVents() + variant.getNumFluxCapacitors();
    }
}
