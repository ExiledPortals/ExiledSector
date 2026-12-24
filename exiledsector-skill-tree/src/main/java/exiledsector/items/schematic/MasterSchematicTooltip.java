package exiledsector.items.schematic;

import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemTooltip;
import exiledsector.ui.VanillaText;

import java.util.List;
import java.util.function.Supplier;

public final class MasterSchematicTooltip {

    private MasterSchematicTooltip() {
    }

    public static void write(TooltipMakerAPI tooltip, Supplier<List<StyledText>> footer) {
        ItemTooltip.writeFrame(tooltip, () -> {
            ItemTooltip.addTitle(tooltip, MasterSchematic.INSTANCE.displayName(), MasterSchematic.COLOR);
            VanillaText.addPara(tooltip, Translation.styled("masterSchematic.tooltip.body"), ItemTooltip.PAD, Misc.getTextColor());
            VanillaText.addPara(tooltip, Translation.styled("masterSchematic.tooltip.flavour"), ItemTooltip.PAD, Misc.getGrayColor());
            if (!MasterSchematic.required()) {
                VanillaText.addPara(tooltip, Translation.styled("masterSchematic.tooltip.notRequired"), ItemTooltip.PAD, Misc.getNegativeHighlightColor());
            }
        }, footer);
    }
}
