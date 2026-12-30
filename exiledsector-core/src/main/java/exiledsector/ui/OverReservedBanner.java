package exiledsector.ui;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.effects.FluxReservationWarning;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.persistence.ShipRecords;
import exiledsector.ui.util.GLDraw;
import exiledsector.ui.util.TextFont;
import exiledsector.ui.util.TextLabel;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;

public final class OverReservedBanner {

    public interface Placement {

        float centreX();

        /*
         * @sps over-reserved-banner.placement-top
         * @what Supply the upper edge used for both banner drawing and hit testing.
         * @params none
         * @sideEffects none
         * @returns The top Y coordinate from which the banner extends downward.
         */
        float top();

        float maxTextWidth();
    }

    static final TextFont FONT = UiFonts.MESSAGE;
    static final float PADDING = 14f;
    private static final float BAND_ALPHA = 0.85f;
    private static final float BORDER_WIDTH = 2f;
    private static final Color TEXT_COLOR = Color.WHITE;
    private static final float REFUSAL_SECONDS = 4f;

    private final TextLabel label = new TextLabel(FONT, TEXT_COLOR);
    private final Placement placement;
    private final BiFunction<FleetMemberAPI, ShipVariantAPI, StyledText> warningLookup;
    private int warningRevision = -1;
    private StyledText currentWarning;
    private StyledText shownWarning;
    private StyledText shownRefusal;
    private float refusalSecondsLeft;
    private float wrappedWidth = -1f;

    public OverReservedBanner(Placement placement) {
        this(placement, OverReservedBanner::warningFor);
    }

    OverReservedBanner(Placement placement, BiFunction<FleetMemberAPI, ShipVariantAPI, StyledText> warningLookup) {
        this.placement = placement;
        this.warningLookup = warningLookup;
    }

    private static StyledText warningFor(FleetMemberAPI member, ShipVariantAPI variant) {
        return FluxReservationWarning.of(SkillTreeHullMod.resolvedTree(member, variant), ShipRecords.resolve(member, variant), variant);
    }

    public void update(float amount, String refusal, int statsRevision, FleetMemberAPI member, ShipVariantAPI variant) {
        refuse(refusal);
        advance(amount);
        if (statsRevision != warningRevision) {
            warningRevision = statsRevision;
            currentWarning = warningLookup.apply(member, variant);
        }
        show(currentWarning, placement.maxTextWidth());
    }

    public void forgetWarning() {
        warningRevision = -1;
    }

    private void show(StyledText warning, float maxTextWidth) {
        if (Objects.equals(warning, shownWarning) && maxTextWidth == wrappedWidth) {
            return;
        }
        shownWarning = warning;
        wrappedWidth = maxTextWidth;
        rewrap();
    }

    private void refuse(String refusal) {
        if (refusal == null) {
            return;
        }
        shownRefusal = StyledText.styled(refusal, Style.BAD);
        refusalSecondsLeft = REFUSAL_SECONDS;
        rewrap();
    }

    private void advance(float amount) {
        if (shownRefusal == null) {
            return;
        }
        refusalSecondsLeft -= amount;
        if (refusalSecondsLeft <= 0f) {
            shownRefusal = null;
            rewrap();
        }
    }

    public boolean isShown() {
        return (shownWarning != null || shownRefusal != null) && !label.isEmpty();
    }

    private void rewrap() {
        List<StyledText> paragraphs = new ArrayList<>(2);
        if (shownRefusal != null) {
            paragraphs.add(shownRefusal);
        }
        if (shownWarning != null) {
            paragraphs.add(shownWarning);
        }
        if (paragraphs.isEmpty() || wrappedWidth <= 0f) {
            label.set("");
            return;
        }
        label.setParagraphs(paragraphs, wrappedWidth, Float.MAX_VALUE, SkillTreePanelStyle::standardHighlightColor);
    }

    public float width() {
        return isShown() ? label.width() + PADDING * 2f : 0f;
    }

    public float height() {
        return isShown() ? label.height() + PADDING * 2f : 0f;
    }

    public boolean contains(float x, float y) {
        if (!isShown()) {
            return false;
        }
        float centreX = placement.centreX();
        float top = placement.top();
        float halfWidth = width() / 2f;
        return x >= centreX - halfWidth && x <= centreX + halfWidth && y <= top && y >= top - height();
    }

    public void render(float alphaMult) {
        if (!isShown() || alphaMult <= 0f) {
            return;
        }
        float centreX = placement.centreX();
        float top = placement.top();
        float bandWidth = width();
        float bandHeight = height();
        float left = centreX - bandWidth / 2f;
        GLDraw.fillQuad(left, top - bandHeight, bandWidth, bandHeight, Color.BLACK, BAND_ALPHA * alphaMult);
        GLDraw.strokeQuad(left, top - bandHeight, bandWidth, bandHeight, Misc.getNegativeHighlightColor(), BORDER_WIDTH, alphaMult);
        label.setAlpha(alphaMult).draw(left + PADDING, top - PADDING);
    }

    public void dispose() {
        label.dispose();
        shownWarning = null;
        shownRefusal = null;
        wrappedWidth = -1f;
    }
}
