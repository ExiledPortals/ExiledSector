package exiledsector.items.weapon;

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

public final class UnlockedWeaponCustody implements ShipCustody {

    public static final UnlockedWeaponCustody INSTANCE = new UnlockedWeaponCustody();

    private UnlockedWeaponCustody() {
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
        return item instanceof UnlockedWeapon weapon ? weapon.mountedOnShipId() : null;
    }

    @Override
    public boolean checksLiveMounts(Item item) {
        return item instanceof UnlockedWeapon weapon && weapon.specId() != null;
    }

    @Override
    public boolean isMountedOn(Item item, Collection<FleetMemberAPI> ownedMembers) {
        return item instanceof UnlockedWeapon weapon && weapon.specId() != null
                && WeaponMount.unlockedMountsBySpecId(ownedMembers).containsKey(weapon.specId());
    }

    @Override
    public void itemChanged(Item item) {
        if (item instanceof UnlockedWeapon weapon) {
            UnlockedWeaponSpecs.track(weapon);
        }
    }

    @Override
    public void moveShip(String fromShipId, String toShipId) {
        for (UnlockedWeapon weapon : weapons(ItemStore.get().owned())) {
            if (fromShipId.equals(weapon.mountedOnShipId())) {
                weapon.mountOn(toShipId);
            }
        }
    }

    @Override
    public void reconcileFittings(Map<String, ShipPlace> placesById, Set<String> lostInCombat, ItemStore store) {
        reconcile(ownedMembers(placesById.values()), lostInCombat, store, UnlockedWeaponCustody::clearFromSoldShip);
    }

    static void reconcile(Collection<FleetMemberAPI> ownedMembers, Set<String> lostShipIds, ItemStore store,
                          Consumer<UnlockedWeapon> leftOnUnownedShip) {
        Map<String, List<WeaponMount>> mountsBySpecId = WeaponMount.unlockedMountsBySpecId(ownedMembers);
        Set<String> recordedUids = recordedUids(store.owned());
        Set<String> ownedShipIds = new HashSet<>();
        ownedMembers.forEach(member -> ownedShipIds.add(member.getId()));
        for (UnlockedWeapon weapon : weapons(store.owned())) {
            List<WeaponMount> mounts = weapon.specId() == null ? null : mountsBySpecId.remove(weapon.specId());
            if (mounts != null && !mounts.isEmpty()) {
                WeaponMount keptMount = WeaponMount.preferred(mounts, weapon.mountedOnShipId());
                mounts.stream().filter(mount -> mount != keptMount).forEach(WeaponMount::clear);
                weapon.mountOn(keptMount.hostId());
            } else if (weapon.mountedOnShipId() != null) {
                if (lostShipIds.contains(weapon.mountedOnShipId())) {
                    store.remove(weapon);
                    continue;
                }
                if (!ownedShipIds.contains(weapon.mountedOnShipId())) {
                    leftOnUnownedShip.accept(weapon);
                }
                weapon.mountOn(null);
            }
        }
        mountsBySpecId.forEach((specId, mounts) -> {
            if (!recordedUids.contains(UnlockedWeaponSpecs.uidOf(specId))) {
                mounts.forEach(WeaponMount::clear);
            }
        });
    }

    public static void noteFleetMounts(Collection<FleetMemberAPI> fleetMembers, ItemStore store) {
        Map<String, List<WeaponMount>> mountsBySpecId = WeaponMount.unlockedMountsBySpecId(fleetMembers);
        Set<String> fleetShipIds = new HashSet<>();
        fleetMembers.forEach(member -> fleetShipIds.add(member.getId()));
        for (UnlockedWeapon weapon : weapons(store.owned())) {
            List<WeaponMount> mounts = weapon.specId() == null ? null : mountsBySpecId.get(weapon.specId());
            if (mounts != null && !mounts.isEmpty()) {
                weapon.mountOn(WeaponMount.preferred(mounts, weapon.mountedOnShipId()).hostId());
            } else if (weapon.mountedOnShipId() != null && fleetShipIds.contains(weapon.mountedOnShipId())) {
                weapon.mountOn(null);
            }
        }
    }

    private static Set<String> recordedUids(List<Item> items) {
        Set<String> uids = new HashSet<>();
        for (Item item : items) {
            if (item instanceof UnlockedWeapon weapon && weapon.weaponUid() != null) {
                uids.add(weapon.weaponUid());
            } else if (item instanceof UnresolvedItem unresolved && unresolved.weaponUid() != null) {
                uids.add(unresolved.weaponUid());
            }
        }
        return uids;
    }

    static List<UnlockedWeapon> weapons(List<Item> items) {
        return items.stream().filter(UnlockedWeapon.class::isInstance).map(UnlockedWeapon.class::cast).toList();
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

    private static void clearFromSoldShip(UnlockedWeapon weapon) {
        SectorMarkets.forEach(Global.getSector(), market -> {
            for (SubmarketAPI submarket : market.getSubmarketsCopy()) {
                if (submarket.getCargo() == null || submarket.getCargo().getMothballedShips() == null) {
                    continue;
                }
                for (FleetMemberAPI member : submarket.getCargo().getMothballedShips().getMembersListCopy()) {
                    if (member.getId().equals(weapon.mountedOnShipId())) {
                        WeaponMount.mountsOf(weapon.specId(), member).forEach(WeaponMount::clear);
                    }
                }
            }
        });
    }
}
