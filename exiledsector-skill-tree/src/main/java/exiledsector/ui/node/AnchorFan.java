package exiledsector.ui.node;

import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.anchor.WormholeAnchor;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.SkillTreePanelStyle;
import exiledsector.ui.TitleBodyTooltip;
import exiledsector.ui.TreeLayers;
import exiledsector.ui.TreeViewport;
import exiledsector.ui.cargo.AnimatedItemIcons;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.SpriteDraw;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

import static exiledsector.ui.node.NodeMetrics.NODE_SIZE;

public final class AnchorFan {

    public record Slot(int index, WormholeAnchor anchor) {

        public boolean opensStorage() {
            return anchor == null;
        }
    }

    static final String STORAGE_ICON_PATH = "graphics/exiledSector/ui/socket_storage.png";
    static final float OPEN_SECONDS = 0.35f;
    static final float SURROUNDING_DIM = 0.45f;
    private static final float SPIRAL_TURN_RADIANS = (float) (0.5 * Math.PI);
    private static final float HOVERABLE_EXPANSION = 0.6f;
    private static final float SLOT_SIZE = 56f;
    private static final float SLOT_GAP = 16f;
    private static final float SOCKET_CLEARANCE = 18f;
    private static final float GROWN_FROM = 0.5f;
    private static final float HOVER_SCALE = 1.15f;
    private static final float ANCHOR_ICON_SHARE = 0.8f;
    private static final String DISC_TEXTURE = "graphics/fx/circle64.png";
    private static final Color DISC_COLOR = new Color(8, 12, 18);
    private static final float DISC_ALPHA = 0.85f;
    private static final float WORMHOLE_RADIUS_SHARE = 0.9f;
    private static final float WORMHOLE_ALPHA = 0.35f;
    private static final float RING_WIDTH_SCALE = NodeBeams.widthScale(SLOT_SIZE / NODE_SIZE);
    private static final String PULSE_KEY_PREFIX = "anchorFan:";

    private final NodeRingArt ringArt = new NodeRingArt();
    private final NodeBeams beams = new NodeBeams(ringArt);
    private final WormholeArt wormholeArt = new WormholeArt(ringArt);
    private final SpriteCache sprites = new SpriteCache(AnchorFan.class);
    private final SkillTreePanelStyle panelStyle;
    private final TitleBodyTooltip tooltip = new TitleBodyTooltip();
    private Object tooltipSignature;
    private SkillNode socket;
    private List<Slot> slots = List.of();
    private Color[] slotColors = new Color[0];
    private String[] pulseKeys = new String[0];
    private Slot pulsedSlot;
    private float[] slotX = new float[0];
    private float[] slotY = new float[0];
    private boolean open;
    private float expansion;
    private Slot refusedSlot;
    private String refusalText;
    private TreeLayers.Focus focus = TreeLayers.Focus.NONE;

    public AnchorFan(SkillTreePanelStyle panelStyle) {
        this.panelStyle = panelStyle;
    }

    public static List<WormholeAnchor> distinctTypes(List<WormholeAnchor> freeAnchors, String socketedDefinitionId, Predicate<WormholeAnchor> fitsSocket) {
        Map<String, WormholeAnchor> firstOfType = new LinkedHashMap<>();
        for (WormholeAnchor anchor : freeAnchors) {
            String definitionId = anchor.definitionId();
            if (!definitionId.equals(socketedDefinitionId) && !firstOfType.containsKey(definitionId) && fitsSocket.test(anchor)) {
                firstOfType.put(definitionId, anchor);
            }
        }
        List<WormholeAnchor> types = new ArrayList<>(firstOfType.values());
        types.sort(Comparator.comparing(WormholeAnchor::name, String.CASE_INSENSITIVE_ORDER));
        return types;
    }

    public void open(SkillNode socketNode, List<WormholeAnchor> anchorTypes) {
        if (socketNode != socket) {
            expansion = 0f;
        }
        socket = socketNode;
        open = true;
        refusedSlot = null;
        refusalText = null;
        tooltipSignature = null;
        List<Slot> shownSlots = new ArrayList<>(anchorTypes.size() + 1);
        shownSlots.add(new Slot(0, null));
        for (WormholeAnchor anchor : anchorTypes) {
            shownSlots.add(new Slot(shownSlots.size(), anchor));
        }
        slots = List.copyOf(shownSlots);
        slotColors = new Color[slots.size()];
        pulseKeys = new String[slots.size()];
        for (int index = 0; index < slots.size(); index++) {
            WormholeAnchor anchor = slots.get(index).anchor();
            slotColors[index] = anchor == null ? panelStyle.getAccentColor() : anchor.color();
            pulseKeys[index] = PULSE_KEY_PREFIX + index;
        }
        pulsedSlot = null;
        slotX = new float[slots.size()];
        slotY = new float[slots.size()];
    }

    public void close() {
        open = false;
    }

    public boolean isOpen() {
        return open;
    }

    public SkillNode socket() {
        return open ? socket : null;
    }

    public List<Slot> slots() {
        return slots;
    }

    public void showRefusal(Slot slot, String text) {
        refusedSlot = slot;
        refusalText = text;
    }

    public void advance(float amount) {
        if (socket != null) {
            ringArt.advance(amount);
        }
        expansion = Fade.step(expansion, open, amount / OPEN_SECONDS);
        if (!open && expansion <= 0f) {
            socket = null;
            slots = List.of();
        }
        float surroundingAlpha = 1f - SURROUNDING_DIM * Fade.smooth(expansion);
        if (socket == null) {
            focus = TreeLayers.Focus.NONE;
        } else if (focus.node() != socket || focus.surroundingAlpha() != surroundingAlpha) {
            focus = new TreeLayers.Focus(socket, surroundingAlpha);
        }
    }

