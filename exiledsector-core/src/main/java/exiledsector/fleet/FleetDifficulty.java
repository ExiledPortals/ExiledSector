package exiledsector.fleet;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.util.List;
import java.util.Map;

public interface FleetDifficulty {

    default Float difficultyMultiplier(float battleDifficulty) {
        return null;
    }

    default boolean ratesShipLevels() {
        return false;
    }

    default int shipLevel(FleetMemberAPI member) {
        return 0;
    }

    default FleetLevelRange levelRange(MemoryAPI fleetMemory) {
        return null;
    }

    default boolean bossFleet(MemoryAPI fleetMemory) {
        return false;
    }

    default String levelSeed(MemoryAPI fleetMemory) {
        return null;
    }

    default String memberLevelSeed(MemoryAPI fleetMemory, FleetMemberAPI member) {
        return null;
    }

    default int memberExtraLevels(MemoryAPI fleetMemory, FleetMemberAPI member) {
        return 0;
    }

    default List<String> grantedNodeIds(MemoryAPI fleetMemory) {
        return null;
    }

    default Map<String, Float> npcFocus(MemoryAPI fleetMemory) {
        return null;
    }

    default String commanderIntent(MemoryAPI fleetMemory) {
        return null;
    }

    default boolean keepsOwnOfficer(PersonAPI officer) {
        return false;
    }
}
