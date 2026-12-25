package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.i18n.Translation;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.anchor.WormholeAnchor;
import exiledsector.items.custody.HeldItem;
import exiledsector.items.custody.HeldItemTransfer;
import exiledsector.items.subroutine.SubroutineRadius;
import exiledsector.ui.node.AnchorFan;
import exiledsector.ui.node.HeldSocketEditor;
import exiledsector.ui.node.NodeSearch;
import exiledsector.ui.node.SocketActions;
import exiledsector.ui.node.TreeAllocationSession;
import exiledsector.ui.socket.HeldItemText;
import exiledsector.ui.socket.SocketPanelPlacement;
import exiledsector.ui.socket.ItemStoragePanel;
import exiledsector.ui.socket.StoragePlacement;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.function.Predicate;

final class SocketPlacement {

    private static final float PANEL_TOP = SkillTreeChrome.sidePanelTop();
    private static final float PANEL_GAP = 12f;

    private final CustomPanelAPI hostPanel;
    private final TreeAllocationSession treeSession;
    private final SocketActions socketActions;
    private final NodeSearch nodeSearch;
    private final CanvasSearchBar searchBar;
    private final CanvasButton storageButton = new CanvasButton("");
    private final StoragePlacement<SkillNode> storage = new StoragePlacement<>(SocketPlacement::placingHint);
    private final AnchorFan anchorFan;
    private Item hoveredStorageItem;

    SocketPlacement(CustomPanelAPI hostPanel, TreeAllocationSession treeSession, NodeSearch nodeSearch, CanvasSearchBar searchBar,
                    SkillTreePanelStyle panelStyle) {
        this.hostPanel = hostPanel;
        this.treeSession = treeSession;
        this.socketActions = treeSession.sockets();
        this.nodeSearch = nodeSearch;
        this.searchBar = searchBar;
        this.anchorFan = new AnchorFan(panelStyle);
        refreshButtonLabel();
    }

    private static float sidePanelHeight(PositionAPI canvasPosition, ScreenRect shipCard) {
        float reservedBottom = shipCard.bottom() + shipCard.height() - canvasPosition.getY() + PANEL_GAP;
        return canvasPosition.getHeight() - PANEL_TOP - reservedBottom;
    }

    Item placingItem() {
        return storage.placingItem();
    }

    SubroutineRadius.Footprint hoveredStorageFootprint() {
        if (!storage.isOpen() || hoveredStorageItem == null || !SubroutineRadius.hasRadius(hoveredStorageItem)) {
            return null;
        }
        String socketId = socketActions.socketHolding(hoveredStorageItem);
        if (socketId == null && storage.target() != null) {
            socketId = storage.target().getId();
        }
        return socketId == null ? null : SubroutineRadius.footprint(hoveredStorageItem, socketId);
    }

    boolean isEngaged() {
        return storage.isOpen() || storage.placingItem() != null || anchorFan.isOpen();
    }

    boolean isTyping() {
        return storage.isOpen() && storage.panel().isTyping();
    }

    boolean isFanOpen() {
        return anchorFan.isOpen();
    }

    AnchorFan.Slot fanSlotAt(TreeLayers layers, float x, float y) {
        return anchorFan.slotAt(layers, x, y);
    }

    Vector2f fanSlotCentre(TreeLayers layers, String anchorDefinitionId) {
        return anchorFan.slotCentre(layers, anchorDefinitionId);
    }

    TreeLayers.Focus fanFocus() {
        return anchorFan.focus();
    }

    void renderFan(TreeLayers layers, AnchorFan.Slot hoveredSlot) {
        anchorFan.render(layers, hoveredSlot);
    }

    void renderFanTooltip(AnchorFan.Slot hoveredSlot, float mouseX, float mouseY, float alphaMult) {
        anchorFan.renderTooltip(hoveredSlot, mouseX, mouseY, alphaMult);
    }

