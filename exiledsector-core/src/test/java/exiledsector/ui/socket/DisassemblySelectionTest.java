package exiledsector.ui.socket;

import exiledsector.items.Item;
import exiledsector.items.modifier.ItemRarity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DisassemblySelectionTest {

    private final List<Runnable> queuedActions = new ArrayList<>();
    private HoloPanel panel;
    private DisassemblySelection.Host host;
    private DisassemblySelection selection;

    private static Item item() {
        Item item = mock(Item.class);
        when(item.rarity()).thenReturn(ItemRarity.COMMON);
        return item;
    }

    @BeforeEach
    void createSelection() {
        panel = mock(HoloPanel.class);
        doAnswer(invocation -> queuedActions.add(invocation.getArgument(0))).when(panel).queue(any());
        host = mock(DisassemblySelection.Host.class);
        selection = new DisassemblySelection(panel, DisassemblySelection.ITEM_TEXTS, host);
    }

    private void runQueued() {
        List<Runnable> actions = List.copyOf(queuedActions);
        queuedActions.clear();
        actions.forEach(Runnable::run);
    }

    @Test
    void markingTogglesAndLeavingClearsTheMarks() {
        Item first = item();
        Item second = item();

        selection.enter();
        selection.toggle(first);
        selection.toggle(second);
        selection.toggle(second);

        assertTrue(selection.active());
        assertEquals(List.of(first), selection.marked());
        selection.forget(first::equals);
        assertTrue(selection.marked().isEmpty());
        selection.toggle(second);
        selection.leave();
        assertFalse(selection.active());
        assertTrue(selection.marked().isEmpty());
    }

    @Test
    void disassemblingUnmarksTheTargetsLeavesWhenAskedAndGivesNoNoticeWhenNothingBrokeDown() {
        Item marked = item();
        selection.enter();
        selection.toggle(marked);

        assertNull(selection.disassemble(List.of(marked), target -> 0, false));
        assertTrue(selection.marked().isEmpty());
        assertTrue(selection.active());
        selection.disassemble(List.of(marked), target -> 0, true);
        assertFalse(selection.active());
    }

    @Test
    void clicksOnlyMarkWhileTheModeIsActive() {
        Item clicked = item();

        assertFalse(selection.clicked(clicked));
        selection.modePressed();
        assertTrue(selection.active());
        assertTrue(selection.clicked(clicked));
        runQueued();

        assertTrue(selection.isMarked(clicked));
        verify(host, times(2)).marksChanged();
    }

    @Test
    void confirmingTheMarkedItemsRunsTheHostOnThoseItemsAndForgetsThemWhenClosed() {
        Item marked = item();
        selection.enter();
        selection.toggle(marked);
        ArgumentCaptor<Runnable> onConfirm = ArgumentCaptor.forClass(Runnable.class);
        ArgumentCaptor<Runnable> onClosed = ArgumentCaptor.forClass(Runnable.class);

        selection.modePressed();

        verify(panel).openConfirm(anyFloat(), any(), anyString(), anyString(), onConfirm.capture(), onClosed.capture());
        selection.closeConfirmIfGone(marked::equals);
        verify(panel).closeConfirm();
        onClosed.getValue().run();
        onConfirm.getValue().run();
        verify(host).disassemble(List.of(marked), true);
        selection.closeConfirmIfGone(item -> true);
        verify(panel, times(1)).closeConfirm();
    }

    @Test
    void theConfirmClosesOnlyWhenOneOfItsItemsIsGone() {
        Item kept = item();
        Item gone = item();
        selection.rightClicked(kept);
        runQueued();

        selection.closeConfirmIfGone(gone::equals);
        verify(panel, never()).closeConfirm();
        selection.closeConfirmIfGone(kept::equals);
        verify(panel).closeConfirm();
    }

    @Test
    void refreshingReopensTheConfirmForTheSameItems() {
        Item target = item();
        selection.rightClicked(target);
        runQueued();

        selection.refreshConfirm(item -> false);

        verify(panel).closeConfirm();
        verify(panel, times(2)).openConfirm(anyFloat(), any(), anyString(), anyString(), any(), any());
        selection.closeConfirmIfGone(target::equals);
        verify(panel, times(2)).closeConfirm();
    }
}
