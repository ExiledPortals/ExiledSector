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
            Tags.THEME_HIDDEN, Tags.SYSTEM_CUT_OFF_FROM_HYPER, Tags.SYSTEM_ABYSSAL, Tags.SYSTEM_ALREADY_USED_FOR_STORY);
    static final String THEME_TAG_PREFIX = "theme_";
    static final Set<String> VANILLA_THEME_TAGS = Set.of(Tags.THEME_INTERESTING, Tags.THEME_INTERESTING_MINOR, Tags.THEME_MISC, Tags.THEME_MISC_SKIP,
            Tags.THEME_RUINS, Tags.THEME_RUINS_MAIN, Tags.THEME_RUINS_SECONDARY, Tags.THEME_DERELICT, Tags.THEME_DERELICT_MOTHERSHIP,
            Tags.THEME_DERELICT_CRYOSLEEPER, Tags.THEME_DERELICT_SURVEY_SHIP, Tags.THEME_DERELICT_PROBES, Tags.THEME_UNSAFE, Tags.THEME_REMNANT,
            Tags.THEME_REMNANT_MAIN, Tags.THEME_REMNANT_SECONDARY, Tags.THEME_REMNANT_NO_FLEETS, Tags.THEME_REMNANT_DESTROYED,
            Tags.THEME_REMNANT_SUPPRESSED, Tags.THEME_REMNANT_RESURGENT);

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
        return !hasOtherModTheme(system) && !isInhabited(system);
    }

    static boolean hasOtherModTheme(StarSystemAPI system) {
        for (String tag : system.getTags()) {
            if (tag.startsWith(THEME_TAG_PREFIX) && !VANILLA_THEME_TAGS.contains(tag) && !EXCLUDED_TAGS.contains(tag)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isOffLimits(SectorEntityToken entity) {
        return entity.hasTag(Tags.NOT_RANDOM_MISSION_TARGET);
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
