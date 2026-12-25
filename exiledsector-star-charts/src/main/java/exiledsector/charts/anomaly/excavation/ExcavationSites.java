package exiledsector.charts.anomaly.excavation;

import com.fs.starfarer.api.campaign.BattleCreationPlugin;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI.SurveyLevel;
import exiledsector.ExiledSector;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.ContentPlacer;
import exiledsector.charts.anomaly.settlingdust.SettlingDust;
import exiledsector.charts.anomaly.LayoutShaper;
import exiledsector.charts.anomaly.LootShaper;
import exiledsector.charts.anomaly.RunParticipant;
import exiledsector.charts.anomaly.StateFields;
import exiledsector.charts.loot.ChartFleetLedger;
import exiledsector.charts.loot.ChartFleetLoot;
import exiledsector.charts.loot.ChartLootContext;
import exiledsector.charts.loot.FleetClaim;
import exiledsector.loot.Loot;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class ExcavationSites implements LayoutShaper, ContentPlacer, RunParticipant, LootShaper {

    public static final String ANOMALY_ID = "excavation_sites";
    public static final String EXTRA_KEY = ChartModifier.CHART_EXTRA_EXCAVATION_SITES.anomalyTuningKey();
    public static final String LOOT_KEY = ChartModifier.CHART_EXCAVATION_LOOT_QUANTITY_PERCENT.anomalyTuningKey();
    public static final ExcavationSites INSTANCE = new ExcavationSites();
    static final long PLACEMENT_SALT = 0x45584341564154L;
    private static final Logger LOG = Logger.getLogger(ExcavationSites.class);

    private ExcavationSites() {
    }

    @Override
    public String id() {
        return ANOMALY_ID;
    }

    @Override
    public int minPlanets() {
        return ExcavationRules.MIN_PLANETS;
    }

    @Override
    public void generate(AnomalyContentSite site) {
        if (place(site).isEmpty()) {
            throw new IllegalStateException("no planet for an excavation site");
        }
    }

    static List<ExcavationSite> place(AnomalyContentSite site) {
        Random random = site.random(PLACEMENT_SALT);
        List<PlanetAPI> planets = new ArrayList<>(site.freePlanets(true).stream().filter(planet -> StateFields.fits(planet.getId())).toList());
        Collections.shuffle(planets, random);
        int count = Math.min(planets.size(), ExcavationRules.siteCount(random, site.context().anomalyCount(EXTRA_KEY)));
        ExcavationTuning tuning = ExcavationTuning.of(site.context());
        List<ExcavationSite> placed = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            ExcavationSite placedSite = new ExcavationSite(index, planets.get(index).getId(), ExcavationRules.access(random, tuning), random.nextLong(),
                    false);
            ExcavationStates.record(site.state(ANOMALY_ID), placedSite);
            site.claim(planets.get(index));
            placed.add(placedSite);
        }
        return placed;
    }

    static boolean fullySurveyed(SectorEntityToken planet) {
        return planet != null && planet.getMarket() != null && planet.getMarket().getSurveyLevel() == SurveyLevel.FULL;
    }

    @Override
    public BattleCreationPlugin battleFor(SectorEntityToken opponent) {
        if (!ExcavationEncounters.isExcavationBattle(opponent)) {
            return null;
        }
        LOG.info(ExiledSector.LOG_PREFIX + "Offering the cavern map for the shaft fight against " + opponent.getName());
        return new ExcavationBattleCreationPlugin();
    }

    @Override
    public Loot fleetLoot(FleetClaim claim, ChartLootContext loot, ChartFleetLoot.Battle battle, Random random) {
        return ExcavationLoot.fleetItems(claim.fleet(), loot, SettlingDust.stacks(ChartFleetLedger.liveRunOf(claim.fleet())), claim.mergedFleetShare(), random);
    }

    @Override
    public String intelText(AnomalyRun run) {
        List<StyledText> planets = new ArrayList<>();
        for (ExcavationSite site : ExcavationStates.standing(ExcavationStates.of(run))) {
            SectorEntityToken planet = run.system().getEntityById(site.planetId());
            if (fullySurveyed(planet)) {
                planets.add(StyledText.styled(planet.getName(), Style.HIGHLIGHT));
            }
        }
        if (planets.isEmpty()) {
            return null;
        }
        return I18n.forGameText(() -> Translation.msg("chart.anomaly.excavation_sites.intel").count(planets.size()).arg("planets", Translation.list(planets)).text());
    }
}
