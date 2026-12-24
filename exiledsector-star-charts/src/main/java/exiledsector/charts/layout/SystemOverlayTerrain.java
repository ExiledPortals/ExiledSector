package exiledsector.charts.layout;

import com.fs.starfarer.api.campaign.CampaignEngineLayers;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.impl.campaign.terrain.BaseTerrain;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.compat.FirstFailureLog;
import exiledsector.compat.Guarded;
import org.apache.log4j.Logger;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.EnumSet;

public abstract class SystemOverlayTerrain extends BaseTerrain {

    static final float RENDER_RANGE = 100000f;
    private static final EnumSet<CampaignEngineLayers> LAYERS = EnumSet.of(CampaignEngineLayers.ABOVE);
    private static final FirstFailureLog ADVANCE_FAILURES = FirstFailureLog.errors(Logger.getLogger(SystemOverlayTerrain.class));

    protected abstract void advanceWhilePlayerInside(float amount, LocationAPI location);

    protected abstract void renderOverlay(ViewportAPI viewport);

    @Override
    public final void advance(float amount) {
        LocationAPI location = entity == null ? null : entity.getContainingLocation();
        if (PlayerFleet.isIn(location)) {
            Guarded.run(this::advanceFailed, "update", () -> advanceWhilePlayerInside(amount, location));
        }
    }

    private void advanceFailed(String what, Throwable cause) {
        String failure = ExiledSector.LOG_PREFIX + "The " + getClass().getSimpleName() + " terrain failed to " + what;
        ADVANCE_FAILURES.reportThenDebug(getClass().getName(), failure + "; later failures of this terrain are logged at debug level", failure + " again",
                cause);
    }

    @Override
    public final void render(CampaignEngineLayers layer, ViewportAPI viewport) {
        if (layer == CampaignEngineLayers.ABOVE && PlayerFleet.isIn(entity.getContainingLocation())) {
            renderOverlay(viewport);
        }
    }

    protected static void coverViewport(SpriteAPI sprite, ViewportAPI viewport, float overhang, Color colour, float alpha) {
        sprite.setSize(viewport.getVisibleWidth() + overhang, viewport.getVisibleHeight() + overhang);
        sprite.setAngle(0f);
        sprite.setNormalBlend();
        sprite.setColor(colour);
        sprite.setAlphaMult(alpha * viewport.getAlphaMult());
        sprite.render(viewport.getLLX() - overhang / 2f, viewport.getLLY() - overhang / 2f);
    }

    @Override
    protected boolean shouldCheckFleetsToApplyEffect() {
        return false;
    }

    @Override
    public EnumSet<CampaignEngineLayers> getActiveLayers() {
        return LAYERS;
    }

    @Override
    public float getRenderRange() {
        return RENDER_RANGE;
    }

    @Override
    public boolean containsPoint(Vector2f point, float radius) {
        return false;
    }

    @Override
    public boolean hasTooltip() {
        return false;
    }
}
