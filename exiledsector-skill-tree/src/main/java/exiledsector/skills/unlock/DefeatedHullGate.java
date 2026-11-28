package exiledsector.skills.unlock;

import com.fs.starfarer.api.campaign.EngagementResultForFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.FleetMembers;
import exiledsector.HullIds;
import exiledsector.compat.RandomAssortmentCompat;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

public record DefeatedHullGate(String gateName, UnlockConditionType conditionType, String hullId, String flagKey,
                               Function<SectorAPI, MemoryAPI> flagMemory, boolean shipsLeftInBeatenFleetCount,
                               BooleanSupplier watched, String beatenReason) {

    public static final DefeatedHullGate MOTHERSHIP = new DefeatedHullGate("Explorarium", UnlockConditionType.MOTHERSHIP_DEFEATED,
            "station_derelict_survey_mothership", "$exiledSector_defeatedMothership", SectorAPI::getPlayerMemoryWithoutUpdate, true,
            () -> true, "the player beat a Domain-era survey mothership");
    public static final DefeatedHullGate SINGULARITY = new DefeatedHullGate("Abyss", UnlockConditionType.RAT_SINGULARITY_DEFEATED,
            RandomAssortmentCompat.GENESIS_HULL_ID, "$exiledSector_singularityDefeated", SectorAPI::getMemoryWithoutUpdate, false,
            RandomAssortmentCompat::isModEnabled, "the player destroyed the Singularity's Genesis-class ship");
    public static final List<DefeatedHullGate> ALL = List.of(MOTHERSHIP, SINGULARITY);

    public boolean isMet(SectorAPI sector) {
        MemoryAPI memory = sector == null ? null : flagMemory.apply(sector);
        return memory != null && memory.getBoolean(flagKey);
    }

    public void recordBattle(SectorAPI sector, EngagementResultAPI result) {
        if (sector == null || result == null || !result.didPlayerWin() || !watched.getAsBoolean()
                || !GateTriggers.awaits(sector, conditionType, isMet(sector))) {
            return;
        }
        if (beatenIn(result.getLoserResult())) {
            open(sector, beatenReason);
        }
    }

    public void open(SectorAPI sector, String reason) {
        GateTriggers.record(sector, conditionType, flagMemory.apply(sector), flagKey, "Opened the " + gateName + " gate: " + reason);
    }

    public boolean isAmong(List<FleetMemberAPI> members) {
        if (members == null) {
            return false;
        }
        for (FleetMemberAPI member : members) {
            if (member != null && HullIds.isOrDerivesFrom(member.getHullSpec(), hullId)) {
                return true;
            }
        }
        return false;
    }

    private boolean beatenIn(EngagementResultForFleetAPI losers) {
        if (losers == null) {
            return false;
        }
        return isAmong(losers.getDestroyed()) || isAmong(losers.getDisabled())
                || shipsLeftInBeatenFleetCount && isAmong(FleetMembers.of(losers.getFleet()));
    }
}
