package exiledsector.items.unlocked;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class UnlockedItemLoan {

    private UnlockedItemLoan() {
    }

    public static <R extends UnlockedItem> List<R> stored(ItemStore store, Collection<FleetMemberAPI> fleetMembers, PrivateFitting<R> fitting) {
        Set<String> mountedSpecIds = PrivateMount.bySpecId(fleetMembers).keySet();
        Set<String> fleetShipIds = new HashSet<>();
        fleetMembers.forEach(member -> fleetShipIds.add(member.getId()));
        List<R> storedItems = new ArrayList<>();
        for (UnlockedItem unlocked : UnlockedFamilies.items(store.owned())) {
            String specId = unlocked.specId();
            boolean onShipOutsideFleet = unlocked.mountedOnShipId() != null && !fleetShipIds.contains(unlocked.mountedOnShipId());
            if (fitting.itemClass().isInstance(unlocked) && specId != null && !mountedSpecIds.contains(specId) && !onShipOutsideFleet
                    && fitting.specs().spec(unlocked.uid()) != null) {
                storedItems.add(fitting.itemClass().cast(unlocked));
            }
        }
        return storedItems;
    }

    public static int lend(CargoAPI cargo, PrivateFitting<?> fitting, List<? extends UnlockedItem> storedItems) {
        Set<String> tokenIdsInCargo = new HashSet<>();
        for (CargoStackAPI stack : cargo.getStacksCopy()) {
            if (fitting.isToken(stack)) {
                tokenIdsInCargo.add(fitting.tokenId(stack));
            }
        }
        int lentCount = 0;
        for (UnlockedItem unlocked : storedItems) {
            if (tokenIdsInCargo.add(unlocked.specId())) {
                fitting.lend(cargo, unlocked.specId());
                lentCount++;
            }
        }
        return lentCount;
    }

    public static int takeBack(CargoAPI cargo) {
        int takenCount = 0;
        for (CargoStackAPI stack : cargo.getStacksCopy()) {
            if (UnlockedItemTokens.isToken(stack)) {
                cargo.removeStack(stack);
                takenCount++;
            }
        }
        return takenCount;
    }

    public static <R extends UnlockedItem> R ownedByUid(Class<R> itemClass, String uid) {
        if (Global.getSector() == null) {
            return null;
        }
        for (Item item : ItemStore.get().owned()) {
            if (itemClass.isInstance(item) && uid.equals(itemClass.cast(item).uid())) {
                return itemClass.cast(item);
            }
        }
        return null;
    }

    public static <R extends UnlockedItem> Map<String, R> bySpecId(List<?> items, Class<R> itemClass) {
        Map<String, R> itemsBySpecId = new LinkedHashMap<>();
        for (Object item : items) {
            if (itemClass.isInstance(item) && itemClass.cast(item).specId() != null) {
                itemsBySpecId.put(itemClass.cast(item).specId(), itemClass.cast(item));
            }
        }
        return itemsBySpecId;
    }
}
