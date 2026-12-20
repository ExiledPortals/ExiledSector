package exiledsector.items.unlocked;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.SectorMarkets;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.custody.CargoRefund;
import exiledsector.items.custody.ShipCustody;
import exiledsector.items.custody.ShipPlace;
import exiledsector.skills.ShipSkillData;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class UnlockedItemCustody implements ShipCustody {

    public static final UnlockedItemCustody INSTANCE = new UnlockedItemCustody();

    private UnlockedItemCustody() {
    }

    @Override
    public boolean holdsItems(ShipSkillData shipData) {
        return false;
    }

    @Override
    public List<? extends CargoRefund> release(ShipSkillData shipData, boolean destroyed, ItemStore store) {
        return List.of();
    }

    @Override
    public boolean unsocketIfMisfit(ShipSkillData shipData, Item item) {
        return false;
    }

    @Override
    public String hostShipId(Item item) {
        return item instanceof UnlockedItem unlocked ? unlocked.mountedOnShipId() : null;
    }

    @Override
    public boolean checksLiveMounts(Item item) {
        return item instanceof UnlockedItem unlocked && unlocked.specId() != null;
    }

    @Override
    public boolean isMountedOn(Item item, Collection<FleetMemberAPI> ownedMembers) {
        return item instanceof UnlockedItem unlocked && unlocked.specId() != null
                && PrivateMount.bySpecId(ownedMembers).containsKey(unlocked.specId());
    }

    @Override
    public void itemChanged(Item item) {
        if (item instanceof UnlockedItem unlocked) {
            unlocked.fitting().track(unlocked);
        }
    }


    @Override
    public void moveShip(String fromShipId, String toShipId) {
        for (UnlockedItem unlocked : UnlockedFamilies.items(ItemStore.get().owned())) {
            if (fromShipId.equals(unlocked.mountedOnShipId())) {
                unlocked.mountOn(toShipId);
            }
        }
    }

    @Override
    public void reconcileFittings(Map<String, ShipPlace> placesById, Set<String> lostInCombat, ItemStore store) {
        reconcile(ownedMembers(placesById.values()), lostInCombat, store, UnlockedItemCustody::clearFromSoldShip);
    }

    static void reconcile(Collection<FleetMemberAPI> ownedMembers, Set<String> lostShipIds, ItemStore store, Consumer<UnlockedItem> leftOnUnownedShip) {
        Map<String, List<PrivateMount>> mountsBySpecId = PrivateMount.bySpecId(ownedMembers);
        Set<String> recordedSpecIds = recordedSpecIds(store.owned());
        Set<String> ownedShipIds = new HashSet<>();
        ownedMembers.forEach(member -> ownedShipIds.add(member.getId()));
        for (UnlockedItem unlocked : UnlockedFamilies.items(store.owned())) {
            List<PrivateMount> mounts = unlocked.specId() == null ? null : mountsBySpecId.remove(unlocked.specId());
            if (mounts != null && !mounts.isEmpty()) {
                PrivateMount keptMount = PrivateMount.preferred(mounts, unlocked.mountedOnShipId());
                mounts.stream().filter(mount -> mount != keptMount).forEach(PrivateMount::clear);
                unlocked.mountOn(keptMount.hostId());
            } else if (unlocked.mountedOnShipId() != null) {
                if (lostShipIds.contains(unlocked.mountedOnShipId())) {
                    store.remove(unlocked);
                    continue;
                }
                if (!ownedShipIds.contains(unlocked.mountedOnShipId())) {
                    leftOnUnownedShip.accept(unlocked);
                }
                unlocked.mountOn(null);
            }
        }
        mountsBySpecId.forEach((specId, mounts) -> {
            if (!recordedSpecIds.contains(specId)) {
                mounts.forEach(PrivateMount::clear);
            }
        });
    }

    public static void noteFleetMounts(Collection<FleetMemberAPI> fleetMembers, ItemStore store) {
        Map<String, List<PrivateMount>> mountsBySpecId = PrivateMount.bySpecId(fleetMembers);
        Set<String> fleetShipIds = new HashSet<>();
        fleetMembers.forEach(member -> fleetShipIds.add(member.getId()));
        for (UnlockedItem unlocked : UnlockedFamilies.items(store.owned())) {
            List<PrivateMount> mounts = unlocked.specId() == null ? null : mountsBySpecId.get(unlocked.specId());
            if (mounts != null && !mounts.isEmpty()) {
                unlocked.mountOn(PrivateMount.preferred(mounts, unlocked.mountedOnShipId()).hostId());
            } else if (unlocked.mountedOnShipId() != null && fleetShipIds.contains(unlocked.mountedOnShipId())) {
                unlocked.mountOn(null);
            }
        }
    }

    private static Set<String> recordedSpecIds(List<Item> items) {
        Set<String> specIds = new HashSet<>();
        for (Item item : items) {
            if (item instanceof UnlockedItem unlocked && unlocked.specId() != null) {
                specIds.add(unlocked.specId());
            } else if (item instanceof UnresolvedItem unresolved) {
                for (PrivateFitting<?> fitting : UnlockedFamilies.fittings()) {
                    String uid = fitting.unresolvedUid(unresolved);
                    if (uid != null) {
                        specIds.add(fitting.family().specId(uid));
                    }
                }
            }
        }
        return specIds;
    }

    private static Collection<FleetMemberAPI> ownedMembers(Collection<ShipPlace> places) {
        Set<FleetMemberAPI> members = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ShipPlace place : places) {
            if (place.member() != null) {
                members.add(place.member());
            }
        }
        return members;
    }

    private static void clearFromSoldShip(UnlockedItem unlocked) {
        SectorMarkets.forEach(Global.getSector(), market -> {
            for (SubmarketAPI submarket : market.getSubmarketsCopy()) {
                if (submarket.getCargo() == null || submarket.getCargo().getMothballedShips() == null) {
                    continue;
                }
                for (FleetMemberAPI member : submarket.getCargo().getMothballedShips().getMembersListCopy()) {
                    if (member.getId().equals(unlocked.mountedOnShipId())) {
                        PrivateMount.mountsOf(unlocked.specId(), member).forEach(PrivateMount::clear);
                    }
                }
            }
        });
    }
}
