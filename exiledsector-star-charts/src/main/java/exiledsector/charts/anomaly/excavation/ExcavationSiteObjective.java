package exiledsector.charts.anomaly.excavation;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD.RaidDangerLevel;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.Translation;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.AnomalyState;
import exiledsector.charts.anomaly.ChartRaidObjective;
import exiledsector.charts.run.ChartRuns;
import exiledsector.ui.VanillaText;

import java.util.Random;
import java.util.function.DoubleSupplier;

public class ExcavationSiteObjective extends ChartRaidObjective {

    public static final String OBJECTIVE_ID = "exiledSector_excavationSite";
    static final float PARAGRAPH_PAD = 10f;

    private final ExcavationSite site;
    private final DoubleSupplier raidEffectiveness;

    public ExcavationSiteObjective(MarketAPI market, ExcavationSite site, RaidDangerLevel danger, DoubleSupplier raidEffectiveness) {
        super(market, OBJECTIVE_ID, danger);
        this.site = site;
        this.raidEffectiveness = raidEffectiveness;
    }

    @Override
    public String getName() {
        return Translation.gameText("chart.anomaly.excavation_sites.objective.name");
    }

    @Override
    protected void describe(TooltipMakerAPI tooltip) {
        VanillaText.plainPara(tooltip, Translation.gameText("chart.anomaly.excavation_sites.objective.tooltip"), 0f, Misc.getTextColor());
        VanillaText.addPara(tooltip, ExcavationSiteDialog.findsLine(), PARAGRAPH_PAD, Misc.getTextColor());
    }

    @Override
    protected CargoAPI take(Random random) {
        SectorEntityToken planet = getMarket() == null ? null : getMarket().getPrimaryEntity();
        AnomalyRun host = hostOf(planet);
        AnomalyState state = ExcavationStates.of(host);
        ExcavationSite current = host == null ? null : ExcavationStates.standingAt(state, site.planetId());
        if (current == null || !current.hasCollapsedShaft()) {
            return null;
        }
        float share = ExcavationRules.raidShare((float) raidEffectiveness.getAsDouble());
        CargoAPI cargo = ExcavationLoot.raidCargo(host, share, ExcavationDeliveries.lootPercent(planet), random);
        CargoAPI delivered = ExcavationDeliveries.takeCache(planet);
        if (delivered != null) {
            cargo.addAll(delivered);
        }
        ExcavationStates.clearShaft(state, current, ExcavationSite.Access.COLLAPSED);
        return cargo;
    }

    static AnomalyRun hostOf(SectorEntityToken planet) {
        AnomalyRun host = planet == null ? null : AnomalyRun.in(planet.getContainingLocation());
        return host != null ? host : AnomalyRun.of(ChartRuns.live(), null);
    }
}
