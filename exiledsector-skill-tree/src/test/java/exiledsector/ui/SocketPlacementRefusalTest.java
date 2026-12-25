package exiledsector.ui;

import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.items.Item;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import exiledsector.ui.node.NodeSearch;
import exiledsector.ui.node.SocketActions;
import exiledsector.ui.node.TreeAllocationSession;
import exiledsector.ui.socket.ItemStoragePanel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SocketPlacementRefusalTest {

    private static final String REFUSAL = "Second Bypass can't be installed";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final TreeAllocationSession treeSession = mock(TreeAllocationSession.class);
    private final SocketActions socketActions = mock(SocketActions.class);
    private final ItemStoragePanel storagePanel = mock(ItemStoragePanel.class);
    private final AtomicReference<ItemStoragePanel.Listener> storageListener = new AtomicReference<>();
    private final SkillNode socket = TestTrees.unregistered("socket_2", TestTrees.type("socket_type", "Socket", SkillTier.SOCKET).build());
    private final Item secondBypass = mock(Item.class);
    private final Item volume = mock(Item.class);
    private MockedStatic<ItemStoragePanel> storagePanelMock;
    private SocketPlacement placement;

    @BeforeEach
    void setUp() {
        storagePanelMock = Mockito.mockStatic(ItemStoragePanel.class);
        storagePanelMock.when(() -> ItemStoragePanel.openHullItems(any(), any(), any(), any())).thenAnswer(invocation -> {
            storageListener.set(invocation.getArgument(3));
            return storagePanel;
        });
        when(treeSession.isAllocated(socket)).thenReturn(true);
        when(treeSession.sockets()).thenReturn(socketActions);
        when(socketActions.isAllocatedSocket(socket)).thenReturn(true);
        when(socketActions.installInSocket(socket, secondBypass)).thenReturn(false);
        when(socketActions.socketRefusal(socket, secondBypass)).thenReturn(REFUSAL);
        when(socketActions.installInSocket(socket, volume)).thenReturn(true);
        placement = new SocketPlacement(mock(CustomPanelAPI.class), treeSession, mock(NodeSearch.class), mock(CanvasSearchBar.class),
                new SkillTreePanelStyle());
        placement.handleSocketClick(socket, true, mock(PositionAPI.class), ScreenRect.NONE);
    }

    @AfterEach
    void tearDown() {
        storagePanelMock.close();
    }

    @Test
    void aRefusalInTargetedSocketModeIsClearedOnceAnotherItemInstalls() {
        storageListener.get().selected(secondBypass);
        storageListener.get().selected(volume);

        InOrder notices = inOrder(storagePanel);
        notices.verify(storagePanel).showRefusal(REFUSAL);
        notices.verify(storagePanel).clearRefusal();
    }

    @Test
    void aRefusedItemIsNotPickedUpForPlacing() {
        storageListener.get().selected(secondBypass);

        verify(storagePanel).showRefusal(REFUSAL);
        verify(storagePanel, never()).setSelected(any(), any());
    }

    @Test
    void retargetingASocketClearsTheRefusalInsideThePanel() {
        storageListener.get().selected(secondBypass);
        placement.handleSocketClick(socket, false, mock(PositionAPI.class), ScreenRect.NONE);

        InOrder notices = inOrder(storagePanel);
        notices.verify(storagePanel).showRefusal(REFUSAL);
        notices.verify(storagePanel).setTargetingSocket(true);
    }
}
