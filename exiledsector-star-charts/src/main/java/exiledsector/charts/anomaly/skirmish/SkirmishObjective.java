package exiledsector.charts.anomaly.skirmish;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.CurrentDialog;
import exiledsector.ExiledSector;
import exiledsector.charts.anomaly.AnomalyState;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.OfficerDefeat;
import exiledsector.charts.officer.turn.OfficerTurns;
import exiledsector.charts.run.ChartRun;
import exiledsector.loot.Loot;
import org.apache.log4j.Logger;

import java.util.List;

public final class SkirmishObjective {

    static final String BEATEN_FLAGSHIP_MEMORY_KEY = "$exiledSector_skirmishFlagshipBeatenByPlayer";
    private static final Logger LOG = Logger.getLogger(SkirmishObjective.class);

    private SkirmishObjective() {
    }

    public static boolean tracks(ChartRun run) {
        return SkirmishFlagships.of(run) != null;
    }

    public static SkirmishProgress fellInBattle(SectorAPI sector, ChartRun run, CampaignFleetAPI sourceFleet, List<FleetMemberAPI> lostMembers) {
        SkirmishFlagships flagships = SkirmishFlagships.of(run);
        if (flagships == null || sourceFleet == null || lostMembers == null) {
            return SkirmishProgress.NONE;
        }
        for (SkirmishFlagship flagship : flagships.standing()) {
            if (flagship.flies(sourceFleet) && lostMembers.stream().anyMatch(member -> flagship.flagshipId().equals(member.getId()))) {
                return fell(sector, run, flagship, FlagshipFall.BEATEN_BY_PLAYER);
            }
        }
        return SkirmishProgress.NONE;
    }

    public static void fellInWonEngagement(ChartRun run, CampaignFleetAPI sourceFleet, List<FleetMemberAPI> lostMembers) {
        SkirmishFlagships flagships = SkirmishFlagships.of(run);
        if (flagships == null || sourceFleet == null || lostMembers == null) {
            return;
        }
        for (SkirmishFlagship flagship : flagships.standing()) {
            if (flagship.flies(sourceFleet) && lostMembers.stream().anyMatch(member -> flagship.flagshipId().equals(member.getId()))) {
                sourceFleet.getMemoryWithoutUpdate().set(BEATEN_FLAGSHIP_MEMORY_KEY, flagship.flagshipId());
            }
        }
    }

    public static SkirmishProgress fleetGone(SectorAPI sector, ChartRun run, CampaignFleetAPI fleet, boolean inPlayerBattle) {
        SkirmishFlagships flagships = SkirmishFlagships.of(run);
        if (flagships == null) {
            return SkirmishProgress.NONE;
        }
        for (SkirmishFlagship flagship : flagships.standing()) {
            if (flagship.flies(fleet)) {
                boolean beatenByPlayer = inPlayerBattle || beatenByPlayerEarlier(fleet, flagship);
                return fell(sector, run, flagship, beatenByPlayer ? FlagshipFall.BEATEN_BY_PLAYER : FlagshipFall.LOST_TO_RIVAL);
            }
        }
        return SkirmishProgress.NONE;
    }

    public static SkirmishProgress reconcile(SectorAPI sector, ChartRun run, StarSystemAPI system) {
        SkirmishFlagships flagships = SkirmishFlagships.of(run);
        if (flagships == null || system == null || CurrentDialog.isOpen(sector)) {
            return SkirmishProgress.NONE;
        }
        SkirmishProgress progress = SkirmishProgress.NONE;
        for (SkirmishFlagship flagship : flagships.standing()) {
            CampaignFleetAPI carrier = carrierOf(system, flagship);
            if (!stillFlies(carrier, flagship)) {
                FlagshipFall how = beatenByPlayerEarlier(carrier, flagship) ? FlagshipFall.BEATEN_BY_PLAYER : FlagshipFall.LOST_TO_RIVAL;
                progress = progress.then(fell(sector, run, flagship, how));
            }
        }
        return progress;
    }

    private static boolean beatenByPlayerEarlier(CampaignFleetAPI fleet, SkirmishFlagship flagship) {
        return fleet != null && flagship.flagshipId().equals(fleet.getMemoryWithoutUpdate().getString(BEATEN_FLAGSHIP_MEMORY_KEY));
    }

    private static SkirmishProgress fell(SectorAPI sector, ChartRun run, SkirmishFlagship flagship, FlagshipFall how) {
        SkirmishFlagships before = SkirmishFlagships.of(run);
        int fallOrder = before == null ? 1 : before.fallenCount() + 1;
        SkirmishFlagships.record(AnomalyState.of(run, FactionSkirmish.ANOMALY_ID), flagship.fallen(how, fallOrder));

        boolean beatenByPlayer = how == FlagshipFall.BEATEN_BY_PLAYER;
        Loot officerLoot = beatenByPlayer ? beatenOfficerLoot(sector, run, flagship) : Loot.NONE;
        SkirmishFlagships after = SkirmishFlagships.of(run);
        boolean bothFallen = after == null || after.allFallen();
        if (beatenByPlayer && !bothFallen) {
            takeTurnAfterDefeat(sector, flagship.officerRecordId());
        }
        return new SkirmishProgress(true, officerLoot, bothFallen, beatenByPlayer ? flagship.officerRecordId() : null);
    }

    private static Loot beatenOfficerLoot(SectorAPI sector, ChartRun run, SkirmishFlagship flagship) {
        return spoilsOfWar(sector, run, flagship.officerRecordId())
                .plus(OfficerDefeat.officerBeaten(sector, run, flagship.officerRecordId(), flagship.flagshipId()));
    }

    private static Loot spoilsOfWar(SectorAPI sector, ChartRun run, int officerRecordId) {
        try {
            AtlasState state = AtlasState.getIfCreated(sector);
            AtlasOfficer officer = state == null ? null : state.officer(officerRecordId);
            return SpoilsOfWar.of(run).extraLoot(sector, officer, run);
        } catch (RuntimeException | LinkageError e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Rolling the Spoils of War of Atlas officer " + officerRecordId + " failed", e);
            return Loot.NONE;
        }
    }

    private static void takeTurnAfterDefeat(SectorAPI sector, int officerRecordId) {
        try {
            AtlasState state = AtlasState.getIfCreated(sector);
            if (state != null) {
                OfficerTurns.officerBeatenInOpenRun(AtlasRuntime.generator(sector), state, officerRecordId);
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Taking the Atlas officer turn after a Faction Skirmish officer was beaten failed", e);
        }
    }

    private static CampaignFleetAPI carrierOf(StarSystemAPI system, SkirmishFlagship flagship) {
        CampaignFleetAPI carrier = null;
        for (CampaignFleetAPI fleet : system.getFleets()) {
            if (flagship.flies(fleet)) {
                carrier = fleet;
                if (!fleet.isDespawning() && !fleet.isEmpty()) {
                    return fleet;
                }
            }
        }
        return carrier;
    }

    private static boolean stillFlies(CampaignFleetAPI carrier, SkirmishFlagship flagship) {
        if (carrier == null || carrier.isDespawning() || carrier.isEmpty()) {
            return false;
        }
        return carrier.getFleetData() == null || carrier.getFleetData().getMembersListCopy().stream()
                .anyMatch(member -> flagship.flagshipId().equals(member.getId()));
    }
}
