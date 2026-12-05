package exiledsector.ui;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.decoration.ShipPart;
import exiledsector.ui.decoration.ShipPartSprites;
import exiledsector.ui.decoration.ShipPartViews;
import exiledsector.ui.util.SpriteDraw;
import exiledsector.ui.util.TextLabel;
import org.lazywizard.lazylib.ui.LazyFont;

import java.awt.Color;
import java.util.List;

final class ShipPartsDisplay {

    record Target(int part) {
    }

    private static final Target WHOLE_SHIP = new Target(ShipPartsLayout.NO_PART);
    private static final Color DIM_TINT = new Color(110, 116, 128);
    private static final float DIM_ALPHA_LOSS = 0.25f;
    private static final Color GLOW_COLOUR = new Color(170, 215, 255);
    private static final float GLOW_ALPHA = 0.35f;
    private static final float LABEL_GAP = 6f;
    private static final float COLOUR_CHANNEL_MAX = 255f;

    private final ModularShip ship;
    private final ShipPartsLayout layout;
    private final ShipPartViews views;
    private final ShipPartsState state;
    private final Target[] targets;
    private final String[] labels;
    private final Color[] tints;
    private final float[] tintDims;
    private final SpriteCache spriteCache = new SpriteCache(ShipPartsDisplay.class);
    private final TextLabel label = new TextLabel(UiFonts.BODY, Misc.getTextColor(), LazyFont.TextAnchor.BOTTOM_CENTER);
    private ShipPartsLayout.Boxes boxes = ShipPartsLayout.Boxes.NONE;
    private float boxedCanvasX = Float.NaN;
    private float boxedCanvasY = Float.NaN;
    private float boxedCanvasWidth = Float.NaN;
    private float boxedCanvasHeight = Float.NaN;
    private float boxedGapLeft = Float.NaN;
    private float boxedGapRight = Float.NaN;
    private float placedShare = Float.NaN;
    private float canvasLeft;
    private float canvasRight;

    private ShipPartsDisplay(ModularShip ship, List<ShipPart> parts, String shownSlot) {
        this.ship = ship;
        this.layout = new ShipPartsLayout(parts);
        this.views = ShipPartViews.of(ship.parentVariant(), parts);
        this.state = new ShipPartsState(parts.size(), layout.indexOfSlot(shownSlot));
        int partCount = parts.size();
        targets = new Target[partCount];
        labels = new String[partCount];
        tints = new Color[partCount];
        tintDims = new float[partCount];
        for (int index = 0; index < partCount; index++) {
            targets[index] = new Target(index);
            labels[index] = labelFor(ship, parts.get(index).slotId());
            tints[index] = Color.WHITE;
        }
    }

    static ShipPartsDisplay of(ModularShip ship, FleetMemberAPI shownMember) {
        if (ship == null) {
            return null;
        }
        List<ShipPart> parts = ShipPartSprites.inDrawOrder(ship.parentVariant());
        if (parts.size() < 2) {
            return null;
        }
        return new ShipPartsDisplay(ship, parts, ship.slotOf(shownMember));
    }

    private static String labelFor(ModularShip ship, String slotId) {
        if (slotId == null) {
            String shipName = ship.parentMember().getShipName();
            return shipName != null && !shipName.isBlank() ? shipName : hullName(ship.parentVariant());
        }
        return hullName(ship.parentVariant().getModuleVariant(slotId));
    }

    private static String hullName(ShipVariantAPI variant) {
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        return hullSpec == null ? "" : hullSpec.getHullName();
    }

    void startExpanded() {
        state.startExpanded();
    }

    boolean isExpanded() {
        return state.isExpanded();
    }

    boolean collapse() {
        return state.collapse();
    }

    void advance(float amount, boolean shown, PositionAPI canvasPosition, ScreenRect leftCluster, ScreenRect rightCluster, boolean pointerLive,
                 float mouseX, float mouseY) {
        boolean boxesChanged = refreshBoxes(canvasPosition, leftCluster, rightCluster);
        int partUnderPointer = pointerLive ? layout.partAt(mouseX, mouseY) : ShipPartsLayout.NO_PART;
        boolean figureUnderPointer = pointerLive && layout.bounds().contains(mouseX, mouseY);
        state.advance(amount, shown && !boxes.collapsed().isEmpty(), partUnderPointer, figureUnderPointer);
        float share = state.explodeShare();
        if (boxesChanged || share != placedShare) {
            placedShare = share;
            layout.place(boxes, share);
        }
    }