    void closeFan() {
        if (anchorFan.isOpen()) {
            anchorFan.close();
            socketActions.setTargetedSocket(null);
        }
    }

    void commitFanSlot(AnchorFan.Slot slot) {
        SkillNode socket = anchorFan.socket();
        if (socket == null || !socketActions.isAllocatedSocket(socket)) {
            closeFan();
            return;
        }
        if (socketActions.installInSocket(socket, slot.anchor())) {
            closeFan();
        } else {
            SkillTreeSounds.refused();
            anchorFan.showRefusal(slot, socketActions.socketRefusal(socket, slot.anchor()));
        }
    }

    private void openFan(SkillNode socket) {
        if (ItemStore.get().absorbPlayerCargo() > 0) {
            refreshButtonLabel();
        }
        Item socketed = socketActions.socketedItem(socket);
        List<WormholeAnchor> anchorTypes = AnchorFan.distinctTypes(WormholeAnchor.unusedInStorage(), socketed == null ? null : socketed.definitionId(),
                anchor -> socketActions.fitsSocket(socket, anchor));
        if (anchorTypes.isEmpty()) {
            closeFan();
            SkillTreeSounds.refused();
            return;
        }
        if (storage.isOpen()) {
            storage.panel().close();
        }
        stopPlacing();
        treeSession.closeChoicePicker();
        searchBar.unfocus();
        anchorFan.open(socket, anchorTypes);
        socketActions.setTargetedSocket(socket);
        SkillTreeSounds.panelOpened();
    }

    boolean isCraftingBenchOpen() {
        return storage.isOpen() && storage.panel().isCraftingBenchOpen();
    }

    boolean panelContains(float x, float y) {
        return storage.isOpen() && (storage.panel().contains(x, y) || storage.panel().advancedSearchContains(x, y));
    }

    boolean buttonContains(float x, float y) {
        return storageButton.contains(x, y);
    }

    ScreenRect buttonBounds() {
        return storageButton.bounds();
    }

    boolean isButtonClickable(float x, float y) {
        return storageButton.isClickable(x, y);
    }

    void escape() {
        if (anchorFan.isOpen()) {
            closeFan();
            return;
        }
        ItemStoragePanel storagePanel = storage.panel();
        if (storagePanel != null && storagePanel.escape()) {
            return;
        }
        if (storage.placingItem() != null) {
            stopPlacing();
        } else if (storage.target() != null && storagePanel != null) {
            clearTargetSocket();
        } else if (storagePanel != null) {
            storagePanel.close();
        }
    }

    void dismiss() {
        closeFan();
        if (storage.placingItem() != null) {
            stopPlacing();
        }
        if (storage.isOpen()) {
            storage.panel().close();
        }
    }

    boolean emptySocket(SkillNode node) {
        if (node == null || !node.getType().getTier().holdsItem()) {
            return false;
        }
        if (socketActions.clearGhost(node)) {
            SkillTreeSounds.deallocated();
            refresh();
        } else if (socketActions.emptySocket(node)) {
            refresh();
        } else if (storage.isOpen() && treeSession.releaseWarning(node) != null) {
            storage.panel().showRefusal(treeSession.releaseWarning(node));
        }
        return true;
    }

    void advance(float amount, boolean mustClose) {
        if (anchorFan.isOpen() && (mustClose || !socketActions.isAllocatedSocket(anchorFan.socket()))) {
            closeFan();
        }
        anchorFan.advance(amount);
        if (!storage.isOpen()) {
            return;
        }
        if (mustClose) {
            storage.panel().close();
        } else if (storage.isStale(treeSession.statsRevision())) {
            refresh();
            if (storage.target() != null && !socketActions.isAllocatedSocket(storage.target())) {
                clearTargetSocket();
            }
        }
    }

