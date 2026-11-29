package exiledsector.charts.anomaly;

import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.loot.ChartLootContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunEffects;
import exiledsector.charts.run.ChartRuns;

import java.util.List;

public record AnomalyRun(ChartRun run, StarSystemAPI system) {

    public static AnomalyRun in(LocationAPI location) {
        ChartRun run = ChartRuns.liveIn(location);
        if (run != null && location instanceof StarSystemAPI system) {
            return new AnomalyRun(run, system);
        }
        return inSector(location);
    }

    public static AnomalyRun inSector(LocationAPI location) {
        return SectorAnomalyHost.isHost(location) && !ChartIds.isChartSystem(location) ? new AnomalyRun(null, (StarSystemAPI) location) : null;
    }

    public static AnomalyRun of(ChartRun run, LocationAPI location) {
        return run == null ? null : new AnomalyRun(run, location instanceof StarSystemAPI system ? system : null);
    }

    public static AnomalyRun live(SectorAPI sector) {
        ChartRun run = ChartRuns.live();
        StarSystemAPI system = run == null || sector == null ? null : sector.getStarSystem(run.systemId());
        return system == null ? null : new AnomalyRun(run, system);
    }

    public boolean inChart() {
        return run != null;
    }

    public String runId() {
        if (run != null) {
            return run.runId();
        }
        return system == null ? null : ChartIds.sectorHostId(system);
    }

    public int tier() {
        return run == null ? SectorAnomalyHost.TIER : run.tier();
    }

    public String contentFaction() {
        return run == null ? null : run.contentFaction();
    }

    public ChartGenContext context() {
        return ChartRunEffects.contextOf(run);
    }

    public ChartLootContext loot() {
        return run == null ? ChartLootContext.atTier(SectorAnomalyHost.TIER) : ChartLootContext.of(run);
    }

    public AnomalyState state(String anomalyId) {
        return run == null ? SectorAnomalyHost.state(system, anomalyId) : AnomalyState.of(run, anomalyId);
    }

    public List<String> anomalyIds() {
        return run == null ? SectorAnomalyHost.anomalyIds(system) : run.anomalyIds();
    }

    public boolean has(ChartAnomaly anomaly) {
        return anomalyIds().contains(anomaly.id());
    }

    public boolean holds(SectorEntityToken entity) {
        return entity != null && entity.getContainingLocation() == system && ChartIds.belongsToRun(entity, runId());
    }
}
