package exiledsector.items;

import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SocketedItem;

public record HullItemOrigin(AllocatedNode socket, HullItem item) implements SocketedItem {

    @Override
    public HullItemType hullItemType() {
        return item.hullItemType();
    }
}
