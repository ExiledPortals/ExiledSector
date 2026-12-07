package exiledsector.ui.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class UnitCircleTest {

    @Test
    void theSameSegmentCountSharesOneTable() {
        assertSame(UnitCircle.of(160), UnitCircle.of(160));
    }

    @Test
    void aSegmentCountBelowOneStillGivesACircle() {
        assertEquals(1, UnitCircle.of(0).segments());
    }
}
