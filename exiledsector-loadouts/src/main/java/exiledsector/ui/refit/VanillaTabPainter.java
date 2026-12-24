package exiledsector.ui.refit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.TextLabel;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

final class VanillaTabPainter {

    static final float TAB_THICKNESS = 18f;
    static final float TAB_CUT = 6f;
    static final float TAB_ANGLE = 90f;
    static final float SELECTED_HIGHLIGHT = 0.65f;
    static final float HOVERED_HIGHLIGHT = 0.4f;
    static final float DISABLED_SHADE = 0.5f;
    static final float DISABLED_TEXT_ALPHA = 0.75f;
    static final float SCANLINE_WIDTH = 32f;
    static final float SCANLINE_HEIGHT = 2f;
    static final float SCANLINE_HALF_TEXEL = 0.5f;
    static final float GLOW_ALPHA_FLOOR = 50f;
    static final float GLOW_SHARE = 0.5f;
    static final float FULL_CHANNEL = 255f;
    static final String TAB_COLOUR_FACTION = Factions.HEGEMONY;
    static final String SCANLINE_CATEGORY = "ui";
    static final String SCANLINE_KEY = "scanline11";

    enum TabState {
        IDLE,
        HOVERED,
        SELECTED,
        DISABLED
    }

    private record TabLook(Color fillColor, Color glowColor, float glowAlpha, Color textColor) {
    }

    private final TabLook idleLook;
    private final TabLook hoveredLook;
    private final TabLook selectedLook;
    private final TabLook disabledLook;
    private final SpriteAPI scanline;

    VanillaTabPainter() {
        SectorAPI sector = Global.getSector();
        FactionAPI tabFaction = sector == null ? null : sector.getFaction(TAB_COLOUR_FACTION);
        Color baseColor = tabFaction == null ? Misc.getBasePlayerColor() : tabFaction.getBaseUIColor();
        Color darkColor = tabFaction == null ? Misc.getDarkPlayerColor() : tabFaction.getDarkUIColor();
        idleLook = new TabLook(darkColor, null, 0f, baseColor);
        hoveredLook = highlighted(baseColor, darkColor, HOVERED_HIGHLIGHT);
        selectedLook = highlighted(baseColor, darkColor, SELECTED_HIGHLIGHT);
        disabledLook = new TabLook(Misc.interpolateColor(darkColor, Color.BLACK, DISABLED_SHADE), null, 0f,
                Misc.scaleAlpha(Misc.interpolateColor(baseColor, Color.BLACK, DISABLED_SHADE), DISABLED_TEXT_ALPHA));
        scanline = Global.getSettings().getSprite(SCANLINE_CATEGORY, SCANLINE_KEY);
        scanline.setColor(Color.BLACK);
        scanline.setSize(SCANLINE_WIDTH, SCANLINE_HEIGHT);
    }

    private static TabLook highlighted(Color baseColor, Color darkColor, float highlight) {
        float glowAlpha = highlight * GLOW_SHARE * Math.min(1f, (darkColor.getAlpha() + GLOW_ALPHA_FLOOR) / FULL_CHANNEL);
        return new TabLook(darkColor, Misc.interpolateColor(baseColor, Color.WHITE, highlight * GLOW_SHARE), glowAlpha,
                Misc.interpolateColor(baseColor, Color.WHITE, highlight));
    }

    Color idleTextColor() {
        return idleLook.textColor();
    }

    private TabLook lookOf(TabState state) {
        return switch (state) {
            case IDLE -> idleLook;
            case HOVERED -> hoveredLook;
            case SELECTED -> selectedLook;
            case DISABLED -> disabledLook;
        };
    }

    void paint(TabState state, TextLabel label, float centreX, float centreY, float tabLength, boolean tabsOnLeft, float alphaMult) {
        TabLook look = lookOf(state);
        float left = -tabLength / 2f;
        float bottom = -TAB_THICKNESS / 2f;
        GL11.glPushMatrix();
        GL11.glTranslatef(Math.round(centreX), Math.round(centreY), 0f);
        GL11.glRotatef(TAB_ANGLE, 0f, 0f, 1f);
        try (GlScope scope = GlScope.save(GlScope.DRAW_ATTRIBS)) {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glColorMask(false, false, false, true);
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ZERO);
            GL11.glColor4f(0f, 0f, 0f, 0f);
            GL11.glRectf(left - 1f, bottom - 1f, left + tabLength + 1f, bottom + TAB_THICKNESS + 1f);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ZERO);
            GL11.glColor4f(0f, 0f, 0f, alphaMult);
            fillTabShape(left, bottom, tabLength, tabsOnLeft);
            scanline.setBlendFunc(GL11.GL_ZERO, GL11.GL_SRC_ALPHA);
            scanline.renderRegion(left, bottom + SCANLINE_HALF_TEXEL, 0f, 0f, tabLength / SCANLINE_WIDTH, TAB_THICKNESS / SCANLINE_HEIGHT);
            GL11.glColorMask(true, true, true, false);
            scanline.setBlendFunc(GL11.GL_DST_ALPHA, GL11.GL_ONE_MINUS_DST_ALPHA);
            scanline.renderRegion(left, bottom + SCANLINE_HALF_TEXEL, 0f, 0f, tabLength / SCANLINE_WIDTH, TAB_THICKNESS / SCANLINE_HEIGHT);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Misc.setColor(look.fillColor(), alphaMult);
            fillTabShape(left, bottom, tabLength, tabsOnLeft);
            if (look.glowColor() != null) {
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
                Misc.setColor(look.glowColor(), look.glowAlpha() * alphaMult);
                fillTabShape(left, bottom, tabLength, tabsOnLeft);
            }
            GL11.glColorMask(true, true, true, true);
        }
        label.setColor(look.textColor());
        label.setAlpha(alphaMult);
        label.draw(0f, 0f);
        GL11.glPopMatrix();
    }

    private static void fillTabShape(float left, float bottom, float tabLength, boolean tabsOnLeft) {
        float right = left + tabLength;
        float top = bottom + TAB_THICKNESS;
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        if (tabsOnLeft) {
            GL11.glVertex2f(left, bottom);
            GL11.glVertex2f(right, bottom);
            GL11.glVertex2f(left, top - TAB_CUT);
            GL11.glVertex2f(right, top - TAB_CUT);
            GL11.glVertex2f(left + TAB_CUT, top);
            GL11.glVertex2f(right - TAB_CUT, top);
        } else {
            GL11.glVertex2f(left + TAB_CUT, bottom);
            GL11.glVertex2f(right - TAB_CUT, bottom);
            GL11.glVertex2f(left, bottom + TAB_CUT);
            GL11.glVertex2f(right, bottom + TAB_CUT);
            GL11.glVertex2f(left, top);
            GL11.glVertex2f(right, top);
        }
        GL11.glEnd();
    }
}
