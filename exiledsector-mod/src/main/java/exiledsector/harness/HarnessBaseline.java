package exiledsector.harness;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.run.diagnostics.ChartCensus;
import exiledsector.items.ItemStore;
import exiledsector.items.starchart.StarChartStore;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class HarnessBaseline {

    private record MemberState(FleetMemberAPI member, ShipVariantAPI variant, float combatReadiness, float hullFraction) {
    }

    private final LocationAPI fleetLocation;
    private final float fleetX;
    private final float fleetY;
    private final boolean transponderOn;
    private final boolean campaignPaused;
    private final CargoAPI cargo;
    private final List<MemberState> members;
    private final List<PersistentSnapshot> persistentState;
    private final Map<String, ShipSkillData> shipRecords;
    private final ChartCensus census;
    private final SectorRoster roster;

    private HarnessBaseline(CampaignFleetAPI playerFleet, boolean campaignPaused, List<PersistentSnapshot> persistentState, ChartCensus census, SectorRoster roster) {
        this.fleetLocation = playerFleet.getContainingLocation();
        this.fleetX = playerFleet.getLocation().x;
        this.fleetY = playerFleet.getLocation().y;
        this.transponderOn = playerFleet.isTransponderOn();
        this.campaignPaused = campaignPaused;
        this.cargo = playerFleet.getCargo().createCopy();
        this.members = new ArrayList<>();
        for (FleetMemberAPI member : playerFleet.getFleetData().getMembersListCopy()) {
            members.add(new MemberState(member, member.getVariant().clone(), member.getRepairTracker().getCR(), member.getStatus().getHullFraction()));
        }
        this.persistentState = persistentState;
        this.shipRecords = copiesOf(ShipSkillDataManager.all());
        this.census = census;
        this.roster = roster;
    }

    private static Map<String, ShipSkillData> copiesOf(Map<String, ShipSkillData> records) {
        Map<String, ShipSkillData> copies = new LinkedHashMap<>();
        records.forEach((shipId, shipData) -> copies.put(shipId, shipData.fullCopy()));
        return copies;
    }

    static List<String> persistentKeys() {
        return List.of(AtlasState.PERSISTENT_KEY, ItemStore.dataKey(), StarChartStore.dataKey());
    }

    static HarnessBaseline capture(SectorAPI sector) throws Throwable {
        List<PersistentSnapshot> persistentState = new ArrayList<>();
        for (String key : persistentKeys()) {
            persistentState.add(PersistentSnapshot.of(sector.getPersistentData(), key));
        }
        return new HarnessBaseline(sector.getPlayerFleet(), sector.isPaused(), persistentState, ChartCensus.take(sector), SectorRoster.take(sector));
    }

    String describe() {
        return members.size() + " ships at " + fleetLocation.getName() + " (" + Math.round(fleetX) + ", " + Math.round(fleetY) + "), "
                + cargo.getStacksCopy().size() + " cargo stacks, the campaign " + (campaignPaused ? "paused" : "running") + ", persistent state " + persistentKeys();
    }

    void restore(SectorAPI sector) throws Throwable {
        CampaignFleetAPI playerFleet = sector.getPlayerFleet();
        sector.setPaused(campaignPaused);
        HarnessCampaign.movePlayerFleetTo(sector, fleetLocation, fleetX, fleetY);
        playerFleet.setVelocity(0f, 0f);
        playerFleet.setTransponderOn(transponderOn);
        restoreShipRecords();
        restoreMembers(playerFleet);
        playerFleet.getCargo().clear();
        playerFleet.getCargo().addAll(cargo.createCopy());
        Map<String, Object> persistentData = sector.getPersistentData();
        for (PersistentSnapshot snapshot : persistentState) {
            snapshot.restore(persistentData);
        }
        AtlasRuntime.invalidate();
    }

    private void restoreShipRecords() {
        for (String shipId : List.copyOf(ShipSkillDataManager.all().keySet())) {
            ShipSkillDataManager.remove(shipId);
        }
        copiesOf(shipRecords).forEach(ShipSkillDataManager::put);
    }

    private void restoreMembers(CampaignFleetAPI playerFleet) {
        List<FleetMemberAPI> baselineMembers = members.stream().map(MemberState::member).toList();
        for (FleetMemberAPI member : playerFleet.getFleetData().getMembersListCopy()) {
            if (!baselineMembers.contains(member)) {
                playerFleet.getFleetData().removeFleetMember(member);
            }
        }
        for (MemberState state : members) {
            if (!playerFleet.getFleetData().getMembersListCopy().contains(state.member())) {
                playerFleet.getFleetData().addFleetMember(state.member());
            }
            state.member().setVariant(state.variant().clone(), false, true);
            if (state.hullFraction() >= 1f) {
                state.member().getStatus().repairFully();
            } else {
                state.member().getStatus().setHullFraction(state.hullFraction());
            }
            state.member().getRepairTracker().setCR(state.combatReadiness());
        }
        playerFleet.getFleetData().setSyncNeeded();
        playerFleet.getFleetData().syncIfNeeded();
    }

    List<String> leaks(SectorAPI sector) {
        return ChartCensus.take(sector).changesSince(census);
    }

    List<String> arrivals(SectorAPI sector) {
        return SectorRoster.take(sector).arrivalsSince(roster);
    }
}
