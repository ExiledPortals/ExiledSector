package exiledsector.items.weapon;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponGroupSpec;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.unlocked.PrivateFitting;
import exiledsector.items.unlocked.PrivateSpecFamily;

import java.util.LinkedHashMap;
import java.util.Map;

public final class UnlockedWeaponFitting implements PrivateFitting<UnlockedWeapon> {

    public static final UnlockedWeaponFitting INSTANCE = new UnlockedWeaponFitting();

    private UnlockedWeaponFitting() {
    }

    @Override
    public PrivateSpecFamily<WeaponSpecAPI, UnlockedWeapon> family() {
        return UnlockedWeaponSpecs.FAMILY;
    }

    @Override
    public Class<UnlockedWeapon> itemClass() {
        return UnlockedWeapon.class;
    }

    @Override
    public Map<String, String> fittedIdsBySlot(ShipVariantAPI variant) {
        Map<String, String> weaponIdsBySlot = new LinkedHashMap<>();
        for (String slotId : variant.getFittedWeaponSlots()) {
            String weaponId = variant.getWeaponId(slotId);
            if (weaponId != null) {
                weaponIdsBySlot.put(slotId, weaponId);
            }
        }
        return weaponIdsBySlot;
    }

    @Override
    public String fittedId(ShipVariantAPI variant, String slotId) {
        return variant.getWeaponId(slotId);
    }

    @Override
    public void fit(ShipVariantAPI variant, String slotId, String specId) {
        variant.addWeapon(slotId, specId);
    }

    @Override
    public void clear(ShipVariantAPI variant, String slotId) {
        variant.clearSlot(slotId);
        for (WeaponGroupSpec group : variant.getWeaponGroups()) {
            group.removeSlot(slotId);
        }
    }

    @Override
    public String tokenId(CargoStackAPI stack) {
        return stack != null && stack.isWeaponStack() && stack.getData() instanceof String weaponId ? weaponId : null;
    }

    @Override
    public void lend(CargoAPI cargo, String specId) {
        cargo.addWeapons(specId, 1);
    }

    @Override
    public String unresolvedUid(UnresolvedItem unresolved) {
        return unresolved.weaponUid();
    }

    @Override
    public String unresolvedBaseId(UnresolvedItem unresolved) {
        return unresolved.baseWeaponId();
    }

    @Override
    public String unresolvedMountedOnShipId(UnresolvedItem unresolved) {
        return unresolved.mountedOnShipId();
    }

    @Override
    public void keepUnresolved(UnresolvedItem unresolved, String mountedOnShipId) {
        unresolved.keepWeapon(unresolved.baseWeaponId(), unresolved.weaponUid(), mountedOnShipId);
    }
}
