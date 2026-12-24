package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.items.ItemStore;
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

public final class UnlockedItemSaves {

    private static final Logger LOG = Logger.getLogger(UnlockedItemSaves.class);

    public interface SavedDesigns {
        Map<String, ShipVariantAPI> byVariantId(SectorAPI sector);
    }

    private static volatile SavedDesigns savedDesigns = UnlockedItemSaves::reflectedSavedDesigns;

    record Scope(Collection<FleetMemberAPI> ownedMembers, Collection<FleetMemberAPI> otherMembers, Map<String, ShipVariantAPI> savedDesignsById,
                 List<CargoAPI> cargoes) {
    }

    private UnlockedItemSaves() {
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
            LOG.error(ExiledSector.LOG_PREFIX + "Could not take DRM-unlocked items out of the save; the saved game may name their private ids", e);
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
            LOG.error(ExiledSector.LOG_PREFIX + "Could not put DRM-unlocked items back on their mounts after a save or load", e);
        }
    }

    public static void registerSpecs(ItemStore store) {
        for (UnlockedItem unlocked : UnlockedFamilies.items(store.owned())) {
            unlocked.fitting().registerSpec(unlocked.uid(), unlocked.baseId());
        }
        UnresolvedRecord.bySpecId(store.owned()).values().forEach(UnresolvedRecord::registerSpec);
    }

    static void strip(ItemStore store, Scope scope) {
        SavedCargo.removeStacks(scope.cargoes(), UnlockedItemTokens::isToken);
        Map<String, UnlockedItem> itemsBySpecId = new HashMap<>();
        Map<String, UnresolvedRecord> unresolvedBySpecId = UnresolvedRecord.bySpecId(store.owned());
        for (UnlockedItem unlocked : UnlockedFamilies.items(store.owned())) {
            if (unlocked.specId() != null) {
                unlocked.takeStrippedMounts();
                itemsBySpecId.put(unlocked.specId(), unlocked);
            }
        }
        Map<String, List<PrivateMount>> ownedMountsBySpecId = PrivateMount.bySpecId(scope.ownedMembers());
        ownedMountsBySpecId.forEach((specId, mounts) -> stripOwnedMounts(mounts, itemsBySpecId.get(specId), unresolvedBySpecId.get(specId)));
        PrivateMount.bySpecId(scope.otherMembers()).forEach((specId, mounts) -> {
            mounts.forEach(PrivateMount::clear);
            UnlockedItem unlocked = itemsBySpecId.get(specId);
            if (unlocked != null && !ownedMountsBySpecId.containsKey(specId)
                    && mounts.stream().anyMatch(mount -> mount.hostId().equals(unlocked.mountedOnShipId()))) {
                unlocked.mountOn(null);
            }
        });
        PrivateMount.bySpecId(scope.savedDesignsById()).forEach((specId, mounts) -> {
            UnlockedItem unlocked = itemsBySpecId.get(specId);
            UnresolvedRecord unresolved = unresolvedBySpecId.get(specId);
            String baseId = unlocked != null ? unlocked.baseId() : unresolved != null ? unresolved.baseId() : null;
            for (PrivateMount mount : mounts) {
                if (!swapToBase(mount, baseId)) {
                    mount.clear();
                } else if (unlocked != null) {
                    unlocked.recordStripped(StrippedMount.inSavedDesign(mount));
                }
            }
        });
    }

    private static void stripOwnedMounts(List<PrivateMount> mounts, UnlockedItem unlocked, UnresolvedRecord unresolved) {
        String previousHostId = unlocked != null ? unlocked.mountedOnShipId()
                : unresolved != null ? unresolved.mountedOnShipId() : null;
        PrivateMount keptMount = PrivateMount.preferred(mounts, previousHostId);
        mounts.stream().filter(mount -> mount != keptMount).forEach(PrivateMount::clear);
        if (unlocked != null && swapToBase(keptMount, unlocked.baseId())) {
            unlocked.mountOn(keptMount.hostId());
            unlocked.recordStripped(StrippedMount.onShip(keptMount));
        } else if (unresolved != null && swapToBase(keptMount, unresolved.baseId())) {
            unresolved.unmount();
        } else {
            keptMount.clear();
        }
    }

    private static boolean swapToBase(PrivateMount mount, String baseId) {
        if (mount.fitting().specs().baseSpec(baseId) == null) {
            return false;
        }
        mount.swapTo(baseId);
        return true;
    }

    static void restore(ItemStore store, Map<String, FleetMemberAPI> ownedMembersById, Map<String, ShipVariantAPI> savedDesignsById) {
        for (UnlockedItem unlocked : UnlockedFamilies.items(store.owned())) {
            List<StrippedMount> strippedMounts = unlocked.takeStrippedMounts();
            if (strippedMounts.isEmpty()) {
                continue;
            }
            PrivateFitting<?> fitting = unlocked.fitting();
            boolean specReady = fitting.registerSpec(unlocked.uid(), unlocked.baseId());
            String restoredShipId = null;
            boolean strippedFromShip = false;
            for (StrippedMount strippedMount : strippedMounts) {
                strippedFromShip |= !strippedMount.savedDesign();
                ShipVariantAPI hostVariant = strippedMount.savedDesign() ? savedDesignsById.get(strippedMount.hostId())
                        : variantOf(ownedMembersById.get(strippedMount.hostId()));
                ShipVariantAPI variant = strippedMount.variantIn(hostVariant);
                if (specReady && variant != null && unlocked.baseId().equals(fitting.fittedId(variant, strippedMount.slotId()))) {
                    fitting.fit(variant, strippedMount.slotId(), unlocked.specId());
                    if (!strippedMount.savedDesign()) {
                        restoredShipId = strippedMount.hostId();
                    }
                }
            }
            if (restoredShipId != null) {
                unlocked.mountOn(restoredShipId);
            } else if (strippedFromShip) {
                unlocked.mountOn(null);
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
        List<FleetMemberAPI> ownedMembers = ShipPlace.membersOf(SocketCustody.ownedShipPlaces().values());
        List<CargoAPI> cargoes = SavedCargo.withFleets(sector, SavedCargo.cargoes(sector));
        Set<FleetMemberAPI> otherMembers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (LocationAPI location : sector.getAllLocations()) {
            for (CampaignFleetAPI fleet : location.getFleets()) {
                if (fleet.getFleetData() != null) {
                    otherMembers.addAll(fleet.getFleetData().getMembersListCopy());
                }
            }
        }
        for (CargoAPI cargo : cargoes) {
            if (cargo.getMothballedShips() != null) {
                otherMembers.addAll(cargo.getMothballedShips().getMembersListCopy());
            }
        }
        ownedMembers.forEach(otherMembers::remove);
        return new Scope(ownedMembers, new ArrayList<>(otherMembers), savedDesigns.byVariantId(sector), cargoes);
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
            LOG.warn(ExiledSector.LOG_PREFIX + "Could not read the saved ship designs; DRM-unlocked items in them are left as they are", e);
            return Map.of();
        }
    }
}
