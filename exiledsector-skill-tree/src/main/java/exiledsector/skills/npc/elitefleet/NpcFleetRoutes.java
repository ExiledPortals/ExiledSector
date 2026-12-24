package exiledsector.skills.npc.elitefleet;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.impl.campaign.fleets.RouteManager;
import com.fs.starfarer.api.impl.campaign.fleets.RouteManager.RouteData;
import exiledsector.ExiledSector;
import exiledsector.ui.refit.UiReflection;
import org.apache.log4j.Logger;

import java.util.List;

final class NpcFleetRoutes {

    private static final String ROUTES_FIELD = "routes";
    private static final Logger LOG = Logger.getLogger(NpcFleetRoutes.class);

    private NpcFleetRoutes() {
    }

    static Long seedOf(CampaignFleetAPI fleet) {
        SectorAPI sector = Global.getSector();
        Object manager = sector == null || sector.getMemoryWithoutUpdate() == null ? null : sector.getMemoryWithoutUpdate().get(RouteManager.KEY);
        if (!(manager instanceof RouteManager routeManager)) {
            return null;
        }
        for (Object route : routesOf(routeManager)) {
            if (route instanceof RouteData routeData && routeData.getActiveFleet() == fleet) {
                return routeData.getSeed();
            }
        }
        return null;
    }

    // a reflection failure must never stop a fleet from spawning, so any throwable falls back to the fleet's own id
    @SuppressWarnings("java:S1181")
    private static List<?> routesOf(RouteManager routeManager) {
        try {
            List<?> routes = UiReflection.fieldNamed(routeManager, ROUTES_FIELD, List.class);
            return routes == null ? List.of() : routes;
        } catch (Throwable e) {
            LOG.debug(ExiledSector.LOG_PREFIX + "Could not read the routes of the route manager", e);
            return List.of();
        }
    }
}
