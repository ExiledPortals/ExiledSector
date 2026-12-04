package exiledsector.ui.socket;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import exiledsector.ui.util.FramedPanelPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HoloPanelConfirmTest {

    private static final class TestPanel extends HoloPanel {

        private TestPanel(CustomPanelAPI hostPanel) {
            super(hostPanel);
        }

        @Override
        protected void build() {
        }

        @Override
        protected UIComponentAPI[] chromeComponents() {
            return new UIComponentAPI[0];
        }

        @Override
        protected UIComponentAPI[] contentComponents() {
            return new UIComponentAPI[0];
        }

        @Override
        protected void onClose() {
        }
    }

    private final TooltipMakerAPI confirmElement = mock(TooltipMakerAPI.class, RETURNS_DEEP_STUBS);
    private final List<CustomUIPanelPlugin> createdPlugins = new ArrayList<>();
    private MockedStatic<Global> global;
    private TestPanel panel;

    @BeforeEach
    void openPanel() {
        SettingsAPI settings = mock(SettingsAPI.class);
        when(settings.createCustom(anyFloat(), anyFloat(), any())).thenAnswer(invocation -> {
            createdPlugins.add(invocation.getArgument(2));
            CustomPanelAPI created = mock(CustomPanelAPI.class, RETURNS_DEEP_STUBS);
            when(created.createUIElement(anyFloat(), anyFloat(), anyBoolean())).thenReturn(confirmElement);
            return created;
        });
        global = Mockito.mockStatic(Global.class);
        global.when(Global::getSettings).thenReturn(settings);
        panel = new TestPanel(mock(CustomPanelAPI.class, RETURNS_DEEP_STUBS));
        panel.panelRoot = mock(CustomPanelAPI.class, RETURNS_DEEP_STUBS);
    }

    @AfterEach
    void closeSettings() {
        global.close();
    }

    private List<Object> confirmButtonIds() {
        ArgumentCaptor<Object> ids = ArgumentCaptor.forClass(Object.class);
        verify(confirmElement, atLeastOnce()).addButton(anyString(), ids.capture(), anyFloat(), anyFloat(), anyFloat());
        return ids.getAllValues();
    }

    private void press(Object buttonId) {
        FramedPanelPlugin confirmPlugin = (FramedPanelPlugin) createdPlugins.stream().filter(FramedPanelPlugin.class::isInstance).reduce((first, last) -> last)
                .orElseThrow();
        confirmPlugin.buttonPressed(buttonId);
        panel.advance(0f);
    }

    private void openCountingConfirm(AtomicInteger counter, int step, AtomicInteger closings) {
        panel.openConfirm(100f, element -> {
        }, "ui.socketStorage.confirm.disassemble", "ui.socketStorage.confirm.cancel", () -> counter.addAndGet(step), closings::incrementAndGet);
    }

    @Test
    void confirmingRunsTheActionOfTheDialogThatWasOpenedAndClosesIt() {
        AtomicInteger confirmed = new AtomicInteger();
        AtomicInteger closings = new AtomicInteger();
        openCountingConfirm(confirmed, 1, closings);
        openCountingConfirm(confirmed, 100, closings);

        press(confirmButtonIds().get(0));

        assertEquals(1, confirmed.get());
        assertEquals(1, closings.get());
        assertFalse(panel.isConfirmOpen());
    }

    @Test
    void cancellingClosesWithoutRunningTheActionAndAStalePressDoesNothing() {
        AtomicInteger confirmed = new AtomicInteger();
        AtomicInteger closings = new AtomicInteger();
        openCountingConfirm(confirmed, 1, closings);
        List<Object> firstDialogButtons = confirmButtonIds();

        press(firstDialogButtons.get(1));
        assertFalse(panel.isConfirmOpen());
        assertEquals(1, closings.get());
        openCountingConfirm(confirmed, 100, closings);
        press(firstDialogButtons.get(0));

        assertEquals(0, confirmed.get());
        assertTrue(panel.isConfirmOpen());
    }

    @Test
    void hoverTooltipsAreSkippedWhileAConfirmIsOpen() {
        AtomicInteger shown = new AtomicInteger();
        panel.queueHoverTooltip(shown::incrementAndGet);
        panel.advance(0f);
        openCountingConfirm(new AtomicInteger(), 1, new AtomicInteger());
        panel.queueHoverTooltip(shown::incrementAndGet);
        panel.advance(0f);

        assertEquals(1, shown.get());
    }

    @Test
    void actionsQueuedBehindOneThatClosesThePanelNeverRun() {
        AtomicInteger ranAfterClose = new AtomicInteger();
        panel.queue(panel::close);
        panel.queue(ranAfterClose::incrementAndGet);

        panel.advance(0f);

        assertTrue(panel.isClosing());
        assertEquals(0, ranAfterClose.get());
    }
}
