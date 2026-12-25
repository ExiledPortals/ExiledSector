package exiledsector.ui.refit;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

@RecordedKitMocks
class RefitPickerWatchTest {

    public static class Core {
        public final List<Object> children = new ArrayList<>();
        public int childReads;

        public List<Object> getChildrenNonCopy() {
            childReads++;
            return children;
        }
    }

    public abstract static class CampaignState implements CampaignUIAPI {
        public Core core;

        public Core getCore() {
            return core;
        }
    }

    private abstract static class RecordingListener implements RefitPickerWatch.Listener {
        private final String name;
        private final List<String> events;

        RecordingListener(String name, List<String> events) {
            this.name = name;
            this.events = events;
        }

        @Override
        public void refitEntered() {
            events.add(name + " entered");
        }

        @Override
        public void refitUnreachable(Throwable failure) {
            events.add(name + " unreachable");
        }

        // java:S1181: the watch hands reflection failures on as Throwable; the test records them as events
        @SuppressWarnings("java:S1181")
        @Override
        public void refitFrame(float amount, RefitPickerWatch watch) {
            try {
                assertNull(watch.openPicker());
                events.add(name + " frame");
            } catch (Throwable e) {
                events.add(name + " failed");
            }
        }

        @Override
        public void refitLeft() {
            events.add(name + " left");
        }
    }

    private static final class FirstListener extends RecordingListener {
        private FirstListener(List<String> events) {
            super("first", events);
        }
    }

    private static final class SecondListener extends RecordingListener {
        private SecondListener(List<String> events) {
            super("second", events);
        }
    }

    @RegisterExtension
    final TestGame game = new TestGame();

    private final List<String> events = new ArrayList<>();
    private final RefitPickerWatch watch = new RefitPickerWatch();
    private Core core;
    private CampaignState campaignState;

    @BeforeEach
    void setUp() {
        core = new Core();
        campaignState = mock(CampaignState.class, withSettings().defaultAnswer(CALLS_REAL_METHODS));
        campaignState.core = core;
        doReturn(null).when(campaignState).getCurrentInteractionDialog();
        when(game.sector().getCampaignUI()).thenReturn(campaignState);
        watch.listen(FirstListener.class, () -> new FirstListener(events));
        watch.listen(SecondListener.class, () -> new SecondListener(events));
    }

    private void showTab(CoreUITabId tab) {
        doReturn(tab).when(campaignState).getCurrentCoreTab();
        watch.advance(0.016f);
    }

    @Test
    void twoListenersShareOneDialogScanPerFrame() {
        showTab(CoreUITabId.REFIT);
        showTab(CoreUITabId.REFIT);
        showTab(CoreUITabId.REFIT);

        assertEquals(List.of("first entered", "first frame", "second entered", "second frame",
                "first frame", "second frame", "first frame", "second frame"), events);
        assertEquals(3, core.childReads);
    }

    @Test
    void leavingTheRefitScreenTellsEveryListenerOnceAndStopsScanning() {
        showTab(CoreUITabId.REFIT);
        events.clear();

        showTab(CoreUITabId.FLEET);
        showTab(CoreUITabId.FLEET);

        assertEquals(List.of("first left", "second left"), events);
        assertEquals(1, core.childReads);
    }

    @Test
    void aListenerClassListensOnceAndASectorGetsOneWatch() {
        List<EveryFrameScript> transientScripts = new ArrayList<>();
        when(game.sector().getTransientScripts()).thenReturn(transientScripts);
        doAnswer(invocation -> transientScripts.add(invocation.getArgument(0))).when(game.sector()).addTransientScript(any());

        RefitPickerWatch.listen(game.sector(), FirstListener.class, () -> new FirstListener(events));
        RefitPickerWatch.listen(game.sector(), FirstListener.class, () -> new FirstListener(events));
        RefitPickerWatch.listen(game.sector(), SecondListener.class, () -> new SecondListener(events));
        ((RefitPickerWatch) transientScripts.get(0)).advance(0.016f);
        doReturn(CoreUITabId.REFIT).when(campaignState).getCurrentCoreTab();
        ((RefitPickerWatch) transientScripts.get(0)).advance(0.016f);

        verify(game.sector()).addTransientScript(any(RefitPickerWatch.class));
        assertEquals(List.of("first entered", "first frame", "second entered", "second frame"), events);
    }
}