    private boolean refreshBoxes(PositionAPI canvasPosition, ScreenRect leftCluster, ScreenRect rightCluster) {
        float canvasX = canvasPosition.getX();
        float canvasY = canvasPosition.getY();
        float canvasWidth = canvasPosition.getWidth();
        float canvasHeight = canvasPosition.getHeight();
        canvasLeft = canvasX;
        canvasRight = canvasX + canvasWidth;
        float gapLeft = (leftCluster == null || leftCluster.isEmpty() ? canvasX : leftCluster.right()) + ChromeMetrics.EDGE_MARGIN;
        float gapRight = (rightCluster == null || rightCluster.isEmpty() ? canvasRight : rightCluster.left()) - ChromeMetrics.EDGE_MARGIN;
        if (canvasX == boxedCanvasX && canvasY == boxedCanvasY && canvasWidth == boxedCanvasWidth && canvasHeight == boxedCanvasHeight
                && gapLeft == boxedGapLeft && gapRight == boxedGapRight) {
            return false;
        }
        boxedCanvasX = canvasX;
        boxedCanvasY = canvasY;
        boxedCanvasWidth = canvasWidth;
        boxedCanvasHeight = canvasHeight;
        boxedGapLeft = gapLeft;
        boxedGapRight = gapRight;
        boxes = ShipPartsLayout.boxes(new ScreenRect(canvasX, canvasY, canvasWidth, canvasHeight), gapLeft, gapRight);
        return true;
    }

    boolean blocksPointer(float x, float y) {
        return state.visibility() > 0f && layout.bounds().contains(x, y);
    }

    Target targetAt(float x, float y) {
        if (!state.interactive()) {
            return null;
        }
        if (state.isExpanded()) {
            int part = layout.partAt(x, y);
            return part == ShipPartsLayout.NO_PART ? null : targets[part];
        }
        return layout.bounds().contains(x, y) ? WHOLE_SHIP : null;
    }

    ShipPartsState.Click click(Target target) {
        return state.click(target.part(), target.part() != ShipPartsLayout.NO_PART && ship.hasTree(slotOf(target)));
    }

    String slotOf(Target target) {
        return target.part() == ShipPartsLayout.NO_PART ? null : layout.parts().get(target.part()).slotId();
    }

    void render(float alphaMult) {
        float alpha = alphaMult * state.visibility();
        float scale = layout.scale();
        if (alpha <= 0f || scale <= 0f) {
            return;
        }
        List<ShipPart> parts = layout.parts();
        for (int index = 0; index < parts.size(); index++) {
            ShipPart part = parts.get(index);
            float dim = state.dim(index);
            float partAlpha = alpha * (1f - DIM_ALPHA_LOSS * dim);
            float pivotX = layout.pivotScreenX(index);
            float pivotY = layout.pivotScreenY(index);
            float width = part.spriteWidth() * scale;
            float height = part.spriteHeight() * scale;
            Color tint = tintFor(index, dim);
            if (!views.draw(index, pivotX, pivotY, scale, tint, partAlpha)) {
                SpriteDraw.drawAtPivot(spriteCache, part.spritePath(), pivotX, pivotY, width, height, part.pivotX() * scale,
                        part.pivotY() * scale, tint, partAlpha, part.angleDeg());
            }
            float glow = state.glow(index);
            if (glow > 0f) {
                SpriteDraw.drawAtPivot(spriteCache, part.spritePath(), pivotX, pivotY, width, height, part.pivotX() * scale,
                        part.pivotY() * scale, GLOW_COLOUR, partAlpha * glow * GLOW_ALPHA, part.angleDeg(), true);
            }
        }
        renderLabel(alpha);
    }

    private void renderLabel(float alpha) {
        int hovered = state.hoveredPart();
        if (hovered == ShipPartsLayout.NO_PART || labels[hovered].isEmpty()) {
            return;
        }
        label.set(labels[hovered]);
        float halfWidth = label.width() / 2f + ChromeMetrics.EDGE_MARGIN;
        float labelX = Math.max(canvasLeft + halfWidth, Math.min(canvasRight - halfWidth, layout.partCentreX(hovered)));
        label.setAlpha(alpha).drawWithShadow(labelX, layout.partTop(hovered) + LABEL_GAP, Color.BLACK);
    }

    private Color tintFor(int part, float dim) {
        if (Float.compare(dim, tintDims[part]) != 0) {
            tintDims[part] = dim;
            tints[part] = new Color(channel(DIM_TINT.getRed(), dim), channel(DIM_TINT.getGreen(), dim), channel(DIM_TINT.getBlue(), dim));
        }
        return tints[part];
    }

    private static int channel(int dimmed, float dim) {
        return Math.round(Fade.lerp(COLOUR_CHANNEL_MAX, dimmed, dim));
    }

    void dispose() {
        label.dispose();
        views.cleanup();
    }
}
