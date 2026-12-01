package exiledsector.ui;

import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.i18n.Translation;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.decoration.TreeFactionColours;
import exiledsector.ui.hyperspace.HyperspaceAnchor;
import exiledsector.ui.util.SpriteDraw;
import exiledsector.ui.util.TextLabel;
import org.lwjgl.input.Keyboard;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

final class VolumeCompass {

    record Destination(String volume, float treeX, float treeY, Color colour, String label) {
    }

    static final String ARROW_PATH = "graphics/icons/fleet0.png";
    static final String GLOW_PATH = "graphics/fx/hit_glow.png";
    private static final float GROW_SECONDS = 1f;
    private static final float FADE_OUT_SECONDS = 0.15f;
    private static final float ARROW_WIDTH = 50f;
    private static final float ARROW_HEIGHT = 40f;
    private static final float ICON_RADIUS = 30f;
    private static final float ICON_GAP = 10f;
    private static final float OUTLINE_SCALE = 1.22f;
    private static final float HALO_SCALE = 3.2f;
    private static final float HALO_ALPHA = 0.7f;
    private static final float BLOOM_ALPHA = 0.45f;
    private static final float PULSE_SECONDS = 1.6f;
    private static final float PULSE_DEPTH = 0.3f;
    private static final float HOVER_SCALE = 1.18f;
    private static final float HOVERABLE_GROWTH = 0.5f;
    private static final float POP_OVERSHOOT = 1.70158f;
    private static final float TOOLTIP_PADDING = 10f;
    private static final float TOOLTIP_WIDTH_SAFETY_MARGIN = 8f;
    private static final float TOOLTIP_MAX_HEIGHT = 200f;
    private static final Color OUTLINE_COLOUR = Color.BLACK;
    private static final Color HOVER_BLOOM_COLOUR = Color.WHITE;

    private final SpriteCache sprites = new SpriteCache(VolumeCompass.class);
    private final Predicate<SkillNode> hidden;
    private final TooltipText tooltipText = SkillTreePanelStyle.tooltipText();
    private final TextLabel tooltipLabel = new TextLabel(tooltipText.body(), SkillTreePanelStyle.TOOLTIP_BODY_COLOR);
    private final Map<String, Color> colourByVolume = new HashMap<>();
    private List<Destination> destinations = List.of();
    private List<VolumeCompassLayout.Pointer<Destination>> pointers = List.of();
    private boolean held;
    private float growth;
    private float visibility;
    private float elapsedSeconds;

    VolumeCompass(Predicate<SkillNode> hidden) {
        this.hidden = hidden;
    }

