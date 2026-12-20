package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import exiledsector.items.ItemStore;

public final class UnlockedItemTokens {

    public static final ItemStore.StackAbsorber ABSORBER = UnlockedItemTokens::absorb;

    private UnlockedItemTokens() {
    }

    public static Integer absorb(ItemStore store, CargoAPI cargo, CargoStackAPI stack) {
        if (!isToken(stack)) {
            return null;
        }
        cargo.removeStack(stack);
        return 0;
    }

    public static boolean isToken(CargoStackAPI stack) {
        if (stack == null) {
            return false;
        }
        for (PrivateFitting<?> fitting : UnlockedFamilies.fittings()) {
            if (fitting.isToken(stack)) {
                return true;
            }
        }
        return false;
    }
}
