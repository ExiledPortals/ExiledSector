package exiledsector.items.hull;

import exiledsector.items.SocketOrigin;
import exiledsector.skills.AllocatedNode;

public record HullItemOrigin(AllocatedNode socket, HullItem item) implements SocketOrigin {

    @Override
    public String category() {
        return HULL_ITEM;
    }

    @Override
    public String slotId() {
        ShipSection section = item.section();
        return section == null ? null : section.id();
    }

    @Override
    public String targetSlotId() {
        ShipSection target = item.targetSection();
        return target == null ? null : target.id();
    }
}
