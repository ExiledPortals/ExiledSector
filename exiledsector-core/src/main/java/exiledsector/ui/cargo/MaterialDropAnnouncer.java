package exiledsector.ui.cargo;

import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.ui.CampaignMessages;

import java.util.Map;

public final class MaterialDropAnnouncer {

    private MaterialDropAnnouncer() {
    }

    public static void announceOnLootScreen(Map<String, Integer> droppedMaterials) {
        if (!CampaignMessages.available()) {
            return;
        }
        for (Map.Entry<String, Integer> dropped : droppedMaterials.entrySet()) {
            if (dropped.getValue() > 0 && MaterialItems.tier(dropped.getKey()).announced()) {
                String materialName = MaterialItems.displayName(dropped.getKey());
                String message = I18n.forGameText(() -> Translation.msg("material.dropped").arg("name", materialName).text());
                CampaignMessages.highlighted(message, MaterialItems.color(dropped.getKey()), materialName, null,
                        MaterialItems.color(dropped.getKey()), null);
            }
        }
    }
}
