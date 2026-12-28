package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.Easing;
import exiledsector.Seeds;
import exiledsector.fleet.FleetDifficulties;
import exiledsector.fleet.FleetFactions;
import exiledsector.fleet.FleetLevelRange;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.elitefleet.NpcEliteFleets;
import exiledsector.skills.npc.faction.NpcPersonalities;
import exiledsector.skills.npc.faction.NpcVolumeGrants;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.NpcFleetRules;
import exiledsector.skills.npc.level.NpcLevelLimit;
import exiledsector.skills.npc.level.NpcNodeRange;
import exiledsector.skills.npc.record.NpcIntegratedNodes;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.progression.ShipLevelConfig;

import java.util.List;
import java.util.Map;
import java.util.Random;

record FleetLevelContext(MemoryAPI fleetMemory, NpcFleetSeeds seeds, List<Integer> playerShipPowers,
                         NpcNodeRange chartLevels, float chartTreeShare, NpcLevelLimit levelLimit, String fleetFactionId,
                         String factionVolume, List<String> grantedNodeIds, int rolledAverageSMods, Map<String, Float> chartFocus,
                         NpcFleetDoctrine doctrine, int factionAggression, float eliteShare, NpcBuildQuality buildQuality) {

    static FleetLevelContext of(CampaignFleetAPI npcFleet, NpcLevelLimit levelLimit) {
        NpcEliteFleets.decide(npcFleet);
        NpcFleetSeeds seeds = NpcFleetSeeds.of(npcFleet);
        NpcBuildQuality buildQuality = NpcBuildQuality.of(npcFleet);
        NpcEliteShips.pickAtLevelling(npcFleet, buildQuality);
        MemoryAPI fleetMemory = npcFleet.getMemoryWithoutUpdate();
        String fleetFactionId = FleetFactions.realFactionIdOf(npcFleet);
        FleetLevelRange chartRange = FleetDifficulties.levelRange(fleetMemory);
        NpcNodeRange chartLevels = NpcNodeRange.of(chartRange, ShipLevelConfig.maxLevel(), ShipLevelConfig.maxAllocatedNodesBesidesRoot());
        Map<String, Float> chartFocus = FleetDifficulties.npcFocus(fleetMemory);
        int factionAggression = NpcPersonalities.aggressionOf(npcFleet, fleetFactionId);
        return new FleetLevelContext(fleetMemory, seeds, chartLevels != null ? List.of() : PlayerTreePower.current(),
                chartLevels, chartRange == null || !MasterSchematic.required() ? 1f : chartRange.treeShare(), levelLimit, fleetFactionId,
                NpcVolumeGrants.volumeOf(fleetFactionId), FleetDifficulties.grantedNodeIds(fleetMemory),
                NpcIntegratedNodes.rolledAverageSMods(npcFleet), chartFocus,
                NpcFleetLeveller.storedDoctrine(npcFleet, fleetMemory, seeds, fleetFactionId, chartFocus, factionAggression), factionAggression,
                NpcFleetRules.eliteShare(npcFleet), buildQuality);
    }

    float levelShareFor(FleetMemberAPI member, NpcNodeRange memberChartLevels) {
        if (memberChartLevels != null) {
            return Easing.unit(memberChartLevels.max() / (float) ShipLevelConfig.maxAllocatedNodesBesidesRoot());
        }
        return Easing.unit(levelLimit.capFor(member.isFlagship()) / (float) ShipLevelConfig.maxLevel());
    }

    NpcNodeRange chartLevelsFor(FleetMemberAPI member) {
        return chartLevels == null ? null
                : chartLevels.raisedBy(FleetDifficulties.memberExtraLevels(fleetMemory, member), ShipLevelConfig.maxAllocatedNodesBesidesRoot());
    }

    Random randomFor(List<FleetMemberAPI> members, int memberIndex) {
        return Seeds.random(seeds.memberSeedText(members, memberIndex));
    }
}
