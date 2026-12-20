package exiledsector.ui.util;

import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.ScreenRect;

import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

public final class BorderedPanel {

    public record EdgeSet(String westTop, String westMiddle, String westBottom, String eastTop, String eastMiddle, String eastBottom) {

        private static EdgeSet under(String folder, String prefix) {
            return new EdgeSet(folder + prefix + "w_top.png", folder + prefix + "w.png", folder + prefix + "w_bot.png",
                    folder + prefix + "e_top.png", folder + prefix + "e.png", folder + prefix + "e_bot.png");
        }
    }

    public static final EdgeSet VANILLA_EDGES = EdgeSet.under("graphics/ui/bgs/", "ui_border1b_");
    public static final EdgeSet TINTABLE_EDGES = EdgeSet.under("graphics/exiledSector/ui/tooltip_border/", "");
    private static final float BORDER_EDGE_WIDTH = 16f;
    private static final float BORDER_SOURCE_PIXELS = 16f;
    private static final float BORDER_CAP_HEIGHT = 8f;
    private static final Color BORDER_TINT = Color.WHITE;

    public static final Color BACKGROUND_COLOR = new Color(0, 0, 0, 230);

    private static final SpriteCache SPRITE_CACHE = new SpriteCache(BorderedPanel.class);
    private static final Set<String> INSET_SPRITES = new HashSet<>();

    private BorderedPanel() {
    }

    public static boolean loadTintableEdges() {
        EdgeSet edges = TINTABLE_EDGES;
        return SPRITE_CACHE.ensureLoaded(edges.westTop()) && SPRITE_CACHE.ensureLoaded(edges.westMiddle())
                && SPRITE_CACHE.ensureLoaded(edges.westBottom()) && SPRITE_CACHE.ensureLoaded(edges.eastTop())
                && SPRITE_CACHE.ensureLoaded(edges.eastMiddle()) && SPRITE_CACHE.ensureLoaded(edges.eastBottom());
    }

    public static String tintableEdgeFor(String textureId) {
        if (textureId == null) return null;
        String texturePath = textureId.replace('\\', '/');
        if (texturePath.endsWith(VANILLA_EDGES.westTop())) return TINTABLE_EDGES.westTop();
        if (texturePath.endsWith(VANILLA_EDGES.westMiddle())) return TINTABLE_EDGES.westMiddle();
        if (texturePath.endsWith(VANILLA_EDGES.westBottom())) return TINTABLE_EDGES.westBottom();
        if (texturePath.endsWith(VANILLA_EDGES.eastTop())) return TINTABLE_EDGES.eastTop();
        if (texturePath.endsWith(VANILLA_EDGES.eastMiddle())) return TINTABLE_EDGES.eastMiddle();
        if (texturePath.endsWith(VANILLA_EDGES.eastBottom())) return TINTABLE_EDGES.eastBottom();
        return null;
    }

    public static void draw(PositionAPI area, float alphaMult) {
        draw(area, alphaMult, null);
    }

    public static void draw(PositionAPI area, float alphaMult, Color edgeTint) {
        float x = area.getX();
        float y = area.getY();
        GLDraw.fillQuad(x, y, area.getWidth(), area.getHeight(), BACKGROUND_COLOR, alphaMult);
        drawEdges(x, y, area.getWidth(), area.getHeight(), alphaMult, edgeTint);
    }

    public static void draw(ScreenRect area, float alphaMult) {
        draw(area.left(), area.bottom(), area.width(), area.height(), alphaMult);
    }

    public static void draw(float x, float y, float width, float height, float alphaMult) {
        GLDraw.fillQuad(x, y, width, height, BACKGROUND_COLOR, alphaMult);
        drawEdges(x, y, width, height, alphaMult);
    }

    public static void drawEdges(float x, float y, float width, float height, float alphaMult) {
        drawEdges(x, y, width, height, alphaMult, null);
    }

    public static void drawEdges(float x, float y, float width, float height, float alphaMult, Color edgeTint) {
        EdgeSet edges = edgeTint == null ? VANILLA_EDGES : TINTABLE_EDGES;
        Color tint = edgeTint == null ? BORDER_TINT : edgeTint;
        float edgeWidth = Math.min(BORDER_EDGE_WIDTH, width / 2f);
        float capHeight = Math.min(BORDER_CAP_HEIGHT, height / 2f);
        float midHeight = Math.max(0f, height - capHeight * 2f);

        drawPiece(edges.westTop(), x, y + height - capHeight, edgeWidth, capHeight, tint, alphaMult);
        drawPiece(edges.westMiddle(), x, y + capHeight, edgeWidth, midHeight, tint, alphaMult);
        drawPiece(edges.westBottom(), x, y, edgeWidth, capHeight, tint, alphaMult);

        drawPiece(edges.eastTop(), x + width - edgeWidth, y + height - capHeight, edgeWidth, capHeight, tint, alphaMult);
        drawPiece(edges.eastMiddle(), x + width - edgeWidth, y + capHeight, edgeWidth, midHeight, tint, alphaMult);
        drawPiece(edges.eastBottom(), x + width - edgeWidth, y, edgeWidth, capHeight, tint, alphaMult);
    }

    private static void drawPiece(String path, float x, float y, float width, float height, Color tint, float alphaMult) {
        if (width <= 0f || height <= 0f) return;
        SpriteAPI sprite = SPRITE_CACHE.sprite(path);
        if (sprite == null) return;
        if (INSET_SPRITES.add(path)) {
            float fullWidth = sprite.getTextureWidth();
            float halfTexel = fullWidth * 0.5f / BORDER_SOURCE_PIXELS;
            sprite.setTexX(halfTexel);
            sprite.setTexWidth(fullWidth - 2f * halfTexel);
        }
        SpriteDraw.drawAtCenter(SPRITE_CACHE, path, x + width / 2f, y + height / 2f,
                width, height, tint, alphaMult);
    }
}
