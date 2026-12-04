package exiledsector.ui.socket;

import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

class GameTextTooltipTest {

    @Test
    void aPlainTooltipWritesItsTextAsOneParagraphInTheTextColour() {
        GameTextTooltip plain = GameTextTooltip.plain(320f, "Opens the bench.");
        TooltipMakerAPI tooltip = mock(TooltipMakerAPI.class);

        try (MockedStatic<Misc> misc = mockStatic(Misc.class)) {
            misc.when(Misc::getTextColor).thenReturn(Color.WHITE);
            plain.createTooltip(tooltip, false, null);
        }

        assertEquals(320f, plain.getTooltipWidth(null));
        verify(tooltip).addPara("%s", 0f, Color.WHITE, Color.WHITE, "Opens the bench.");
    }
}
