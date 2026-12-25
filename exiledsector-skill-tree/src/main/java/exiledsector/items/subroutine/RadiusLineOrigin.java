package exiledsector.items.subroutine;

import exiledsector.items.HullItemType;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.SocketedItem;

public record RadiusLineOrigin(AllocatedNode node, String sourceSocketNodeId) implements SocketedItem {

    @Override
    public HullItemType hullItemType() {
        return HullItemType.DOCTRINE_ARCHIVE;
    }
}
