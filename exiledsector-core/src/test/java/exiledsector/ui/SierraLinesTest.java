package exiledsector.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class SierraLinesTest {

    @Test
    void quotesAreFoundInEnglishAndChineseLines() {
        assertArrayEquals(new String[]{"\"Hi,\"", "\"there.\""}, SierraLines.quotes("\"Hi,\" she says. \"there.\""));
        assertArrayEquals(new String[]{"“你好”"}, SierraLines.quotes("塔拉说：“你好”"));
    }
}
