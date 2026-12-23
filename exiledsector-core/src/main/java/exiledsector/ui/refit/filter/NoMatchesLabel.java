package exiledsector.ui.refit.filter;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;

final class NoMatchesLabel {

    private NoMatchesLabel() {
    }

    static CustomPanelAPI create(float labelWidth, float labelHeight) {
        CustomPanelAPI labelPanel = Global.getSettings().createCustom(labelWidth, labelHeight, null);
        TooltipMakerAPI labelText = labelPanel.createUIElement(labelWidth, labelHeight, false);
        I18n.forGameText(() -> {
            LabelAPI message = labelText.addPara(Translation.text("pickerFilters.noMatches"), Misc.getGrayColor(), 0f);
            message.setAlignment(Alignment.MID);
            float textTop = Math.max(0f, (labelHeight - message.getPosition().getHeight()) / 2f);
            message.getPosition().inTL(0f, textTop);
        });
        labelPanel.addUIElement(labelText).inTL(0f, 0f);
        return labelPanel;
    }
}
