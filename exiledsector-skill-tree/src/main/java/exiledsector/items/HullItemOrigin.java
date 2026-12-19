package exiledsector.items;

import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SocketedItem;

public record HullItemOrigin(AllocatedNode socket, HullItem item) implements SocketedItem {

    @Override
    public String category() {
        return item.socketCategory();
    }

    @Override
    public String slotId() {
        return item.socketSlotId(socket);
    }

    @Override
    public String targetSlotId() {
        return item.socketTargetSlotId();
    }
}
