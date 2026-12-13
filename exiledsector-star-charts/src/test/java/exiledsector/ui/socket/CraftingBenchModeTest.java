package exiledsector.ui.socket;

import com.fs.starfarer.api.ui.CustomPanelAPI;
import exiledsector.items.Item;
import exiledsector.testkit.TestGame;
import exiledsector.ui.chart.StarChartBrowser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class CraftingBenchModeTest {

    private static final SocketPanelPlacement SIDE_BY_SIDE_AREA = new SocketPanelPlacement(40f, 40f, 1840f, 1000f, true);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final AtomicReference<BenchMode> openedMode = new AtomicReference<>();
    private final AtomicReference<CraftingBenchPanel.Listener> benchListener = new AtomicReference<>();
    private MockedStatic<CraftingBenchPanel> craftingBenchMock;
    private MockedStatic<ItemStoragePanel> itemStorageMock;
    private MockedStatic<StarChartStoragePanel> chartStorageMock;
    private MockedStatic<StarChartBrowser> browserMock;
    private final CraftingBench.Listener bayListener = mock(CraftingBench.Listener.class);
    private final CraftingBenchPanel craftingBench = mock(CraftingBenchPanel.class);

    @BeforeEach
    void setUp() {
        craftingBenchMock = Mockito.mockStatic(CraftingBenchPanel.class, invocation -> {
            if (!"open".equals(invocation.getMethod().getName())) {
                return invocation.callRealMethod();
            }
            openedMode.set(invocation.getArgument(3));
            benchListener.set(invocation.getArgument(4));
            return craftingBench;
        });
        itemStorageMock = Mockito.mockStatic(ItemStoragePanel.class);
        chartStorageMock = Mockito.mockStatic(StarChartStoragePanel.class);
        browserMock = Mockito.mockStatic(StarChartBrowser.class);
    }

    @AfterEach
    void tearDown() {
        browserMock.close();
        chartStorageMock.close();
        itemStorageMock.close();
        craftingBenchMock.close();
    }

    @Test
    void theStarChartsOnlyBayOpensOnChartsAndOffersItsTarget() {
        BenchModeSupport.OpenTarget target = new BenchModeSupport.OpenTarget("system", List::of);
        CraftingBench.openMode(mock(CustomPanelAPI.class), SIDE_BY_SIDE_AREA, BenchMode.STAR_CHARTS, item -> null, target, bayListener);

        assertEquals(BenchMode.STAR_CHARTS, openedMode.get());
        assertSame(target, benchListener.get().openTarget());
        chartStorageMock.verify(() -> StarChartStoragePanel.open(any(), any(), any(), any(), any()), times(1));
        itemStorageMock.verify(() -> ItemStoragePanel.openPicker(any(), any(), any(), any(), anyBoolean()), never());
    }

    @Test
    void theCraftingBayOpensOnHullItemsWithoutCharts() {
        CraftingBench.open(mock(CustomPanelAPI.class), SIDE_BY_SIDE_AREA, item -> null, bayListener);

        assertEquals(BenchMode.HULL_ITEMS, openedMode.get());
        assertNull(benchListener.get().openTarget());
        chartStorageMock.verify(() -> StarChartStoragePanel.open(any(), any(), any(), any(), any()), never());
    }

    @Test
    void theHullItemsOnlyBayHidesWormholeOpening() {
        CraftingBench.openHullItemsOnly(mock(CustomPanelAPI.class), SIDE_BY_SIDE_AREA, item -> null, bayListener);

        assertEquals(BenchMode.HULL_ITEMS, openedMode.get());
        assertNull(benchListener.get().openTarget());
    }

    @Test
    void theHullItemsOnlyBayLoadsTheItemItWasOpenedWith() {
        Item benchItem = mock(Item.class);
        CraftingBench bay = CraftingBench.openHullItemsOnly(mock(CustomPanelAPI.class), SIDE_BY_SIDE_AREA, item -> null, bayListener);

        bay.load(benchItem);

        verify(craftingBench).load(same(benchItem), any());
    }

    @Test
    void aClosedBayLoadsNothing() {
        CraftingBench bay = CraftingBench.openHullItemsOnly(mock(CustomPanelAPI.class), SIDE_BY_SIDE_AREA, item -> null, bayListener);
        bay.close();

        bay.load(mock(Item.class));

        verify(craftingBench, never()).load(any(), any());
    }

    @Test
    void aStarChartsBayWithoutATargetOffersNoWormhole() {
        CraftingBench.openMode(mock(CustomPanelAPI.class), SIDE_BY_SIDE_AREA, BenchMode.STAR_CHARTS, item -> null, null, bayListener);

        assertNull(benchListener.get().openTarget());
    }
}
