package exiledsector.items.unlocked;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record PrivateMount(PrivateFitting<?> fitting, String hostId, String moduleSlotId, ShipVariantAPI variant, String slotId) {

    public static Map<String, List<PrivateMount>> bySpecId(Iterable<FleetMemberAPI> members) {
        Map<String, List<PrivateMount>> mountsBySpecId = new LinkedHashMap<>();
        for (FleetMemberAPI member : members) {
            addMounts(member.getId(), null, member.getVariant(), mountsBySpecId);
        }
        return mountsBySpecId;
    }

    public static Map<String, List<PrivateMount>> bySpecId(Map<String, ShipVariantAPI> variantsByHostId) {
        Map<String, List<PrivateMount>> mountsBySpecId = new LinkedHashMap<>();
        variantsByHostId.forEach((hostId, variant) -> addMounts(hostId, null, variant, mountsBySpecId));
        return mountsBySpecId;
    }

    static List<PrivateMount> mountsOf(String specId, FleetMemberAPI member) {
        return bySpecId(List.of(member)).getOrDefault(specId, List.of());
    }

    static PrivateMount preferred(List<PrivateMount> mounts, String previousHostId) {
        for (PrivateMount mount : mounts) {
            if (mount.hostId().equals(previousHostId)) {
                return mount;
            }
        }
        return mounts.get(0);
    }

    private static void addMounts(String hostId, String moduleSlotId, ShipVariantAPI variant, Map<String, List<PrivateMount>> mountsBySpecId) {
        if (variant == null) {
            return;
        }
        for (PrivateFitting<?> fitting : UnlockedFamilies.fittings()) {
            fitting.fittedIdsBySlot(variant).forEach((slotId, specId) -> {
                if (fitting.family().isPrivateId(specId)) {
                    mountsBySpecId.computeIfAbsent(specId, key -> new ArrayList<>()).add(new PrivateMount(fitting, hostId, moduleSlotId, variant, slotId));
                }
            });
        }
        if (moduleSlotId != null || variant.getModuleSlots() == null) {
            return;
        }
        for (String moduleSlot : variant.getModuleSlots()) {
            addMounts(hostId, moduleSlot, variant.getModuleVariant(moduleSlot), mountsBySpecId);
        }
    }

    void swapTo(String specId) {
        fitting.fit(variant, slotId, specId);
    }

    void clear() {
        fitting.clear(variant, slotId);
    }
}
