package exiledsector.items.schematic;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import exiledsector.i18n.Translation;
import exiledsector.skills.integration.IntegratedNodes;
import exiledsector.skills.integration.NodeIntegration;
import exiledsector.skills.shiptree.ShipSkillData;

public enum DeintegrationSchematic implements ShipSchematic {

    INSTANCE;

    public static final String ITEM_ID = "exiledSector_deintegration_schematic";
    public static final String ICON_PATH = "graphics/exiledSector/items/schematics/deintegration_schematic.png";

    public static int refundFor(ShipSkillData shipData) {
        return shipData == null ? 0 : IntegratedNodes.refundFor(shipData, shipData.getIntegratedNodeIds());
    }

    public static int useOn(CargoAPI cargo, ShipSkillData shipData) {
        int refund = refundFor(shipData);
        if (refund < 1 || !INSTANCE.takeOneFrom(cargo)) {
            return 0;
        }
        shipData.clearIntegrations();
        NodeIntegration.refundStoryPoints(refund);
        return refund;
    }

    @Override
    public SpecialItemData toSpecialItem() {
        return new SpecialItemData(ITEM_ID, null);
    }

    @Override
    public String displayName() {
        return Translation.text("deintegrationSchematic.name");
    }
}
