package exiledsector.ui.node;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effectsource.module.ModuleTrees;
import exiledsector.skills.allocation.FluxReservationPreview;
import exiledsector.items.Item;
import exiledsector.items.custody.HeldItem;
import exiledsector.items.custody.SocketCustody;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;

import java.util.function.Consumer;

public final class HeldSocketEditor {

    private final NodeAllocator allocator;
    private final SkillNode socket;

    private HeldSocketEditor(FleetMemberAPI holder, SkillNode socket) {
        this.allocator = new NodeAllocator(holder, holder.getVariant(), () -> startingRoot(holder));
        this.socket = socket;
    }

    public static HeldSocketEditor of(HeldItem heldItem) {
        FleetMemberAPI holder = heldItem == null ? null : ModuleTrees.treeMember(heldItem.shipId(), heldItem.member());
        if (holder == null) {
            return null;
        }
        SkillNode socket = SkillTree.get(heldItem.installation().nodeId());
        return socket == null ? null : new HeldSocketEditor(holder, socket);
    }

    private static SkillNode startingRoot(FleetMemberAPI holder) {
        String rootId = StartingRoots.resolveId(ShipSkillDataManager.get(holder.getId()));
        return rootId == null ? null : SkillTree.get(rootId);
    }

    public String unequipWarning() {
        return ReleaseConfirmation.releaseWarning(allocator, socket, planned -> planned.unsocketItem(socket.getId()), allocator::opCostPerNode);
    }

    String swapOutReservationRefusal(Item replacement) {
        return replacement != null && accepts(replacement)
                ? allocator.socketReservationRefusal(socket, replacement.id(), FluxReservationPreview.Action.SWAP_ITEMS) : null;
    }

    String swapOutLogisticsRefusal(Item replacement) {
        Consumer<ShipSkillData> swapOut = replacement != null && accepts(replacement)
                ? planned -> planned.socketItem(socket.getId(), replacement.id())
                : planned -> planned.unsocketItem(socket.getId());
        return allocator.socketEditLogisticsRefusal(swapOut);
    }

    boolean accepts(Item item) {
        return allocator.data().isAllocated(socket.getId()) && SocketActions.socketAccepts(allocator, socket, item);
    }

    boolean unequip(Item item) {
        if (!item.id().equals(allocator.data().getSocketedItem(socket.getId())) || !allocator.unsocketItem(socket)) {
            return false;
        }
        allocator.settleSockets();
        return true;
    }

    boolean equip(Item item) {
        if (!accepts(item) || SocketCustody.isInstalled(item) || !allocator.socketItem(socket, item.id())) {
            return false;
        }
        allocator.settleSockets();
        return true;
    }
}
