package exiledsector.ui.socket;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ItemHoverTooltipTest {

    private static final Object SHOWN_KEY = new Object();
    private static final Object OTHER_KEY = new Object();

    private final CustomPanelAPI hostPanel = mock(CustomPanelAPI.class, RETURNS_DEEP_STUBS);
    private final CustomPanelAPI tooltipPanel = mock(CustomPanelAPI.class, RETURNS_DEEP_STUBS);
    private final ItemHoverTooltip hoverTooltip = new ItemHoverTooltip(hostPanel);
    private MockedStatic<Global> global;

    @BeforeEach
    void mockSettings() {
        SettingsAPI settings = mock(SettingsAPI.class);
        when(settings.createCustom(anyFloat(), anyFloat(), any(CustomUIPanelPlugin.class))).thenReturn(tooltipPanel);
        global = Mockito.mockStatic(Global.class);
        global.when(Global::getSettings).thenReturn(settings);
    }

    @AfterEach
    void closeSettings() {
        global.close();
    }

    private void showTooltip() {
        hoverTooltip.show(SHOWN_KEY, 300f, (element, expanded) -> { }, mock(PositionAPI.class));
    }

    @Test
    void hidingAnotherKeyLeavesTheShownTooltipUp() {
        showTooltip();

        hoverTooltip.hideIfShowing(OTHER_KEY);

        assertTrue(hoverTooltip.isShowing(SHOWN_KEY));
        verify(hostPanel, never()).removeComponent(tooltipPanel);
    }

    @Test
    void hidingTheShownKeyRemovesItsTooltip() {
        showTooltip();

        hoverTooltip.hideIfShowing(SHOWN_KEY);

        assertFalse(hoverTooltip.isShowing(SHOWN_KEY));
        verify(hostPanel).removeComponent(tooltipPanel);
    }

    @Test
    void hidingWithNothingShownTouchesNothing() {
        hoverTooltip.hideIfShowing(SHOWN_KEY);

        verify(hostPanel, never()).removeComponent(any());
    }
}
