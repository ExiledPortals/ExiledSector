package exiledsector.ui.decoration;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.items.hull.ShipSection;
import org.lwjgl.util.vector.Vector2f;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ShipAnchors {

    static final HullPoint CENTRE = new HullPoint(0f, 0f);
    static final float ARMOR_RAY_FORWARD = 0.35f;
    static final float ARMOR_EDGE_INSET = 0.85f;
    static final int PULL_IN_STEPS = 10;
    private static final float PARALLEL_TOLERANCE = 1e-6f;

    private final Map<ShipSection, HullPoint> anchorsBySection;

    private ShipAnchors(Map<ShipSection, HullPoint> anchorsBySection) {
        this.anchorsBySection = anchorsBySection;
    }

    public HullPoint forSection(ShipSection section) {
        return anchorsBySection.getOrDefault(section, CENTRE);
    }

    public static ShipAnchors of(RefitShipPortrait portrait) {
        return of(portrait.hullSpec(), portrait.visuals(), portrait.spriteWidth(), portrait.spriteHeight());
    }

    ShipAnchors placedOn(HullModule module) {
        double angleRad = Math.toRadians(module.angleDeg());
        float angleCos = (float) Math.cos(angleRad);
        float angleSin = (float) Math.sin(angleRad);
        Map<ShipSection, HullPoint> placed = new EnumMap<>(ShipSection.class);
        anchorsBySection.forEach((section, anchor) -> placed.put(section, new HullPoint(
                module.forwardOffset() + HullFrame.rotatedX(anchor.forward(), anchor.left(), angleCos, angleSin),
                module.leftOffset() + HullFrame.rotatedY(anchor.forward(), anchor.left(), angleCos, angleSin))));
        return new ShipAnchors(placed);
    }

    static ShipAnchors of(ShipHullSpecAPI hullSpec, FleetHullVisuals visuals, float spriteWidth, float spriteHeight) {
        float centreY = visuals.hasCenter() ? visuals.centerY() : spriteHeight / 2f;
        float frontExtent = Math.max(1f, spriteHeight - centreY);
        float rearExtent = Math.max(1f, centreY);
        float halfBeam = Math.max(1f, spriteWidth / 2f);
        List<WeaponSlotAPI> weaponSlots = hullSpec == null ? List.of() : hullSpec.getAllWeaponSlotsCopy();
        Map<ShipSection, HullPoint> anchors = new EnumMap<>(ShipSection.class);
        anchors.put(ShipSection.BRIDGE, new HullPoint(frontExtent * 0.45f, 0f));
        anchors.put(ShipSection.CREW_QUARTERS, new HullPoint(frontExtent * 0.1f, halfBeam * 0.4f));
        anchors.put(ShipSection.REACTOR, new HullPoint(-rearExtent * 0.25f, 0f));
        anchors.put(ShipSection.ARMOR_PLATING, new HullPoint(frontExtent * 0.3f, halfBeam * 0.85f));
        anchors.put(ShipSection.PHASE_COIL, new HullPoint(-rearExtent * 0.05f, -halfBeam * 0.35f));
        anchors.put(ShipSection.ENGINE_ROOM, engineAnchor(visuals.flames(), rearExtent));
        anchors.put(ShipSection.WEAPON_MOUNT, weaponAnchor(weaponSlots, frontExtent));
        anchors.put(ShipSection.FLIGHT_DECK, launchBayAnchor(weaponSlots, halfBeam));
        anchors.put(ShipSection.SHIELD_GENERATOR, shieldAnchor(hullSpec, frontExtent, halfBeam));
        List<HullPoint> outline = visuals.outline();
        if (outline.size() >= 3) {
            anchors.put(ShipSection.ARMOR_PLATING, armorAnchor(outline, anchors.get(ShipSection.ARMOR_PLATING)));
            if (contains(outline, CENTRE)) {
                anchors.replaceAll((section, anchor) -> section == ShipSection.ARMOR_PLATING ? anchor : pullInside(outline, anchor));
            }
        }
        return new ShipAnchors(anchors);
    }

    static HullPoint armorAnchor(List<HullPoint> outline, HullPoint fallback) {
        HullPoint armorEdge = rayExit(outline, ARMOR_RAY_FORWARD, 1f);
        return armorEdge == null ? fallback : scaled(armorEdge, ARMOR_EDGE_INSET);
    }

    static HullPoint engineAnchor(List<FleetHullVisuals.EngineFlame> flames, float rearExtent) {
        FleetHullVisuals.EngineFlame mainFlame = null;
        for (FleetHullVisuals.EngineFlame flame : flames) {
            if (mainFlame == null || beatsAsMainFlame(flame, mainFlame)) {
                mainFlame = flame;
            }
        }
        return mainFlame == null ? new HullPoint(-rearExtent * 0.8f, 0f)
                : new HullPoint(mainFlame.forwardOffset() * 0.9f, mainFlame.leftOffset());
    }

    private static boolean beatsAsMainFlame(FleetHullVisuals.EngineFlame flame, FleetHullVisuals.EngineFlame mainFlame) {
        if (flame.width() != mainFlame.width()) {
            return flame.width() > mainFlame.width();
        }
        if (Math.abs(flame.leftOffset()) != Math.abs(mainFlame.leftOffset())) {
            return Math.abs(flame.leftOffset()) < Math.abs(mainFlame.leftOffset());
        }
        return flame.leftOffset() > mainFlame.leftOffset();
    }

    private static HullPoint weaponAnchor(List<WeaponSlotAPI> weaponSlots, float frontExtent) {
        WeaponSlotAPI largestSlot = null;
        for (WeaponSlotAPI slot : weaponSlots) {
            if (isWeaponMount(slot) && (largestSlot == null || slot.getSlotSize().ordinal() > largestSlot.getSlotSize().ordinal()
                    || slot.getSlotSize() == largestSlot.getSlotSize() && slot.getLocation().x > largestSlot.getLocation().x)) {
                largestSlot = slot;
            }
        }
        return largestSlot == null ? new HullPoint(frontExtent * 0.6f, 0f) : anchorAt(largestSlot.getLocation());
    }

    private static boolean isWeaponMount(WeaponSlotAPI slot) {
        return slot.getLocation() != null && slot.getSlotSize() != null && !slot.isDecorative() && !slot.isSystemSlot()
                && !slot.isStationModule() && slot.getWeaponType() != WeaponType.LAUNCH_BAY;
    }

    static HullPoint launchBayAnchor(List<WeaponSlotAPI> weaponSlots, float halfBeam) {
        Vector2f innermostBay = null;
        for (WeaponSlotAPI slot : weaponSlots) {
            Vector2f bay = slot.getLocation();
            if (slot.getWeaponType() == WeaponType.LAUNCH_BAY && bay != null && (innermostBay == null || beatsAsInnermostBay(bay, innermostBay))) {
                innermostBay = bay;
            }
        }
        return innermostBay == null ? new HullPoint(0f, -halfBeam * 0.45f) : anchorAt(innermostBay);
    }

    private static boolean beatsAsInnermostBay(Vector2f bay, Vector2f innermostBay) {
        float distanceSquared = bay.lengthSquared();
        float innermostDistanceSquared = innermostBay.lengthSquared();
        if (distanceSquared != innermostDistanceSquared) {
            return distanceSquared < innermostDistanceSquared;
        }
        if (bay.x != innermostBay.x) {
            return bay.x > innermostBay.x;
        }
        return bay.y > innermostBay.y;
    }

    static HullPoint shieldAnchor(ShipHullSpecAPI hullSpec, float frontExtent, float halfBeam) {
        ShipHullSpecAPI.ShieldSpecAPI shieldSpec = hullSpec == null ? null : hullSpec.getShieldSpec();
        if (shieldSpec != null && hasShield(hullSpec)) {
            return new HullPoint(shieldSpec.getCenterX(), shieldSpec.getCenterY());
        }
        return new HullPoint(frontExtent * 0.15f, -halfBeam * 0.2f);
    }

    private static boolean hasShield(ShipHullSpecAPI hullSpec) {
        ShieldType shieldType = hullSpec.getShieldType();
        return shieldType == ShieldType.FRONT || shieldType == ShieldType.OMNI;
    }

    static boolean contains(List<HullPoint> outline, HullPoint point) {
        boolean inside = false;
        for (int i = 0, j = outline.size() - 1; i < outline.size(); j = i++) {
            HullPoint current = outline.get(i);
            HullPoint previous = outline.get(j);
            boolean straddles = (current.left() > point.left()) != (previous.left() > point.left());
            if (straddles && point.forward() < (previous.forward() - current.forward()) * (point.left() - current.left())
                    / (previous.left() - current.left()) + current.forward()) {
                inside = !inside;
            }
        }
        return inside;
    }

    static HullPoint rayExit(List<HullPoint> outline, float directionForward, float directionLeft) {
        float furthest = -1f;
        for (int i = 0, j = outline.size() - 1; i < outline.size(); j = i++) {
            HullPoint start = outline.get(j);
            float edgeForward = outline.get(i).forward() - start.forward();
            float edgeLeft = outline.get(i).left() - start.left();
            float denominator = directionForward * edgeLeft - directionLeft * edgeForward;
            if (Math.abs(denominator) < PARALLEL_TOLERANCE) {
                continue;
            }
            float rayDistance = (start.forward() * edgeLeft - start.left() * edgeForward) / denominator;
            float edgeShare = (start.forward() * directionLeft - start.left() * directionForward) / denominator;
            if (rayDistance > 0f && edgeShare >= 0f && edgeShare <= 1f) {
                furthest = Math.max(furthest, rayDistance);
            }
        }
        return furthest > 0f ? new HullPoint(directionForward * furthest, directionLeft * furthest) : null;
    }

    static HullPoint pullInside(List<HullPoint> outline, HullPoint anchor) {
        for (int step = 0; step < PULL_IN_STEPS; step++) {
            HullPoint candidate = scaled(anchor, 1f - step / (float) PULL_IN_STEPS);
            if (contains(outline, candidate)) {
                return candidate;
            }
        }
        return CENTRE;
    }

    private static HullPoint scaled(HullPoint anchor, float share) {
        return new HullPoint(anchor.forward() * share, anchor.left() * share);
    }

    private static HullPoint anchorAt(Vector2f location) {
        return new HullPoint(location.x, location.y);
    }
}
