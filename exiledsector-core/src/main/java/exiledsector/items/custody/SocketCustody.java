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
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

public final class SocketCustody {

    private static final Logger LOG = Logger.getLogger(SocketCustody.class);
    static final String LOST_KEY = "exiledSector_socketShipsLostInCombat";
    private static final DomainContributions<ShipCustody> CUSTODIES = DomainContributions.fromEveryDomain(ExiledSectorDomain::shipCustodies);

    public record Installation(String shipId, String nodeId, String sectionType) {

        public Installation(String shipId, String nodeId) {
            this(shipId, nodeId, null);
        }

        public static Installation inSection(String shipId, String sectionType) {
            return new Installation(shipId, null, sectionType);
        }

        public boolean isSection() {
            return sectionType != null;
        }
    }

    private SocketCustody() {
    }

    public static Map<String, Installation> installations(Map<String, ShipSkillData> shipDataById) {
        Map<String, Installation> installations = new HashMap<>();
        shipDataById.forEach((shipId, shipData) -> {
            shipData.getSocketedItems().forEach((nodeId, itemId) -> installations.put(itemId, new Installation(shipId, nodeId)));
            shipData.getSectionItems().forEach((sectionKindId, itemId) ->
                    installations.put(itemId, Installation.inSection(shipId, sectionKindId)));
        });
        return installations;
    }

    public static Set<String> reconcile(Map<String, ShipSkillData> shipDataById, Set<String> ownedShipIds, Set<String> lostInCombat, ItemStore store) {
        return reconcile(shipDataById, ownedShipIds, lostInCombat, store, refundedCharge -> { });
    }

    static Set<String> reconcile(Map<String, ShipSkillData> shipDataById, Set<String> ownedShipIds, Set<String> lostInCombat, ItemStore store,
                                 Consumer<CargoRefund> refund) {
        lostInCombat.removeIf(ownedShipIds::contains);
        Set<String> lostForGood = new HashSet<>(lostInCombat);
        lostForGood.retainAll(shipDataById.keySet());
        shipDataById.forEach((shipId, shipData) -> {
            if (ownedShipIds.contains(shipId) || !holdsSocketItems(shipId, shipData)) {
                return;
            }
            boolean destroyed = lostInCombat.contains(shipId);
            for (ShipCustody custody : custodies()) {
                custody.release(shipId, shipData, destroyed, store).forEach(refund);
            }
        });
        lostInCombat.removeIf(shipId -> !shipDataById.containsKey(shipId) || !holdsSocketItems(shipId, shipDataById.get(shipId)));
        return lostForGood;
    }

    static boolean holdsSocketItems(String shipId, ShipSkillData shipData) {
        return custodies().stream().anyMatch(custody -> custody.holdsItems(shipId, shipData));
    }

    public static List<ShipCustody> custodies() {
        return CUSTODIES.all();
    }

    public static Map<String, FleetMemberAPI> reconcile() {
        if (PlayerFleet.orNull() == null) {
            return Map.of();
        }
        Map<String, FleetMemberAPI> ownedShipsById = ownedShips();
        CargoAPI refundCargo = PlayerFleet.cargoOrNull();
        Set<String> lostForGood = reconcile(ShipSkillDataManager.all(), ownedShipsById.keySet(), lostInCombat(), ItemStore.get(),
                refundedCharge -> refundedCharge.refundTo(refundCargo));
        if (!lostForGood.isEmpty()) {
            forget(lostForGood);
        }
        return ownedShipsById;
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
        return false;
    }

    public static void markHostsChanged(Item item) {
        String itemId = item.id();
        for (ShipSkillData shipData : ShipSkillDataManager.all().values()) {
            if (shipData.holdsItem(itemId)) {
                shipData.markChanged();
            }
        }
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

    public static void recordLostInCombat(Collection<FleetMemberAPI> members) {
        Set<String> lostShipIds = lostInCombat();
        members.forEach(member -> lostShipIds.add(member.getId()));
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
        return wreckOfAnotherShip && ShipSkillDataManager.find(taggedShipId) != null && ShipSkillDataManager.find(member.getId()) == null
                ? taggedShipId : null;
    }

    static void moveRecord(String formerShipId, String recoveredShipId, Set<String> lostShipIds) {
        ShipSkillData shipData = ShipSkillDataManager.find(formerShipId);
        ShipSkillDataManager.remove(formerShipId);
        ShipSkillDataManager.put(recoveredShipId, shipData);
        custodies().forEach(custody -> custody.moveShip(formerShipId, recoveredShipId));
        lostShipIds.remove(formerShipId);
        LOG.info("[ExiledSector] Moved the skill tree of " + formerShipId + " onto its recovered wreck " + recoveredShipId);
    }

    public static Function<Item, String> shipNames(Map<String, FleetMemberAPI> ownedShipsById) {
        Map<String, Installation> installations = installations(ShipSkillDataManager.all());
        return item -> {
            Installation installation = installations.get(item.id());
            if (installation == null) {
                return null;
            }
            FleetMemberAPI ownerMember = ownedShipsById.get(installation.shipId());
            return ownerMember == null ? installation.shipId() : ownerMember.getShipName();
        };
    }

    private static Set<String> lostInCombat() {
        return SaveData.getOrCreate(LOST_KEY, HashSet::new);
    }

    public static Map<String, FleetMemberAPI> ownedShips() {
        Map<String, FleetMemberAPI> ownedShipsById = new LinkedHashMap<>();
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (playerFleet != null) {
            playerFleet.getFleetData().getMembersListCopy().forEach(member -> ownedShipsById.put(member.getId(), member));
        }
        for (LocationAPI location : Global.getSector().getAllLocations()) {
            for (CampaignFleetAPI locationFleet : location.getFleets()) {
                if (locationFleet.getFaction() != null && locationFleet.getFaction().isPlayerFaction()) {
                    locationFleet.getFleetData().getMembersListCopy().forEach(member -> ownedShipsById.put(member.getId(), member));
                }
            }
        }
        SectorMarkets.forEach(Global.getSector(), market -> addStoredShips(market, ownedShipsById));
        IndustrialEvolutionHeldShips.heldShips().forEach(member -> ownedShipsById.putIfAbsent(member.getId(), member));
        addDockedShips(ownedShipsById);
        return ownedShipsById;
    }

    private static void addStoredShips(MarketAPI market, Map<String, FleetMemberAPI> ownedShipsById) {
        for (SubmarketAPI submarket : market.getSubmarketsCopy()) {
            boolean isStorage = Submarkets.SUBMARKET_STORAGE.equals(submarket.getSpecId())
                    || (submarket.getPlugin() != null && submarket.getPlugin().isFreeTransfer());
            CargoAPI storageCargo = isStorage ? submarket.getCargoNullOk() : null;
            if (storageCargo != null && storageCargo.getMothballedShips() != null) {
                storageCargo.getMothballedShips().getMembersListCopy().forEach(member -> ownedShipsById.put(member.getId(), member));
            }
        }
    }

    static void addDockedShips(Map<String, FleetMemberAPI> ownedShipsById) {
        for (FleetMemberAPI owner : List.copyOf(ownedShipsById.values())) {
            ShipVariantAPI variant = owner.getVariant();
            if (variant == null || variant.getModuleSlots() == null) {
                continue;
            }
            for (String slotId : variant.getModuleSlots()) {
                String dockedShipId = ShipRecords.taggedShipId(variant.getModuleVariant(slotId));
                if (dockedShipId != null) {
                    ownedShipsById.putIfAbsent(dockedShipId, owner);
                }
            }
        }
    }
}
