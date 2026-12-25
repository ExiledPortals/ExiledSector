package exiledsector.skills.link;

import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.custody.CargoRefund;
import exiledsector.items.custody.ShipCustody;
import exiledsector.items.custody.ShipPlace;
import exiledsector.skills.shiptree.ShipSkillData;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TreeLinkCustody implements ShipCustody {

    public static final TreeLinkCustody INSTANCE = new TreeLinkCustody();

    private TreeLinkCustody() {
    }

    @Override
    public boolean holdsItems(ShipSkillData shipData) {
        return false;
    }

    @Override
    public List<CargoRefund> release(ShipSkillData shipData, boolean destroyed, ItemStore store) {
        return List.of();
    }

    @Override
    public boolean unsocketIfMisfit(ShipSkillData shipData, Item item) {
        return false;
    }

    @Override
    public void forgetShip(String shipId) {
        TreeLinks.forgetShip(shipId);
    }

    @Override
    public void moveShip(String fromShipId, String toShipId) {
        TreeLinks.moveShip(fromShipId, toShipId);
    }

    @Override
    public void reconcileFittings(Map<String, ShipPlace> placesById, Set<String> lostInCombat, ItemStore store) {
        Set<String> keptShipIds = new HashSet<>(placesById.keySet());
        keptShipIds.addAll(lostInCombat);
        TreeLinks.keepOnly(keptShipIds);
    }
}
