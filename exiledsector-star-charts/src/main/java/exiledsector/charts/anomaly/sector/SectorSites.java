package exiledsector.charts.anomaly.sector;

import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.SectorAnomalyHost;
import exiledsector.charts.generation.ChartGenContext;
import org.apache.log4j.Logger;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

public final class SectorSites {

    static final float JUMP_POINT_CLEARANCE = 2000f;
    static final float BODY_CLEARANCE = 400f;
    private static final Logger LOG = Logger.getLogger(SectorSites.class);

    private SectorSites() {
    }

    public static AnomalyContentSite siteIn(StarSystemAPI system, long seed) {
        return new AnomalyContentSite(system, ChartIds.sectorHostId(system), SectorAnomalyHost.TIER, null, ChartGenContext.none(), poisOf(system),
                null, spot -> isClear(system, spot.position()), salt -> new Random(seed ^ salt));
    }

    public static boolean place(StarSystemAPI system, String anomalyId, long seed, Consumer<AnomalyContentSite> placer) {
        AnomalyContentSite site = siteIn(system, seed);
        try {
            placer.accept(site);
        } catch (RuntimeException | LinkageError e) {
            site.rollBack();
            LOG.info("[ExiledSector] The " + anomalyId + " anomaly found no room in " + system.getId() + ": " + e.getMessage());
            return false;
        }
        if (site.placed().isEmpty() && !site.hasStagedStates()) {
            return false;
        }
        site.commitToSector(anomalyId);
        return true;
    }

    static List<SectorEntityToken> poisOf(StarSystemAPI system) {
        List<SectorEntityToken> pois = new ArrayList<>();
        for (PlanetAPI planet : system.getPlanets()) {
            if (!planet.isStar()) {
                pois.add(planet);
            }
        }
        for (SectorEntityToken entity : system.getCustomEntities()) {
            if (entity.hasTag(Tags.SALVAGEABLE)) {
                pois.add(entity);
            }
        }
        return pois;
    }

    static boolean isClear(StarSystemAPI system, Vector2f point) {
        if (point == null) {
            return false;
        }
        for (SectorEntityToken jumpPoint : system.getJumpPoints()) {
            if (distance(jumpPoint, point) < jumpPoint.getRadius() + JUMP_POINT_CLEARANCE) {
                return false;
            }
        }
        for (PlanetAPI planet : system.getPlanets()) {
            if (distance(planet, point) < planet.getRadius() + BODY_CLEARANCE) {
                return false;
            }
        }
        return true;
    }

    private static float distance(SectorEntityToken entity, Vector2f point) {
        Vector2f location = entity.getLocation();
        return location == null ? Float.MAX_VALUE : Vector2f.sub(location, point, new Vector2f()).length();
    }
}
