package exiledsector.charts.anomaly.listeningpost;

import com.fs.starfarer.api.campaign.CampaignEventListener.FleetDespawnReason;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.listeners.FleetEventListener;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.i18n.Translation;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.settlingdust.SettlingDustFleets;
import exiledsector.charts.content.ChartAnomalyFleets;
import exiledsector.charts.content.ChartFleetOrders;
import exiledsector.charts.content.ChartContentPlanner;
import exiledsector.charts.content.ChartFleetMarks;
import exiledsector.charts.content.ChartFleetVisibility;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartTier;
import exiledsector.charts.loot.ChartFleetLedger;
import org.lwjgl.util.vector.Vector2f;

import java.util.Random;

final class Lookouts {

    static final String LOOKOUT_MEMORY_KEY = "$exiledSector_chartPicket";
    static final String GUARD_MEMORY_KEY = "$exiledSector_chartPostGuard";
    static final String REPORT_MEMORY_KEY = "$exiledSector_chartPicketReport";
    static final String HUNTING_MEMORY_KEY = "$exiledSector_chartPicketHunting";
    static final String SENSOR_MOD_ID = ChartIds.PREFIX + "picket_sensors";
    static final String REVEAL_MOD_ID = ChartIds.PREFIX + "picket_reveal";

    private Lookouts() {
    }

    static ChartAnomalyFleets.Spec spec(String factionId, ChartTier tier, boolean garrison) {
        return ChartAnomalyFleets.combat(factionId, garrison ? FleetTypes.PATROL_LARGE : FleetTypes.PATROL_SMALL, tier,
                ListeningPostRules.lookoutSize(tier, garrison), ListeningPostRules.lookoutSizeCap(garrison));
    }

    static CampaignFleetAPI spawn(AnomalyContentSite site, LookoutStation station, Vector2f postAt, FleetEventListener listener, Random random) {
        ChartGenContext context = site.context();
        boolean garrison = DepotTuning.of(context).garrisonLookouts();
        ChartTier tier = ChartAnomalyFleets.tier(site.tier(), context);
        long fleetSeed = random.nextLong();
        CampaignFleetAPI fleet = ChartAnomalyFleets.create(spec(site.factionId(), tier, garrison), new Random(fleetSeed));
        if (fleet == null) {
            return null;
        }
        ChartAnomalyFleets.prepare(fleet, site.runId(), site.tier(), fleetSeed, true, context);
        if (garrison) {
            ChartFleetMarks.setStrengthBonus(fleet.getMemoryWithoutUpdate(),
                    ChartContentPlanner.overflowStrength(ListeningPostRules.lookoutSize(tier, true), ChartContentPlanner.BOSS_SIZE_CAP));
        }
        dress(fleet, station.index());
        Vector2f at = station.around(postAt);
        site.addFleet(fleet, at);
        SectorEntityToken point = site.system().createToken(at.x, at.y);
        station.setPoint(point);
        station.setFleetId(fleet.getId());
        fleet.addAssignment(FleetAssignment.ORBIT_PASSIVE, point, ChartFleetOrders.ASSIGNMENT_DAYS);
        fleet.addEventListener(listener);
        return fleet;
    }

    static void dress(CampaignFleetAPI fleet, int index) {
        fleet.setName(Translation.gameText("chart.anomaly.listening_post.fleet.lookout.name"));
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        memory.set(LOOKOUT_MEMORY_KEY, index);
        memory.unset(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE);
        memory.unset(MemFlags.MEMORY_KEY_ALLOW_LONG_PURSUIT);
        memory.set(MemFlags.MEMORY_KEY_MAKE_NON_AGGRESSIVE, true);
        memory.set(MemFlags.MEMORY_KEY_FLEET_DO_NOT_GET_SIDETRACKED, true);
        if (fleet.getStats() != null) {
            fleet.getStats().getSensorRangeMod().modifyMult(SENSOR_MOD_ID, ListeningPostRules.LOOKOUT_SENSOR_MULT);
        }
        ChartFleetVisibility.reveal(fleet, REVEAL_MOD_ID);
    }

    static boolean isLookout(SectorEntityToken entity) {
        return entity instanceof CampaignFleetAPI fleet && fleet.getMemoryWithoutUpdate() != null
                && fleet.getMemoryWithoutUpdate().contains(LOOKOUT_MEMORY_KEY);
    }

    static boolean isGuard(SectorEntityToken entity) {
        return entity instanceof CampaignFleetAPI fleet && fleet.getMemoryWithoutUpdate() != null
                && fleet.getMemoryWithoutUpdate().getBoolean(GUARD_MEMORY_KEY);
    }

