package exiledsector.ui.decoration;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.util.SpriteDraw;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class ShipModuleParts {

    public record Part(String slotId) {

        public static final Part PARENT = new Part(null);
    }

    private record ModulePart(Part part, HullModule module, List<HullPoint> outline, ShipAnchors anchors) {
    }

    static final Color UNSELECTED_TINT = new Color(171, 171, 171);
    private static final Color GLOW_COLOUR = new Color(170, 215, 255);
    private static final float GLOW_ALPHA = 0.35f;
    private static final Comparator<ModulePart> OVER_PARENT_FIRST = Comparator.comparing(modulePart -> modulePart.module().underParent());

    private final RefitShipPortrait parentPortrait;
    private final List<ModulePart> moduleParts;
    private final SpriteCache spriteCache = new SpriteCache(ShipModuleParts.class);

    private ShipModuleParts(RefitShipPortrait parentPortrait, List<ModulePart> moduleParts) {
        this.parentPortrait = parentPortrait;
        this.moduleParts = moduleParts;
    }

    public static ShipModuleParts of(RefitShipPortrait parentPortrait, ShipVariantAPI parentVariant, Collection<String> selectableSlots) {
        Map<String, HullModule> modulesBySlot = HullModules.bySlot(parentVariant);
        List<ModulePart> moduleParts = new ArrayList<>();
        for (String slotId : selectableSlots) {
            HullModule module = modulesBySlot.get(slotId);
            ShipVariantAPI moduleVariant = HullModules.moduleVariant(parentVariant, slotId);
            ShipHullSpecAPI moduleHull = moduleVariant == null ? null : moduleVariant.getHullSpec();
            if (module != null && moduleHull != null) {
                FleetHullVisuals visuals = FleetHullVisuals.of(moduleHull);
                ShipAnchors anchors = ShipAnchors.of(moduleHull, visuals, module.spriteWidth(), module.spriteHeight()).placedOn(module);
                moduleParts.add(new ModulePart(new Part(slotId), module, visuals.outline(), anchors));
            }
        }
        moduleParts.sort(OVER_PARENT_FIRST);
        return new ShipModuleParts(parentPortrait, List.copyOf(moduleParts));
    }

    public ShipAnchors anchors(Part shown) {
        ModulePart shownModule = moduleOf(shown);
        return shownModule == null ? ShipAnchors.of(parentPortrait) : shownModule.anchors();
    }

    public Part partAt(InspectedShip ship, float pointerX, float pointerY) {
        HullPoint point = ship.pointAt(pointerX, pointerY);
        for (ModulePart modulePart : moduleParts) {
            if (!modulePart.module().underParent() && covers(modulePart, point)) {
                return modulePart.part();
            }
        }
        FleetHullVisuals parentVisuals = parentPortrait.visuals();
        if (covers(parentVisuals.outline(), parentPortrait.spriteWidth(), parentPortrait.spriteHeight(), parentVisuals.centerX(),
                parentVisuals.centerY(), point)) {
            return Part.PARENT;
        }
        for (ModulePart modulePart : moduleParts) {
            if (modulePart.module().underParent() && covers(modulePart, point)) {
                return modulePart.part();
            }
        }
        return null;
    }

    public void draw(InspectedShip ship, Part shown, RefitShipPortrait shownModulePortrait, Part hovered, float alpha) {
        ModulePart shownModule = shownModulePortrait == null ? null : moduleOf(shown);
        parentPortrait.drawAtPivot(ship.screenX(), ship.screenY(), ship.screenScale(), ship.facingDeg(), alpha,
                shownModule == null ? Color.WHITE : UNSELECTED_TINT);
        if (shownModule != null) {
            HullModule module = shownModule.module();
            shownModulePortrait.drawAtPivot(moduleScreenX(module, ship), moduleScreenY(module, ship), ship.screenScale(),
                    module.facingDeg(ship.facingDeg()), alpha, Color.WHITE);
        }
        if (hovered != null && !hovered.equals(shown)) {
            drawGlow(ship, hovered, alpha * GLOW_ALPHA);
        }
    }

    private void drawGlow(InspectedShip ship, Part hovered, float alpha) {
        float screenScale = ship.screenScale();
        if (hovered.slotId() == null) {
            FleetHullVisuals parentVisuals = parentPortrait.visuals();
            drawGlowSprite(parentPortrait.spritePath(), ship.screenX(), ship.screenY(), parentPortrait.spriteWidth(), parentPortrait.spriteHeight(),
                    parentVisuals.centerX(), parentVisuals.centerY(), screenScale, ship.facingDeg(), alpha);
            return;
        }
        ModulePart hoveredModule = moduleOf(hovered);
        if (hoveredModule != null) {
            HullModule module = hoveredModule.module();
            drawGlowSprite(module.spritePath(), moduleScreenX(module, ship), moduleScreenY(module, ship), module.spriteWidth(), module.spriteHeight(),
                    module.centerX(), module.centerY(), screenScale, module.facingDeg(ship.facingDeg()), alpha);
        }
    }

    private void drawGlowSprite(String spritePath, float pivotScreenX, float pivotScreenY, float spriteWidth, float spriteHeight, float centerX,
                                float centerY, float screenScale, float facingDeg, float alpha) {
        SpriteDraw.drawAtPivot(spriteCache, spritePath, pivotScreenX, pivotScreenY, spriteWidth * screenScale, spriteHeight * screenScale,
                pivotOrMiddle(centerX, spriteWidth) * screenScale, pivotOrMiddle(centerY, spriteHeight) * screenScale, GLOW_COLOUR, alpha,
                facingDeg - HullEngines.SPRITE_ANGLE_OFFSET, true);
    }

    private ModulePart moduleOf(Part part) {
        if (part == null || part.slotId() == null) {
            return null;
        }
        for (ModulePart modulePart : moduleParts) {
            if (modulePart.part().equals(part)) {
                return modulePart;
            }
        }
        return null;
    }

    private static boolean covers(ModulePart modulePart, HullPoint parentPoint) {
        HullModule module = modulePart.module();
        return covers(modulePart.outline(), module.spriteWidth(), module.spriteHeight(), module.centerX(), module.centerY(),
                inModuleFrame(module, parentPoint));
    }

    static boolean covers(List<HullPoint> outline, float spriteWidth, float spriteHeight, float centerX, float centerY, HullPoint point) {
        if (outline.size() >= 3) {
            return ShipAnchors.contains(outline, point);
        }
        float pivotX = pivotOrMiddle(centerX, spriteWidth);
        float pivotY = pivotOrMiddle(centerY, spriteHeight);
        return point.forward() >= -pivotY && point.forward() <= spriteHeight - pivotY && point.left() >= pivotX - spriteWidth && point.left() <= pivotX;
    }

    static HullPoint inModuleFrame(HullModule module, HullPoint parentPoint) {
        double reverseAngleRad = Math.toRadians(-module.angleDeg());
        float reverseCos = (float) Math.cos(reverseAngleRad);
        float reverseSin = (float) Math.sin(reverseAngleRad);
        float forward = parentPoint.forward() - module.forwardOffset();
        float left = parentPoint.left() - module.leftOffset();
        return new HullPoint(HullFrame.rotatedX(forward, left, reverseCos, reverseSin), HullFrame.rotatedY(forward, left, reverseCos, reverseSin));
    }

    private static float pivotOrMiddle(float pivot, float spriteSize) {
        return Float.isNaN(pivot) ? spriteSize / 2f : pivot;
    }

    private static float moduleScreenX(HullModule module, InspectedShip ship) {
        double facingRad = Math.toRadians(ship.facingDeg());
        return module.screenX(ship.screenX(), (float) Math.cos(facingRad), (float) Math.sin(facingRad), ship.screenScale());
    }

    private static float moduleScreenY(HullModule module, InspectedShip ship) {
        double facingRad = Math.toRadians(ship.facingDeg());
        return module.screenY(ship.screenY(), (float) Math.cos(facingRad), (float) Math.sin(facingRad), ship.screenScale());
    }
}
