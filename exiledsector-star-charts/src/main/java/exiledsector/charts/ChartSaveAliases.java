package exiledsector.charts;

import com.thoughtworks.xstream.XStream;
import exiledsector.charts.anomaly.breach.BreachCorePlugin;
import exiledsector.charts.anomaly.breach.BreachSupplyBuff;
import exiledsector.charts.anomaly.breach.BreachTerrainPlugin;
import exiledsector.charts.anomaly.breach.EventHorizonTerrainPlugin;
import exiledsector.charts.anomaly.convoy.ConvoyIntel;
import exiledsector.charts.anomaly.convoy.ConvoyScript;
import exiledsector.charts.anomaly.convoy.ConvoyState;
import exiledsector.charts.anomaly.convoy.ConvoyStep;
import exiledsector.charts.anomaly.debris.AnomalousDebrisTerrainPlugin;
import exiledsector.charts.anomaly.forge.ConcordForgePlugin;
import exiledsector.charts.anomaly.holdouts.HoldoutRestraint;
import exiledsector.charts.anomaly.relay.RelayLogIntel;
import exiledsector.charts.anomaly.listeningpost.ListeningPostPlugin;
import exiledsector.charts.anomaly.listeningpost.PicketStation;
import exiledsector.charts.anomaly.listeningpost.PostScript;
import exiledsector.charts.anomaly.landmark.MothershipFleetManager;
import exiledsector.charts.anomaly.landmark.NexusFleetManager;
import exiledsector.charts.anomaly.landmark.StationLaunches;
import exiledsector.charts.anomaly.abyssstorm.AbyssalStormTerrainPlugin;
import exiledsector.charts.anomaly.abyssstorm.StormCycle;
import exiledsector.charts.anomaly.stellarflares.FlareTempo;
import exiledsector.charts.anomaly.stormfront.StormFrontTerrainPlugin;
import exiledsector.charts.layout.ChartCoronaTerrainPlugin;
import exiledsector.charts.layout.ChartPulsarBeamTerrainPlugin;
import exiledsector.charts.layout.abyss.AbyssalDarknessTerrainPlugin;
import exiledsector.charts.layout.abyss.AbyssalFogTerrainPlugin;
import exiledsector.charts.layout.abyss.ChartPhotospherePlugin;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.objective.ChartObjectiveIntel;
import exiledsector.charts.objective.VengeanceScript;
import exiledsector.charts.phasing.PhaseDisplacementGate;
import exiledsector.charts.phasing.PhaseDisplacementIntel;
import exiledsector.charts.phasing.PhaseGateEntityPlugin;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunState;
import exiledsector.charts.wormhole.ChartWormholePlugin;
import exiledsector.charts.wormhole.MobileGatewayAbility;
import exiledsector.charts.wormhole.WormholeGateway;
import exiledsector.items.starchart.StarChart;
import exiledsector.ui.atlas.AtlasAbility;

import java.util.Map;

public final class ChartSaveAliases {

    static final Map<String, Class<?>> ALIASES = Map.ofEntries(
            Map.entry("exiledSector.ChartRun", ChartRun.class),
            Map.entry("exiledSector.ChartRunState", ChartRunState.class),
            Map.entry("exiledSector.ChartWormholePlugin", ChartWormholePlugin.class),
            Map.entry("exiledSector.ChartObjectiveIntel", ChartObjectiveIntel.class),
            Map.entry("exiledSector.VengeanceScript", VengeanceScript.class),
            Map.entry("exiledSector.WormholeGateway", WormholeGateway.class),
            Map.entry("exiledSector.AtlasAbility", AtlasAbility.class),
            Map.entry("exiledSector.BreachTerrainPlugin", BreachTerrainPlugin.class),
            Map.entry("exiledSector.BreachCorePlugin", BreachCorePlugin.class),
            Map.entry("exiledSector.BreachSupplyBuff", BreachSupplyBuff.class),
            Map.entry("exiledSector.EventHorizonTerrainPlugin", EventHorizonTerrainPlugin.class),
            Map.entry("exiledSector.AtlasState", AtlasState.class),
            Map.entry("exiledSector.ConvoyScript", ConvoyScript.class),
            Map.entry("exiledSector.ConvoyState", ConvoyState.class),
            Map.entry("exiledSector.ConvoyPhase", ConvoyState.Phase.class),
            Map.entry("exiledSector.ConvoyStep", ConvoyStep.class),
            Map.entry("exiledSector.ConvoyStepKind", ConvoyStep.Kind.class),
            Map.entry("exiledSector.ConvoyIntel", ConvoyIntel.class),
            Map.entry("exiledSector.RelayLogIntel", RelayLogIntel.class),
            Map.entry("exiledSector.AnomalousDebrisTerrainPlugin", AnomalousDebrisTerrainPlugin.class),
            Map.entry("exiledSector.StormFrontTerrainPlugin", StormFrontTerrainPlugin.class),
            Map.entry("exiledSector.AbyssalStormTerrainPlugin", AbyssalStormTerrainPlugin.class),
            Map.entry("exiledSector.AbyssalStormCycle", StormCycle.class),
            Map.entry("exiledSector.ChartPhotospherePlugin", ChartPhotospherePlugin.class),
            Map.entry("exiledSector.AbyssalFogTerrainPlugin", AbyssalFogTerrainPlugin.class),
            Map.entry("exiledSector.AbyssalDarknessTerrainPlugin", AbyssalDarknessTerrainPlugin.class),
            Map.entry("exiledSector.ChartCoronaTerrainPlugin", ChartCoronaTerrainPlugin.class),
            Map.entry("exiledSector.ChartPulsarBeamTerrainPlugin", ChartPulsarBeamTerrainPlugin.class),
            Map.entry("exiledSector.ListeningPostPlugin", ListeningPostPlugin.class),
            Map.entry("exiledSector.ConcordForgePlugin", ConcordForgePlugin.class),
            Map.entry("exiledSector.PostScript", PostScript.class),
            Map.entry("exiledSector.HoldoutRestraint", HoldoutRestraint.class),
            Map.entry("exiledSector.PicketStation", PicketStation.class),
            Map.entry("exiledSector.MobileGatewayAbility", MobileGatewayAbility.class),
            Map.entry("exiledSector.MothershipFleetManager", MothershipFleetManager.class),
            Map.entry("exiledSector.NexusFleetManager", NexusFleetManager.class),
            Map.entry("exiledSector.StationLaunches", StationLaunches.class),
            Map.entry("exiledSector.PhaseDisplacementGate", PhaseDisplacementGate.class),
            Map.entry("exiledSector.PhaseDisplacementIntel", PhaseDisplacementIntel.class),
            Map.entry("exiledSector.PhaseGateEntityPlugin", PhaseGateEntityPlugin.class),
            Map.entry("exiledSector.FlareTempo", FlareTempo.class));

    private ChartSaveAliases() {
    }

    public static void register(XStream xstream) {
        ALIASES.forEach(xstream::alias);
        xstream.aliasField("quality", StarChart.class, "quantity");
    }
}
