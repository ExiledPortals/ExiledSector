package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.i18n.Translation;
import exiledsector.skills.link.TreeLinkRules;
import exiledsector.skills.link.TreeLinks;
import exiledsector.ui.refit.ShipEditSession;
import exiledsector.ui.util.TextLabel;
import org.lazywizard.lazylib.ui.LazyFont;

import java.util.ArrayList;
import java.util.List;

final class LinkedTreesBar {

    static final float ROW_GAP = 8f;
    static final float CARD_GAP = 6f;
    static final float MAX_CARD_SIZE = 64f;
    static final int MAX_SHOWN_CARDS = 8;

    private final CustomPanelAPI hostPanel;
    private final FleetMemberAPI member;
    private final float cardSize;
    private final CanvasButton button = new CanvasButton(Translation.text("ui.linkedTrees.button"));
    private final LinkedTreesList list;
    private final TextLabel overflowLabel = new TextLabel(UiFonts.TITLE, Misc.getHighlightColor(), LazyFont.TextAnchor.CENTER_LEFT);
    private final String tooltipTitle = Translation.text("ui.linkedTrees.title");
    private final String tooltipBody;
    private final List<ShipCardClickTarget> cardTargets = new ArrayList<>();
    private CustomPanelAPI cardsPanel;
    private List<FleetMemberAPI> linkedShips = List.of();
    private boolean offered;
    private int shownRevision = -1;
    private float placedCanvasX = Float.NaN;
    private float placedCanvasY = Float.NaN;
    private float cardsOpacity = -1f;
    private ScreenRect cardsBounds = ScreenRect.NONE;
    private ScreenRect laidOutBounds = ScreenRect.NONE;

    LinkedTreesBar(CustomPanelAPI hostPanel, FleetMemberAPI member, float shipCardHeight) {
        this.hostPanel = hostPanel;
        this.member = member;
        this.cardSize = Math.min(MAX_CARD_SIZE, shipCardHeight - ChromeMetrics.CONTROL_HEIGHT - ROW_GAP);
        this.list = new LinkedTreesList(hostPanel, member, this::linksChanged);
        this.tooltipBody = Translation.msg("ui.linkedTrees.tooltip")
                .arg("frigate", Misc.getWithDGS(TreeLinkRules.linkCost(HullSize.FRIGATE)))
                .arg("destroyer", Misc.getWithDGS(TreeLinkRules.linkCost(HullSize.DESTROYER)))
                .arg("cruiser", Misc.getWithDGS(TreeLinkRules.linkCost(HullSize.CRUISER)))
                .arg("capital", Misc.getWithDGS(TreeLinkRules.linkCost(HullSize.CAPITAL_SHIP))).text();
    }

    void layout(PositionAPI canvasPosition, ScreenRect shipCard, boolean shown, float alpha) {
        refreshLinks();
        if (!shown || !offered) {
            button.hide();
            list.close();
            setCardsOpacity(0f);
            laidOutBounds = ScreenRect.NONE;
            return;
        }
        float rowLeft = shipCard.right() + ChromeMetrics.EDGE_MARGIN;
        float rowBottom = canvasPosition.getY() + ChromeMetrics.EDGE_MARGIN + ChromeMetrics.CONTROL_HEIGHT + ROW_GAP;
        float buttonWidth = button.preferredWidth();
        button.place(rowLeft, rowBottom + (cardSize - ChromeMetrics.CONTROL_HEIGHT) / 2f, buttonWidth, ChromeMetrics.CONTROL_HEIGHT);
        if (canvasPosition.getX() != placedCanvasX || canvasPosition.getY() != placedCanvasY) {
            placedCanvasX = canvasPosition.getX();
            placedCanvasY = canvasPosition.getY();
            rebuildCards(canvasPosition, rowLeft + buttonWidth + CARD_GAP, rowBottom);
        }
        setCardsOpacity(alpha);
        laidOutBounds = button.bounds().union(cardsBounds);
    }

    private void refreshLinks() {
        if (shownRevision == TreeLinks.revision()) {
            return;
        }
        shownRevision = TreeLinks.revision();
        List<FleetMemberAPI> fleetMembers = PlayerFleet.members();
        offered = fleetMembers.contains(member) && LinkedTreesList.hasCandidates(member, fleetMembers);
        linkedShips = TreeLinks.activeChildren(member);
        placedCanvasX = Float.NaN;
    }

