package exiledsector.skills;

public interface PlacedNode {

    String nodeId();

    String skillTypeId();

    default boolean notable() {
        return false;
    }
}
