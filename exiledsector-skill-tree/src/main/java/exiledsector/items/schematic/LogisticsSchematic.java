package exiledsector.items.schematic;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import exiledsector.i18n.Translation;
import exiledsector.skills.ShipSkillData;

public enum LogisticsSchematic implements ShipSchematic {

    INSTANCE;

    public static final String ITEM_ID = "exiledSector_logistics_schematic";
    public static final String ICON_PATH = "graphics/exiledSector/items/schematics/logistics_schematic.png";

    public static boolean is(SpecialItemData special) {
        return special != null && ITEM_ID.equals(special.getId());
    }

    public static boolean useOn(CargoAPI cargo, ShipSkillData shipData) {
        if (shipData == null || !INSTANCE.takeOneFrom(cargo)) {
            return false;
        }
        shipData.addLogisticsSlot();
        return true;
    }

    @Override
    public SpecialItemData toSpecialItem() {
        return new SpecialItemData(ITEM_ID, null);
    }

    @Override
    public String displayName() {
        return Translation.text("logisticsSchematic.name");
    }
}
