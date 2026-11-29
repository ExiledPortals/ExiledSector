package exiledsector.charts.anomaly.sector;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import exiledsector.charts.ChartIds;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class SectorEligibility {

    static final Set<String> EXCLUDED_TAGS = Set.of(Tags.THEME_CORE, Tags.THEME_CORE_POPULATED, Tags.THEME_CORE_UNPOPULATED, Tags.THEME_SPECIAL,
            Tags.THEME_HIDDEN, Tags.SYSTEM_CUT_OFF_FROM_HYPER, Tags.SYSTEM_ABYSSAL);

    private SectorEligibility() {
    }

    public static List<StarSystemAPI> eligible(List<StarSystemAPI> systems) {
        return systems.stream().filter(SectorEligibility::isEligible).toList();
    }

    public static boolean isEligible(StarSystemAPI system) {
        if (system == null || !system.isProcgen() || ChartIds.isChartSystem(system) || system.getHyperspaceAnchor() == null) {
            return false;
        }
        for (String tag : EXCLUDED_TAGS) {
            if (system.hasTag(tag)) {
                return false;
            }
        }
        return !isInhabited(system);
    }

    static boolean isInhabited(StarSystemAPI system) {
        List<SectorEntityToken> holders = new ArrayList<>(system.getPlanets());
        holders.addAll(system.getCustomEntities());
        for (SectorEntityToken holder : holders) {
            MarketAPI market = holder.getMarket();
            if (market != null && !market.isPlanetConditionMarketOnly()) {
                return true;
            }
        }
        return false;
    }
}
