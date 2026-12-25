package exiledsector.loot;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.items.schematic.ShipSchematic;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class LootDelivery {

    public interface Announcer {

        void announceItems(List<ItemData> items);

        void announceSchematics(List<ShipSchematic> schematics);

        void announceMaterials(Map<String, Integer> materials);
    }

    private LootDelivery() {
    }

    public static Announcer eachFind(Consumer<Supplier<String>> announceFind, Consumer<Map<String, Integer>> announceMaterials) {
        return new Announcer() {

            @Override
            public void announceItems(List<ItemData> items) {
                for (ItemData item : items) {
                    Item previewItem = item.preview();
                    if (previewItem != null) {
                        announceFind.accept(previewItem::name);
                    }
                }
            }

            @Override
            public void announceSchematics(List<ShipSchematic> schematics) {
                schematics.forEach(schematic -> announceFind.accept(schematic::displayName));
            }

            @Override
            public void announceMaterials(Map<String, Integer> materials) {
                announceMaterials.accept(materials);
            }
        };
    }

    public static void toLootScreen(CargoAPI cargo, Loot loot, DropOrigin origin) {
        add(cargo, shaped(loot, origin));
    }

    public static SectorEntityToken toPods(LootPods.Spot fallenAt, Loot loot, DropOrigin origin) {
        if (loot.isEmpty()) {
            return null;
        }
        CargoAPI podCargo = Global.getFactory().createCargo(true);
        toLootScreen(podCargo, loot, origin);
        return LootPods.drop(fallenAt, podCargo);
    }

    public static void deliverFoundAt(CargoAPI cargo, Loot loot, LocationAPI foundAt, Announcer announcer) {
        addAndAnnounce(cargo, loot.withItems(LootSources.shape(loot.items(), DropOrigin.ANYWHERE, foundAt)), announcer);
    }

    private static void addAndAnnounce(CargoAPI cargo, Loot loot, Announcer announcer) {
        add(cargo, loot);
        announcer.announceItems(loot.items());
        announcer.announceSchematics(loot.schematics());
        announcer.announceMaterials(loot.materials());
    }

    private static Loot shaped(Loot loot, DropOrigin origin) {
        return loot.withItems(LootSources.shape(loot.items(), origin));
    }

    private static void add(CargoAPI cargo, Loot loot) {
        loot.items().forEach(item -> cargo.addSpecial(item.toSpecialItem(), 1f));
        loot.schematics().forEach(schematic -> cargo.addSpecial(schematic.toSpecialItem(), 1f));
        loot.materials().forEach((itemId, quantity) -> MaterialItems.add(cargo, itemId, quantity));
    }
}
