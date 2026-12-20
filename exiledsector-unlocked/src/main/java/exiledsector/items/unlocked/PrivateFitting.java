package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.items.UnresolvedItem;

import java.util.Map;

public interface PrivateFitting<R extends UnlockedItem> {

    PrivateSpecFamily<?, R> family();

    Class<R> itemClass();

    Map<String, String> fittedIdsBySlot(ShipVariantAPI variant);

    String fittedId(ShipVariantAPI variant, String slotId);

    void fit(ShipVariantAPI variant, String slotId, String specId);

    void clear(ShipVariantAPI variant, String slotId);

    String tokenId(CargoStackAPI stack);

    void lend(CargoAPI cargo, String specId);

    String unresolvedUid(UnresolvedItem unresolved);

    String unresolvedBaseId(UnresolvedItem unresolved);

    String unresolvedMountedOnShipId(UnresolvedItem unresolved);

    void keepUnresolved(UnresolvedItem unresolved, String mountedOnShipId);

    default boolean track(UnlockedItem item) {
        return itemClass().isInstance(item) && family().track(itemClass().cast(item));
    }

    default boolean registerSpec(String uid, String baseId) {
        return family().registerIfMissing(uid, baseId);
    }

    default boolean isToken(CargoStackAPI stack) {
        return family().isPrivateId(tokenId(stack));
    }
}
