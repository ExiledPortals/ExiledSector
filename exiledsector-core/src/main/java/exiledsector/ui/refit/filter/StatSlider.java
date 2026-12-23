package exiledsector.ui.refit.filter;

import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ui.UiFonts;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.TextLabel;
import org.lazywizard.lazylib.ui.LazyFont;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

final class StatSlider {

    static final float SIDE_PAD = 6f;
    static final float TRACK_FROM_BOTTOM = 6f;
    static final float HANDLE_HALF_WIDTH = 3f;
    static final float HANDLE_HALF_HEIGHT = 5f;
    static final float TICK_HEIGHT = 3f;
    static final float LABEL_FROM_TOP = 1f;
    static final int NO_HANDLE = -1;
    static final int LOWER_HANDLE = 0;
    static final int UPPER_HANDLE = 1;

    private final FilterState state;
    private final FilterStat stat;
    private final float left;
    private final float top;
    private final float sliderWidth;
    private final float sliderHeight;
    private final TextLabel lowerLabel = new TextLabel(UiFonts.HINT, Misc.getTextColor(), LazyFont.TextAnchor.TOP_LEFT);
    private final TextLabel upperLabel = new TextLabel(UiFonts.HINT, Misc.getTextColor(), LazyFont.TextAnchor.TOP_RIGHT);
    private int lowerTick;
    private int upperTick;
    private int draggedHandle = NO_HANDLE;

    StatSlider(FilterState state, float left, float top, float sliderWidth, float sliderHeight) {
        this.state = state;
        this.stat = state.sliderStat();
        this.left = left;
        this.top = top;
        this.sliderWidth = sliderWidth;
        this.sliderHeight = sliderHeight;
        this.lowerTick = tickOf(state.lower(stat));
        this.upperTick = tickOf(state.upper(stat));
        refreshLabels();
    }

    private int tickOf(float value) {
        return Math.round((value - stat.min()) / stat.step());
    }

    private float trackLeft() {
        return left + SIDE_PAD;
    }

    private float trackWidth() {
        return sliderWidth - 2f * SIDE_PAD;
    }

    float tickX(int tick) {
        return trackLeft() + trackWidth() * tick / stat.tickCount();
    }

    int tickAt(float localX) {
        float fraction = (localX - trackLeft()) / trackWidth();
        return Math.max(0, Math.min(stat.tickCount(), Math.round(fraction * stat.tickCount())));
    }

    void processInput(InputEventAPI event, float panelLeft, float panelTop) {
        float localX = event.getX() - panelLeft;
        float localY = panelTop - event.getY();
        boolean inside = localX >= left && localX <= left + sliderWidth && localY >= top && localY <= top + sliderHeight;
        if (event.isLMBDownEvent() && inside) {
            int tick = tickAt(localX);
            draggedHandle = handleFor(tick);
            drag(tick);
            event.consume();
        } else if (event.isMouseMoveEvent() && draggedHandle != NO_HANDLE) {
            drag(tickAt(localX));
            event.consume();
        } else if (event.isLMBUpEvent() && draggedHandle != NO_HANDLE) {
            draggedHandle = NO_HANDLE;
            state.bound(stat, stat.tickValue(lowerTick), stat.tickValue(upperTick));
            event.consume();
        }
    }

    private int handleFor(int tick) {
        if (lowerTick == upperTick) {
            return lowerTick == stat.tickCount() || tick < lowerTick ? LOWER_HANDLE : UPPER_HANDLE;
        }
        return tick - lowerTick <= upperTick - tick ? LOWER_HANDLE : UPPER_HANDLE;
    }

    private void drag(int tick) {
        if (draggedHandle == LOWER_HANDLE) {
            lowerTick = Math.min(tick, upperTick);
        } else {
            upperTick = Math.max(tick, lowerTick);
        }
        refreshLabels();
    }

    boolean dragging() {
        return draggedHandle != NO_HANDLE;
    }

    private void refreshLabels() {
        lowerLabel.set(stat.format(stat.tickValue(lowerTick)));
        String upperText = stat.format(stat.tickValue(upperTick));
        upperLabel.set(upperTick == stat.tickCount() ? upperText + "+" : upperText);
        Color limitColor = Misc.getHighlightColor();
        lowerLabel.setColor(lowerTick > 0 ? limitColor : Misc.getGrayColor());
        upperLabel.setColor(upperTick < stat.tickCount() ? limitColor : Misc.getGrayColor());
    }

    void render(float panelLeft, float panelTop, float alphaMult) {
        float trackY = panelTop - top - sliderHeight + TRACK_FROM_BOTTOM;
        Color dark = Misc.getDarkPlayerColor();
        Color bright = Misc.getBrightPlayerColor();
        try (GlScope scope = GlScope.flat()) {
            GL11.glBegin(GL11.GL_LINES);
            color(dark, alphaMult);
            GL11.glVertex2f(panelLeft + tickX(0), trackY);
            GL11.glVertex2f(panelLeft + tickX(stat.tickCount()), trackY);
            for (int tick = 0; tick <= stat.tickCount(); tick++) {
                GL11.glVertex2f(panelLeft + tickX(tick), trackY - TICK_HEIGHT);
                GL11.glVertex2f(panelLeft + tickX(tick), trackY + TICK_HEIGHT);
            }
            color(bright, alphaMult);
            GL11.glVertex2f(panelLeft + tickX(lowerTick), trackY);
            GL11.glVertex2f(panelLeft + tickX(upperTick), trackY);
            GL11.glEnd();
            handle(panelLeft + tickX(lowerTick), trackY, bright, alphaMult);
            handle(panelLeft + tickX(upperTick), trackY, bright, alphaMult);
        }
        lowerLabel.setAlpha(alphaMult);
        upperLabel.setAlpha(alphaMult);
        lowerLabel.draw(panelLeft + left, panelTop - top - LABEL_FROM_TOP);
        upperLabel.draw(panelLeft + left + sliderWidth, panelTop - top - LABEL_FROM_TOP);
    }

    private static void handle(float centreX, float centreY, Color handleColor, float alphaMult) {
        GL11.glBegin(GL11.GL_QUADS);
        color(handleColor, alphaMult);
        GL11.glVertex2f(centreX - HANDLE_HALF_WIDTH, centreY - HANDLE_HALF_HEIGHT);
        GL11.glVertex2f(centreX + HANDLE_HALF_WIDTH, centreY - HANDLE_HALF_HEIGHT);
        GL11.glVertex2f(centreX + HANDLE_HALF_WIDTH, centreY + HANDLE_HALF_HEIGHT);
        GL11.glVertex2f(centreX - HANDLE_HALF_WIDTH, centreY + HANDLE_HALF_HEIGHT);
        GL11.glEnd();
    }

    private static void color(Color drawColor, float alphaMult) {
        GL11.glColor4f(drawColor.getRed() / 255f, drawColor.getGreen() / 255f, drawColor.getBlue() / 255f, drawColor.getAlpha() / 255f * alphaMult);
    }

    void dispose() {
        lowerLabel.dispose();
        upperLabel.dispose();
    }
}
