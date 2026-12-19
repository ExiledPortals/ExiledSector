package exiledsector.items.hull;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.PlayerFleet;
import exiledsector.effects.ModuleLinks;
import exiledsector.effects.PlayerFleetStats;
import exiledsector.items.ItemStore;
import exiledsector.items.custody.SectionCustody;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;

import java.util.Map;

public final class ModuleHullItems {

    private ModuleHullItems() {
    }

    public static boolean ownItems() {
        return HullUpgradesSetting.moduleHullItems();
    }

    public static String ownRecordId(ShipVariantAPI moduleVariant) {
        return ownItems() ? ModuleLinks.moduleRecordId(moduleVariant) : null;
    }

    public static FleetMemberAPI parentOfRecord(String moduleRecordId) {
        String parentId = ShipRecords.moduleParentId(moduleRecordId);
        return parentId == null ? null : PlayerFleet.member(parentId);
    }

    static void settingChanged() {
        if (PlayerFleet.orNull() != null) {
            sync();
        }
        PlayerFleetStats.markForStatUpdate();
    }

    public static void sync() {
        if (!ownItems()) {
            returnToStorage(ShipSkillDataManager.all(), ItemStore.get());
        }
    }

    static void returnToStorage(Map<String, ShipSkillData> recordsById, ItemStore store) {
        recordsById.forEach((recordId, record) -> {
            if (ShipRecords.isModuleRecordId(recordId) && !record.getSectionItems().isEmpty()) {
                SectionCustody.INSTANCE.release(record, false, store);
            }
        });
    }
}
