package exiledsector.ui;

import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.link.TreeLinks;
import exiledsector.ui.util.GLDraw;
import exiledsector.ui.util.TextLabel;
import org.lazywizard.lazylib.ui.LazyFont;

import java.awt.Color;

final class UnusedPointsBadge extends BaseCustomUIPanelPlugin {

    private static final float EDGE_INSET = 4f;
    private static final float TEXT_PADDING_X = 5f;
    private static final float TEXT_PADDING_Y = 2f;
    private static final float BORDER_WIDTH = 1.5f;
    private static final float BACKING_ALPHA = 0.8f;
    private static final Color BACKING_COLOR = new Color(8, 10, 16);

    private final TextLabel countLabel = new TextLabel(UiFonts.TITLE, Misc.getHighlightColor(), LazyFont.TextAnchor.CENTER);
    private PositionAPI cardPosition;

    private UnusedPointsBadge(int unusedPoints) {
        countLabel.set("+" + unusedPoints);
    }

    static UnusedPointsBadge forShip(FleetMemberAPI member) {
        int unusedPoints = unusedPoints(member);
        return unusedPoints > 0 ? new UnusedPointsBadge(unusedPoints) : null;
    }

    static boolean hasUnusedPoints(FleetMemberAPI member) {
        return unusedPoints(member) > 0;
    }

    private static int unusedPoints(FleetMemberAPI member) {
        if (member == null || TreeLinks.activeParentId(member.getId()) != null) {
            return 0;
        }
        ShipSkillData skillData = ShipSkillDataManager.find(member.getId());
        return skillData == null ? 0 : skillData.getBankedFreeAllocations();
    }

    void dispose() {
        countLabel.dispose();
    }

    @Override
    public void positionChanged(PositionAPI cardPosition) {
        this.cardPosition = cardPosition;
    }

    @Override
    public void render(float alphaMult) {
        if (cardPosition == null) {
            return;
        }
        float badgeWidth = countLabel.width() + TEXT_PADDING_X * 2f;
        float badgeHeight = countLabel.height() + TEXT_PADDING_Y * 2f;
        float badgeLeft = cardPosition.getX() + cardPosition.getWidth() - EDGE_INSET - badgeWidth;
        float badgeBottom = cardPosition.getY() + cardPosition.getHeight() - EDGE_INSET - badgeHeight;
        GLDraw.fillQuad(badgeLeft, badgeBottom, badgeWidth, badgeHeight, BACKING_COLOR, BACKING_ALPHA * alphaMult);
        GLDraw.strokeQuad(badgeLeft, badgeBottom, badgeWidth, badgeHeight, Misc.getHighlightColor(), BORDER_WIDTH, alphaMult);
        countLabel.setAlpha(alphaMult).draw(badgeLeft + badgeWidth / 2f, badgeBottom + badgeHeight / 2f);
    }
}
