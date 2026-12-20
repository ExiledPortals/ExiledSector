package exiledsector.items.weapon;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import exiledsector.items.ItemStore;

public final class UnlockedWeaponTokens {

    public static final ItemStore.StackAbsorber ABSORBER = UnlockedWeaponTokens::absorb;

    private UnlockedWeaponTokens() {
    }

    static Integer absorb(ItemStore store, CargoAPI cargo, CargoStackAPI stack) {
        if (!isToken(stack)) {
            return null;
        }
        cargo.removeStack(stack);
        return 0;
    }

    public static boolean isToken(CargoStackAPI stack) {
        return stack != null && stack.isWeaponStack() && stack.getData() instanceof String weaponId && UnlockedWeaponSpecs.isUnlockedWeaponId(weaponId);
    }
}