    void layoutButton(PositionAPI canvasPosition, ScreenRect shipCard, boolean buttonShown) {
        if (!buttonShown) {
            storageButton.hide();
            return;
        }
        float buttonWidth = Math.max(ChromeMetrics.MIN_BUTTON_WIDTH, storageButton.preferredWidth());
        storageButton.place(shipCard.left() + shipCard.width() + ChromeMetrics.EDGE_MARGIN, canvasPosition.getY() + ChromeMetrics.EDGE_MARGIN,
                buttonWidth, ChromeMetrics.CONTROL_HEIGHT);
    }

    void renderButton(float mouseX, float mouseY, float alphaMult, boolean live) {
        storageButton.setEnabled(live);
        storageButton.render(mouseX, mouseY, alphaMult);
    }

    void toggle(PositionAPI canvasPosition, ScreenRect shipCard) {
        closeFan();
        if (storage.isOpen()) {
            storage.panel().close();
        } else {
            open(canvasPosition, shipCard);
        }
    }

    private void refreshButtonSelected() {
        storageButton.setSelected(storage.isOpen());
    }

    boolean placeInto(SkillNode node) {
        Item placingItem = storage.placingItem();
        if (placingItem == null) {
            return false;
        }
        clearRefusal();
        if (storage.offered(placingItem)) {
            transferInto(node, placingItem);
        } else if (socketActions.installInSocket(node, placingItem)) {
            stopPlacing();
            refresh();
        } else {
            SkillTreeSounds.refused();
            showRefusal(node, placingItem);
        }
        return true;
    }

    private void transferInto(SkillNode socket, Item item) {
        HeldItem heldItem = storage.heldItem(item);
        HeldItemTransfer.Outcome outcome = socketActions.transferIntoSocket(socket, item, heldItem, storage.dockedMarketId());
        String text = HeldItemText.outcome(outcome, item, heldItem);
        if (!outcome.result().moved()) {
            SkillTreeSounds.refused();
            if (text != null && storage.isOpen()) {
                storage.panel().showRefusal(text);
            }
            return;
        }
        if (storage.placingItem() != null) {
            stopPlacing();
        }
        refresh();
        if (text != null && storage.isOpen()) {
            storage.panel().showNotice(text);
        }
    }

    private void showRefusal(SkillNode node, Item item) {
        String refusal = socketActions.socketRefusal(node, item);
        if (refusal != null && storage.isOpen()) {
            storage.panel().showRefusal(refusal);
        }
    }

    private void clearRefusal() {
        if (storage.isOpen()) {
            storage.panel().clearRefusal();
        }
    }

    boolean handleSocketClick(SkillNode node, boolean ctrlDown, PositionAPI canvasPosition, ScreenRect shipCard) {
        if (ctrlDown && node.getType().getTier().holdsItem()) {
            if (!treeSession.isAllocated(node)) {
                treeSession.clickNode(node, false);
            }
            if (!treeSession.isAllocated(node)) {
                return true;
            }
            if (node.getType().getTier() == SkillTier.STABLE_LOCATION) {
                openFan(node);
            } else {
                closeFan();
                setTargetSocket(node);
                open(canvasPosition, shipCard);
            }
            return true;
        }
        if (storage.target() != null && storage.isOpen() && socketActions.isAllocatedSocket(node) && node.getType().getTier() == SkillTier.SOCKET) {
            setTargetSocket(node);
            return true;
        }
        return false;
    }

    void refresh() {
        storage.refresh(treeSession.statsRevision());
    }

    private void refreshButtonLabel() {
        storageButton.setLabel(Translation.msg("ui.socketItems.button").arg("count", ownedCount(item -> item.hullItemType() != null)).text());
    }

    boolean hasSocketItems() {
        return ownedCount(Item::socketable) > 0;
    }

    private static int ownedCount(Predicate<Item> counted) {
        List<Item> owned = Global.getSector() == null ? List.of() : ItemStore.get().owned();
        return (int) owned.stream().filter(counted).count();
    }

