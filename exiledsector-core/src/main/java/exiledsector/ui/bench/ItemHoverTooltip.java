package exiledsector.ui.bench;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.i18n.I18n;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.ItemTooltip;
import exiledsector.ui.tooltip.TooltipExpansion;
import exiledsector.ui.util.FramedPanelPlugin;
import exiledsector.ui.codex.ItemCodexLink;
import org.lwjgl.input.Keyboard;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class ItemHoverTooltip {

    public enum Placement {BESIDE, BELOW, CURSOR}

    private static final float PAD = 10f;
    private static final float GAP = 6f;
    private static final float CURSOR_OFFSET = 16f;

    private final CustomPanelAPI hostPanel;
    private CustomPanelAPI shownPanel;
    private Object shownKey;
    private float shownWidth;
    private BiConsumer<TooltipMakerAPI, Boolean> shownWriter;
    private PositionAPI shownAnchor;
    private Placement shownPlacement;
    private float shownInnerPad;
    private boolean shownExpanded;
    private String shownCodexDefinitionId;
    private Color shownEdgeTint;

    public ItemHoverTooltip(CustomPanelAPI hostPanel) {
        this.hostPanel = hostPanel;
    }

    public boolean isShowing(Object key) {
        return shownPanel != null && shownKey == key;
    }

    public void show(Object key, Item item, Function<Boolean, List<StyledText>> footer, PositionAPI anchor) {
        show(key, item, null, footer, anchor);
    }

    public void show(Object key, Item item, HullSize hullSize, Function<Boolean, List<StyledText>> footer, PositionAPI anchor) {
        String definitionId = item == null ? null : item.definitionId();
        boolean codexLinked = ItemCodexLink.existingEntryId(definitionId) != null && !Global.getSettings().isShowingCodex();
        String codexDefinitionId = codexLinked ? definitionId : null;
        show(key, ItemTooltip.width(), (element, expanded) -> ItemTooltip.write(element, item, hullSize,
                        () -> footerLines(footer.apply(expanded), codexLinked && expanded), expanded),
                anchor, Placement.BESIDE, PAD, codexDefinitionId, item == null ? null : item.tooltipBorderColor());
    }

    private static List<StyledText> footerLines(List<StyledText> footerLines, boolean showCodexHint) {
        if (!showCodexHint) {
            return footerLines;
        }
        List<StyledText> lines = new ArrayList<>(footerLines);
        lines.add(Translation.styled("socketable.tooltip.codexHint"));
        return lines;
    }

    public void show(Object key, float tooltipWidth, BiConsumer<TooltipMakerAPI, Boolean> writer, PositionAPI anchor) {
        show(key, tooltipWidth, writer, anchor, Placement.BESIDE, PAD, null, null);
    }

    public void show(Object key, float tooltipWidth, BiConsumer<TooltipMakerAPI, Boolean> writer, PositionAPI anchor, Placement placement,
                     float innerPad) {
        show(key, tooltipWidth, writer, anchor, placement, innerPad, null, null);
    }

    private void show(Object key, float tooltipWidth, BiConsumer<TooltipMakerAPI, Boolean> writer, PositionAPI anchor, Placement placement,
                      float innerPad, String codexDefinitionId, Color edgeTint) {
        hide();
        boolean expanded = TooltipExpansion.isExpandedOrHeld();
        FramedPanelPlugin panelPlugin = FramedPanelPlugin.forHoverTooltip().withEdgeTint(edgeTint);
        if (codexDefinitionId != null) {
            panelPlugin.onKeyDown(Keyboard.KEY_F2, () -> ItemCodexLink.open(codexDefinitionId));
        }
        CustomPanelAPI tooltipPanel = Global.getSettings().createCustom(tooltipWidth, anchor.getHeight(), panelPlugin);
        TooltipMakerAPI element = tooltipPanel.createUIElement(tooltipWidth - innerPad * 2f, 0f, false);
        I18n.forGameText(() -> writer.accept(element, expanded));
        float contentHeight = element.getHeightSoFar();
        element.getPosition().setSize(tooltipWidth - innerPad * 2f, contentHeight);
        float tooltipHeight = contentHeight + innerPad * 2f;
        tooltipPanel.getPosition().setSize(tooltipWidth, tooltipHeight);
        tooltipPanel.addUIElement(element).inTL(innerPad, innerPad);
        PositionAPI hostPosition = hostPanel.getPosition();
        float hostWidth = hostPosition.getWidth();
        float hostHeight = hostPosition.getHeight();
        float anchorLeft = anchor.getX() - hostPosition.getX();
        float anchorTop = hostPosition.getY() + hostHeight - (anchor.getY() + anchor.getHeight());
        float tooltipLeft;
        float tooltipTop;
        if (placement == Placement.CURSOR) {
            float mouseLeft = Global.getSettings().getMouseX() - hostPosition.getX();
            float mouseTop = hostPosition.getY() + hostHeight - Global.getSettings().getMouseY();
            boolean fitsRight = mouseLeft + CURSOR_OFFSET + tooltipWidth <= hostWidth;
            tooltipLeft = Math.max(0f, fitsRight ? mouseLeft + CURSOR_OFFSET : mouseLeft - CURSOR_OFFSET - tooltipWidth);
            tooltipTop = mouseTop + CURSOR_OFFSET;
        } else if (placement == Placement.BELOW) {
            tooltipLeft = Math.max(0f, Math.min(anchorLeft, hostWidth - tooltipWidth));
            tooltipTop = anchorTop + anchor.getHeight() + GAP;
        } else if (anchorLeft + anchor.getWidth() + GAP + tooltipWidth <= hostWidth) {
            tooltipLeft = anchorLeft + anchor.getWidth() + GAP;
            tooltipTop = anchorTop;
        } else if (anchorLeft - GAP - tooltipWidth >= 0f) {
            tooltipLeft = anchorLeft - GAP - tooltipWidth;
            tooltipTop = anchorTop;
        } else {
            tooltipLeft = Math.max(0f, Math.min(anchorLeft, hostWidth - tooltipWidth));
            float belowTop = anchorTop + anchor.getHeight() + GAP;
            tooltipTop = belowTop + tooltipHeight <= hostHeight ? belowTop : anchorTop - GAP - tooltipHeight;
        }
        tooltipTop = Math.max(0f, Math.min(tooltipTop, hostHeight - tooltipHeight));
        hostPanel.addComponent(tooltipPanel).inTL(tooltipLeft, tooltipTop);
        shownPanel = tooltipPanel;
        shownKey = key;
        shownWidth = tooltipWidth;
        shownWriter = writer;
        shownAnchor = anchor;
        shownPlacement = placement;
        shownInnerPad = innerPad;
        shownExpanded = expanded;
        shownCodexDefinitionId = codexDefinitionId;
        shownEdgeTint = edgeTint;
    }

    public void refreshIfExpansionChanged() {
        if (shownPanel != null && shownExpanded != TooltipExpansion.isExpandedOrHeld()) {
            show(shownKey, shownWidth, shownWriter, shownAnchor, shownPlacement, shownInnerPad, shownCodexDefinitionId, shownEdgeTint);
        }
    }

    public void hideIfShowing(Object key) {
        if (isShowing(key)) {
            hide();
        }
    }

    public void hide() {
        if (shownPanel != null) {
            hostPanel.removeComponent(shownPanel);
        }
        shownPanel = null;
        shownKey = null;
        shownWriter = null;
        shownAnchor = null;
        shownPlacement = null;
        shownCodexDefinitionId = null;
        shownEdgeTint = null;
    }
}
