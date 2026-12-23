package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.ScrollPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.skills.link.TreeLinks;
import exiledsector.ui.refit.RefitFleetList;
import exiledsector.ui.util.BorderedPanel;
import exiledsector.ui.util.Rects;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

final class FleetShipList extends BaseCustomUIPanelPlugin {

    static final float ROW_GAP = 6f;
    static final float CARD_GAP = 12f;
    static final float SCROLLBAR_ROOM = 14f;
    static final float LINKED_CARD_GAP = 4f;
    static final int LINKED_CARD_ROWS = 2;
    static final float LOCKED_OPACITY = 0.35f;

    record Layout(float innerHeight, boolean scrolls, float scrollOffset) {
    }

    record ShipRow(FleetMemberAPI member, int rosterIndex, List<FleetMemberAPI> linkedShips) {
    }

    private final CustomPanelAPI hostPanel;
    private final float cardHeight;
    private final Consumer<FleetMemberAPI> picked;
    private final boolean shownShipPickable;
    private final List<ShipCardClickTarget> clickTargets = new ArrayList<>();
    private final List<UnusedPointsBadge> unusedPointsBadges = new ArrayList<>();
    private CustomPanelAPI listPanel;
    private PositionAPI listPosition;

    FleetShipList(CustomPanelAPI hostPanel, float cardHeight, Consumer<FleetMemberAPI> picked, boolean shownShipPickable) {
        this.hostPanel = hostPanel;
        this.cardHeight = cardHeight;
        this.picked = picked;
        this.shownShipPickable = shownShipPickable;
    }

    static Layout layout(int rowCount, int selectedRow, float cardHeight, float maxInnerHeight) {
        float rowsHeight = rowCount * cardHeight + Math.max(0, rowCount - 1) * ROW_GAP;
        boolean scrolls = rowsHeight > maxInnerHeight;
        float innerHeight = Math.min(rowsHeight, maxInnerHeight);
        if (!scrolls || selectedRow < 0) {
            return new Layout(innerHeight, scrolls, 0f);
        }
        float selectedCentre = selectedRow * (cardHeight + ROW_GAP) + cardHeight / 2f;
        float scrollOffset = Math.max(0f, Math.min(selectedCentre - innerHeight / 2f, rowsHeight - innerHeight));
        return new Layout(innerHeight, true, scrollOffset);
    }

    static List<ShipRow> rows(List<FleetMemberAPI> members, UnaryOperator<String> activeParentId) {
        Map<String, ShipRow> rowsByLeadId = new LinkedHashMap<>();
        for (int index = 0; index < members.size(); index++) {
            FleetMemberAPI member = members.get(index);
            if (!leadsItsOwnRow(member, members, activeParentId)) {
                continue;
            }
            rowsByLeadId.put(member.getId(), new ShipRow(member, index, new ArrayList<>()));
        }
        for (FleetMemberAPI member : members) {
            ShipRow parentRow = rowsByLeadId.get(activeParentId.apply(member.getId()));
            if (parentRow != null && !leadsItsOwnRow(member, members, activeParentId)) {
                parentRow.linkedShips().add(member);
            }
        }
        return List.copyOf(rowsByLeadId.values());
    }

    private static boolean leadsItsOwnRow(FleetMemberAPI member, List<FleetMemberAPI> members, UnaryOperator<String> activeParentId) {
        String parentId = activeParentId.apply(member.getId());
        return parentId == null || members.stream().noneMatch(candidate -> candidate.getId().equals(parentId));
    }

    static int rowOf(List<ShipRow> rows, int rosterIndex, List<FleetMemberAPI> members) {
        if (rosterIndex < 0 || rosterIndex >= members.size()) {
            return -1;
        }
        FleetMemberAPI member = members.get(rosterIndex);
        for (int row = 0; row < rows.size(); row++) {
            ShipRow shipRow = rows.get(row);
            if (shipRow.member() == member || shipRow.linkedShips().contains(member)) {
                return row;
            }
        }
        return -1;
    }

    static float linkedCardSize(float cardHeight) {
        return (cardHeight - LINKED_CARD_GAP * (LINKED_CARD_ROWS - 1)) / LINKED_CARD_ROWS;
    }

    static float rowWidth(float cardWidth, float cardHeight, int linkedShipCount) {
        if (linkedShipCount == 0) {
            return cardWidth;
        }
        int columns = (linkedShipCount + LINKED_CARD_ROWS - 1) / LINKED_CARD_ROWS;
        return cardWidth + CARD_GAP + columns * linkedCardSize(cardHeight) + (columns - 1) * LINKED_CARD_GAP;
    }

    boolean isOpen() {
        return listPanel != null;
    }

    boolean contains(float x, float y) {
        return listPosition != null && Rects.contains(listPosition, x, y);
    }