    private void open(PositionAPI canvasPosition, ScreenRect shipCard) {
        if (storage.isOpen()) {
            return;
        }
        SkillTreeSounds.panelOpened();
        treeSession.closeChoicePicker();
        searchBar.unfocus();
        storage.reconcileOwnedShips();
        storage.offerTransfersTo(treeSession.shipId(), heldItem -> {
            HeldSocketEditor holder = HeldSocketEditor.of(heldItem);
            return holder == null ? null : holder.unequipWarning();
        });
        SocketPanelPlacement placement = new SocketPanelPlacement(ChromeMetrics.EDGE_MARGIN, PANEL_TOP, ItemStoragePanel.WIDTH,
                sidePanelHeight(canvasPosition, shipCard), false);
        ItemStoragePanel storagePanel = ItemStoragePanel.openHullItems(hostPanel, placement, storage.shipNames(), new ItemStoragePanel.Listener() {
            @Override
            public void selected(Item item) {
                if (item == null) {
                    stopPlacing();
                } else if (!installInTargetSocket(item)) {
                    startPlacing(item);
                }
            }

            @Override
            public void closed() {
                forgetStorage();
            }

            @Override
            public void pressedInside() {
                searchBar.unfocus();
            }

            @Override
            public void hovered(Item item) {
                hoveredStorageItem = item;
            }

            @Override
            public void disassembled() {
                refreshButtonLabel();
            }
        });
        storage.opened(storagePanel, treeSession.statsRevision());
        storagePanel.setTargetingSocket(storage.target() != null);
        showItemsFittingTarget();
        showDoctrineRemovalWarning(storage.target());
        refreshButtonSelected();
    }

    private void forgetStorage() {
        storage.forget();
        hoveredStorageItem = null;
        nodeSearch.clearSocketFocus();
        socketActions.setTargetedSocket(null);
        refreshButtonSelected();
    }

    private void startPlacing(Item item) {
        nodeSearch.focusSockets(socketsHolding(item));
        storage.startPlacing(item);
    }

    static Predicate<SkillNode> socketsHolding(Item item) {
        return node -> item.heldBy(node.getType().getTier());
    }

    private static String placingHint(Item item) {
        return Translation.msg("ui.socketStorage.placingHint").arg("name", item.name()).text();
    }

    private void stopPlacing() {
        storage.stopPlacing();
        nodeSearch.clearSocketFocus();
    }

    private void setTargetSocket(SkillNode socket) {
        stopPlacing();
        storage.setTarget(socket);
        socketActions.setTargetedSocket(socket);
        showItemsFittingTarget();
        showDoctrineRemovalWarning(socket);
    }

    private void showItemsFittingTarget() {
        SkillNode targetSocket = storage.target();
        if (storage.isOpen()) {
            storage.panel().showOnlyItemsFitting(targetSocket == null ? null : itemsHeldBy(targetSocket));
        }
    }

    private static Predicate<Item> itemsHeldBy(SkillNode socket) {
        SkillTier socketTier = socket.getType().getTier();
        return item -> item.heldBy(socketTier);
    }

    private void showDoctrineRemovalWarning(SkillNode socket) {
        String warning = socketActions.doctrineRemovalWarning(socket);
        if (warning != null && storage.isOpen()) {
            storage.panel().showRefusal(warning);
        }
    }

    private void clearTargetSocket() {
        storage.setTarget(null);
        socketActions.setTargetedSocket(null);
        showItemsFittingTarget();
    }

    private boolean installInTargetSocket(Item item) {
        SkillNode targetSocket = storage.target();
        if (targetSocket == null) {
            return false;
        }
        if (!socketActions.isAllocatedSocket(targetSocket)) {
            clearTargetSocket();
            return false;
        }
        clearRefusal();
        if (storage.offered(item)) {
            transferInto(targetSocket, item);
        } else if (socketActions.installInSocket(targetSocket, item)) {
            refresh();
        } else if (socketActions.socketRefusal(targetSocket, item) != null) {
            SkillTreeSounds.refused();
            showRefusal(targetSocket, item);
        }
        return true;
    }
}
