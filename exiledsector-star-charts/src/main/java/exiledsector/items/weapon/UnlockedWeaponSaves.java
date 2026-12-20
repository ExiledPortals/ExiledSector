package exiledsector.items.weapon;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.custody.SavedCargo;
import exiledsector.items.custody.ShipPlace;
import exiledsector.items.custody.SocketCustody;
import exiledsector.ui.refit.UiReflection;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class UnlockedWeaponSaves {

    private static final Logger LOG = Logger.getLogger(UnlockedWeaponSaves.class);

    public interface SavedDesigns {
        Map<String, ShipVariantAPI> byVariantId(SectorAPI sector);
    }

    private static volatile SavedDesigns savedDesigns = UnlockedWeaponSaves::reflectedSavedDesigns;

    record Scope(Collection<FleetMemberAPI> ownedMembers, Collection<FleetMemberAPI> otherMembers, Map<String, ShipVariantAPI> savedDesignsById,
                 List<CargoAPI> cargoes) {
    }

    private UnlockedWeaponSaves() {
    }

    static void useSavedDesigns(SavedDesigns replacement) {
        savedDesigns = replacement;
    }

    // java:S1181: a save must never fail because of this pass; any error is logged and the save goes ahead
    @SuppressWarnings("java:S1181")
    public static void stripBeforeSave(SectorAPI sector) {
        if (sector == null) {
            return;
        }
        try {
            strip(ItemStore.get(), scope(sector));
        } catch (Throwable e) {
            LOG.error("[ExiledSector] Could not take DRM-unlocked weapons out of the save; the saved game may name their private weapon ids", e);
        }
    }

    // java:S1181: a broken restore must leave the plain base weapons in place instead of breaking the game
    @SuppressWarnings("java:S1181")
    public static void restore(SectorAPI sector) {
        if (sector == null) {
            return;
        }
        try {
            Scope scope = scope(sector);
            restore(ItemStore.get(), membersById(scope.ownedMembers()), scope.savedDesignsById());
        } catch (Throwable e) {
            LOG.error("[ExiledSector] Could not put DRM-unlocked weapons back on their mounts after a save or load", e);
        }
    }

    public static void registerSpecs(ItemStore store) {
        for (Item item : store.owned()) {
            if (item instanceof UnlockedWeapon weapon) {
                registerSpec(weapon.weaponUid(), weapon.baseWeaponId());
            } else if (item instanceof UnresolvedItem unresolved) {
                registerSpec(unresolved.weaponUid(), unresolved.baseWeaponId());
            }
        }
    }

    private static boolean registerSpec(String weaponUid, String baseWeaponId) {
        if (weaponUid == null || baseWeaponId == null) {
            return false;
        }
        return UnlockedWeaponSpecs.spec(weaponUid) != null || UnlockedWeaponSpecs.register(weaponUid, baseWeaponId) != null;
    }

    static void strip(ItemStore store, Scope scope) {
        SavedCargo.removeStacks(scope.cargoes(), UnlockedWeaponTokens::isToken);
        Map<String, UnlockedWeapon> weaponsBySpecId = new HashMap<>();
        Map<String, UnresolvedItem> unresolvedBySpecId = new HashMap<>();
        for (Item item : store.owned()) {
            if (item instanceof UnlockedWeapon weapon && weapon.specId() != null) {
                weapon.takeStrippedMounts();
                weaponsBySpecId.put(weapon.specId(), weapon);
            } else if (item instanceof UnresolvedItem unresolved && unresolved.weaponUid() != null) {
                unresolvedBySpecId.put(UnlockedWeaponSpecs.specId(unresolved.weaponUid()), unresolved);
            }
        }
        Map<String, List<WeaponMount>> ownedMountsBySpecId = WeaponMount.unlockedMountsBySpecId(scope.ownedMembers());
        ownedMountsBySpecId.forEach((specId, mounts) -> stripOwnedMounts(mounts, weaponsBySpecId.get(specId), unresolvedBySpecId.get(specId)));
        WeaponMount.unlockedMountsBySpecId(scope.otherMembers()).forEach((specId, mounts) -> {
            mounts.forEach(WeaponMount::clear);
            UnlockedWeapon weapon = weaponsBySpecId.get(specId);
            if (weapon != null && !ownedMountsBySpecId.containsKey(specId)
                    && mounts.stream().anyMatch(mount -> mount.hostId().equals(weapon.mountedOnShipId()))) {
                weapon.mountOn(null);
            }
        });
        WeaponMount.unlockedMountsBySpecId(scope.savedDesignsById()).forEach((specId, mounts) -> {
            UnlockedWeapon weapon = weaponsBySpecId.get(specId);
            UnresolvedItem unresolved = unresolvedBySpecId.get(specId);
            String baseWeaponId = weapon != null ? weapon.baseWeaponId() : unresolved != null ? unresolved.baseWeaponId() : null;
            for (WeaponMount mount : mounts) {
                if (!swapToBase(mount, baseWeaponId)) {
                    mount.clear();
                } else if (weapon != null) {
                    weapon.recordStripped(StrippedMount.inSavedDesign(mount));
                }
            }
        });
    }

    private static void stripOwnedMounts(List<WeaponMount> mounts, UnlockedWeapon weapon, UnresolvedItem unresolved) {
        String previousHostId = weapon != null ? weapon.mountedOnShipId() : unresolved != null ? unresolved.mountedOnShipId() : null;
        WeaponMount keptMount = WeaponMount.preferred(mounts, previousHostId);
        mounts.stream().filter(mount -> mount != keptMount).forEach(WeaponMount::clear);
        if (weapon != null && swapToBase(keptMount, weapon.baseWeaponId())) {
            weapon.mountOn(keptMount.hostId());
            weapon.recordStripped(StrippedMount.onShip(keptMount));
        } else if (unresolved != null && swapToBase(keptMount, unresolved.baseWeaponId())) {
            unresolved.keepWeapon(unresolved.baseWeaponId(), unresolved.weaponUid(), null);
        } else {
            keptMount.clear();
        }
    }

    private static boolean swapToBase(WeaponMount mount, String baseWeaponId) {
        if (UnlockedWeaponSpecs.baseSpec(baseWeaponId) == null) {
            return false;
        }
        mount.swapTo(baseWeaponId);
        return true;
    }

    static void restore(ItemStore store, Map<String, FleetMemberAPI> ownedMembersById, Map<String, ShipVariantAPI> savedDesignsById) {
        for (UnlockedWeapon weapon : UnlockedWeaponCustody.weapons(store.owned())) {
            List<StrippedMount> strippedMounts = weapon.takeStrippedMounts();
            if (strippedMounts.isEmpty()) {
                continue;
            }
            boolean specReady = registerSpec(weapon.weaponUid(), weapon.baseWeaponId());
            String restoredShipId = null;
            boolean strippedFromShip = false;
            for (StrippedMount strippedMount : strippedMounts) {
                strippedFromShip |= !strippedMount.savedDesign();
                ShipVariantAPI hostVariant = strippedMount.savedDesign() ? savedDesignsById.get(strippedMount.hostId())
                        : variantOf(ownedMembersById.get(strippedMount.hostId()));
                ShipVariantAPI variant = strippedMount.variantIn(hostVariant);
                if (specReady && variant != null && weapon.baseWeaponId().equals(variant.getWeaponId(strippedMount.slotId()))) {
                    variant.addWeapon(strippedMount.slotId(), weapon.specId());
                    if (!strippedMount.savedDesign()) {
                        restoredShipId = strippedMount.hostId();
                    }
                }
            }
            if (restoredShipId != null) {
                weapon.mountOn(restoredShipId);
            } else if (strippedFromShip) {
                weapon.mountOn(null);
            }
        }
    }

    private static ShipVariantAPI variantOf(FleetMemberAPI member) {
        return member == null ? null : member.getVariant();
    }

    private static Map<String, FleetMemberAPI> membersById(Collection<FleetMemberAPI> members) {
        Map<String, FleetMemberAPI> membersById = new LinkedHashMap<>();
        members.forEach(member -> membersById.putIfAbsent(member.getId(), member));
        return membersById;
    }

    static Scope scope(SectorAPI sector) {
        Set<FleetMemberAPI> ownedMembers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ShipPlace place : SocketCustody.ownedShipPlaces().values()) {
            if (place.member() != null) {
                ownedMembers.add(place.member());
            }
        }
        List<CargoAPI> cargoes = SavedCargo.withFleets(sector, SavedCargo.cargoes(sector));
        Set<FleetMemberAPI> otherMembers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (LocationAPI location : sector.getAllLocations()) {
            for (CampaignFleetAPI fleet : location.getFleets()) {
                if (fleet.getFleetData() != null) {
                    fleet.getFleetData().getMembersListCopy().stream().filter(member -> !ownedMembers.contains(member)).forEach(otherMembers::add);
                }
            }
        }
        for (CargoAPI cargo : cargoes) {
            if (cargo.getMothballedShips() != null) {
                cargo.getMothballedShips().getMembersListCopy().stream().filter(member -> !ownedMembers.contains(member)).forEach(otherMembers::add);
            }
        }
        return new Scope(new ArrayList<>(ownedMembers), new ArrayList<>(otherMembers), savedDesigns.byVariantId(sector), cargoes);
    }

    // java:S1181: the saved designs are read from the game's campaign engine by reflection; any failure leaves them untouched
    @SuppressWarnings("java:S1181")
    private static Map<String, ShipVariantAPI> reflectedSavedDesigns(SectorAPI sector) {
        try {
            Object savedVariantData = UiReflection.call(sector, "getSavedVariantData");
            if (!(UiReflection.call(savedVariantData, "getVariantMap") instanceof Map<?, ?> variantMap)) {
                return Map.of();
            }
            Map<String, ShipVariantAPI> designsById = new LinkedHashMap<>();
            variantMap.forEach((variantId, variant) -> {
                if (variantId instanceof String id && variant instanceof ShipVariantAPI design) {
                    designsById.put(id, design);
                }
            });
            return designsById;
        } catch (Throwable e) {
            LOG.warn("[ExiledSector] Could not read the saved ship designs; DRM-unlocked weapons in them are left as they are", e);
            return Map.of();
        }
    }
}
