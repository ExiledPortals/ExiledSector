package exiledsector.items.anchor;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import exiledsector.SectorMarkets;
import exiledsector.items.ItemData;
import exiledsector.persistence.OneTimeLoadPass;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.unlock.AnchorFinds;
import exiledsector.skills.unlock.RelockedGates;
import exiledsector.skills.unlock.UnlockConditionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class HeldAnchorFinds {

    static final String DONE_KEY = "exiledSector_heldAnchorFindsDone";

    private HeldAnchorFinds() {
    }

    public static void recordOnce(SectorAPI sector, Map<String, ShipSkillData> shipDataById, Set<String> ownedShipIds) {
        OneTimeLoadPass.runOnce(sector, DONE_KEY, "Held Anchor Finds", () -> record(sector, shipDataById, ownedShipIds));
    }

    private static void record(SectorAPI sector, Map<String, ShipSkillData> shipDataById, Set<String> ownedShipIds) {
        if (RelockedGates.isRelocked(sector, UnlockConditionType.ANCHOR_FOUND)) {
            return;
        }
        WormholeAnchorDefinitions.recordFound(heldItems(sector), sector, "held when the save was loaded");
        for (String volume : allocatedVolumes(shipDataById, ownedShipIds)) {
            if (!AnchorFinds.isFound(sector, volume)) {
                AnchorFinds.record(sector, volume, "a ship already had nodes allocated in it");
            }
        }
    }

    static List<ItemData> heldItems(SectorAPI sector) {
        List<ItemData> held = new ArrayList<>();
        CampaignFleetAPI playerFleet = sector.getPlayerFleet();
        if (playerFleet != null) {
            addItems(playerFleet.getCargo(), held);
        }
        SectorMarkets.forEach(sector, market -> {
            for (SubmarketAPI submarket : market.getSubmarketsCopy()) {
                boolean isStorage = Submarkets.SUBMARKET_STORAGE.equals(submarket.getSpecId())
                        || (submarket.getPlugin() != null && submarket.getPlugin().isFreeTransfer());
                if (isStorage) {
                    addItems(submarket.getCargoNullOk(), held);
                }
            }
        });
        return held;
    }

    static List<String> allocatedVolumes(Map<String, ShipSkillData> shipDataById, Set<String> ownedShipIds) {
        List<String> volumes = new ArrayList<>();
        for (Map.Entry<String, ShipSkillData> record : shipDataById.entrySet()) {
            if (!ownedShipIds.contains(record.getKey())) {
                continue;
            }
            for (String nodeId : record.getValue().getAllocatedNodeIds()) {
                SkillNode node = SkillTree.get(nodeId);
                String volume = node == null ? null : node.getVolume();
                if (volume != null && WormholeAnchorDefinitions.isVolume(volume) && !volumes.contains(volume)) {
                    volumes.add(volume);
                }
            }
        }
        return volumes;
    }

    private static void addItems(CargoAPI cargo, List<ItemData> held) {
        if (cargo == null) {
            return;
        }
        for (CargoStackAPI stack : cargo.getStacksCopy()) {
            ItemData item = stack.isSpecialStack() && !ItemData.isMarketListing(stack.getSpecialDataIfSpecial())
                    ? ItemData.of(stack.getSpecialDataIfSpecial()) : null;
            if (item != null) {
                held.add(item);
            }
        }
    }
}
