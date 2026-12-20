package exiledsector.items.weapon;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.ItemStore;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public final class UnlockedWeaponLoan {

    private UnlockedWeaponLoan() {
    }

    public static List<UnlockedWeapon> stored(ItemStore store, Collection<FleetMemberAPI> fleetMembers) {
        Set<String> mountedSpecIds = WeaponMount.unlockedMountsBySpecId(fleetMembers).keySet();
        Set<String> fleetShipIds = new HashSet<>();
        fleetMembers.forEach(member -> fleetShipIds.add(member.getId()));
        List<UnlockedWeapon> storedWeapons = new ArrayList<>();
        for (UnlockedWeapon weapon : UnlockedWeaponCustody.weapons(store.owned())) {
            String specId = weapon.specId();
            boolean onShipOutsideFleet = weapon.mountedOnShipId() != null && !fleetShipIds.contains(weapon.mountedOnShipId());
            if (specId != null && !mountedSpecIds.contains(specId) && !onShipOutsideFleet && UnlockedWeaponSpecs.spec(weapon.weaponUid()) != null) {
                storedWeapons.add(weapon);
            }
        }
        return storedWeapons;
    }

    public static int lend(CargoAPI cargo, List<UnlockedWeapon> storedWeapons) {
        Set<String> tokenIdsInCargo = new HashSet<>();
        for (CargoStackAPI stack : cargo.getStacksCopy()) {
            if (UnlockedWeaponTokens.isToken(stack)) {
                tokenIdsInCargo.add((String) stack.getData());
            }
        }
        int lentCount = 0;
        for (UnlockedWeapon weapon : storedWeapons) {
            if (tokenIdsInCargo.add(weapon.specId())) {
                cargo.addWeapons(weapon.specId(), 1);
                lentCount++;
            }
        }
        return lentCount;
    }

    public static int takeBack(CargoAPI cargo) {
        int takenCount = 0;
        for (CargoStackAPI stack : cargo.getStacksCopy()) {
            if (UnlockedWeaponTokens.isToken(stack)) {
                cargo.removeStack(stack);
                takenCount++;
            }
        }
        return takenCount;
    }

    public static int countFitting(List<UnlockedWeapon> storedWeapons, Predicate<WeaponSpecAPI> fitsMount) {
        int fittingCount = 0;
        for (UnlockedWeapon weapon : storedWeapons) {
            WeaponSpecAPI spec = UnlockedWeaponSpecs.spec(weapon.weaponUid());
            if (spec != null && fitsMount.test(spec)) {
                fittingCount++;
            }
        }
        return fittingCount;
    }

    public static Map<String, UnlockedWeapon> bySpecId(List<?> items) {
        Map<String, UnlockedWeapon> weaponsBySpecId = new LinkedHashMap<>();
        for (Object item : items) {
            if (item instanceof UnlockedWeapon weapon && weapon.specId() != null) {
                weaponsBySpecId.put(weapon.specId(), weapon);
            }
        }
        return weaponsBySpecId;
    }
}
