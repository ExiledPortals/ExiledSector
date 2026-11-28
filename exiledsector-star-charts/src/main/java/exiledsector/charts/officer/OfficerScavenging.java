package exiledsector.charts.officer;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.officer.reward.CarriedItem;
import exiledsector.charts.officer.reward.OfficerRewardPool;
import exiledsector.charts.officer.reward.RewardContext;
import exiledsector.charts.officer.reward.StartingItemOdds;
import org.apache.log4j.Logger;

import java.util.Random;
import java.util.function.UnaryOperator;

public final class OfficerScavenging {

    private static final Logger LOG = Logger.getLogger(OfficerScavenging.class);

    private OfficerScavenging() {
    }

    public static ScavengeRoll forSector(SectorAPI sector) {
        return forSector(sector, false);
    }

    public static ScavengeRoll forSector(SectorAPI sector, boolean lucky) {
        return (officer, random) -> rolled(sector, officer, lucky, random);
    }

    private static CarriedItem rolled(SectorAPI sector, AtlasOfficer officer, boolean lucky, Random random) {
        try {
            String commandCentreBiomeId = officer.isActive() ? AtlasRuntime.generator(sector).node(officer.commandCentre()).regionId() : null;
            RewardContext context = RewardContext.forOfficer(sector, officer, commandCentreBiomeId, UnaryOperator.identity());
            StartingItemOdds odds = OfficerRanks.startingOdds(officer.rankId());
            return lucky ? OfficerRewardPool.luckyStartingItem(context, odds, random) : OfficerRewardPool.startingItem(context, odds, random);
        } catch (RuntimeException | LinkageError e) {
            LOG.error("[ExiledSector] Rolling the scavenged item of Atlas officer " + officer.recordId() + " failed", e);
            return null;
        }
    }
}
