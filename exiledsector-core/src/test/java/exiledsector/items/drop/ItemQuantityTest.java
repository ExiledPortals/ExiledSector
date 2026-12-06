package exiledsector.items.drop;

import exiledsector.loot.DropType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemQuantityTest {

    private static final float EPSILON = 1e-6f;

    @Test
    void increasedPercentsAddUpInsteadOfMultiplying() {
        assertEquals(1.2f, new ItemQuantity(20f, 1f).mult(), EPSILON);
        assertEquals(1.2f, ItemChances.BASE.plusPercent(DropType.ITEM, 10f).plusPercent(DropType.ITEM, 10f).quantity(DropType.ITEM), EPSILON);
    }

    @Test
    void aShareScalesTheSummedPercentAsItsOwnMultiplier() {
        assertEquals(1f, new ItemQuantity(100f, 0.5f).mult(), EPSILON);
        assertEquals(1f, ItemChances.atShare(0.5f).plusPercent(DropType.ITEM, 100f).quantity(DropType.ITEM), EPSILON);
        assertEquals(0f, new ItemQuantity(100f, 0f).mult(), EPSILON);
        assertEquals(0f, new ItemQuantity(100f, -1f).mult(), EPSILON);
        assertEquals(0f, new ItemQuantity(-150f, 1f).mult(), EPSILON);
    }
}
