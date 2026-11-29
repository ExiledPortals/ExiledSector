package exiledsector.charts.anomaly.sector;

import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import com.fs.starfarer.api.impl.campaign.ids.Tags;

import java.util.List;
import java.util.Set;

public final class SectorFeatures {

    public static final Set<String> RUIN_CONDITIONS = Set.of(Conditions.RUINS_SCATTERED, Conditions.RUINS_WIDESPREAD, Conditions.RUINS_EXTENSIVE,
            Conditions.RUINS_VAST);

    private SectorFeatures() {
    }

    public static int widespreadRuins(List<StarSystemAPI> systems) {
        int ruinCount = 0;
        for (StarSystemAPI system : systems) {
            for (PlanetAPI planet : system.getPlanets()) {
                MarketAPI market = planet.getMarket();
                if (market != null && market.hasCondition(Conditions.RUINS_WIDESPREAD)) {
                    ruinCount++;
                }
            }
        }
        return ruinCount;
    }

    public static int remnantSystems(List<StarSystemAPI> systems) {
        return (int) systems.stream().filter(system -> system.hasTag(Tags.THEME_REMNANT)).count();
    }

    public static int inactiveGates(List<StarSystemAPI> systems) {
        int gateCount = 0;
        for (StarSystemAPI system : systems) {
            for (SectorEntityToken entity : system.getCustomEntities()) {
                if (Entities.INACTIVE_GATE.equals(entity.getCustomEntityType())) {
                    gateCount++;
                }
            }
        }
        return gateCount;
    }

    public static boolean hasRuins(PlanetAPI planet) {
        MarketAPI market = planet.getMarket();
        if (market == null) {
            return false;
        }
        for (String condition : RUIN_CONDITIONS) {
            if (market.hasCondition(condition)) {
                return true;
            }
        }
        return false;
    }
}
