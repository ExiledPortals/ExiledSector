package exiledsector.harness;

import com.fs.starfarer.api.Global;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.weapon.UnlockedWeapon;
import exiledsector.ui.bench.CraftingBenchCargoLauncher;

final class OpenCraftingBenchStep implements HarnessStep {

    private final String baseWeaponId;

    OpenCraftingBenchStep(String baseWeaponId) {
        this.baseWeaponId = baseWeaponId == null || baseWeaponId.isBlank() ? null : baseWeaponId;
    }

    @Override
    public String name() {
        return "openCraftingBench" + (baseWeaponId == null ? "" : " with " + baseWeaponId);
    }

    @Override
    public StepOutcome advance(StepContext context) {
        Item loadedItem = null;
        if (baseWeaponId != null) {
            loadedItem = unmountedWeapon();
            if (loadedItem == null) {
                return StepOutcome.failed("no unmounted DRM-unlocked " + baseWeaponId + " in storage");
            }
        }
        if (!CraftingBenchCargoLauncher.openWith(Global.getSector().getCampaignUI(), loadedItem)) {
            return StepOutcome.failed("the crafting bench did not open; another Exiled Sector screen may already be open");
        }
        return StepOutcome.passed("opened the crafting bench" + (loadedItem == null ? "" : " with " + loadedItem.name()));
    }

    private UnlockedWeapon unmountedWeapon() {
        for (Item item : ItemStore.get().owned()) {
            if (item instanceof UnlockedWeapon weapon && baseWeaponId.equals(weapon.baseWeaponId()) && weapon.mountedOnShipId() == null) {
                return weapon;
            }
        }
        return null;
    }
}
