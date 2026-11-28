package exiledsector.ui.util;

import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.ScrollPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScrollMemoryTest {

    private static TooltipMakerAPI scrolledElement(ScrollPanelAPI scroller, float contentHeight) {
        TooltipMakerAPI element = mock(TooltipMakerAPI.class);
        when(element.getExternalScroller()).thenReturn(scroller);
        when(element.getHeightSoFar()).thenReturn(contentHeight);
        return element;
    }

    @Test
    void theOffsetIsTheScrollersAndZeroWithoutAnElementOrScroller() {
        ScrollPanelAPI scroller = mock(ScrollPanelAPI.class);
        when(scroller.getYOffset()).thenReturn(42f);

        assertEquals(42f, ScrollMemory.offsetOf(scrolledElement(scroller, 500f)));
        assertEquals(0f, ScrollMemory.offsetOf(scrolledElement(null, 500f)));
        assertEquals(0f, ScrollMemory.offsetOf(null));
    }

    @Test
    void aRestoredOffsetStaysWhenTheContentStillReachesIt() {
        ScrollPanelAPI scroller = mock(ScrollPanelAPI.class);

        ScrollMemory.restore(scrolledElement(scroller, 500f), 120f, 200f);

        verify(scroller).setYOffset(120f);
    }

    @Test
    void aRestoredOffsetClampsToTheLastFullViewOfShorterContent() {
        ScrollPanelAPI scroller = mock(ScrollPanelAPI.class);

        ScrollMemory.restore(scrolledElement(scroller, 300f), 250f, 200f);

        verify(scroller).setYOffset(100f);
    }

    @Test
    void contentShorterThanTheViewRestoresToTheTop() {
        ScrollPanelAPI scroller = mock(ScrollPanelAPI.class);

        ScrollMemory.restore(scrolledElement(scroller, 150f), 80f, 200f);

        verify(scroller).setYOffset(0f);
    }

    @Test
    void nothingIsRestoredFromTheTopOrWithoutAScroller() {
        ScrollPanelAPI scroller = mock(ScrollPanelAPI.class);

        ScrollMemory.restore(scrolledElement(scroller, 500f), 0f, 200f);
        ScrollMemory.restore(scrolledElement(scroller, 500f), 0f);
        ScrollMemory.restore(scrolledElement(null, 500f), 120f, 200f);
        ScrollMemory.restore(scrolledElement(null, 500f), 120f);

        verify(scroller, never()).setYOffset(anyFloat());
    }

    @Test
    void withoutAViewHeightTheScrollersOwnHeightIsTheView() {
        ScrollPanelAPI scroller = mock(ScrollPanelAPI.class);
        PositionAPI scrollerPosition = mock(PositionAPI.class);
        when(scroller.getPosition()).thenReturn(scrollerPosition);
        when(scrollerPosition.getHeight()).thenReturn(200f);

        ScrollMemory.restore(scrolledElement(scroller, 300f), 250f);

        verify(scroller).setYOffset(100f);
    }
}
