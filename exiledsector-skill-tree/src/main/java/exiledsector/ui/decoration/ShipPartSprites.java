package exiledsector.ui.decoration;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.skills.skilleffect.render.SpriteCache;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class ShipPartSprites {

    private static final Comparator<Map.Entry<String, HullModule>> LARGEST_FIRST =
            Comparator.comparingDouble(entry -> -entry.getValue().sizeNum());

    private ShipPartSprites() {
    }

    public static List<ShipPart> inDrawOrder(ShipVariantAPI parentVariant) {
        ShipHullSpecAPI hullSpec = parentVariant == null ? null : parentVariant.getHullSpec();
        String spritePath = hullSpec == null ? null : hullSpec.getSpriteName();
        SpriteAPI texture = spritePath == null ? null : new SpriteCache(ShipPartSprites.class).texture(spritePath);
        if (texture == null) {
            return List.of();
        }
        FleetHullVisuals visuals = FleetHullVisuals.of(hullSpec);
        List<Map.Entry<String, HullModule>> under = new ArrayList<>();
        List<Map.Entry<String, HullModule>> over = new ArrayList<>();
        for (Map.Entry<String, HullModule> slotModule : HullModules.bySlot(parentVariant).entrySet()) {
            (slotModule.getValue().underParent() ? under : over).add(slotModule);
        }
        under.sort(LARGEST_FIRST);
        over.sort(LARGEST_FIRST);
        List<ShipPart> parts = new ArrayList<>(under.size() + over.size() + 1);
        under.forEach(slotModule -> parts.add(part(slotModule)));
        parts.add(ShipPart.core(spritePath, texture.getWidth(), texture.getHeight(), visuals.centerX(), visuals.centerY()));
        over.forEach(slotModule -> parts.add(part(slotModule)));
        return List.copyOf(parts);
    }

    private static ShipPart part(Map.Entry<String, HullModule> slotModule) {
        HullModule module = slotModule.getValue();
        return ShipPart.module(slotModule.getKey(), module.spritePath(), module.spriteWidth(), module.spriteHeight(), module.centerX(),
                module.centerY(), module.forwardOffset(), module.leftOffset(), module.angleDeg());
    }
}
