package exiledsector.ui.socket;

import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.ui.VanillaText;

import java.util.function.Consumer;

public record GameTextTooltip(float tooltipWidth, Consumer<TooltipMakerAPI> writer) implements TooltipMakerAPI.TooltipCreator {

    public static GameTextTooltip plain(float tooltipWidth, String text) {
        return new GameTextTooltip(tooltipWidth, tooltip -> VanillaText.plainPara(tooltip, text, 0f, Misc.getTextColor()));
    }

    @Override
    public boolean isTooltipExpandable(Object tooltipParam) {
        return false;
    }

    @Override
    public float getTooltipWidth(Object tooltipParam) {
        return tooltipWidth;
    }

    @Override
    public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, Object tooltipParam) {
        I18n.forGameText(() -> writer.accept(tooltip));
    }
}
