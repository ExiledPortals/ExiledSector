package exiledsector.items;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.SpecialItemSpecAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.i18n.Translation;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ItemPluginTest {

    private static final String CODEX_ITEM_ID = "exiledSector_codex_test_item";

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

    @Test
    void inTheCodexAnItemWithoutDataShowsItsSpecDescriptionAndNoTitle() {
        SpecialItemSpecAPI itemSpec = mock(SpecialItemSpecAPI.class);
        when(itemSpec.getDesc()).thenReturn("Coordinates to a cut-off system.");
        when(game.settings().getSpecialItemSpec(CODEX_ITEM_ID)).thenReturn(itemSpec);
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.getSpecialDataIfSpecial()).thenReturn(new SpecialItemData(CODEX_ITEM_ID, null));
        ItemPlugin plugin = new ItemPlugin();
        plugin.setId(CODEX_ITEM_ID);
        plugin.init(stack);
        TooltipMakerAPI tooltip = mock(TooltipMakerAPI.class);

        Global.CODEX_TOOLTIP_MODE = true;
        try {
            plugin.createTooltip(tooltip, false, null, null);
        } finally {
            Global.CODEX_TOOLTIP_MODE = false;
        }

        verify(tooltip, never()).addTitle(anyString());
        verify(tooltip, never()).addTitle(anyString(), any(Color.class));
        verify(tooltip).addPara(eq("%s"), anyFloat(), (Color) any(), (Color) any(), eq("Coordinates to a cut-off system."));
    }
}
