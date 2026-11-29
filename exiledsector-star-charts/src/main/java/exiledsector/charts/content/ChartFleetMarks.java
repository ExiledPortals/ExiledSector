package exiledsector.charts.content;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.charts.ChartIds;

public final class ChartFleetMarks {

    private ChartFleetMarks() {
    }

    public static boolean isRunFleet(CampaignFleetAPI fleet) {
        MemoryAPI memory = fleet == null ? null : fleet.getMemoryWithoutUpdate();
        return memory != null && memory.contains(ChartIds.TIER_MEMORY_KEY) && !memory.getBoolean(ChartIds.SECTOR_FLEET_MEMORY_KEY);
    }

    public static boolean isSectorAnomalyFleet(CampaignFleetAPI fleet) {
        MemoryAPI memory = fleet == null ? null : fleet.getMemoryWithoutUpdate();
        return memory != null && memory.getBoolean(ChartIds.SECTOR_FLEET_MEMORY_KEY);
    }

    public static void markRunFleet(MemoryAPI memory, String runId, int tier, long fleetSeed) {
        memory.set(ChartIds.TIER_MEMORY_KEY, tier);
        memory.set(ChartIds.SEED_MEMORY_KEY, Long.toString(fleetSeed, Character.MAX_RADIX));
        if (ChartIds.isSectorHostId(runId)) {
            memory.set(ChartIds.SECTOR_FLEET_MEMORY_KEY, true);
        }
        markInRun(memory, runId);
    }

    public static void markInRun(MemoryAPI memory, String runId) {
        memory.set(ChartIds.fleetRunKey(runId), true);
    }

    public static boolean inRun(MemoryAPI memory, String runId) {
        return memory != null && memory.getBoolean(ChartIds.fleetRunKey(runId));
    }

    public static Integer tierOrNull(MemoryAPI memory) {
        return memory != null && memory.get(ChartIds.TIER_MEMORY_KEY) instanceof Number storedTier ? storedTier.intValue() : null;
    }

    public static int tierOf(MemoryAPI memory, int fallback) {
        Integer storedTier = tierOrNull(memory);
        return storedTier != null ? storedTier : fallback;
    }

    public static String seedOf(MemoryAPI memory) {
        Object stored = memory == null ? null : memory.get(ChartIds.SEED_MEMORY_KEY);
        return stored instanceof String seed && !seed.isEmpty() ? seed : null;
    }

    public static void markBoss(MemoryAPI memory) {
        memory.set(ChartIds.BOSS_MEMORY_KEY, true);
    }

    public static boolean hasBossMark(MemoryAPI memory) {
        return memory != null && Boolean.TRUE.equals(memory.get(ChartIds.BOSS_MEMORY_KEY));
    }

    public static int strengthBonus(MemoryAPI memory) {
        return memory.get(ChartIds.STRENGTH_BONUS_MEMORY_KEY) instanceof Number storedBonus ? storedBonus.intValue() : 0;
    }

    public static void setStrengthBonus(MemoryAPI memory, int bonus) {
        if (bonus > 0) {
            memory.set(ChartIds.STRENGTH_BONUS_MEMORY_KEY, bonus);
        } else {
            memory.unset(ChartIds.STRENGTH_BONUS_MEMORY_KEY);
        }
    }

    public static void addStrengthBonus(MemoryAPI memory, int addedBonus) {
        memory.set(ChartIds.STRENGTH_BONUS_MEMORY_KEY, strengthBonus(memory) + addedBonus);
    }

    public static void markAnomalyFleet(CampaignFleetAPI fleet) {
        fleet.getMemoryWithoutUpdate().set(ChartIds.ANOMALY_FLEET_MEMORY_KEY, true);
    }

    public static boolean isAnomalyFleet(CampaignFleetAPI fleet) {
        return hasMark(fleet, ChartIds.ANOMALY_FLEET_MEMORY_KEY);
    }

    public static void markAvenger(CampaignFleetAPI fleet) {
        fleet.getMemoryWithoutUpdate().set(ChartIds.AVENGER_MEMORY_KEY, true);
    }

    public static boolean isAvenger(CampaignFleetAPI fleet) {
        return hasMark(fleet, ChartIds.AVENGER_MEMORY_KEY);
    }

    private static boolean hasMark(CampaignFleetAPI fleet, String key) {
        MemoryAPI memory = fleet == null ? null : fleet.getMemoryWithoutUpdate();
        return memory != null && memory.getBoolean(key);
    }

    public static void markTwinBoss(CampaignFleetAPI twin, String flagshipId) {
        if (flagshipId != null) {
            twin.getMemoryWithoutUpdate().set(ChartIds.TWIN_BOSS_FLAGSHIP_MEMORY_KEY, flagshipId);
        }
    }

    public static String twinBossFlagshipId(CampaignFleetAPI fleet) {
        MemoryAPI memory = fleet == null ? null : fleet.getMemoryWithoutUpdate();
        return memory != null && memory.get(ChartIds.TWIN_BOSS_FLAGSHIP_MEMORY_KEY) instanceof String flagshipId ? flagshipId : null;
    }
}
