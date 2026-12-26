package exiledsector.ui.node;

import exiledsector.skills.allocation.FluxReservationPreview;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.NodeSocketable;
import exiledsector.items.UseVerdict;
import exiledsector.items.custody.HeldItem;
import exiledsector.items.custody.HeldItemTransfer;
import exiledsector.items.custody.SocketCustody;
import exiledsector.items.doctrine.DoctrineLayer;
import exiledsector.items.doctrine.DoctrineOverrides;
import exiledsector.items.subroutine.SubroutineRadius;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.ui.SkillTreeSounds;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class SocketActions {

    private final TreeAllocationSession session;
    private final NodeAllocator allocator;
    private final ReleaseConfirmation releaseConfirmation;
    private final DoctrineRemovalWarningCache doctrineRemovalWarnings = new DoctrineRemovalWarningCache(this::buildDoctrineRemovalWarning);
    private String targetedSocketId;
    private NodeAllocator.Snapshot footprintSnapshot;
    private SubroutineRadius.Footprint socketedFootprint;

    SocketActions(TreeAllocationSession session, NodeAllocator allocator, ReleaseConfirmation releaseConfirmation) {
        this.session = session;
        this.allocator = allocator;
        this.releaseConfirmation = releaseConfirmation;
    }

    public Item socketedItem(SkillNode node) {
        return node == null ? null : ItemStore.lookup(allocator.data().getSocketedItem(node.getId()));
    }

    public DoctrineLayer doctrineLayer() {
        return DoctrineOverrides.layer(allocator.data());
    }

    public SubroutineRadius.Footprint socketedRadiusFootprint() {
        NodeAllocator.Snapshot liveSnapshot = session.snapshot();
        if (liveSnapshot != footprintSnapshot) {
            footprintSnapshot = liveSnapshot;
            socketedFootprint = radiusFootprintIn(liveSnapshot.skillData());
        }
        return socketedFootprint;
    }

    private static SubroutineRadius.Footprint radiusFootprintIn(ShipSkillData skillData) {
        for (Map.Entry<String, String> socketed : skillData.getSocketedItems().entrySet()) {
            SubroutineRadius.Footprint footprint = SubroutineRadius.footprint(ItemStore.lookup(socketed.getValue()), socketed.getKey());
            if (footprint != null) {
                return footprint;
            }
        }
        return null;
    }

    public String doctrineRemovalWarning(SkillNode socket) {
        return doctrineRemovalWarnings.warningFor(socket, session.snapshot());
    }

    private String buildDoctrineRemovalWarning(SkillNode socket) {
        List<String> lostHullModNames = allocator.hullModNamesLostOnDoctrineRemoval(socket);
        return lostHullModNames.isEmpty() ? null
                : Translation.msg("socketable.doctrine.revertConflict").arg("hullMods", Translation.list(lostHullModNames.stream().map(StyledText::of).toList())).text();
    }

    public String socketHolding(Item item) {
        if (item == null) {
            return null;
        }
        for (Map.Entry<String, String> socketed : allocator.data().getSocketedItems().entrySet()) {
            if (item.id().equals(socketed.getValue())) {
                return socketed.getKey();
            }
        }
        return null;
    }

    public boolean isAllocatedSocket(SkillNode node) {
        return node != null && node.getType().getTier().holdsItem() && session.isAllocated(node);
    }

    public boolean clearGhost(SkillNode socket) {
        if (session.isBusy() || socket == null || session.planning().isActive() || session.snapshot().ghostItem(socket) == null) {
            return false;
        }
        return session.apply(socket, () -> allocator.clearGhost(socket));
    }

    void reinstallGhost(SkillNode socket, Item ghost) {
        if (ghost != null && ItemStore.lookup(ghost.id()) != null) {
            installInSocket(socket, ghost);
        }
    }

    String targetedSocketId() {
        return targetedSocketId;
    }

    public void setTargetedSocket(SkillNode socket) {
        targetedSocketId = socket == null ? null : socket.getId();
        if (socket != null) {
            session.feedback().pulse(socket);
        }
    }

    public String socketRefusal(SkillNode node, Item item) {
        if (node == null || item == null) {
            return null;
        }
        UseVerdict refusal = blockingSocketRefusal(allocator, node, item);
        if (!refusal.allowed()) {
            return refusal.text(item.name());
        }
        String reservationRefusal = allocator.socketReservationRefusal(node, item.id(), FluxReservationPreview.Action.SOCKET_ITEM);
        if (reservationRefusal != null) {
            return reservationRefusal;
        }
        String logisticsRefusal = allocator.socketEditLogisticsRefusal(installing(node, item));
        return logisticsRefusal != null ? logisticsRefusal : releaseConfirmation.warningForAction(ReleaseConfirmation.INSTALL_ACTION + node.getId());
    }

    private static Consumer<ShipSkillData> installing(SkillNode node, Item item) {
        return planned -> planned.socketItem(node.getId(), item.id());
    }

    static UseVerdict blockingSocketRefusal(NodeAllocator shipAllocator, SkillNode node, Item item) {
        if (!(item instanceof NodeSocketable socketable)) {
            return UseVerdict.ALLOW;
        }
        return socketable.socketRefusal(node.getId(), shipAllocator.data(), shipAllocator::currentFit);
    }

    static boolean socketAccepts(NodeAllocator shipAllocator, SkillNode node, Item item) {
        return NodeSocketable.fits(item, node) && blockingSocketRefusal(shipAllocator, node, item).allowed();
    }

    public boolean fitsSocket(SkillNode node, Item item) {
        return node != null && item != null && socketAccepts(allocator, node, item);
    }

    public boolean installInSocket(SkillNode node, Item item) {
        if (session.isBusy() || node == null || item == null || !socketAccepts(allocator, node, item)
                || SocketCustody.installations(ShipSkillDataManager.all()).containsKey(item.id())
                || session.refusedForReservation(allocator.socketReservationRefusal(node, item.id(), FluxReservationPreview.Action.SOCKET_ITEM))
                || session.refusedForReservation(allocator.socketEditLogisticsRefusal(installing(node, item)))
                || !session.confirmRelease(ReleaseConfirmation.INSTALL_ACTION, node, installing(node, item))) {
            return false;
        }
        return socketChecked(node, item);
    }

    private boolean socketChecked(SkillNode node, Item item) {
        if (!session.apply(node, () -> allocator.socketItem(node, item.id()))) {
            return false;
        }
        SkillTreeSounds.socketed();
        session.feedback().pulse(node);
        return true;
    }

    public HeldItemTransfer.Outcome transferIntoSocket(SkillNode node, Item item, HeldItem heldItem, String dockedMarketId) {
        HeldSocketEditor holder = HeldSocketEditor.of(heldItem);
        if (session.isBusy() || node == null || item == null || holder == null) {
            return HeldItemTransfer.Outcome.of(HeldItemTransfer.Result.FAILED);
        }
        return HeldItemTransfer.move(heldItem, item, new HeldItemTransfer.Destination(allocator.shipId(), dockedMarketId), new HeldItemTransfer.Slots() {
            @Override
            public String targetRefusal(Item incoming) {
                String refusal = transferRefusal(node, incoming);
                if (refusal != null) {
                    return refusal;
                }
                Item occupant = ItemStore.lookup(allocator.data().getSocketedItem(node.getId()));
                String holderRefusal = holder.swapOutReservationRefusal(occupant);
                if (holderRefusal == null) {
                    holderRefusal = holder.swapOutLogisticsRefusal(occupant);
                }
                session.refusedForReservation(holderRefusal);
                return holderRefusal;
            }

            @Override
            public Item targetOccupant() {
                return ItemStore.lookup(allocator.data().getSocketedItem(node.getId()));
            }

            @Override
            public boolean holderAccepts(Item occupant) {
                return holder.accepts(occupant);
            }

            @Override
            public boolean unequipFromHolder() {
                return holder.unequip(item);
            }

            @Override
            public boolean equipOnTarget(Item incoming) {
                return socketChecked(node, incoming);
            }

            @Override
            public boolean equipOnHolder(Item returning) {
                return holder.equip(returning);
            }
        });
    }

    private String transferRefusal(SkillNode node, Item item) {
        if (!isAllocatedSocket(node) || !NodeSocketable.fits(item, node)) {
            return Translation.msg("ui.socketStorage.transfer.noFit").arg("name", item.name()).text();
        }
        UseVerdict refusal = blockingSocketRefusal(allocator, node, item);
        if (!refusal.allowed()) {
            return refusal.text(item.name());
        }
        String reservationRefusal = allocator.socketReservationRefusal(node, item.id(), FluxReservationPreview.Action.SOCKET_ITEM);
        if (session.refusedForReservation(reservationRefusal)) {
            return reservationRefusal;
        }
        String logisticsRefusal = allocator.socketEditLogisticsRefusal(installing(node, item));
        if (session.refusedForReservation(logisticsRefusal)) {
            return logisticsRefusal;
        }
        if (!session.confirmRelease(ReleaseConfirmation.INSTALL_ACTION, node, installing(node, item))) {
            return releaseConfirmation.warningForAction(ReleaseConfirmation.INSTALL_ACTION + node.getId());
        }
        return null;
    }

    public boolean emptySocket(SkillNode node) {
        return emptySocket(node, node);
    }

    boolean emptySocket(SkillNode socket, SkillNode clicked) {
        if (session.isBusy() || socket == null) {
            return false;
        }
        Consumer<ShipSkillData> emptying = planned -> planned.unsocketItem(socket.getId());
        if (session.refusedForReservation(allocator.socketEditLogisticsRefusal(emptying))) {
            SkillTreeSounds.refused();
            return false;
        }
        if (!session.confirmRelease(ReleaseConfirmation.EMPTY_ACTION, clicked, emptying)) {
            return false;
        }
        return session.apply(clicked, () -> allocator.unsocketItem(socket));
    }
}
