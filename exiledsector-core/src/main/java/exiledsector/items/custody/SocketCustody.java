package exiledsector.items.custody;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import exiledsector.PlayerFleet;
import exiledsector.SectorMarkets;
import exiledsector.compat.IndustrialEvolutionHeldShips;
import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.persistence.SaveData;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import org.apache.log4j.Logger;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

public final class SocketCustody {

    private static final Logger LOG = Logger.getLogger(SocketCustody.class);
    static final String LOST_KEY = "exiledSector_socketShipsLostInCombat";
    private static final DomainContributions<ShipCustody> CUSTODIES = DomainContributions.fromEveryDomain(ExiledSectorDomain::shipCustodies);

    public record Installation(String shipId, String nodeId) {
    }

    private SocketCustody() {
    }

    public static Map<String, Installation> installations(Map<String, ShipSkillData> shipDataById) {
        Map<String, Installation> installations = new HashMap<>();
        shipDataById.forEach((shipId, shipData) ->
                shipData.getSocketedItems().forEach((nodeId, itemId) -> installations.put(itemId, new Installation(shipId, nodeId))));
        return installations;
    }

    public static Set<String> reconcile(Map<String, ShipSkillData> shipDataById, Set<String> ownedShipIds, Set<String> lostInCombat, ItemStore store) {
        return reconcile(shipDataById, ownedShipIds, lostInCombat, store, refundedCharge -> { });
    }

    static Set<String> reconcile(Map<String, ShipSkillData> shipDataById, Set<String> ownedShipIds, Set<String> lostInCombat, ItemStore store,
                                 Consumer<CargoRefund> refund) {
        lostInCombat.removeIf(ownedShipIds::contains);
        addModulesOfLostShips(shipDataById.keySet(), ownedShipIds, lostInCombat);
        Set<String> lostForGood = new HashSet<>(lostInCombat);
        lostForGood.retainAll(shipDataById.keySet());
        shipDataById.forEach((shipId, shipData) -> {
            if (ownedShipIds.contains(shipId) || !holdsSocketItems(shipData)) {
                return;
            }
            boolean destroyed = lostInCombat.contains(shipId);
            for (ShipCustody custody : custodies()) {
                custody.release(shipData, destroyed, store).forEach(refund);
            }
        });
        lostInCombat.removeIf(shipId -> !shipDataById.containsKey(shipId) || !holdsSocketItems(shipDataById.get(shipId)));
        return lostForGood;
    }

    private static void addModulesOfLostShips(Set<String> shipIds, Set<String> ownedShipIds, Set<String> lostInCombat) {
        for (String shipId : shipIds) {
            if (ShipRecords.isModuleRecordId(shipId) && !ownedShipIds.contains(shipId) && lostInCombat.contains(ShipRecords.moduleParentId(shipId))) {
                lostInCombat.add(shipId);
            }
        }
    }

    static boolean holdsSocketItems(ShipSkillData shipData) {
        return custodies().stream().anyMatch(custody -> custody.holdsItems(shipData));
    }

    public static List<ShipCustody> custodies() {
        return CUSTODIES.all();
    }

    public static Map<String, FleetMemberAPI> reconcile() {
        return members(reconcilePlaces());
    }

    public static Map<String, ShipPlace> reconcilePlaces() {
        if (PlayerFleet.orNull() == null) {
            return Map.of();
        }
        Map<String, ShipPlace> placesById = ownedShipPlaces();
        CargoAPI refundCargo = PlayerFleet.cargoOrNull();
        Set<String> lostShipIds = lostInCombat();
        for (ShipCustody custody : custodies()) {
            custody.reconcileFittings(placesById, lostShipIds, ItemStore.get());
        }
        Set<String> lostForGood = reconcile(ShipSkillDataManager.all(), placesById.keySet(), lostShipIds, ItemStore.get(),
                refundedCharge -> refundedCharge.refundTo(refundCargo));
        if (!lostForGood.isEmpty()) {
            forget(lostForGood);
        }
        return placesById;
    }

    private static void forget(Set<String> lostShipIds) {
        lostShipIds.forEach(ShipSkillDataManager::remove);
        lostShipIds.forEach(shipId -> custodies().forEach(custody -> custody.forgetShip(shipId)));
        LOG.info("[ExiledSector] Forgot the skill trees of ships lost in combat: " + lostShipIds);
    }

    public static Set<String> ownedShipIds() {
        if (PlayerFleet.orNull() == null) {
            return Set.of();
        }
        return ownedShips().keySet();
    }

    public static boolean isInstalled(Item item) {
        return isInstalled(ShipSkillDataManager.all(), item);
    }

    public static boolean isInstalled(Map<String, ShipSkillData> shipDataById, Item item) {
        String itemId = item.id();
        for (ShipSkillData shipData : shipDataById.values()) {
            if (shipData.holdsItem(itemId)) {
                return true;
            }
        }
        return fittedShipId(item) != null;
    }

