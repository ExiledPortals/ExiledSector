package exiledsector.ui.refit;

import com.fs.graphics.Sprite;
import exiledsector.ui.util.BorderedPanel;

import java.awt.Color;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class VanillaTooltipBorder {

    static final String TOOLTIP_CLASS = "com.fs.starfarer.ui.impl.StandardTooltipV2";
    static final String LEFT_EDGE_FIELD = "left";
    static final String RIGHT_EDGE_FIELD = "right";
    static final String TEXTURE_ID_FIELD = "textureId";

    private record SpriteSlot(MethodHandle getter, MethodHandle setter) {
    }

    private final MethodHandle leftEdgeGetter;
    private final MethodHandle rightEdgeGetter;
    private final MethodHandle textureIdGetter;
    private final Map<Class<?>, List<SpriteSlot>> spriteSlotsByEdgeClass = new HashMap<>();
    private final Map<Color, Map<String, Sprite>> tintedEdgesByTint = new HashMap<>();

    private VanillaTooltipBorder(MethodHandle leftEdgeGetter, MethodHandle rightEdgeGetter, MethodHandle textureIdGetter) {
        this.leftEdgeGetter = leftEdgeGetter;
        this.rightEdgeGetter = rightEdgeGetter;
        this.textureIdGetter = textureIdGetter;
    }

    static VanillaTooltipBorder resolve() throws Throwable {
        Class<?> tooltipClass = Class.forName(TOOLTIP_CLASS);
        if (!BorderedPanel.loadTintableEdges()) {
            throw new IllegalStateException("the tintable tooltip edge textures did not load");
        }
        return new VanillaTooltipBorder(getter(tooltipClass, LEFT_EDGE_FIELD), getter(tooltipClass, RIGHT_EDGE_FIELD),
                getter(Sprite.class, TEXTURE_ID_FIELD));
    }

    Object leftEdge(Object tooltip) throws Throwable {
        return leftEdgeGetter.invoke(tooltip);
    }

    void tint(Object tooltip, Color tint) throws Throwable {
        tintEdge(leftEdgeGetter.invoke(tooltip), tint);
        tintEdge(rightEdgeGetter.invoke(tooltip), tint);
    }

    private void tintEdge(Object edge, Color tint) throws Throwable {
        if (edge == null) return;
        for (SpriteSlot slot : spriteSlots(edge.getClass())) {
            Object current = slot.getter().invoke(edge);
            if (current instanceof Sprite sprite) {
                String tintablePath = BorderedPanel.tintableEdgeFor((String) textureIdGetter.invoke(sprite));
                if (tintablePath != null) {
                    slot.setter().invoke(edge, tintedEdge(tintablePath, tint));
                }
            }
        }
    }

    private Sprite tintedEdge(String tintablePath, Color tint) {
        return tintedEdgesByTint.computeIfAbsent(tint, key -> new HashMap<>()).computeIfAbsent(tintablePath, path -> {
            Sprite sprite = new Sprite(path);
            sprite.setColor(tint);
            return sprite;
        });
    }

    private List<SpriteSlot> spriteSlots(Class<?> edgeClass) throws Throwable {
        List<SpriteSlot> slots = spriteSlotsByEdgeClass.get(edgeClass);
        if (slots != null) return slots;
        slots = new ArrayList<>();
        MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(edgeClass, MethodHandles.lookup());
        for (UiReflection.DeclaredField field : UiReflection.instanceFields(edgeClass)) {
            if (field.type() == Sprite.class && field.owner() == edgeClass) {
                slots.add(new SpriteSlot(lookup.findGetter(edgeClass, field.name(), Sprite.class),
                        lookup.findSetter(edgeClass, field.name(), Sprite.class)));
            }
        }
        if (slots.isEmpty()) {
            throw new IllegalStateException("the tooltip edge " + edgeClass.getName() + " holds no sprites");
        }
        spriteSlotsByEdgeClass.put(edgeClass, slots);
        return slots;
    }

    private static MethodHandle getter(Class<?> owner, String fieldName) throws Throwable {
        for (UiReflection.DeclaredField field : UiReflection.instanceFields(owner)) {
            if (field.name().equals(fieldName)) {
                return MethodHandles.privateLookupIn(field.owner(), MethodHandles.lookup()).findGetter(field.owner(), field.name(), field.type());
            }
        }
        throw new NoSuchFieldException(owner.getName() + "." + fieldName);
    }
}
