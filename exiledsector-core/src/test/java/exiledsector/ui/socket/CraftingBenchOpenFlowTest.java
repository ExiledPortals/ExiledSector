package exiledsector.ui.socket;

import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.InOrder;

import java.util.List;
import java.util.Random;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CraftingBenchOpenFlowTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final CraftingBenchPanel bench = mock(CraftingBenchPanel.class);
    private final BenchModeSupport support = mock(BenchModeSupport.class);
    private final CraftingBenchPanel.Listener listener = mock(CraftingBenchPanel.Listener.class);
    private final Item loadedItem = Item.create("loaded", "test_hull_item", 1L, List.of());

    @BeforeEach
    void loadTheBench() {
        game.sector();
        when(bench.support()).thenReturn(support);
        when(bench.listener()).thenReturn(listener);
        when(bench.loaded()).thenReturn(loadedItem);
        when(bench.craftingRandom()).thenReturn(new Random(1L));
        when(support.store()).thenReturn(mock(ItemStore.class));
    }

    private void opensWith(BenchModeSupport.OpenOutcome outcome) {
        when(support.openAt(any(), any(), any(), anyInt(), any(), any())).thenReturn(outcome);
    }

    @Test
    void aProgramThatReplacesTheItemShowsTheReplacementBeforeTheHostHearsOfIt() {
        Item replacement = Item.create("replacement", "test_hull_item", 2L, List.of());
        opensWith(new BenchModeSupport.OpenOutcome(true, "ran", false, replacement));

        new CraftingBenchOpenFlow(bench).confirmOpen(loadedItem, null);

        InOrder order = inOrder(bench, listener);
        order.verify(bench).showOpenedItem(replacement);
        order.verify(listener).targetOpened(anyString());
    }

    @Test
    void aProgramThatChangesTheItemInPlaceRewritesItsDetails() {
        opensWith(new BenchModeSupport.OpenOutcome(true, "ran", false, loadedItem));

        new CraftingBenchOpenFlow(bench).confirmOpen(loadedItem, null);

        verify(bench).showOpenedItem(loadedItem);
    }

    @Test
    void anOpeningThatLeavesNoItemKeepsTheLoadedOne() {
        opensWith(new BenchModeSupport.OpenOutcome(true, "opened"));

        new CraftingBenchOpenFlow(bench).confirmOpen(loadedItem, null);

        verify(bench, never()).showOpenedItem(any());
        verify(listener).targetOpened(anyString());
    }
}
