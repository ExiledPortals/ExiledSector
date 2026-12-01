package exiledsector.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class VolumeCompassLayout {

    interface IconBlocker {
        boolean blocks(float centreX, float centreY, float iconRadius);
    }

    record Heading<T>(T target, float screenX, float screenY, boolean pinned) {
    }

    record Pointer<T>(T target, float x, float y, float angleDegrees) {
    }

    private static final float STEP_IN = 12f;
    private static final float MIN_REACH_IN_ICONS = 2f;
    private static final float SPRITE_POINTS_UP_DEGREES = 90f;
    static final float MIN_SEPARATION_DEGREES = 45f;

    private VolumeCompassLayout() {
    }

    static <T> List<Pointer<T>> place(List<Heading<T>> headings, ScreenRect canvas, float iconRadius, float iconGap, IconBlocker blocker) {
        float edgeInset = iconRadius + iconGap;
        ScreenRect ring = canvas.inflated(-edgeInset);
        float centreX = ring.centreX();
        float centreY = ring.centreY();
        List<Heading<T>> nearestFirst = new ArrayList<>(headings);
        nearestFirst.sort(Comparator.comparingDouble(heading -> squaredDistance(heading.screenX() - centreX, heading.screenY() - centreY)));
        List<Pointer<T>> placed = new ArrayList<>();
        float minimumSpacing = iconRadius * 2f + iconGap;
        float minimumReach = iconRadius * MIN_REACH_IN_ICONS;
        IconBlocker blockedOrTaken = (x, y, radius) -> blocker.blocks(x, y, radius) || !clearOf(placed, x, y, minimumSpacing);
        for (Heading<T> heading : nearestFirst) {
            if (heading.pinned() && !onScreen(heading, ring, iconRadius, blocker)) {
                Pointer<T> pointer = edgePointer(heading, ring, iconRadius, minimumReach, blockedOrTaken);
                if (pointer != null) {
                    placed.add(pointer);
                }
            }
        }
        for (Heading<T> heading : nearestFirst) {
            if (heading.pinned() || onScreen(heading, ring, iconRadius, blocker)) {
                continue;
            }
            Pointer<T> pointer = edgePointer(heading, ring, iconRadius, minimumReach, blocker);
            if (pointer != null && clearOf(placed, pointer.x(), pointer.y(), minimumSpacing) && aimsElsewhere(placed, pointer)) {
                placed.add(pointer);
            }
        }
        return placed;
    }

    private static boolean onScreen(Heading<?> heading, ScreenRect ring, float iconRadius, IconBlocker blocker) {
        return ring.contains(heading.screenX(), heading.screenY()) && !blocker.blocks(heading.screenX(), heading.screenY(), iconRadius);
    }

    private static <T> Pointer<T> edgePointer(Heading<T> heading, ScreenRect ring, float iconRadius, float minimumReach, IconBlocker blocker) {
        float centreX = ring.centreX();
        float centreY = ring.centreY();
        float towardX = heading.screenX() - centreX;
        float towardY = heading.screenY() - centreY;
        float length = (float) Math.sqrt(squaredDistance(towardX, towardY));
        if (length < 1f) {
            return null;
        }
        float unitX = towardX / length;
        float unitY = towardY / length;
        float reach = reachToEdge(unitX, unitY, ring.width() / 2f, ring.height() / 2f);
        while (reach >= minimumReach && blocker.blocks(centreX + unitX * reach, centreY + unitY * reach, iconRadius)) {
            reach -= STEP_IN;
        }
        if (reach < minimumReach) {
            return null;
        }
        float angle = (float) Math.toDegrees(Math.atan2(unitY, unitX)) - SPRITE_POINTS_UP_DEGREES;
        return new Pointer<>(heading.target(), centreX + unitX * reach, centreY + unitY * reach, angle);
    }

    private static float reachToEdge(float unitX, float unitY, float halfWidth, float halfHeight) {
        float reachX = Math.abs(unitX) > 1e-4f ? halfWidth / Math.abs(unitX) : Float.MAX_VALUE;
        float reachY = Math.abs(unitY) > 1e-4f ? halfHeight / Math.abs(unitY) : Float.MAX_VALUE;
        return Math.min(reachX, reachY);
    }

    private static boolean clearOf(List<? extends Pointer<?>> placed, float x, float y, float minimumSpacing) {
        for (Pointer<?> other : placed) {
            if (squaredDistance(other.x() - x, other.y() - y) < minimumSpacing * minimumSpacing) {
                return false;
            }
        }
        return true;
    }

    private static boolean aimsElsewhere(List<? extends Pointer<?>> placed, Pointer<?> candidate) {
        for (Pointer<?> other : placed) {
            float difference = Math.abs(other.angleDegrees() - candidate.angleDegrees()) % 360f;
            if (Math.min(difference, 360f - difference) < MIN_SEPARATION_DEGREES) {
                return false;
            }
        }
        return true;
    }

    private static float squaredDistance(float dx, float dy) {
        return dx * dx + dy * dy;
    }
}
