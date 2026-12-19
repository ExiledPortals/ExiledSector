package exiledsector.skills;

public interface SocketedItem {

    enum Category {
        SECTION_ITEM, SUBROUTINE
    }

    Category category();

    String slotId();

    default String targetSlotId() {
        return null;
    }
}
