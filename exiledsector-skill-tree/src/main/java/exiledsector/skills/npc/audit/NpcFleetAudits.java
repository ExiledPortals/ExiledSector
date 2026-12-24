package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.SectorMemory;
import exiledsector.skills.npc.inflate.NpcInflaterAdoption;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class NpcFleetAudits {

    public static final String MEMORY_KEY = "$exiledSector_npcFleetAudit";
    public static final String PROGRESS_MEMORY_KEY = "$exiledSector_npcFleetAuditProgress";
    public static final String AUDITED_SECTOR_MEMORY_KEY = "$exiledSector_npcFleetAuditsFromStart";

    private NpcFleetAudits() {
    }

    public static boolean isAudited(MemoryAPI fleetMemory) {
        return fleetMemory != null && fleetMemory.get(MEMORY_KEY) instanceof Map<?, ?> && !fleetMemory.contains(PROGRESS_MEMORY_KEY);
    }

    static NpcAuditProgress progressOf(MemoryAPI fleetMemory) {
        return fleetMemory.get(PROGRESS_MEMORY_KEY) instanceof Map<?, ?> encoded ? NpcAuditProgress.decode(encoded) : null;
    }

    static void storeProgress(MemoryAPI fleetMemory, NpcAuditProgress progress) {
        if (!(fleetMemory.get(MEMORY_KEY) instanceof Map<?, ?>)) {
            fleetMemory.set(MEMORY_KEY, new HashMap<String, String>());
        }
        fleetMemory.set(PROGRESS_MEMORY_KEY, new HashMap<>(progress.encode()));
    }

    static void finish(MemoryAPI fleetMemory) {
        if (!(fleetMemory.get(MEMORY_KEY) instanceof Map<?, ?>)) {
            fleetMemory.set(MEMORY_KEY, new HashMap<String, String>());
        }
        fleetMemory.unset(PROGRESS_MEMORY_KEY);
    }

    static void storeRepair(MemoryAPI fleetMemory, NpcAuditRepair repair) {
        Map<String, String> repairsByMemberId = storedRepairs(fleetMemory);
        repairsByMemberId.put(repair.memberId(), repair.encode());
        fleetMemory.set(MEMORY_KEY, repairsByMemberId);
    }

    static void forgetRepair(MemoryAPI fleetMemory, String memberId) {
        Map<String, String> repairsByMemberId = storedRepairs(fleetMemory);
        repairsByMemberId.remove(memberId);
        fleetMemory.set(MEMORY_KEY, repairsByMemberId);
    }

    private static Map<String, String> storedRepairs(MemoryAPI fleetMemory) {
        Map<String, String> repairsByMemberId = new HashMap<>();
        if (fleetMemory.get(MEMORY_KEY) instanceof Map<?, ?> stored) {
            stored.forEach((memberId, encoded) -> {
                if (memberId instanceof String id && encoded instanceof String code) {
                    repairsByMemberId.put(id, code);
                }
            });
        }
        return repairsByMemberId;
    }

    public static NpcAuditRepair repairOf(MemoryAPI fleetMemory, FleetMemberAPI member) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(MEMORY_KEY);
        return stored instanceof Map<?, ?> repairsByMemberId && repairsByMemberId.get(member.getId()) instanceof String encoded
                ? NpcAuditRepair.decode(member.getId(), encoded) : null;
    }

    public static List<NpcAuditRepair> repairsOf(MemoryAPI fleetMemory) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(MEMORY_KEY);
        if (!(stored instanceof Map<?, ?> repairsByMemberId)) {
            return List.of();
        }
        return repairsByMemberId.entrySet().stream()
                .filter(entry -> entry.getKey() instanceof String && entry.getValue() instanceof String)
                .map(entry -> NpcAuditRepair.decode((String) entry.getKey(), (String) entry.getValue()))
                .filter(Objects::nonNull)
                .sorted((first, second) -> first.memberId().compareTo(second.memberId()))
                .toList();
    }

    public static Map<String, String> swapsOf(MemoryAPI fleetMemory, FleetMemberAPI member) {
        NpcAuditRepair repair = repairOf(fleetMemory, member);
        return repair == null ? Map.of() : repair.weaponIdsBySlot();
    }

    public static void markAuditedFromStart(SectorAPI sector) {
        SectorMemory.raise(sector, AUDITED_SECTOR_MEMORY_KEY);
    }

    public static void markOlderFleetsAudited(SectorAPI sector) {
        MemoryAPI sectorMemory = sector.getMemoryWithoutUpdate();
        if (sectorMemory.contains(AUDITED_SECTOR_MEMORY_KEY)) {
            return;
        }
        for (LocationAPI location : sector.getAllLocations()) {
            for (CampaignFleetAPI fleet : location.getFleets()) {
                MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
                if (fleetMemory == null || fleet.isPlayerFleet()) {
                    continue;
                }
                boolean levelledBeforeTheFleetPipeline = NpcInflaterAdoption.levelledBeforeTheFleetPipeline(fleet);
                if (levelledBeforeTheFleetPipeline) {
                    NpcInflaterAdoption.keepVanillaInflater(fleet);
                }
                if (!isAudited(fleetMemory) && (fleet.isInflated() || levelledBeforeTheFleetPipeline)) {
                    finish(fleetMemory);
                }
            }
        }
        markAuditedFromStart(sector);
    }
}
