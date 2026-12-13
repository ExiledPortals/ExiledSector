package exiledsector.items;

import com.fs.starfarer.api.campaign.CargoStackAPI;
import exiledsector.i18n.Translation;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ItemPluginTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void initLeavesTheItemUndecodedUntilSomethingReadsIt() {
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.getSpecialDataIfSpecial()).thenReturn(new ItemData("no_such_definition", 7L).toSpecialItem());
        ItemPlugin plugin = new ItemPlugin();

        plugin.init(stack);

        verify(stack, never()).getSpecialDataIfSpecial();

        String unknownName = Translation.text("socketable.unknown");
        assertEquals(unknownName, plugin.getName());
        assertEquals(unknownName, plugin.getName());
        verify(stack, times(1)).getSpecialDataIfSpecial();
    }
}
