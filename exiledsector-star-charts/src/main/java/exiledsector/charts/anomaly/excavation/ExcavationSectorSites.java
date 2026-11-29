package exiledsector.charts.anomaly.excavation;

import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.SectorAnomalyHost;
import exiledsector.charts.anomaly.StateFields;
import exiledsector.charts.anomaly.sector.SectorAnomaly;
import exiledsector.charts.anomaly.sector.SectorEligibility;
import exiledsector.charts.anomaly.sector.SectorFeatures;
import exiledsector.charts.anomaly.sector.SectorSites;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class ExcavationSectorSites implements SectorAnomaly {

    public static final ExcavationSectorSites INSTANCE = new ExcavationSectorSites();
    static final long SITE_SALT = 0x5345435445584cL;

    private ExcavationSectorSites() {
    }

    @Override
    public String anomalyId() {
        return ExcavationSites.ANOMALY_ID;
    }

    @Override
    public int featureCount(List<StarSystemAPI> systems) {
        return SectorFeatures.widespreadRuins(systems);
    }

    @Override
    public int capacity(List<StarSystemAPI> available) {
        return available.stream().mapToInt(system -> candidates(system).size()).sum();
    }

    @Override
    public List<StarSystemAPI> place(List<StarSystemAPI> available, int count, Random random) {
        Map<PlanetAPI, StarSystemAPI> systemOfPlanet = new IdentityHashMap<>();
        List<PlanetAPI> ruined = new ArrayList<>();
        List<PlanetAPI> plain = new ArrayList<>();
        for (StarSystemAPI system : available) {
            for (PlanetAPI planet : candidates(system)) {
                systemOfPlanet.put(planet, system);
                (SectorFeatures.hasRuins(planet) ? ruined : plain).add(planet);
            }
        }
        Collections.shuffle(ruined, random);
        Collections.shuffle(plain, random);
        Map<StarSystemAPI, List<PlanetAPI>> chosenBySystem = new LinkedHashMap<>();
        for (PlanetAPI planet : choose(ruined, plain, count)) {
            chosenBySystem.computeIfAbsent(systemOfPlanet.get(planet), system -> new ArrayList<>()).add(planet);
        }
        List<StarSystemAPI> hosts = new ArrayList<>();
        for (Map.Entry<StarSystemAPI, List<PlanetAPI>> chosen : chosenBySystem.entrySet()) {
            List<PlanetAPI> planets = chosen.getValue();
            if (SectorSites.place(chosen.getKey(), anomalyId(), random.nextLong(), site -> record(site, planets))) {
                hosts.add(chosen.getKey());
            }
        }
        return hosts;
    }

    static List<PlanetAPI> candidates(StarSystemAPI system) {
        List<PlanetAPI> worlds = system.getPlanets().stream()
                .filter(planet -> !planet.isStar() && planet.getMarket() != null && !SectorEligibility.isOffLimits(planet) && StateFields.fits(planet.getId()))
                .toList();
        List<PlanetAPI> solid = worlds.stream().filter(planet -> !planet.isGasGiant()).toList();
        return solid.isEmpty() ? worlds : solid;
    }

    static List<PlanetAPI> choose(List<PlanetAPI> ruined, List<PlanetAPI> plain, int count) {
        int plainCount = Math.min(plain.size(), count - Math.min(ruined.size(), count / 2));
        int ruinedCount = Math.min(ruined.size(), count - plainCount);
        List<PlanetAPI> chosen = new ArrayList<>(ruined.subList(0, ruinedCount));
        chosen.addAll(plain.subList(0, plainCount));
        return chosen;
    }

    static void record(AnomalyContentSite site, List<PlanetAPI> planets) {
        Random random = site.random(SITE_SALT);
        ExcavationTuning tuning = ExcavationTuning.of(site.context());
        for (int index = 0; index < planets.size(); index++) {
            PlanetAPI planet = planets.get(index);
            ExcavationStates.record(site.state(ExcavationSites.ANOMALY_ID),
                    new ExcavationSite(index, planet.getId(), ExcavationRules.access(random, tuning), random.nextLong(), false));
            site.claim(planet);
        }
    }

    @Override
    public void clearFrom(StarSystemAPI system) {
        for (ExcavationSite site : ExcavationStates.all(SectorAnomalyHost.state(system, ExcavationSites.ANOMALY_ID))) {
            SectorEntityToken planet = system.getEntityById(site.planetId());
            if (planet != null) {
                ExcavationFleets.forget(planet);
            }
        }
    }
}
