package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.ScrollPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.skills.link.TreeLinks;
import exiledsector.ui.refit.RefitFleetList;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

final class FleetShipList extends ShipPopupList {

    static final float CARD_GAP = 12f;
    static final float LINKED_CARD_GAP = 4f;
    static final int LINKED_CARD_ROWS = 2;
    static final float LOCKED_OPACITY = 0.35f;

    record ShipRow(FleetMemberAPI member, int rosterIndex, List<FleetMemberAPI> linkedShips) {
    }

    private final float cardHeight;
    private final Consumer<FleetMemberAPI> picked;
    private final boolean shownShipPickable;
    private final List<UnusedPointsBadge> unusedPointsBadges = new ArrayList<>();

    FleetShipList(CustomPanelAPI hostPanel, float cardHeight, Consumer<FleetMemberAPI> picked, boolean shownShipPickable) {
        super(hostPanel);
        this.cardHeight = cardHeight;
        this.picked = picked;
        this.shownShipPickable = shownShipPickable;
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
        CustomPanelAPI listPanel = showListPanel(elementWidth + outset * 2f, layout.innerHeight() + outset * 2f, left, bottom);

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
        clipClickTargetsTo(element);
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

    @Override
    void close() {
        if (!isOpen()) {
            return;
        }
        for (UnusedPointsBadge badge : unusedPointsBadges) {
            badge.dispose();
        }
        unusedPointsBadges.clear();
        super.close();
    }
}
