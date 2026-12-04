package exiledsector.ui.socket;

import com.fs.starfarer.api.campaign.econ.MarketAPI;
import exiledsector.DockedStorage;
import exiledsector.items.Item;
import exiledsector.items.custody.HeldItem;
import exiledsector.items.custody.HeldItemTransfer;
import exiledsector.items.custody.ShipPlace;
import exiledsector.items.custody.SocketCustody;
import exiledsector.persistence.ShipSkillDataManager;

import java.util.Map;
import java.util.function.Function;

public final class StoragePlacement<T> implements ItemStoragePanel.TransferOffer {

    private final Function<Item, String> placingHint;
    private ItemStoragePanel storagePanel;
    private Item placingItem;
    private T target;
    private int storageRevision = Integer.MIN_VALUE;
    private Map<String, ShipPlace> shipPlaces = Map.of();
    private Map<String, HeldItem> heldItems;
    private String dockedMarketId;
    private String transferTargetShipId;
    private Function<HeldItem, String> unequipWarning = heldItem -> null;

    public StoragePlacement(Function<Item, String> placingHint) {
        this.placingHint = placingHint;
    }

    public ItemStoragePanel panel() {
        return storagePanel;
    }

    public boolean isOpen() {
        return storagePanel != null;
    }

    public Item placingItem() {
        return placingItem;
    }

    public T target() {
        return target;
    }

    public void reconcileOwnedShips() {
        shipPlaces = SocketCustody.reconcilePlaces();
        heldItems = null;
    }

    public Function<Item, String> shipNames() {
        return SocketCustody.shipNames(SocketCustody.members(shipPlaces));
    }

    public void offerTransfersTo(String targetShipId, Function<HeldItem, String> warning) {
        transferTargetShipId = targetShipId;
        unequipWarning = warning;
    }

    @Override
    public HeldItem heldItem(Item item) {
        if (heldItems == null) {
            heldItems = SocketCustody.heldItems(ShipSkillDataManager.all(), shipPlaces);
            MarketAPI dockedMarket = DockedStorage.dockedMarketOrNull();
            dockedMarketId = dockedMarket == null ? null : dockedMarket.getId();
        }
        return item == null ? null : heldItems.get(item.id());
    }

    public String dockedMarketId() {
        heldItem(null);
        return dockedMarketId;
    }

    private HeldItemTransfer.Destination destination() {
        heldItem(null);
        return transferTargetShipId == null ? null : new HeldItemTransfer.Destination(transferTargetShipId, dockedMarketId);
    }

    @Override
    public boolean offered(Item item) {
        HeldItem heldItem = heldItem(item);
        return HeldItemTransfer.offered(heldItem, destination());
    }

    @Override
    public boolean awaitsDocking(Item item) {
        HeldItem heldItem = heldItem(item);
        return transferTargetShipId != null && heldItem != null && heldItem.awaitsDockingWhileDockedAt(dockedMarketId);
    }

    @Override
    public String unequipWarning(Item item) {
        HeldItem heldItem = heldItem(item);
        return heldItem == null ? null : unequipWarning.apply(heldItem);
    }

    public void opened(ItemStoragePanel panel, int revision) {
        storagePanel = panel;
        storageRevision = revision;
        heldItems = null;
        if (transferTargetShipId != null) {
            panel.offerTransfers(this);
        }
    }

    public boolean isStale(int revision) {
        return storagePanel != null && revision != storageRevision;
    }

    public void refresh(int revision) {
        heldItems = null;
        if (storagePanel == null) {
            return;
        }
        storageRevision = revision;
        storagePanel.refresh(shipNames());
        if (placingItem != null) {
            storagePanel.setSelected(placingItem, placingHint.apply(placingItem));
        }
    }

    public void startPlacing(Item item) {
        placingItem = item;
        if (storagePanel != null) {
            storagePanel.setSelected(item, placingHint.apply(item));
        }
    }

    public void stopPlacing() {
        placingItem = null;
        if (storagePanel != null) {
            storagePanel.setSelected(null);
        }
    }

    public void setTarget(T newTarget) {
        target = newTarget;
        if (storagePanel != null) {
            storagePanel.setTargetingSocket(newTarget != null);
        }
    }

    public void forget() {
        storagePanel = null;
        placingItem = null;
        target = null;
    }
}
