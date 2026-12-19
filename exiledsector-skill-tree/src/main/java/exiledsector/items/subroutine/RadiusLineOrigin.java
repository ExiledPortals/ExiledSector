package exiledsector.items.subroutine;

import exiledsector.skills.SocketedItem;
import exiledsector.skills.AllocatedNode;

public record RadiusLineOrigin(AllocatedNode node, String sourceSocketNodeId) implements SocketedItem {

    @Override
    public Category category() {
        return Category.SUBROUTINE;
    }

    @Override
    public String slotId() {
        return sourceSocketNodeId;
    }
}
