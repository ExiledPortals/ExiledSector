package exiledsector.charts.effect;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.charts.content.ChartFleetMarks;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.officer.OfficerFleets;
import exiledsector.fleet.FleetDifficulty;
import exiledsector.fleet.FleetLevelRange;

import java.util.List;
import java.util.Map;

public final class ChartFleetDifficulty implements FleetDifficulty {

    public static final ChartFleetDifficulty INSTANCE = new ChartFleetDifficulty();

    private ChartFleetDifficulty() {
    }

    @Override
    public FleetLevelRange levelRange(MemoryAPI fleetMemory) {
        return ChartTiers.fleetStrengthRangeFor(fleetMemory);
    }

    @Override
    public boolean bossFleet(MemoryAPI fleetMemory) {
        return ChartFleetMarks.hasBossMark(fleetMemory);
    }

    @Override
    public String levelSeed(MemoryAPI fleetMemory) {
        return ChartFleetMarks.seedOf(fleetMemory);
    }

    @Override
    public String memberLevelSeed(MemoryAPI fleetMemory, FleetMemberAPI member) {
        return OfficerFleets.flagshipTreeSeed(fleetMemory, member);
    }

    @Override
    public int memberExtraLevels(MemoryAPI fleetMemory, FleetMemberAPI member) {
        return OfficerFleets.flagshipExtraLevels(fleetMemory, member);
    }

    @Override
    public List<String> grantedNodeIds(MemoryAPI fleetMemory) {
        List<String> nodeIds = ChartEnemyShipEffects.grantedNodeIds(fleetMemory);
        return nodeIds.isEmpty() ? null : nodeIds;
    }

    @Override
    public Map<String, Float> npcFocus(MemoryAPI fleetMemory) {
        Map<String, Float> focus = ChartNpcFocus.of(fleetMemory);
        return focus.isEmpty() ? null : focus;
    }

    @Override
    public String commanderIntent(MemoryAPI fleetMemory) {
        return OfficerFleets.declaredIntentOf(fleetMemory);
    }

    @Override
    public boolean keepsOwnOfficer(PersonAPI officer) {
        return OfficerFleets.isAtlasOfficer(officer);
    }
}
