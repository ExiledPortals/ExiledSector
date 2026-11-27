package exiledsector.ui.stardust;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StardustCloudTest {

    @Test
    void aNodeAllocatedWhenFirstSeenShowsItsMotesAtOnce() {
        StardustCloud cloud = new StardustCloud(List.of());

        assertFalse(cloud.observe(true));
        assertEquals(1f, cloud.fadeLevel(), 0f);
    }

    @Test
    void anUnallocatedNodeStaysDormant() {
        StardustCloud cloud = new StardustCloud(List.of());

        assertFalse(cloud.observe(false));
        assertFalse(cloud.observe(false));
        assertEquals(0f, cloud.fadeLevel(), 0f);
    }

    @Test
    void allocatingFadesTheMotesInOnce() {
        StardustCloud cloud = new StardustCloud(List.of());
        cloud.observe(false);

        assertTrue(cloud.observe(true));
        assertFalse(cloud.observe(true));
        assertTrue(cloud.advanceFade(0.5f));
        assertEquals(0.5f, cloud.fadeLevel(), 1e-6f);
        assertFalse(cloud.advanceFade(0.6f));
        assertEquals(1f, cloud.fadeLevel(), 0f);
    }

    @Test
    void refundingFadesTheMotesOut() {
        StardustCloud cloud = new StardustCloud(List.of());
        cloud.observe(true);

        assertTrue(cloud.observe(false));
        assertFalse(cloud.advanceFade(1f));
        assertEquals(0f, cloud.fadeLevel(), 0f);
    }

    @Test
    void refundingMidwayThroughAFadeInTurnsBackFromWhereItWas() {
        StardustCloud cloud = new StardustCloud(List.of());
        cloud.observe(false);
        cloud.observe(true);
        cloud.advanceFade(0.4f);

        assertFalse(cloud.observe(false));
        assertTrue(cloud.advanceFade(0.1f));
        assertEquals(0.3f, cloud.fadeLevel(), 1e-6f);
    }
}