    public TreeLayers.Focus focus() {
        return focus;
    }

    public Slot slotAt(TreeLayers layers, float screenX, float screenY) {
        if (!open || socket == null || expansion < HOVERABLE_EXPANSION) {
            return null;
        }
        placeSlots(layers.viewportFor(socket));
        float hitRadius = SLOT_SIZE / 2f;
        for (int index = 0; index < slots.size(); index++) {
            float dx = screenX - slotX[index];
            float dy = screenY - slotY[index];
            if (dx * dx + dy * dy <= hitRadius * hitRadius) {
                return slots.get(index);
            }
        }
        return null;
    }

    public void render(TreeLayers layers, Slot hovered) {
        if (socket == null || expansion <= 0f) {
            return;
        }
        float shown = Fade.smooth(expansion);
        float alpha = layers.treeAlpha() * shown;
        if (alpha <= 0f) {
            return;
        }
        placeSlots(layers.viewportFor(socket));
        pulseOnHover(hovered);
        float grownSize = SLOT_SIZE * (GROWN_FROM + (1f - GROWN_FROM) * shown);
        for (int index = 0; index < slots.size(); index++) {
            Slot slot = slots.get(index);
            boolean slotHovered = slot.equals(hovered);
            float discSize = (slotHovered ? grownSize * HOVER_SCALE : grownSize) * NodeMetrics.ICON_INSET_RATIO;
            drawSlot(slot, slotX[index], slotY[index], discSize, slotColors[index], alpha);
            beams.nodeRing(slotX[index], slotY[index], NodeBeams.huggingRingRadius(discSize / 2f, RING_WIDTH_SCALE), null, ringLight(slot, slotHovered),
                    slotColors[index], pulseKeys[index], alpha, RING_WIDTH_SCALE);
        }
        beams.flush();
    }

    private void pulseOnHover(Slot hovered) {
        if (hovered != null && !hovered.equals(pulsedSlot) && hovered.index() < pulseKeys.length) {
            ringArt.startPulse(pulseKeys[hovered.index()]);
        }
        pulsedSlot = hovered;
    }

    private NodeBeams.RingLight ringLight(Slot slot, boolean hovered) {
        if (slot.equals(refusedSlot)) {
            return NodeBeams.RingLight.DULL;
        }
        return hovered ? NodeBeams.RingLight.LIT : NodeBeams.RingLight.BREATHING;
    }

    private void drawSlot(Slot slot, float centreX, float centreY, float discSize, Color slotColor, float alpha) {
        if (!slot.opensStorage()) {
            try (GlScope scope = GlScope.save(GlScope.DRAW_ATTRIBS).normalBlend()) {
                wormholeArt.drawDormant(centreX, centreY, discSize / 2f * WORMHOLE_RADIUS_SHARE, slotColor, alpha * WORMHOLE_ALPHA, 0f);
            }
        }
        if (slot.opensStorage()) {
            SpriteDraw.drawAtCenter(sprites, STORAGE_ICON_PATH, centreX, centreY, discSize, discSize, Color.WHITE, alpha);
        } else {
            SpriteDraw.drawAtCenter(sprites, DISC_TEXTURE, centreX, centreY, discSize, discSize, DISC_COLOR, alpha * DISC_ALPHA);
            float iconSize = discSize * ANCHOR_ICON_SHARE;
            AnimatedItemIcons.drawAtCenter(sprites, slot.anchor().iconPath(), centreX, centreY, iconSize, iconSize, Color.WHITE, alpha);
        }
    }

    public void renderTooltip(Slot hovered, float mouseX, float mouseY, float alphaMult) {
        if (hovered == null) {
            return;
        }
        String refusal = hovered.equals(refusedSlot) ? refusalText : null;
        Object signature = List.of(hovered, Objects.requireNonNullElse(refusal, ""));
        if (!signature.equals(tooltipSignature)) {
            tooltipSignature = signature;
            writeTooltip(hovered, refusal);
        }
        tooltip.draw(panelStyle, mouseX, mouseY, alphaMult);
    }

    private void writeTooltip(Slot hovered, String refusal) {
        if (hovered.opensStorage()) {
            tooltip.write(Translation.text("ui.socketItems.title"), List.of(Translation.styled("ui.anchorFan.storage")));
            return;
        }
        WormholeAnchor anchor = hovered.anchor();
        List<StyledText> lines = new ArrayList<>(anchor.detailLines());
        lines.add(refusal == null ? Translation.styled("ui.anchorFan.install") : StyledText.styled(refusal, Style.BAD));
        tooltip.write(anchor.name(), lines);
    }

    private void placeSlots(TreeViewport viewport) {
        float socketX = viewport.screenX(socket.getOffsetX());
        float socketY = viewport.screenY(socket.getOffsetY());
        float socketHalf = NODE_SIZE * viewport.zoom() * SkillTier.SOCKET.getSizeMultiplier() / 2f;
        float radius = AnchorFanLayout.radius(slots.size(), SLOT_SIZE, SLOT_GAP, socketHalf + SOCKET_CLEARANCE + SLOT_SIZE / 2f);
        float shown = Fade.smooth(expansion);
        double turn = SPIRAL_TURN_RADIANS * (1f - shown);
        for (int index = 0; index < slots.size(); index++) {
            double angle = AnchorFanLayout.angleRadians(index, slots.size()) + turn;
            slotX[index] = socketX + (float) Math.cos(angle) * radius * shown;
            slotY[index] = socketY + (float) Math.sin(angle) * radius * shown;
        }
    }
}