    public static boolean isInstalledRightNow(Item item) {
        return isInstalledRightNow(ShipSkillDataManager.all(), item);
    }

    public static boolean isInstalledRightNow(Map<String, ShipSkillData> shipDataById, Item item) {
        return isInstalled(shipDataById, item) || isMountedRightNow(item);
    }

    public static boolean isMountedRightNow(Item item) {
        if (item == null || Global.getSector() == null) {
            return false;
        }
        List<FleetMemberAPI> ownedMembers = null;
        for (ShipCustody custody : custodies()) {
            if (custody.checksLiveMounts(item)) {
                if (ownedMembers == null) {
                    ownedMembers = ownedShipPlaces().values().stream().map(ShipPlace::member).filter(Objects::nonNull).distinct().toList();
                }
                if (custody.isMountedOn(item, ownedMembers)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String fittedShipId(Item item) {
        for (ShipCustody custody : custodies()) {
            String hostShipId = custody.hostShipId(item);
            if (hostShipId != null) {
                return hostShipId;
            }
        }
        return null;
    }

    public static void itemChanged(Item item) {
        String itemId = item.id();
        for (ShipSkillData shipData : ShipSkillDataManager.all().values()) {
            if (shipData.holdsItem(itemId)) {
                shipData.markChanged();
            }
        }
        custodies().forEach(custody -> custody.itemChanged(item));
    }

    public static boolean unsocketIfMisfit(Item item) {
        return unsocketIfMisfit(ShipSkillDataManager.all(), item);
    }

    public static boolean unsocketIfMisfit(Map<String, ShipSkillData> shipDataById, Item item) {
        for (ShipSkillData shipData : shipDataById.values()) {
            for (ShipCustody custody : custodies()) {
                if (custody.unsocketIfMisfit(shipData, item)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void recordLostInCombat(Collection<String> shipIds) {
        lostInCombat().addAll(shipIds);
    }

    public static void recordRecovered(Collection<FleetMemberAPI> members) {
        Set<String> lostShipIds = lostInCombat();
        members.forEach(member -> lostShipIds.remove(member.getId()));
        Set<String> ownedShipIds = null;
        for (FleetMemberAPI member : members) {
            String formerShipId = formerShipId(member);
            if (formerShipId == null) {
                continue;
            }
            if (ownedShipIds == null) {
                ownedShipIds = ownedShipIds();
            }
            if (!ownedShipIds.contains(formerShipId)) {
                moveRecord(formerShipId, member.getId(), lostShipIds);
            }
        }
    }

    static String formerShipId(FleetMemberAPI member) {
        String taggedShipId = ShipRecords.taggedShipId(member.getVariant());
        boolean wreckOfAnotherShip = taggedShipId != null && !taggedShipId.equals(member.getId());
        return wreckOfAnotherShip && ShipSkillDataManager.hasRecordOrModuleRecords(taggedShipId) && ShipSkillDataManager.find(member.getId()) == null
                ? taggedShipId : null;
    }

    static void moveRecord(String formerShipId, String recoveredShipId, Set<String> lostShipIds) {
        ShipSkillData shipData = ShipSkillDataManager.find(formerShipId);
        if (shipData != null) {
            ShipSkillDataManager.remove(formerShipId);
            ShipSkillDataManager.put(recoveredShipId, shipData);
        }
        custodies().forEach(custody -> custody.moveShip(formerShipId, recoveredShipId));
        lostShipIds.remove(formerShipId);
        LOG.info("[ExiledSector] Moved the skill tree of " + formerShipId + " onto its recovered wreck " + recoveredShipId);
        for (String moduleRecordId : List.copyOf(ShipSkillDataManager.all().keySet())) {
            String recoveredModuleId = ShipRecords.moduleRecordId(recoveredShipId, ShipRecords.moduleSlotId(moduleRecordId));
            if (formerShipId.equals(ShipRecords.moduleParentId(moduleRecordId)) && ShipSkillDataManager.find(recoveredModuleId) == null) {
                moveRecord(moduleRecordId, recoveredModuleId, lostShipIds);
            }
        }
    }

    public static Function<Item, String> shipNames(Map<String, FleetMemberAPI> ownedShipsById) {
        Map<String, Installation> installations = installations(ShipSkillDataManager.all());
        return item -> {
            Installation installation = installations.get(item.id());
            String hostShipId = installation == null ? fittedShipId(item) : installation.shipId();
            if (hostShipId == null) {
                return null;
            }
            FleetMemberAPI ownerMember = ownedShipsById.get(hostShipId);
            return ownerMember == null ? hostShipId : ownerMember.getShipName();
        };
    }

    public static Map<String, HeldItem> heldItems(Map<String, ShipSkillData> shipDataById, Map<String, ShipPlace> placesById) {
        Map<String, HeldItem> heldItemsById = new HashMap<>();
        installations(shipDataById).forEach((itemId, installation) ->
                heldItemsById.put(itemId, new HeldItem(installation, placesById.get(installation.shipId()))));
        return heldItemsById;
    }

    private static Set<String> lostInCombat() {
        return SaveData.getOrCreate(LOST_KEY, HashSet::new);
    }

    public static Map<String, FleetMemberAPI> ownedShips() {
        return members(ownedShipPlaces());
    }

    public static Map<String, FleetMemberAPI> members(Map<String, ShipPlace> placesById) {
        Map<String, FleetMemberAPI> ownedShipsById = new LinkedHashMap<>();
        placesById.forEach((shipId, place) -> ownedShipsById.put(shipId, place.member()));
        return ownedShipsById;
    }

    public static Map<String, ShipPlace> ownedShipPlaces() {
        Map<String, ShipPlace> placesById = new LinkedHashMap<>();
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (playerFleet != null) {
            addFleet(playerFleet, ShipPlace.Kind.PLAYER_FLEET, placesById);
        }
        for (LocationAPI location : Global.getSector().getAllLocations()) {
            for (CampaignFleetAPI locationFleet : location.getFleets()) {
                if (locationFleet != playerFleet && locationFleet.getFaction() != null && locationFleet.getFaction().isPlayerFaction()) {
                    addFleet(locationFleet, ShipPlace.Kind.OTHER_FLEET, placesById);
                }
            }
        }
        SectorMarkets.forEach(Global.getSector(), market -> addStoredShips(market, placesById));
        IndustrialEvolutionHeldShips.heldShips().forEach(member ->
                placesById.putIfAbsent(member.getId(), ShipPlace.of(member, ShipPlace.Kind.INDUSTRIAL_EVOLUTION)));
        forEachDockedShip(placesById.values().stream().map(ShipPlace::member).toList(), (dockedShipId, owner) ->
                placesById.putIfAbsent(dockedShipId, ShipPlace.of(owner, ShipPlace.Kind.DOCKED)));
        forEachModuleRecord(ShipSkillDataManager.all().keySet(), placesById.keySet(), (moduleRecordId, parentShipId) ->
                placesById.putIfAbsent(moduleRecordId, ShipPlace.of(placesById.get(parentShipId).member(), ShipPlace.Kind.DOCKED)));
        return placesById;
    }

    private static void addFleet(CampaignFleetAPI fleet, ShipPlace.Kind kind, Map<String, ShipPlace> placesById) {
        fleet.getFleetData().getMembersListCopy().forEach(member -> placesById.put(member.getId(), ShipPlace.of(member, kind)));
    }

    private static void addStoredShips(MarketAPI market, Map<String, ShipPlace> placesById) {
        for (SubmarketAPI submarket : market.getSubmarketsCopy()) {
            boolean isStorage = Submarkets.SUBMARKET_STORAGE.equals(submarket.getSpecId())
                    || (submarket.getPlugin() != null && submarket.getPlugin().isFreeTransfer());
            CargoAPI storageCargo = isStorage ? submarket.getCargoNullOk() : null;
            if (storageCargo != null && storageCargo.getMothballedShips() != null) {
                storageCargo.getMothballedShips().getMembersListCopy().forEach(member ->
                        placesById.put(member.getId(), ShipPlace.stored(member, submarket.getNameOneLine(), market.getName(), market.getId())));
            }
        }
    }

    static void addDockedShips(Map<String, FleetMemberAPI> ownedShipsById) {
        forEachDockedShip(List.copyOf(ownedShipsById.values()), ownedShipsById::putIfAbsent);
        forEachModuleRecord(ShipSkillDataManager.all().keySet(), Set.copyOf(ownedShipsById.keySet()), (moduleRecordId, parentShipId) ->
                ownedShipsById.putIfAbsent(moduleRecordId, ownedShipsById.get(parentShipId)));
    }

    static void forEachModuleRecord(Set<String> recordIds, Set<String> ownedShipIds, BiConsumer<String, String> moduleRecordAction) {
        for (String recordId : List.copyOf(recordIds)) {
            String parentShipId = ShipRecords.moduleParentId(recordId);
            if (parentShipId != null && ownedShipIds.contains(parentShipId)) {
                moduleRecordAction.accept(recordId, parentShipId);
            }
        }
    }

    private static void forEachDockedShip(List<FleetMemberAPI> owners, BiConsumer<String, FleetMemberAPI> dockedShipAction) {
        for (FleetMemberAPI owner : owners) {
            ShipVariantAPI variant = owner.getVariant();
            if (variant == null || variant.getModuleSlots() == null) {
                continue;
            }
            for (String slotId : variant.getModuleSlots()) {
                String dockedShipId = ShipRecords.taggedShipId(variant.getModuleVariant(slotId));
                if (dockedShipId != null) {
                    dockedShipAction.accept(dockedShipId, owner);
                }
            }
        }
    }
}
