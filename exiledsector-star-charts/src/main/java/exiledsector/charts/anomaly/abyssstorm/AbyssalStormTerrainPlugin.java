package exiledsector.charts.anomaly.abyssstorm;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.fleet.MutableFleetStatsAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.i18n.Translation;
import exiledsector.charts.anomaly.AnomalyTerrains;
import exiledsector.charts.layout.SystemOverlayTerrain;
import exiledsector.charts.layout.abyss.AbyssArt;
import exiledsector.charts.layout.abyss.AbyssalFogTerrainPlugin;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.List;
import java.util.Random;

public class AbyssalStormTerrainPlugin extends SystemOverlayTerrain {

    public static final String TERRAIN_ID = "exiledSector_chart_abyssal_storm";
    static final String MOD_ID = "exiledSector_abyssalStorm";
    static final String THUNDER_SOUND = "terrain_hyperspace_lightning";
    static final float DETECTED_RANGE_MULT_PER_BRIGHTNESS = 1.5f;
    static final float DETECTED_RANGE_FLAT_PER_BRIGHTNESS = 150f;
    static final float MOD_DAYS = 0.1f;
    static final float APPLY_INTERVAL_SECONDS = 0.25f;
    static final float FLASH_OVERHANG = 200f;
    static final float TINTED_FLASH_ALPHA = 0.175f;
    static final float WHITE_FLASH_ALPHA = 0.05f;
    static final Color WHITE_FLASH = new Color(255, 220, 220);

    public record Params(Color colour) {
    }

    private Color colour;
    private StormCycle cycle;
    private transient Random random;
    private transient float sinceApplied;
    private transient List<AbyssalFogTerrainPlugin> fogTerrains;
    private transient String exposedDescription;

    @Override
    public void init(String terrainId, SectorEntityToken entity, Object param) {
        super.init(terrainId, entity, param);
        colour = param instanceof Params params && params.colour() != null ? params.colour() : Color.WHITE;
    }

    private Random random() {
        if (random == null) {
            random = new Random();
        }
        return random;
    }

    @Override
    protected void advanceWhilePlayerInside(float amount, LocationAPI location) {
        if (cycle == null) {
            cycle = new StormCycle(random());
        }
        cycle.advance(amount, random());
        if (cycle.struckThisFrame()) {
            Global.getSoundPlayer().playSound(THUNDER_SOUND, 1f, 1f, Global.getSector().getPlayerFleet().getLocation(), new Vector2f());
        }
        sinceApplied += amount;
        if (sinceApplied >= APPLY_INTERVAL_SECONDS && cycle.brightness() > 0f) {
            sinceApplied = 0f;
            expose(location, cycle.brightness());
        }
    }

    void expose(LocationAPI location, float brightness) {
        if (fogTerrains == null) {
            fogTerrains = AnomalyTerrains.in(location, AbyssalFogTerrainPlugin.class);
            exposedDescription = Translation.gameText("chart.anomaly.abyssal_storm.detected");
        }
        for (CampaignFleetAPI fleet : location.getFleets()) {
            if (AnomalyTerrains.holding(fleet, fogTerrains) != null) {
                continue;
            }
            MutableFleetStatsAPI stats = fleet.getStats();
            stats.addTemporaryModMult(MOD_DAYS, MOD_ID, exposedDescription, detectedRangeMult(brightness), stats.getDetectedRangeMod());
            stats.addTemporaryModFlat(MOD_DAYS, MOD_ID, exposedDescription, DETECTED_RANGE_FLAT_PER_BRIGHTNESS * brightness, stats.getDetectedRangeMod());
        }
    }

    static float detectedRangeMult(float brightness) {
        return 1f + DETECTED_RANGE_MULT_PER_BRIGHTNESS * brightness;
    }

    @Override
    protected void renderOverlay(ViewportAPI viewport) {
        SpriteAPI thunder = cycle == null || cycle.brightness() <= 0f ? null : AbyssArt.thunder();
        if (thunder != null) {
            coverViewport(thunder, viewport, FLASH_OVERHANG, colour, TINTED_FLASH_ALPHA * cycle.brightness());
            coverViewport(thunder, viewport, FLASH_OVERHANG, WHITE_FLASH, WHITE_FLASH_ALPHA * cycle.brightness());
        }
    }
}
