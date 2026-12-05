package exiledsector.ui.node;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.FluxReservationPreview;
import exiledsector.items.Item;
import exiledsector.items.NodeSocketable;
import exiledsector.items.custody.HeldItem;
import exiledsector.items.custody.SocketCustody;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;

public final class HeldSocketEditor {

    private final NodeAllocator allocator;
    private final SkillNode socket;

    private HeldSocketEditor(FleetMemberAPI holder, SkillNode socket) {
        this.allocator = new NodeAllocator(holder, holder.getVariant(), () -> startingRoot(holder));
        this.socket = socket;
    }

    public static HeldSocketEditor of(HeldItem heldItem) {
        if (heldItem == null || heldItem.member() == null || heldItem.installation().isSection()) {
            return null;
        }
        SkillNode socket = SkillTree.get(heldItem.installation().nodeId());
        return socket == null ? null : new HeldSocketEditor(heldItem.member(), socket);
    }

    private static SkillNode startingRoot(FleetMemberAPI holder) {
        String rootId = ShipTrees.resolveStartingRootId(ShipSkillDataManager.get(holder.getId()));
        return rootId == null ? null : SkillTree.get(rootId);
    }

    public String unequipWarning() {
        return TreeAllocationSession.releaseWarning(allocator, socket, planned -> planned.unsocketItem(socket.getId()), allocator::opCostPerNode);
    }

    String swapOutReservationRefusal(Item replacement) {
        return replacement != null && accepts(replacement)
                ? allocator.socketReservationRefusal(socket, replacement.id(), FluxReservationPreview.Action.SWAP_ITEMS) : null;
    }

    boolean accepts(Item item) {
        return allocator.data().isAllocated(socket.getId()) && NodeSocketable.fits(item, socket)
                && TreeAllocationSession.blockingSocketRefusal(allocator.data(), socket, item).allowed();
    }

    boolean unequip(Item item) {
        if (!item.id().equals(allocator.data().getSocketedItem(socket.getId())) || !allocator.unsocketItem(socket)) {
            return false;
        }
        settle();
        return true;
    }

    boolean equip(Item item) {
        if (!accepts(item) || SocketCustody.isInstalled(item) || !allocator.socketItem(socket, item.id())) {
            return false;
        }
        settle();
        return true;
    }

    private void settle() {
        allocator.openAnchorWormholes();
        allocator.grantSocketedNodes();
        allocator.syncResearchStation();
    }
}
