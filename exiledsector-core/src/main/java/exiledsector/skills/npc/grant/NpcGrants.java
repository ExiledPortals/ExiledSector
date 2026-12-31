package exiledsector.skills.npc.grant;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.OwnedVariants;
import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.effectsource.SkillTreeHullMod;

import java.util.List;

public final class NpcGrants {

    public static final String MEMORY_KEY = "$" + ExiledSector.key("npcGrants");

    private static final DomainContributions<NpcGrantMigration> MIGRATIONS = DomainContributions.fromEveryDomain(ExiledSectorDomain::npcGrantMigrations);

    private NpcGrants() {
    }

    public static NpcGrantWriter writer(NpcGrantOrigin origin) {
        return new NpcGrantWriter(origin);
    }

    public static NpcGrantRecord recorded(MemoryAPI fleetMemory) {
        if (fleetMemory == null) {
            return NpcGrantRecord.NONE;
        }
        NpcGrantRecord record = NpcGrantCodec.decode(fleetMemory.getString(MEMORY_KEY));
        for (NpcGrantMigration migration : MIGRATIONS.all()) {
            NpcGrantSet legacy = migration.legacyGrants(fleetMemory);
            if (legacy != null && record.set(legacy.origin()) == null) {
                record = record.replacing(legacy);
            }
        }
        return record;
    }

    public static NpcGrantRecord recorded(CampaignFleetAPI fleet) {
        if (fleet == null) {
            return NpcGrantRecord.NONE;
        }
        migrate(fleet);
        return NpcGrantCodec.decode(fleet.getMemoryWithoutUpdate().getString(MEMORY_KEY));
    }

    public static NpcGrantRecord active(MemoryAPI fleetMemory) {
        return recorded(fleetMemory).active();
    }

    public static NpcGrantRecord activeFor(FleetMemberAPI member) {
        return Global.LOADING_SAVE ? NpcGrantRecord.NONE : recorded(sourceFleetOf(member)).active();
    }

    public static List<String> fleetNodeIds(MemoryAPI fleetMemory) {
        return active(fleetMemory).fleetNodeIds();
    }

    public static List<String> nodeIdsFor(MemoryAPI fleetMemory, String memberId) {
        return active(fleetMemory).nodeIdsFor(memberId);
    }

    public static boolean migrate(CampaignFleetAPI fleet) {
        MemoryAPI memory = fleet == null ? null : fleet.getMemoryWithoutUpdate();
        if (memory == null) {
            return false;
        }
        boolean moved = false;
        for (NpcGrantMigration migration : MIGRATIONS.all()) {
            NpcGrantSet legacy = migration.legacyGrants(memory);
            if (legacy == null) {
                continue;
            }
            NpcGrantRecord record = NpcGrantCodec.decode(memory.getString(MEMORY_KEY));
            if (record.set(legacy.origin()) == null) {
                store(memory, record.replacing(legacy));
            }
            migration.forgetLegacyGrants(memory);
            moved = true;
        }
        if (moved) {
            installSkillTreeHullMod(fleet);
            if (fleet.getFleetData() != null) {
                fleet.getFleetData().setSyncNeeded();
            }
        }
        return moved;
    }

    public static void moveMemberGrants(CampaignFleetAPI fleet, String fromMemberId, String toMemberId) {
        NpcGrantRecord record = recorded(fleet);
        if (record.sets().stream().noneMatch(set -> set.byMemberId().containsKey(fromMemberId))) {
            return;
        }
        store(fleet.getMemoryWithoutUpdate(),
                new NpcGrantRecord(record.sets().stream().map(set -> set.movingMember(fromMemberId, toMemberId)).toList()));
        installSkillTreeHullMod(fleet);
    }

    public static CampaignFleetAPI sourceFleetOf(FleetMemberAPI member) {
        if (member == null) {
            return null;
        }
        FleetDataAPI fleetData = member.getFleetDataForStats() != null ? member.getFleetDataForStats() : member.getFleetData();
        return fleetData == null ? null : fleetData.getFleet();
    }

    public static void installSkillTreeHullMod(CampaignFleetAPI fleet) {
        NpcGrantRecord record = recorded(fleet == null ? null : fleet.getMemoryWithoutUpdate());
        if (record.isEmpty() || fleet.getFleetData() == null) {
            return;
        }
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (member != null && record.grantsTo(member.getId())) {
                installSkillTreeHullMod(member);
            }
        }
    }

    public static void installSkillTreeHullMod(FleetMemberAPI member) {
        ShipVariantAPI variant = member.getVariant();
        if (variant == null || variant.hasHullMod(SkillTreeHullMod.ID)) {
            return;
        }
        OwnedVariants.of(member).addMod(SkillTreeHullMod.ID);
    }

    static void store(MemoryAPI fleetMemory, NpcGrantRecord record) {
        if (record.isEmpty()) {
            fleetMemory.unset(MEMORY_KEY);
        } else {
            fleetMemory.set(MEMORY_KEY, NpcGrantCodec.encode(record));
        }
    }
}
