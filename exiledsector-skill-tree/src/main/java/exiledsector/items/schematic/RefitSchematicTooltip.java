package exiledsector.items.schematic;

import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemTooltip;
import exiledsector.items.hull.HullUpgradePoints;
import exiledsector.items.hull.ShipSection;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.ui.VanillaText;

import java.util.List;
import java.util.function.Supplier;

public final class RefitSchematicTooltip {

    private RefitSchematicTooltip() {
    }

    public static void write(TooltipMakerAPI tooltip, RefitSchematic schematic, Supplier<List<StyledText>> footer) {
        ItemTooltip.writeFrame(tooltip, schematic == null ? null : () -> {
            tooltip.addTitle(schematic.displayName(), schematic.color());
            VanillaText.addPara(tooltip, Translation.msg("schematic.tooltip.body")
                    .arg("points", schematic.points()).styled(), ItemTooltip.PAD, Misc.getTextColor());
            if (!SkillTreeSetting.enabled()) {
                VanillaText.addPara(tooltip, Translation.styled("skillTreeSchematic.tooltip.disabled"), ItemTooltip.PAD, Misc.getNegativeHighlightColor());
            } else if (!HullUpgradePoints.schematicsInUse()) {
                VanillaText.addPara(tooltip, Translation.styled("schematic.tooltip.chartMode"), ItemTooltip.PAD, Misc.getNegativeHighlightColor());
            }
        }, footer);
    }

    public static StyledText sectionLine(ShipSection section) {
        if (section.requirementTag() == null) {
            return StyledText.of(section.displayName());
        }
        return Translation.msg("framework.sectionNeeds").arg("type", section.displayName())
                .arg("requirement", requirementText(section.requirementTag())).styled();
    }

    public static String requirementText(String requirementTag) {
        return Translation.text("framework.requirement." + requirementTag);
    }
}
