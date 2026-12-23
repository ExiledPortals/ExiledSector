package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.custody.SocketCustody;
import exiledsector.skills.link.HullTypes;
import exiledsector.skills.link.TreeLinkRules;
import exiledsector.skills.link.TreeLinks;
import exiledsector.ui.util.BorderedPanel;
import exiledsector.ui.util.Rects;

import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class LinkedTreesList extends BaseCustomUIPanelPlugin {

    static final float ROW_GAP = 6f;
    private static final float CARD_SIZE = 64f;
    private static final float TEXT_GAP = 10f;
    private static final float TEXT_WIDTH = 330f;
    private static final float ROW_WIDTH = CARD_SIZE + TEXT_GAP + TEXT_WIDTH;
    private static final float HEADER_HEIGHT = 44f;
    private static final float SCROLLBAR_ROOM = 14f;
    private static final float LINE_PAD = 3f;
    private static final float BLOCKED_ROW_OPACITY = 0.6f;

    record Candidate(FleetMemberAPI member, boolean linked, TreeLinkRules.LinkBlock block, int cost, int heldBackCount) {
    }

    private final CustomPanelAPI hostPanel;
    private final FleetMemberAPI parent;
    private final Consumer<FleetMemberAPI> linksChanged;
    private final DeleteConfirmation confirmation = new DeleteConfirmation();
    private final List<ShipCardClickTarget> clickTargets = new ArrayList<>();
    private final Map<String, LabelAPI> statusLabels = new LinkedHashMap<>();
    private final Map<String, Candidate> candidatesById = new LinkedHashMap<>();
    private CustomPanelAPI listPanel;
    private PositionAPI listPosition;
    private float openedLeft;
    private float openedBottom;
    private float openedMaxHeight;
    private boolean wasArmed;

    LinkedTreesList(CustomPanelAPI hostPanel, FleetMemberAPI parent, Consumer<FleetMemberAPI> linksChanged) {
        this.hostPanel = hostPanel;
        this.parent = parent;
        this.linksChanged = linksChanged;
    }

    static List<Candidate> candidates(FleetMemberAPI parent, List<FleetMemberAPI> fleetMembers, int feedstock) {
        List<Candidate> linked = new ArrayList<>();
        List<Candidate> others = new ArrayList<>();
        String hullType = HullTypes.of(parent);
        for (FleetMemberAPI member : fleetMembers) {
            if (member == parent || !TreeLinkRules.linkable(member) || !HullTypes.of(member).equals(hullType)) {
                continue;
            }
            if (parent.getId().equals(TreeLinks.parentOf(member.getId()))) {
                linked.add(new Candidate(member, true, null, 0, TreeLinks.heldBackNodeIds(member.getId()).size()));
            } else {
                others.add(new Candidate(member, false, TreeLinkRules.linkBlock(parent, member, feedstock), TreeLinkRules.linkCost(member), 0));
            }
        }
        linked.addAll(others);
        return linked;
    }

    static boolean hasCandidates(FleetMemberAPI parent, List<FleetMemberAPI> fleetMembers) {
        if (!TreeLinkRules.canLead(parent)) {
            return false;
        }
        String hullType = HullTypes.of(parent);
        for (FleetMemberAPI member : fleetMembers) {
            if (member != parent && TreeLinkRules.linkable(member) && HullTypes.of(member).equals(hullType)) {
                return true;
            }
        }
        return false;
    }

    boolean isOpen() {
        return listPanel != null;
    }

    boolean contains(float x, float y) {
        return listPosition != null && Rects.contains(listPosition, x, y);
    }

    void open(float left, float bottom, float maxHeight) {
        if (isOpen()) {
            return;
        }
        openedLeft = left;
        openedBottom = bottom;
        openedMaxHeight = maxHeight;
        CraftingMaterials wallet = CraftingMaterials.forPlayer(PlayerFleet.cargoOrNull());
        int feedstock = wallet.count(TreeLinkRules.FEEDSTOCK_ID);
        List<Candidate> candidates = candidates(parent, PlayerFleet.members(), feedstock);
        candidates.forEach(candidate -> candidatesById.put(candidate.member().getId(), candidate));
        float outset = SkillTreeChrome.SHIP_CARD_FRAME_OUTSET;
        float rowsHeight = candidates.size() * CARD_SIZE + Math.max(0, candidates.size() - 1) * ROW_GAP;
        float maxRowsHeight = Math.max(CARD_SIZE, maxHeight - HEADER_HEIGHT - outset * 2f);
        boolean scrolls = rowsHeight > maxRowsHeight;
        float shownRowsHeight = Math.min(rowsHeight, maxRowsHeight);
        float elementWidth = ROW_WIDTH + (scrolls ? SCROLLBAR_ROOM : 0f);
        listPanel = Global.getSettings().createCustom(elementWidth + outset * 2f, HEADER_HEIGHT + shownRowsHeight + outset * 2f, this);
        hostPanel.addComponent(listPanel).inBL(left, bottom);

        TooltipMakerAPI header = listPanel.createUIElement(elementWidth, HEADER_HEIGHT, false);
        I18n.forGameText(() -> {
            VanillaText.plainPara(header, Translation.text("ui.linkedTrees.title"), 0f, Misc.getBrightPlayerColor());
            VanillaText.plainPara(header, Translation.msg("ui.linkedTrees.feedstock").arg("count", Misc.getWithDGS(feedstock)).text(), LINE_PAD,
                    Misc.getGrayColor());
        });
        listPanel.addUIElement(header).inTL(outset, outset);

        TooltipMakerAPI rows = listPanel.createUIElement(elementWidth, shownRowsHeight, scrolls);
        for (int index = 0; index < candidates.size(); index++) {
            rows.addCustom(rowPanel(candidates.get(index)), index == 0 ? 0f : ROW_GAP);
        }
        listPanel.addUIElement(rows).inTL(outset, outset + HEADER_HEIGHT);
        PositionAPI visibleArea = rows.getExternalScroller() != null ? rows.getExternalScroller().getPosition() : rows.getPosition();
        for (ShipCardClickTarget clickTarget : clickTargets) {
            clickTarget.clipTo(visibleArea);
        }
        SkillTreeSounds.panelOpened();
    }

    private CustomPanelAPI rowPanel(Candidate candidate) {
        FleetMemberAPI member = candidate.member();
        CustomPanelAPI rowPanel = Global.getSettings().createCustom(ROW_WIDTH, CARD_SIZE, null);
        TooltipMakerAPI card = rowPanel.createUIElement(CARD_SIZE, CARD_SIZE, false);
        card.addShipList(1, 1, CARD_SIZE, new Color(0, 0, 0, 0), List.of(member), 0f);
        rowPanel.addUIElement(card).inTL(0f, 0f);
        TooltipMakerAPI text = rowPanel.createUIElement(TEXT_WIDTH, CARD_SIZE, false);
        I18n.forGameText(() -> {
            VanillaText.plainPara(text, Translation.msg("ui.linkedTrees.row.name").arg("ship", member.getShipName())
                    .arg("hull", member.getHullSpec().getHullName()).text(), 0f, Misc.getTextColor());
            LabelAPI status = VanillaText.plainPara(text, statusText(candidate, false), LINE_PAD, statusColor(candidate, false));
            statusLabels.put(member.getId(), status);
        });
        rowPanel.addUIElement(text).inTL(CARD_SIZE + TEXT_GAP, 0f);
        boolean clickable = candidate.linked() || candidate.block() == null;
        ShipCardClickTarget clickTarget = new ShipCardClickTarget(() -> clicked(candidate), () -> clickable, false);
        clickTargets.add(clickTarget);
        rowPanel.addComponent(Global.getSettings().createCustom(ROW_WIDTH, CARD_SIZE, clickTarget)).inTL(0f, 0f);
        if (!clickable) {
            rowPanel.setOpacity(BLOCKED_ROW_OPACITY);
        }
        return rowPanel;
    }

    private void clicked(Candidate candidate) {
        String shipId = candidate.member().getId();
        if (!confirmation.click(shipId)) {
            SkillTreeSounds.play("ui_button_pressed");
            refreshStatusLabels();
            return;
        }
        boolean changed = candidate.linked() ? TreeLinkRules.unlink(shipId)
                : TreeLinkRules.link(parent, candidate.member(), CraftingMaterials.forPlayer(PlayerFleet.cargoOrNull()));
        if (!changed) {
            SkillTreeSounds.refused();
            refreshStatusLabels();
            return;
        }
        SkillTreeSounds.socketed();
        linksChanged.accept(candidate.member());
        reopen();
    }

    private void reopen() {
        close();
        open(openedLeft, openedBottom, openedMaxHeight);
    }

    private void refreshStatusLabels() {
        wasArmed = false;
        I18n.forGameText(() -> statusLabels.forEach((shipId, label) -> {
            Candidate candidate = candidatesById.get(shipId);
            boolean armed = confirmation.isArmed(shipId);
            wasArmed |= armed;
            label.setText(statusText(candidate, armed));
            label.setColor(statusColor(candidate, armed));
        }));
    }

    private static String statusText(Candidate candidate, boolean armed) {
        String cost = Misc.getWithDGS(candidate.cost());
        if (candidate.linked()) {
            if (armed) {
                return Translation.text("ui.linkedTrees.row.unlinkArmed");
            }
            return candidate.heldBackCount() > 0
                    ? Translation.msg("ui.linkedTrees.row.linkedHeldBack").count(candidate.heldBackCount()).text()
                    : Translation.text("ui.linkedTrees.row.linked");
        }
        if (candidate.block() == null) {
            return Translation.msg(armed ? "ui.linkedTrees.row.linkArmed" : "ui.linkedTrees.row.link").arg("cost", cost).text();
        }
        return switch (candidate.block()) {
            case LINKED_ELSEWHERE -> Translation.msg("ui.linkedTrees.row.linkedElsewhere")
                    .arg("ship", shipName(TreeLinks.parentOf(candidate.member().getId()))).text();
            case LEADS_LINKS -> Translation.text("ui.linkedTrees.row.leadsLinks");
            case TREE_LOCKED -> Translation.text("ui.linkedTrees.row.treeLocked");
            case CANNOT_AFFORD -> Translation.msg("ui.linkedTrees.row.cannotAfford").arg("cost", cost).text();
            case NOT_LINKABLE, OTHER_HULL_TYPE -> Translation.text("ui.linkedTrees.row.notLinkable");
        };
    }

    private static Color statusColor(Candidate candidate, boolean armed) {
        if (armed) {
            return candidate.linked() ? Misc.getNegativeHighlightColor() : Misc.getHighlightColor();
        }
        if (candidate.linked()) {
            return Misc.getPositiveHighlightColor();
        }
        return candidate.block() == null ? Misc.getHighlightColor() : Misc.getGrayColor();
    }

    private static String shipName(String shipId) {
        FleetMemberAPI member = PlayerFleet.member(shipId);
        if (member == null) {
            member = SocketCustody.ownedShips().get(shipId);
        }
        return member == null ? "" : member.getShipName();
    }

    void close() {
        if (listPanel == null) {
            return;
        }
        confirmation.disarm();
        wasArmed = false;
        clickTargets.forEach(ShipCardClickTarget::hideTooltip);
        clickTargets.clear();
        statusLabels.clear();
        candidatesById.clear();
        hostPanel.removeComponent(listPanel);
        listPanel = null;
        listPosition = null;
    }

    @Override
    public void positionChanged(PositionAPI listPosition) {
        this.listPosition = listPosition;
    }

    @Override
    public void advance(float amount) {
        confirmation.advance(amount);
        if (wasArmed && !anyArmed()) {
            refreshStatusLabels();
        }
    }

    private boolean anyArmed() {
        for (String shipId : statusLabels.keySet()) {
            if (confirmation.isArmed(shipId)) {
                return true;
            }
        }
        return false;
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
