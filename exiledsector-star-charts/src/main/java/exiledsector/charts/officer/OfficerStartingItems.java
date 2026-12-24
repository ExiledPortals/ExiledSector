package exiledsector.charts.officer;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.ExiledSector;
import exiledsector.charts.officer.reward.CarriedItem;
import exiledsector.charts.officer.reward.OfficerRewardPool;
import exiledsector.charts.officer.reward.RewardContext;
import org.apache.log4j.Logger;

import java.util.List;
import java.util.Random;

public final class OfficerStartingItems {

    private static final Logger LOG = Logger.getLogger(OfficerStartingItems.class);

    private OfficerStartingItems() {
    }

    public static StartingItemRoll forSector(SectorAPI sector) {
        return (officer, random) -> rolled(sector, officer, random);
    }

    public static AtlasOfficer dealt(AtlasOfficer officer, StartingItemRoll roll, Random random) {
        CarriedItem startingItem = roll.roll(officer, random);
        return startingItem == null ? officer : officer.withCarried(CarriedItem.joined(officer.carried(), List.of(startingItem)));
    }

    private static CarriedItem rolled(SectorAPI sector, AtlasOfficer officer, Random random) {
        try {
            RewardContext context = RewardContext.forOfficer(sector, officer);
            return OfficerRewardPool.startingItem(context, OfficerRanks.startingOdds(officer.rankId()), random);
        } catch (RuntimeException | LinkageError e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Rolling the starting item of Atlas officer " + officer.recordId() + " failed", e);
            return null;
        }
    }
}
