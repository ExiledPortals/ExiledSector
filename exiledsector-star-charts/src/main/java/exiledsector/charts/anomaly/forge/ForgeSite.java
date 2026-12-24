package exiledsector.charts.anomaly.forge;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import exiledsector.charts.anomaly.GuardedStation;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunEffects;
import exiledsector.ui.socket.BenchMode;

public enum ForgeSite {
    DERELICT_FORGE(DerelictForge.STATION, new BenchMode("graphics/exiledSector/ui/bench_derelict_forge.png", 165f, 88f, 58f, 42f), DerelictForge.COST_KEY),
    ABYSSAL_RESEARCH_COMPLEX(AbyssalResearchComplex.STATION, new BenchMode("graphics/exiledSector/ui/bench_abyssal_research_complex.png", 160f, 88f, 58f, 42f),
            null);

    private final GuardedStation station;
    private final BenchMode benchMode;
    private final String costKey;

    ForgeSite(GuardedStation station, BenchMode benchMode, String costKey) {
        this.station = station;
        this.benchMode = benchMode;
        this.costKey = costKey;
    }

    public String anomalyId() {
        return station.anomalyId();
    }

    GuardedStation station() {
        return station;
    }

    public BenchMode benchMode() {
        return benchMode;
    }

    public boolean holds(SectorEntityToken entity) {
        return station.holds(entity);
    }

    ChartRun liveRunFor(SectorEntityToken entity) {
        return station.liveRun(entity);
    }

    public String textKey(String suffix) {
        return station.textKey(suffix);
    }

    float costMult(ChartRun run) {
        return costKey == null ? 1f : ChartRunEffects.contextOf(run).anomalyMult(costKey);
    }

    public static ForgeSite of(SectorEntityToken entity) {
        for (ForgeSite site : values()) {
            if (site.holds(entity)) {
                return site;
            }
        }
        return null;
    }
}
