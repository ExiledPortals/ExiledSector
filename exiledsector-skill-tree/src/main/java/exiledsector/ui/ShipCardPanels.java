package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;

import java.awt.Color;
import java.util.List;

final class ShipCardPanels {

    private static final Color CARD_BACKGROUND = new Color(0, 0, 0, 0);

    private ShipCardPanels() {
    }

    static CustomPanelAPI create(FleetMemberAPI member, float cardWidth, float cardHeight, ShipCardClickTarget clickTarget, CustomPanelAPI tooltipHost) {
        CustomPanelAPI cardPanel = Global.getSettings().createCustom(cardWidth, cardHeight, null);
        TooltipMakerAPI card = cardPanel.createUIElement(cardWidth, cardHeight, false);
        card.addShipList(1, 1, cardWidth, CARD_BACKGROUND, List.of(member), 0f);
        clickTarget.showTooltip(ShipCardTooltip.takeFrom(card.getPrev(), member, tooltipHost), () -> true);
        cardPanel.addUIElement(card).inTL(0f, 0f);
        cardPanel.addComponent(Global.getSettings().createCustom(cardWidth, cardHeight, clickTarget)).inTL(0f, 0f);
        return cardPanel;
    }
}