    private void rebuildCards(PositionAPI canvasPosition, float cardsLeft, float cardsBottom) {
        disposeCards();
        int shownCount = Math.min(MAX_SHOWN_CARDS, linkedShips.size());
        int overflow = linkedShips.size() - shownCount;
        overflowLabel.set(overflow > 0 ? Translation.msg("ui.linkedTrees.more").arg("count", overflow).text() : "");
        if (shownCount == 0) {
            cardsBounds = ScreenRect.NONE;
            return;
        }
        float cardsWidth = shownCount * cardSize + (shownCount - 1) * CARD_GAP;
        cardsPanel = Global.getSettings().createCustom(cardsWidth, cardSize, null);
        for (int index = 0; index < shownCount; index++) {
            ShipCardClickTarget clickTarget = new ShipCardClickTarget(this::toggleList, () -> cardsOpacity > 0f, false);
            cardTargets.add(clickTarget);
            cardsPanel.addComponent(ShipCardPanels.create(linkedShips.get(index), cardSize, cardSize, clickTarget, hostPanel))
                    .inTL(index * (cardSize + CARD_GAP), 0f);
        }
        hostPanel.addComponent(cardsPanel).inBL(cardsLeft - canvasPosition.getX(), cardsBottom - canvasPosition.getY());
        cardsOpacity = -1f;
        cardsBounds = new ScreenRect(cardsLeft, cardsBottom, cardsWidth, cardSize);
    }

    private void setCardsOpacity(float opacity) {
        if (cardsPanel != null && opacity != cardsOpacity) {
            cardsOpacity = opacity;
            cardsPanel.setOpacity(opacity);
        }
    }

    private void linksChanged(FleetMemberAPI changedShip) {
        TreeLinks.measureOpRoom(changedShip, changedShip.getVariant());
        ShipEditSession.applyChange(changedShip, null, PlayerFleet.cargoOrNull());
    }

    boolean contains(float x, float y) {
        return laidOutBounds.contains(x, y) || list.contains(x, y);
    }

    boolean press(float x, float y) {
        if (!button.isClickable(x, y)) {
            return false;
        }
        toggleList();
        return true;
    }

    private void toggleList() {
        if (list.isOpen()) {
            list.close();
            return;
        }
        if (laidOutBounds.isEmpty() || Double.isNaN(placedCanvasX)) {
            return;
        }
        float listLeft = button.bounds().left() - placedCanvasX;
        float listBottom = laidOutBounds.top() + ROW_GAP - placedCanvasY;
        float listTop = hostPanel.getPosition().getHeight() - SkillTreeChrome.sidePanelTop();
        list.open(listLeft, listBottom, listTop - listBottom);
    }

    void closeList() {
        list.close();
    }

    boolean isListOpen() {
        return list.isOpen();
    }

    void render(float mouseX, float mouseY, float alphaMult, boolean live) {
        button.setEnabled(live);
        button.render(mouseX, mouseY, alphaMult);
        if (!cardsBounds.isEmpty() && !laidOutBounds.isEmpty() && !overflowLabel.isEmpty()) {
            overflowLabel.setAlpha(alphaMult).draw(cardsBounds.right() + CARD_GAP, cardsBounds.centreY());
        }
    }

    boolean hovered(float x, float y) {
        return button.contains(x, y);
    }

    String tooltipTitle() {
        return tooltipTitle;
    }

    String tooltipBody() {
        return tooltipBody;
    }

    ScreenRect bounds() {
        return cardsBounds.isEmpty() || laidOutBounds.isEmpty() ? laidOutBounds
                : laidOutBounds.union(new ScreenRect(cardsBounds.right(), cardsBounds.bottom(), CARD_GAP + overflowLabel.width(), cardSize));
    }

    void dispose() {
        list.close();
        disposeCards();
        overflowLabel.dispose();
    }

    private void disposeCards() {
        cardTargets.forEach(ShipCardClickTarget::hideTooltip);
        cardTargets.clear();
        if (cardsPanel != null) {
            hostPanel.removeComponent(cardsPanel);
            cardsPanel = null;
        }
        cardsBounds = ScreenRect.NONE;
    }
}