    static float reportDays(CampaignFleetAPI lookout) {
        MemoryAPI memory = lookout.getMemoryWithoutUpdate();
        return memory.contains(REPORT_MEMORY_KEY) ? memory.getFloat(REPORT_MEMORY_KEY) : -1f;
    }

    static void setReportDays(CampaignFleetAPI lookout, float days) {
        lookout.getMemoryWithoutUpdate().set(REPORT_MEMORY_KEY, days);
    }

    static void gather(CampaignFleetAPI lookout, SectorEntityToken post) {
        MemoryAPI memory = lookout.getMemoryWithoutUpdate();
        memory.unset(REPORT_MEMORY_KEY);
        lookout.clearAssignments();
        lookout.addAssignment(FleetAssignment.GO_TO_LOCATION, post, ChartFleetOrders.ASSIGNMENT_DAYS);
    }

    static boolean isHunting(CampaignFleetAPI lookout) {
        return lookout.getMemoryWithoutUpdate() != null && lookout.getMemoryWithoutUpdate().getBoolean(HUNTING_MEMORY_KEY);
    }

    static void hunt(CampaignFleetAPI lookout, SectorEntityToken target) {
        MemoryAPI memory = lookout.getMemoryWithoutUpdate();
        memory.unset(REPORT_MEMORY_KEY);
        memory.unset(MemFlags.MEMORY_KEY_MAKE_NON_AGGRESSIVE);
        memory.unset(MemFlags.MEMORY_KEY_FLEET_DO_NOT_GET_SIDETRACKED);
        memory.set(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE, true);
        memory.set(MemFlags.MEMORY_KEY_ALLOW_LONG_PURSUIT, true);
        memory.set(MemFlags.MEMORY_KEY_NO_JUMP, true);
        memory.set(HUNTING_MEMORY_KEY, true);
        chase(lookout, target);
    }

    static void chase(CampaignFleetAPI lookout, SectorEntityToken target) {
        lookout.clearAssignments();
        lookout.addAssignment(FleetAssignment.INTERCEPT, target, ChartFleetOrders.ASSIGNMENT_DAYS);
    }

    static void search(CampaignFleetAPI lookout, SectorEntityToken post) {
        lookout.clearAssignments();
        lookout.addAssignment(FleetAssignment.PATROL_SYSTEM, post, ChartFleetOrders.ASSIGNMENT_DAYS);
    }

    static boolean chasing(CampaignFleetAPI lookout) {
        return lookout.getCurrentAssignment() != null && lookout.getCurrentAssignment().getAssignment() == FleetAssignment.INTERCEPT;
    }

    static void standGuard(CampaignFleetAPI guard, SectorEntityToken post) {
        MemoryAPI memory = guard.getMemoryWithoutUpdate();
        memory.unset(LOOKOUT_MEMORY_KEY);
        memory.unset(REPORT_MEMORY_KEY);
        memory.unset(MemFlags.MEMORY_KEY_MAKE_NON_AGGRESSIVE);
        memory.unset(MemFlags.MEMORY_KEY_FLEET_DO_NOT_GET_SIDETRACKED);
        memory.set(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE, true);
        memory.set(GUARD_MEMORY_KEY, true);
        guard.setName(Translation.gameText("chart.anomaly.listening_post.fleet.guard.name"));
        guard.clearAssignments();
        guard.addAssignment(FleetAssignment.ORBIT_AGGRESSIVE, post, ChartFleetOrders.ASSIGNMENT_DAYS);
    }

    static void merge(CampaignFleetAPI lookout, CampaignFleetAPI guard) {
        if (ChartFleetLedger.absorb(guard, lookout)) {
            ChartFleetLedger.sumInto(guard.getMemoryWithoutUpdate(), lookout.getMemoryWithoutUpdate(), SettlingDustFleets.ADDED_FLEET_POINTS_KEY);
        }
        lookout.getDropRandom().forEach(guard::addDropRandom);
        lookout.getDropValue().forEach(guard::addDropValue);
        for (FleetMemberAPI member : lookout.getFleetData().getMembersListCopy()) {
            lookout.getFleetData().removeFleetMember(member);
            member.setFlagship(false);
            guard.getFleetData().addFleetMember(member);
            if (member.getCaptain() != null && !member.getCaptain().isDefault()) {
                guard.getFleetData().addOfficer(member.getCaptain());
            }
        }
        guard.getFleetData().sort();
        guard.forceSync();
        lookout.despawn(FleetDespawnReason.OTHER, null);
    }
}
