package exiledsector.ui.bench;

import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.modifier.SlottedLine;
import exiledsector.items.modifier.SlottedRows;
import exiledsector.items.name.ItemName;
import exiledsector.ui.tooltip.TooltipTextSize;
import exiledsector.ui.VanillaText;

import java.util.List;

final class CraftingBenchDetails {

    private static final float CAPTION_TAG_GAP = 12f;
    private static final float SCROLLBAR_ROOM = 20f;

    private CraftingBenchDetails() {
    }

    static void write(TooltipMakerAPI element, Item loadedItem, BenchModeSupport support, boolean showsFlavour, boolean showsRollRanges,
                      float detailsWidth) {
        I18n.forGameText(() -> writeDetails(element, loadedItem, support, showsFlavour, showsRollRanges, detailsWidth));
    }

    private static void writeDetails(TooltipMakerAPI element, Item loadedItem, BenchModeSupport support, boolean showsFlavour, boolean showsRollRanges,
                                     float detailsWidth) {
        TooltipTextSize.applyBodyFont(element);
        if (loadedItem == null) {
            centred(VanillaText.plainPara(element, Translation.text(support.emptyKey()), 0f, Misc.getGrayColor()));
            return;
        }
        ItemName displayName = loadedItem.displayName();
        TooltipTextSize.applyNameFont(element);
        centred(VanillaText.plainPara(element, displayName.title(), 0f, displayName.rarity().color()));
        TooltipTextSize.applyBodyFont(element);
        if (displayName.baseName() != null) {
            centred(VanillaText.plainPara(element, displayName.baseName(), HoloPanel.LINE_PAD, Misc.getTextColor()));
        }
        StyledText flavour = showsFlavour ? support.flavourLine(loadedItem) : null;
        if (flavour != null) {
            centred(VanillaText.addPara(element, flavour, HoloPanel.LINE_PAD, Misc.getGrayColor()));
        }
        for (StyledText line : support.headerLines(loadedItem)) {
            centred(VanillaText.addPara(element, line, HoloPanel.LINE_PAD, Misc.getTextColor()));
        }
        float paraPad = HoloPanel.GAP * 2f;
        float linePad = paraPad;
        for (StyledText line : support.detailLines(loadedItem)) {
            centred(VanillaText.addPara(element, line, linePad, Misc.getTextColor()));
            linePad = HoloPanel.LINE_PAD;
        }
        if (showsRollRanges) {
            addSlottedSection(element, "item.tooltip.implicit", loadedItem.implicitSlottedLines(true), paraPad, detailsWidth);
            addSlottedSection(element, "item.tooltip.explicit", loadedItem.slottedEffectLines(true, null), paraPad, detailsWidth);
        } else {
            addSection(element, "item.tooltip.implicit", loadedItem.implicitSlottedLines(false), paraPad);
            addSection(element, "item.tooltip.explicit", loadedItem.slottedEffectLines(false, null), paraPad);
        }
    }

    static void centred(LabelAPI label) {
        if (label != null) {
            label.setAlignment(Alignment.MID);
        }
    }

    private static void addSection(TooltipMakerAPI element, String headingKey, List<SlottedLine> lines, float headingPad) {
        if (lines.isEmpty()) {
            return;
        }
        element.addSectionHeading(Translation.text(headingKey), Alignment.MID, headingPad);
        float linePad = HoloPanel.GAP;
        for (SlottedLine line : lines) {
            VanillaText.addPara(element, line.text(), linePad, Misc.getTextColor());
            addLineTooltip(element, line);
            linePad = HoloPanel.LINE_PAD;
        }
    }

    private static void addSlottedSection(TooltipMakerAPI element, String headingKey, List<SlottedLine> lines, float headingPad, float sectionWidth) {
        if (lines.isEmpty()) {
            return;
        }
        element.addSectionHeading(Translation.text(headingKey), Alignment.MID, headingPad);
        SlottedRows.Layout layout = new SlottedRows.Layout(sectionWidth - SCROLLBAR_ROOM, CAPTION_TAG_GAP, HoloPanel.GAP, TooltipTextSize::applyBodyFont);
        SlottedRows.add(element, lines, layout, HoloPanel.GAP, HoloPanel.LINE_PAD, line -> addLineTooltip(element, line));
    }

    private static void addLineTooltip(TooltipMakerAPI element, SlottedLine line) {
        if (!line.hasDetails()) {
            return;
        }
        element.addTooltipToPrevious(new GameTextTooltip(CraftingBenchPanel.itemTooltipWidth(), tooltip -> {
            TooltipTextSize.applyTitleFont(tooltip);
            TooltipTextSize.applyBodyFont(tooltip);
            float detailPad = 0f;
            if (line.detailTitle() != null) {
                tooltip.addTitle(line.detailTitle());
                detailPad = HoloPanel.GAP;
            }
            VanillaText.addLines(tooltip, line.details(), detailPad, Misc.getTextColor());
        }), TooltipMakerAPI.TooltipLocation.BELOW);
    }
}
