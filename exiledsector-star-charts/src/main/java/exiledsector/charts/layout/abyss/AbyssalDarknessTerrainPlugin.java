package exiledsector.charts.layout.abyss;

import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.charts.layout.SystemOverlayTerrain;

import java.awt.Color;

public class AbyssalDarknessTerrainPlugin extends SystemOverlayTerrain {

    public static final String TERRAIN_ID = "exiledSector_chart_abyssal_darkness";
    static final float VIGNETTE_ALPHA = 0.85f;
    static final float VIGNETTE_OVERHANG = 400f;
    static final float BACKGROUND_FADE_OUT_SECONDS = 1f;
    static final float MAP_INNER_HALO_ALPHA = 0.6f;
    static final float MAP_OUTER_HALO_ALPHA = 0.8f;

    public record Params(AbyssPalette palette) {
    }

    private Color darkColour;
    private float vignetteLevel;

    @Override
    public void init(String terrainId, SectorEntityToken entity, Object param) {
        super.init(terrainId, entity, param);
        if (param instanceof Params params) {
            darkColour = params.palette().darkColour();
            vignetteLevel = params.palette().vignette();
        }
    }

    @Override
    protected void advanceWhilePlayerInside(float amount, LocationAPI location) {
        if (darkColour != null) {
            location.getBackgroundColorShifter().shift(this, darkColour, 0f, BACKGROUND_FADE_OUT_SECONDS, 1f);
        }
    }

    @Override
    protected void renderOverlay(ViewportAPI viewport) {
        SpriteAPI vignette = darkColour == null ? null : AbyssArt.sprite(AbyssArt.VIGNETTE);
        if (vignette != null) {
            coverViewport(vignette, viewport, VIGNETTE_OVERHANG, Color.WHITE, VIGNETTE_ALPHA * vignetteLevel);
        }
    }

    @Override
    public void renderOnMap(float factor, float alphaMult) {
        SpriteAPI halo = AbyssArt.sprite(AbyssArt.HALO);
        if (halo == null || entity == null || entity.getContainingLocation() == null) {
            return;
        }
        for (CustomCampaignEntityAPI photosphere : entity.getContainingLocation().getCustomEntities()) {
            if (!(photosphere.getCustomPlugin() instanceof ChartPhotospherePlugin plugin) || plugin.colour() == null) {
                continue;
            }
            float x = photosphere.getLocation().x * factor;
            float y = photosphere.getLocation().y * factor;
            ChartPhotospherePlugin.drawAdditive(halo, x, y, ChartPhotospherePlugin.innerHaloSize(plugin.lightRadius()) * factor, plugin.colour(),
                    alphaMult * MAP_INNER_HALO_ALPHA * ChartPhotospherePlugin.INNER_HALO_ALPHA);
            ChartPhotospherePlugin.drawAdditive(halo, x, y, ChartPhotospherePlugin.outerHaloSize(plugin.lightRadius()) * factor, plugin.colour(),
                    alphaMult * MAP_OUTER_HALO_ALPHA * ChartPhotospherePlugin.OUTER_HALO_ALPHA);
        }
    }
}
