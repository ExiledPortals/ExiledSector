package exiledsector.items.custody;

import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.skills.shiptree.ShipSkillData;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface ShipCustody {

    boolean holdsItems(ShipSkillData shipData);

    List<? extends CargoRefund> release(ShipSkillData shipData, boolean destroyed, ItemStore store);

    boolean unsocketIfMisfit(ShipSkillData shipData, Item item);

    default void forgetShip(String shipId) {
    }

    default void moveShip(String fromShipId, String toShipId) {
        forgetShip(fromShipId);
    }

    default List<Item> returnMisfits(ShipSkillData shipData, ItemStore store) {
        return List.of();
    }

    default void enforceLimits(Map<String, ShipSkillData> shipDataById, ItemStore store) {
    }

    default void reconcileFittings(Map<String, ShipPlace> placesById, Set<String> lostInCombat, ItemStore store) {
    }

    default String hostShipId(Item item) {
        return null;
    }

    default boolean isMountedNow(Item item) {
        return false;
    }

    default boolean takeBackFitted(String specId) {
        return false;
    }

    default void itemChanged(Item item) {
    }
}
