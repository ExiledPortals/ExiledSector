package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponGroupSpec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

record WeaponMount(String shipId, ShipVariantAPI variant, String slotId) {

    static Map<String, List<WeaponMount>> unlockedMountsBySpecId(Iterable<FleetMemberAPI> members) {
        Map<String, List<WeaponMount>> mountsBySpecId = new LinkedHashMap<>();
        for (FleetMemberAPI member : members) {
            addUnlockedMounts(member.getId(), member.getVariant(), mountsBySpecId);
        }
        return mountsBySpecId;
    }

    static List<WeaponMount> mountsOf(String specId, FleetMemberAPI member) {
        return unlockedMountsBySpecId(List.of(member)).getOrDefault(specId, List.of());
    }

    private static void addUnlockedMounts(String shipId, ShipVariantAPI variant, Map<String, List<WeaponMount>> mountsBySpecId) {
        if (variant == null) {
            return;
        }
        for (String slotId : variant.getFittedWeaponSlots()) {
            String weaponId = variant.getWeaponId(slotId);
            if (UnlockedWeaponSpecs.isUnlockedWeaponId(weaponId)) {
                mountsBySpecId.computeIfAbsent(weaponId, key -> new ArrayList<>()).add(new WeaponMount(shipId, variant, slotId));
            }
        }
        for (String moduleSlotId : variant.getModuleSlots()) {
            addUnlockedMounts(shipId, variant.getModuleVariant(moduleSlotId), mountsBySpecId);
        }
    }

    void clear() {
        variant.clearSlot(slotId);
        for (WeaponGroupSpec group : variant.getWeaponGroups()) {
            group.removeSlot(slotId);
        }
    }
}
