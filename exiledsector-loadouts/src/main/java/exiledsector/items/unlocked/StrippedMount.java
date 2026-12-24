package exiledsector.items.unlocked;

import com.fs.starfarer.api.combat.ShipVariantAPI;

public final class StrippedMount {

    private final String hostId;
    private final boolean savedDesign;
    private final String moduleSlotId;
    private final String slotId;

    private StrippedMount(String hostId, boolean savedDesign, String moduleSlotId, String slotId) {
        this.hostId = hostId;
        this.savedDesign = savedDesign;
        this.moduleSlotId = moduleSlotId;
        this.slotId = slotId;
    }

    static StrippedMount onShip(PrivateMount mount) {
        return new StrippedMount(mount.hostId(), false, mount.moduleSlotId(), mount.slotId());
    }

    static StrippedMount inSavedDesign(PrivateMount mount) {
        return new StrippedMount(mount.hostId(), true, mount.moduleSlotId(), mount.slotId());
    }

    public String hostId() {
        return hostId;
    }

    public boolean savedDesign() {
        return savedDesign;
    }

    public String moduleSlotId() {
        return moduleSlotId;
    }

    public String slotId() {
        return slotId;
    }

    ShipVariantAPI variantIn(ShipVariantAPI hostVariant) {
        if (hostVariant == null || moduleSlotId == null) {
            return hostVariant;
        }
        return hostVariant.getModuleVariant(moduleSlotId);
    }
}
