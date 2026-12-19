package exiledsector.skills;

public interface SocketedItem {

    String SECTION_ITEM = "hull_item";
    String SUBROUTINE = "subroutine";

    String category();

    String slotId();

    default String targetSlotId() {
        return null;
    }
}
