package exiledsector;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SeedsTest {

    @Test
    void betweenScalesOneDrawIntoTheRange() {
        Random expected = new Random(7L);
        float draw = expected.nextFloat();
        assertEquals(2f + draw * 3f, Seeds.between(new Random(7L), 2f, 5f));
    }

    @Test
    void unitHashKeepsItsPattern() {
        assertEquals(0.0025957227f, Seeds.unitHash(1, 2, 3));
        assertEquals(0.7423471f, Seeds.unitHash(-7, 40, 5));
        assertEquals(0.33491606f, Seeds.unitHash(123456, -9, 77));
        assertEquals(0f, Seeds.unitHash(0, 0, 0));
    }

    @Test
    void splitMixUnitKeepsItsPattern() {
        assertEquals(0.10139096f, Seeds.splitMixUnit(1, 2, 3));
        assertEquals(0.89713836f, Seeds.splitMixUnit(-7, 40, 5));
        assertEquals(0.28732228f, Seeds.splitMixUnit(123456, -9, 77));
    }
}
