package exiledsector.ui;

import com.fs.starfarer.api.ui.PositionAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ScreenRectTest {

    @Test
    void screenRectsIncludeTheirEdgesAndAnEmptyRectContainsNothing() {
        ScreenRect rect = new ScreenRect(10f, 20f, 100f, 50f);

        assertTrue(rect.contains(10f, 20f));
        assertTrue(rect.contains(110f, 70f));
        assertFalse(rect.contains(111f, 70f));
        assertFalse(rect.contains(50f, 19f));
        assertFalse(ScreenRect.NONE.contains(0f, 0f));
    }

    @Test
    void aPanelPositionBecomesTheSameRect() {
        PositionAPI position = mock(PositionAPI.class);
        when(position.getX()).thenReturn(10f);
        when(position.getY()).thenReturn(20f);
        when(position.getWidth()).thenReturn(100f);
        when(position.getHeight()).thenReturn(50f);

        assertEquals(new ScreenRect(10f, 20f, 100f, 50f), ScreenRect.of(position));
    }

    @Test
    void aCentredBoxSitsInTheMiddleOfItsHost() {
        ScreenRect box = ScreenRect.centeredIn(100f, 50f, 1000f, 600f, 400f, 200f);

        assertEquals(new ScreenRect(400f, 250f, 400f, 200f), box);
    }
}
