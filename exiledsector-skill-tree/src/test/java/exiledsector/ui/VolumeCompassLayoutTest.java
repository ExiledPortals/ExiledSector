package exiledsector.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VolumeCompassLayoutTest {

    private static final ScreenRect CANVAS = new ScreenRect(0f, 0f, 1000f, 600f);
    private static final float ICON_RADIUS = 30f;
    private static final float ICON_GAP = 10f;
    private static final VolumeCompassLayout.IconBlocker NOTHING_BLOCKS = (x, y, radius) -> false;

    @Test
    void pointersSitOnTheScreenEdgeFacingTheirVolume() {
        List<VolumeCompassLayout.Pointer<String>> pointers = place(NOTHING_BLOCKS, heading("east", 5000f, 300f), heading("north", 500f, 4000f));

        VolumeCompassLayout.Pointer<String> east = pointer(pointers, "east");
        assertEquals(1000f - ICON_RADIUS - ICON_GAP, east.x(), 0.01f);
        assertEquals(300f, east.y(), 0.01f);
        assertEquals(-90f, east.angleDegrees(), 0.01f);
        VolumeCompassLayout.Pointer<String> north = pointer(pointers, "north");
        assertEquals(600f - ICON_RADIUS - ICON_GAP, north.y(), 0.01f);
        assertEquals(0f, north.angleDegrees(), 0.01f);
    }

    @Test
    void volumesAlreadyOnScreenGetNoPointer() {
        assertTrue(place(NOTHING_BLOCKS, heading("visible", 700f, 400f)).isEmpty());
    }

    @Test
    void theNearerOfTwoVolumesInOneDirectionKeepsThePointer() {
        List<VolumeCompassLayout.Pointer<String>> pointers = place(NOTHING_BLOCKS, heading("far", 9000f, 310f), heading("near", 3000f, 300f));

        assertEquals(1, pointers.size());
        assertEquals("near", pointers.get(0).target());
    }

    @Test
    void pointersNeverOverlap() {
        List<VolumeCompassLayout.Pointer<String>> pointers = place(NOTHING_BLOCKS, heading("a", 5000f, 300f), heading("b", 5000f, 900f),
                heading("c", 5000f, 1500f), heading("d", 5000f, -400f), heading("e", -3000f, 300f), heading("f", 500f, -5000f));

        for (int first = 0; first < pointers.size(); first++) {
            for (int second = first + 1; second < pointers.size(); second++) {
                float dx = pointers.get(first).x() - pointers.get(second).x();
                float dy = pointers.get(first).y() - pointers.get(second).y();
                assertTrue(Math.sqrt(dx * dx + dy * dy) >= ICON_RADIUS * 2f + ICON_GAP);
            }
        }
        assertTrue(pointers.size() >= 3);
    }

    @Test
    void onlyTheNearestVolumeInEachDirectionGetsAPointer() {
        List<VolumeCompassLayout.Pointer<String>> pointers = place(NOTHING_BLOCKS, heading("near east", 3000f, 300f),
                heading("farther east-north-east", 6000f, 2000f), heading("west", -3000f, 300f));

        assertEquals(List.of("near east", "west"), pointers.stream().map(VolumeCompassLayout.Pointer::target).toList());
    }

    @Test
    void pinnedVolumesAlwaysGetAPointerWithoutOverlapping() {
        List<VolumeCompassLayout.Pointer<String>> pointers = place(NOTHING_BLOCKS, heading("near east", 3000f, 300f),
                pinned("allocated far east", 9000f, 310f), pinned("wormhole exit far east", 9500f, 290f));

        assertEquals(List.of("allocated far east", "wormhole exit far east"), pointers.stream().map(VolumeCompassLayout.Pointer::target).toList());
        float dx = pointers.get(0).x() - pointers.get(1).x();
        float dy = pointers.get(0).y() - pointers.get(1).y();
        assertTrue(Math.sqrt(dx * dx + dy * dy) >= ICON_RADIUS * 2f + ICON_GAP);
    }

    @Test
    void pinnedVolumesOnScreenStillGetNoPointer() {
        assertTrue(place(NOTHING_BLOCKS, pinned("visible", 700f, 400f)).isEmpty());
    }

    @Test
    void pointersStepInwardOffPanelsAlongTheirHeading() {
        VolumeCompassLayout.IconBlocker rightPanel = (x, y, radius) -> x + radius > 800f;

        VolumeCompassLayout.Pointer<String> east = place(rightPanel, heading("east", 5000f, 300f)).get(0);

        assertTrue(east.x() + ICON_RADIUS <= 800f);
        assertEquals(300f, east.y(), 0.01f);
    }

    @Test
    void popGrowsFromNothingAndOvershootsBeforeSettling() {
        assertEquals(0f, VolumeCompass.pop(0f), 0.0001f);
        assertEquals(1f, VolumeCompass.pop(1f), 0.0001f);
        assertTrue(VolumeCompass.pop(0.8f) > 1f);
    }

    @SafeVarargs
    private static List<VolumeCompassLayout.Pointer<String>> place(VolumeCompassLayout.IconBlocker blocker,
                                                                   VolumeCompassLayout.Heading<String>... headings) {
        return VolumeCompassLayout.place(List.of(headings), CANVAS, ICON_RADIUS, ICON_GAP, blocker);
    }

    private static VolumeCompassLayout.Heading<String> heading(String volume, float screenX, float screenY) {
        return new VolumeCompassLayout.Heading<>(volume, screenX, screenY, false);
    }

    private static VolumeCompassLayout.Heading<String> pinned(String volume, float screenX, float screenY) {
        return new VolumeCompassLayout.Heading<>(volume, screenX, screenY, true);
    }

    private static VolumeCompassLayout.Pointer<String> pointer(List<VolumeCompassLayout.Pointer<String>> pointers, String volume) {
        return pointers.stream().filter(pointer -> pointer.target().equals(volume)).findFirst().orElseThrow();
    }
}
