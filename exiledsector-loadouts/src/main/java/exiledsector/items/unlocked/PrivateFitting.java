package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.items.unlocked.spec.PrivateSpecs;

import java.util.Map;

public interface PrivateFitting<R extends UnlockedItem> {

    PrivateSpecs<?, R> specs();

    Class<R> itemClass();

    Map<String, String> fittedIdsBySlot(ShipVariantAPI variant);

    String fittedId(ShipVariantAPI variant, String slotId);

    void fit(ShipVariantAPI variant, String slotId, String specId);

    void clear(ShipVariantAPI variant, String slotId);

    String tokenId(CargoStackAPI stack);

    void lend(CargoAPI cargo, String specId);

    default boolean track(UnlockedItem item) {
        return itemClass().isInstance(item) && specs().track(itemClass().cast(item));
    }

    default boolean registerSpec(String uid, String baseId) {
        return specs().registerIfMissing(uid, baseId);
    }

    default boolean isToken(CargoStackAPI stack) {
        return specs().isPrivateId(tokenId(stack));
    }
}