    boolean open(float left, float bottom, float maxHeight) {
        RefitFleetList.Roster roster = RefitFleetList.read();
        List<FleetMemberAPI> members = roster.members();
        if (isOpen() || members.isEmpty()) {
            return false;
        }
        List<ShipRow> rows = rows(members, TreeLinks::activeParentId);
        float outset = SkillTreeChrome.SHIP_CARD_FRAME_OUTSET;
        float cardWidth = SkillTreeRefitButton.SHIP_CARD_ICON_SIZE;
        float widestRow = cardWidth;
        for (ShipRow row : rows) {
            widestRow = Math.max(widestRow, rowWidth(cardWidth, cardHeight, row.linkedShips().size()));
        }
        Layout layout = layout(rows.size(), rowOf(rows, roster.selectedIndex(), members), cardHeight,
                Math.max(cardHeight, maxHeight - outset * 2f));
        float elementWidth = widestRow + (layout.scrolls() ? SCROLLBAR_ROOM : 0f);
        listPanel = Global.getSettings().createCustom(elementWidth + outset * 2f, layout.innerHeight() + outset * 2f, this);
        hostPanel.addComponent(listPanel).inBL(left, bottom);

        TooltipMakerAPI element = listPanel.createUIElement(elementWidth, layout.innerHeight(), layout.scrolls());
        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            ShipRow row = rows.get(rowIndex);
            element.addCustom(rowPanel(row, roster, widestRow, cardWidth), rowIndex == 0 ? 0f : ROW_GAP);
        }
        listPanel.addUIElement(element).inTL(outset, outset);
        ScrollPanelAPI scroller = element.getExternalScroller();
        if (scroller != null) {
            scroller.setYOffset(layout.scrollOffset());
        }
        PositionAPI visibleArea = scroller != null ? scroller.getPosition() : element.getPosition();
        for (ShipCardClickTarget clickTarget : clickTargets) {
            clickTarget.clipTo(visibleArea);
        }
        SkillTreeSounds.panelOpened();
        return true;
    }

    private CustomPanelAPI rowPanel(ShipRow row, RefitFleetList.Roster roster, float rowWidth, float cardWidth) {
        FleetMemberAPI member = row.member();
        boolean selected = row.rosterIndex() == roster.selectedIndex();
        boolean alreadyShown = !shownShipPickable && row.rosterIndex() == roster.shownIndex();
        CustomPanelAPI rowPanel = Global.getSettings().createCustom(rowWidth, cardHeight, null);
        ShipCardClickTarget clickTarget = new ShipCardClickTarget(() -> pick(member, alreadyShown), () -> true, selected);
        clickTargets.add(clickTarget);
        CustomPanelAPI cardPanel = ShipCardPanels.create(member, cardWidth, cardHeight, clickTarget, hostPanel);
        if (!SkillTreeRefitButton.treeOpen(member, member.getVariant())) {
            cardPanel.setOpacity(LOCKED_OPACITY);
        }
        rowPanel.addComponent(cardPanel).inTL(0f, 0f);
        UnusedPointsBadge badge = UnusedPointsBadge.forShip(member);
        if (badge != null) {
            unusedPointsBadges.add(badge);
            rowPanel.addComponent(Global.getSettings().createCustom(cardWidth, cardHeight, badge)).inTL(0f, 0f);
        }
        float linkedSize = linkedCardSize(cardHeight);
        for (int index = 0; index < row.linkedShips().size(); index++) {
            ShipCardClickTarget linkedTarget = new ShipCardClickTarget(() -> pick(member, alreadyShown), () -> true, false);
            clickTargets.add(linkedTarget);
            float linkedLeft = cardWidth + CARD_GAP + (index / LINKED_CARD_ROWS) * (linkedSize + LINKED_CARD_GAP);
            float linkedTop = (index % LINKED_CARD_ROWS) * (linkedSize + LINKED_CARD_GAP);
            rowPanel.addComponent(ShipCardPanels.create(row.linkedShips().get(index), linkedSize, linkedSize, linkedTarget, hostPanel))
                    .inTL(linkedLeft, linkedTop);
        }
        return rowPanel;
    }

    private void pick(FleetMemberAPI member, boolean alreadyShown) {
        close();
        if (!alreadyShown) {
            SkillTreeSounds.play("ui_button_pressed");
            picked.accept(member);
        }
    }

    void close() {
        if (listPanel == null) {
            return;
        }
        for (ShipCardClickTarget clickTarget : clickTargets) {
            clickTarget.hideTooltip();
        }
        clickTargets.clear();
        for (UnusedPointsBadge badge : unusedPointsBadges) {
            badge.dispose();
        }
        unusedPointsBadges.clear();
        hostPanel.removeComponent(listPanel);
        listPanel = null;
        listPosition = null;
    }

    @Override
    public void positionChanged(PositionAPI listPosition) {
        this.listPosition = listPosition;
    }

    @Override
    public void renderBelow(float alphaMult) {
        if (listPosition != null) {
            BorderedPanel.draw(listPosition, alphaMult);
        }
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        if (listPosition == null) {
            return;
        }
        for (InputEventAPI event : events) {
            if (event.isConsumed()) {
                continue;
            }
            boolean inside = Rects.contains(listPosition, event.getX(), event.getY());
            if (event.isMouseDownEvent() && !inside) {
                event.consume();
                close();
                return;
            }
            if ((event.isMouseDownEvent() || event.isMouseScrollEvent()) && inside) {
                event.consume();
            }
        }
    }
}