    static boolean altHeld() {
        return Keyboard.isCreated() && (Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU));
    }

    void advance(float amount, boolean wanted, PositionAPI canvasPosition, TreeViewport viewport, VolumeCompassLayout.IconBlocker blocker) {
        elapsedSeconds += amount;
        if (wanted && !held) {
            destinations = discoveredDestinations();
            growth = 0f;
        }
        held = wanted;
        if (held) {
            growth = Fade.step(growth, true, amount / GROW_SECONDS);
            visibility = 1f;
        } else {
            visibility = Fade.step(visibility, false, amount / FADE_OUT_SECONDS);
        }
        if (held) {
            pointers = VolumeCompassLayout.place(headings(viewport), canvasRect(canvasPosition), ICON_RADIUS, ICON_GAP, blocker);
        } else if (visibility <= 0f) {
            pointers = List.of();
        }
    }

    boolean isShown() {
        return visibility > 0f && !pointers.isEmpty();
    }

    Destination destinationAt(float x, float y) {
        if (!held || growth < HOVERABLE_GROWTH) {
            return null;
        }
        for (VolumeCompassLayout.Pointer<Destination> pointer : pointers) {
            float dx = x - pointer.x();
            float dy = y - pointer.y();
            if (dx * dx + dy * dy <= ICON_RADIUS * ICON_RADIUS) {
                return pointer.target();
            }
        }
        return null;
    }

    void render(float alphaMult, Destination hovered) {
        if (!isShown()) {
            return;
        }
        float scale = pop(growth);
        float alpha = alphaMult * visibility;
        float pulse = 1f - PULSE_DEPTH + PULSE_DEPTH * Fade.pulse(Fade.cycle(elapsedSeconds, PULSE_SECONDS) * (float) Math.PI * 2f);
        for (VolumeCompassLayout.Pointer<Destination> pointer : pointers) {
            boolean isHovered = pointer.target().equals(hovered);
            drawPointer(pointer, scale * (isHovered ? HOVER_SCALE : 1f), alpha, isHovered ? 1f : pulse, isHovered);
        }
    }

    void renderTooltip(Destination hovered, float mouseX, float mouseY, float alphaMult) {
        if (hovered == null || !tooltipText.fontsLoaded()) {
            return;
        }
        String text = Translation.msg("ui.volumeCompass.travel").arg("volume", hovered.label()).text();
        tooltipLabel.refresh(text, label -> label.setWrapped(text, tooltipText.maxTextWidth(), TOOLTIP_MAX_HEIGHT));
        float boxWidth = (float) Math.ceil(tooltipLabel.width() + TOOLTIP_PADDING * 2f + TOOLTIP_WIDTH_SAFETY_MARGIN);
        float boxHeight = (float) Math.ceil(tooltipLabel.height() + TOOLTIP_PADDING * 2f);
        float boxLeft = SkillTreePanelStyle.cursorBoxLeft(mouseX, boxWidth);
        float boxBottom = SkillTreePanelStyle.cursorBoxBottom(mouseY, boxHeight);
        SkillTreePanelStyle.drawTooltipBackground(boxLeft, boxBottom, boxWidth, boxHeight, alphaMult, hovered.colour());
        tooltipLabel.setAlpha(alphaMult).draw(boxLeft + TOOLTIP_PADDING, boxBottom + boxHeight - TOOLTIP_PADDING);
    }

    private void drawPointer(VolumeCompassLayout.Pointer<Destination> pointer, float scale, float alpha, float glow, boolean hovered) {
        if (scale <= 0f) {
            return;
        }
        Color colour = pointer.target().colour();
        float width = ARROW_WIDTH * scale;
        float height = ARROW_HEIGHT * scale;
        float halo = ARROW_WIDTH * HALO_SCALE * scale;
        float angle = pointer.angleDegrees();
        SpriteDraw.drawAdditiveAtCenter(sprites, GLOW_PATH, pointer.x(), pointer.y(), halo, halo, colour, Math.min(1f, alpha * HALO_ALPHA * glow));
        SpriteDraw.drawAtCenter(sprites, ARROW_PATH, pointer.x(), pointer.y(), width * OUTLINE_SCALE, height * OUTLINE_SCALE, OUTLINE_COLOUR, alpha,
                angle);
        SpriteDraw.drawAtCenter(sprites, ARROW_PATH, pointer.x(), pointer.y(), width, height, colour, alpha, angle);
        SpriteDraw.drawAdditiveAtCenter(sprites, ARROW_PATH, pointer.x(), pointer.y(), width, height, hovered ? HOVER_BLOOM_COLOUR : colour,
                Math.min(1f, alpha * BLOOM_ALPHA * glow), angle);
    }

    static float pop(float progress) {
        float remaining = Fade.unit(progress) - 1f;
        return 1f + (POP_OVERSHOOT + 1f) * remaining * remaining * remaining + POP_OVERSHOOT * remaining * remaining;
    }

    private List<VolumeCompassLayout.Heading<Destination>> headings(TreeViewport viewport) {
        List<VolumeCompassLayout.Heading<Destination>> headings = new ArrayList<>(destinations.size());
        for (Destination destination : destinations) {
            headings.add(new VolumeCompassLayout.Heading<>(destination, viewport.screenX(destination.treeX()), viewport.screenY(destination.treeY())));
        }
        return headings;
    }

    private static ScreenRect canvasRect(PositionAPI canvasPosition) {
        return new ScreenRect(canvasPosition.getX(), canvasPosition.getY(), canvasPosition.getWidth(), canvasPosition.getHeight());
    }

    private List<Destination> discoveredDestinations() {
        Set<String> discovered = discoveredVolumes();
        List<Destination> found = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (HyperspaceAnchor anchor : HyperspaceAnchor.collect(SkillTree.getDecorations())) {
            String volume = anchor.volume();
            if (discovered.contains(volume) && seen.add(volume)) {
                found.add(new Destination(volume, anchor.x(), anchor.y(), colour(volume), Translation.text("hyperspace.volume." + volume)));
            }
        }
        return found;
    }

    private Set<String> discoveredVolumes() {
        Set<String> discovered = new HashSet<>();
        for (SkillNode node : SkillTree.getAllNodes().values()) {
            String volume = node.getVolume();
            if (volume != null && !discovered.contains(volume) && !hidden.test(node)) {
                discovered.add(volume);
            }
        }
        return discovered;
    }

    private Color colour(String volume) {
        return colourByVolume.computeIfAbsent(volume, key -> {
            Color colour = TreeFactionColours.volumeColour(key);
            return colour == null ? SkillTreePanelStyle.GLOW_COLOR : colour;
        });
    }
}
