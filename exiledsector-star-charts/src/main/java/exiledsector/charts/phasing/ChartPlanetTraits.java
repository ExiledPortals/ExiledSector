package exiledsector.charts.phasing;

import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.MarketConditionAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.Seeds;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.run.ChartRun;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ChartPlanetTraits {

    static final String SEEDED_MEMORY_KEY = "$exiledSector_phaseTraitsSeeded";
    static final String SEED_PREFIX = "chartPlanetTraits|";

    private ChartPlanetTraits() {
    }

    public static void seed(SectorAPI sector, ChartRun run, StarSystemAPI system) {
        seed(system, run, AtlasRuntime.regionOf(sector, run.atlasNode()));
    }

    static void seed(StarSystemAPI system, ChartRun run, String regionId) {
        List<PlanetAPI> planets = system.getPlanets().stream().filter(PhaseLock::isLockablePlanet).toList();
        List<String> planetIds = planets.stream().map(PlanetAPI::getId).toList();
        Map<String, List<String>> traitsByPlanet = PhasedPlanetTraits.assign(planetIds, run.tier(), regionId, run.anomalyIds(),
                Seeds.random(SEED_PREFIX + run.runId()));
        for (PlanetAPI planet : planets) {
            addHiddenConditions(planet.getMarket(), traitsByPlanet.getOrDefault(planet.getId(), List.of()));
        }
        system.getMemoryWithoutUpdate().set(SEEDED_MEMORY_KEY, true);
    }

    static void addHiddenConditions(MarketAPI market, List<String> conditionIds) {
        if (conditionIds.isEmpty()) {
            return;
        }
        for (String conditionId : conditionIds) {
            market.addCondition(conditionId);
        }
        for (MarketConditionAPI condition : market.getConditions()) {
            if (conditionIds.contains(condition.getId())) {
                condition.setSurveyed(false);
            }
        }
        market.reapplyConditions();
    }

    static boolean seededIn(StarSystemAPI system) {
        MemoryAPI memory = system == null ? null : system.getMemoryWithoutUpdate();
        return memory != null && memory.getBoolean(SEEDED_MEMORY_KEY);
    }

    static List<String> traitsOn(MarketAPI market) {
        List<String> traits = new ArrayList<>();
        for (MarketConditionAPI condition : market.getConditions()) {
            if (PhasedPlanetTraits.isTraitCondition(condition.getId()) && !traits.contains(condition.getId())) {
                traits.add(condition.getId());
            }
        }
        return traits;
    }
}
