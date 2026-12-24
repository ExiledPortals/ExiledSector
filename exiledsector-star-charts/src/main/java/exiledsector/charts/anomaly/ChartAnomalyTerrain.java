package exiledsector.charts.anomaly;

import com.fs.starfarer.api.impl.campaign.terrain.BaseTerrain;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ExiledSector;
import exiledsector.compat.FirstFailureLog;
import exiledsector.compat.Guarded;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.ui.VanillaText;
import org.apache.log4j.Logger;

public abstract class ChartAnomalyTerrain extends BaseTerrain {

    protected static final float TOOLTIP_PAD = 10f;
    private static final FirstFailureLog ADVANCE_FAILURES = FirstFailureLog.errors(Logger.getLogger(ChartAnomalyTerrain.class));

    protected abstract String nameKey();

    protected abstract void tooltipLines(TooltipMakerAPI tooltip);

    protected abstract void advanceLive(float amount);

    protected static void descriptionPara(TooltipMakerAPI tooltip, String key) {
        VanillaText.plainPara(tooltip, Translation.gameText(key), TOOLTIP_PAD, Misc.getTextColor());
    }

    protected boolean isGone() {
        return false;
    }

    @Override
    public void advance(float amount) {
        if (amount <= 0f || entity == null || entity.getContainingLocation() == null || isGone()) {
            return;
        }
        Guarded.run(this::advanceFailed, "update", () -> {
            super.advance(amount);
            advanceLive(amount);
        });
    }

    private void advanceFailed(String what, Throwable cause) {
        String failure = ExiledSector.LOG_PREFIX + "The " + getClass().getSimpleName() + " terrain failed to " + what;
        ADVANCE_FAILURES.reportThenDebug(getClass().getName(), failure + "; later failures of this terrain are logged at debug level", failure + " again",
                cause);
    }

    @Override
    protected boolean shouldCheckFleetsToApplyEffect() {
        return false;
    }

    @Override
    public String getEffectCategory() {
        return getTerrainId();
    }

    @Override
    public boolean hasTooltip() {
        return true;
    }

    @Override
    public boolean isTooltipExpandable() {
        return false;
    }

    @Override
    public void createTooltip(TooltipMakerAPI tooltip, boolean expanded) {
        I18n.forGameText(() -> {
            tooltip.addTitle(getTerrainName());
            tooltipLines(tooltip);
        });
    }

    @Override
    public String getTerrainName() {
        return Translation.gameText(nameKey());
    }

    @Override
    public String getNameForTooltip() {
        return getTerrainName();
    }
}
