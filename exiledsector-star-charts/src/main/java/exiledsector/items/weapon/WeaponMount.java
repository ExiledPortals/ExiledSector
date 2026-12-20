package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponGroupSpec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

record WeaponMount(String hostId, String moduleSlotId, ShipVariantAPI variant, String slotId) {

    static Map<String, List<WeaponMount>> unlockedMountsBySpecId(Iterable<FleetMemberAPI> members) {
        Map<String, List<WeaponMount>> mountsBySpecId = new LinkedHashMap<>();
        for (FleetMemberAPI member : members) {
            addUnlockedMounts(member.getId(), null, member.getVariant(), mountsBySpecId);
        }
        return mountsBySpecId;
    }

    static Map<String, List<WeaponMount>> unlockedMountsBySpecId(Map<String, ShipVariantAPI> variantsByHostId) {
        Map<String, List<WeaponMount>> mountsBySpecId = new LinkedHashMap<>();
        variantsByHostId.forEach((hostId, variant) -> addUnlockedMounts(hostId, null, variant, mountsBySpecId));
        return mountsBySpecId;
    }

    static List<WeaponMount> mountsOf(String specId, FleetMemberAPI member) {
        return unlockedMountsBySpecId(List.of(member)).getOrDefault(specId, List.of());
    }

    static WeaponMount preferred(List<WeaponMount> mounts, String previousHostId) {
        for (WeaponMount mount : mounts) {
            if (mount.hostId().equals(previousHostId)) {
                return mount;
            }
        }
        return mounts.get(0);
    }

    private static void addUnlockedMounts(String hostId, String moduleSlotId, ShipVariantAPI variant, Map<String, List<WeaponMount>> mountsBySpecId) {
        if (variant == null) {
            return;
        }
        for (String slotId : variant.getFittedWeaponSlots()) {
            String weaponId = variant.getWeaponId(slotId);
            if (UnlockedWeaponSpecs.isUnlockedWeaponId(weaponId)) {
                mountsBySpecId.computeIfAbsent(weaponId, key -> new ArrayList<>()).add(new WeaponMount(hostId, moduleSlotId, variant, slotId));
            }
        }
        if (moduleSlotId != null || variant.getModuleSlots() == null) {
            return;
        }
        for (String moduleSlot : variant.getModuleSlots()) {
            addUnlockedMounts(hostId, moduleSlot, variant.getModuleVariant(moduleSlot), mountsBySpecId);
        }
    }

    void swapTo(String weaponId) {
        variant.addWeapon(slotId, weaponId);
    }

    void clear() {
        variant.clearSlot(slotId);
        for (WeaponGroupSpec group : variant.getWeaponGroups()) {
            group.removeSlot(slotId);
        }
    }
}
