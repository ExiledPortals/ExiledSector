package exiledsector.items;

import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SocketedItem;

public record HullItemOrigin(AllocatedNode socket, HullItem item) implements SocketedItem {

    @Override
    public Category category() {
        return item.section() == null ? Category.SUBROUTINE : Category.SECTION_ITEM;
    }

    @Override
    public String slotId() {
        HullItemType section = item.section();
        return section == null ? null : section.id();
    }

    @Override
    public String targetSlotId() {
        HullItemType target = item.socketTarget();
        return target == null ? null : target.id();
    }
}
