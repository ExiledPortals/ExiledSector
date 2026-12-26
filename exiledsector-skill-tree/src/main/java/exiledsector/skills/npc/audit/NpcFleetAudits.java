package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.SectorMemory;
import exiledsector.skills.npc.inflate.NpcInflaterAdoption;
import exiledsector.skills.npc.record.NpcMemberMemory;

import java.util.HashMap;
import java.util.Map;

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
        NpcMemberMemory.of(fleetMemory, MEMORY_KEY);
        fleetMemory.set(PROGRESS_MEMORY_KEY, new HashMap<>(progress.encode()));
    }

    static void finish(MemoryAPI fleetMemory) {
        NpcMemberMemory.of(fleetMemory, MEMORY_KEY);
        fleetMemory.unset(PROGRESS_MEMORY_KEY);
    }

    static void storeRepair(MemoryAPI fleetMemory, NpcAuditRepair repair) {
        NpcMemberMemory.of(fleetMemory, MEMORY_KEY).put(repair.memberId(), repair.encode());
    }

    static void forgetRepair(MemoryAPI fleetMemory, String memberId) {
        NpcMemberMemory.of(fleetMemory, MEMORY_KEY).remove(memberId);
    }

    public static NpcAuditRepair repairOf(MemoryAPI fleetMemory, FleetMemberAPI member) {
        String encoded = NpcMemberMemory.peek(fleetMemory, MEMORY_KEY, member.getId());
        return encoded == null ? null : NpcAuditRepair.decode(member.getId(), encoded);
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
