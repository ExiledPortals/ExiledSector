package exiledsector.skills.npc.elitefleet;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;

import java.util.Map;

public final class NpcElitePlanRecord {

    public static final String PLAN_MEMORY_KEY = "$exiledSector_npcTheme";
    public static final String SEED_MEMORY_KEY = "$exiledSector_npcFleetSeed";
    private static final int SEED_RADIX = Character.MAX_RADIX;

    private NpcElitePlanRecord() {
    }

    public static NpcElitePlan planOf(CampaignFleetAPI fleet) {
        return fleet == null ? null : planOf(fleet.getMemoryWithoutUpdate());
    }

    public static NpcElitePlan planOf(MemoryAPI fleetMemory) {
        String planId = planIdOf(fleetMemory);
        return planId == null ? null : NpcElitePlans.byId(planId);
    }

    public static String planIdOf(MemoryAPI fleetMemory) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(PLAN_MEMORY_KEY);
        return stored instanceof String planId && !planId.isEmpty() ? planId : null;
    }

    public static Long seedOf(MemoryAPI fleetMemory) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(SEED_MEMORY_KEY);
        if (!(stored instanceof String seedText) || seedText.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(seedText, SEED_RADIX);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static boolean isRolled(MemoryAPI fleetMemory) {
        return seedOf(fleetMemory) != null;
    }

    public static Map<String, Float> roleWeightsOf(CampaignFleetAPI fleet) {
        NpcElitePlan plan = planOf(fleet);
        return plan == null ? Map.of() : plan.roleWeights();
    }

    public static Map<String, Float> treeFocusOf(MemoryAPI fleetMemory) {
        NpcElitePlan plan = planOf(fleetMemory);
        return plan == null ? Map.of() : plan.treeFocus();
    }

    static void write(MemoryAPI fleetMemory, long seed, NpcElitePlan plan) {
        fleetMemory.set(SEED_MEMORY_KEY, Long.toString(seed, SEED_RADIX));
        if (plan != null) {
            fleetMemory.set(PLAN_MEMORY_KEY, plan.id());
        }
    }
}
