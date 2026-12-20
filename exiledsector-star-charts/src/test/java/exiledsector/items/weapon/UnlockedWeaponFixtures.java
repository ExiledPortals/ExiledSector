package exiledsector.items.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.ItemData;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypes;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.LinkedHashMap;
import java.util.Map;

public final class UnlockedWeaponFixtures {

    public static final class MapRegistry implements WeaponSpecRegistry {

        final Map<String, WeaponSpecAPI> specsById = new LinkedHashMap<>();

        @Override
        public WeaponSpecAPI find(String weaponId) {
            return specsById.get(weaponId);
        }

        @Override
        public void put(String weaponId, WeaponSpecAPI spec) {
            specsById.put(weaponId, spec);
        }
    }

    private UnlockedWeaponFixtures() {
    }

    public static MapRegistry install(WeaponSpecAPI... baseSpecs) throws JSONException {
        MapRegistry registry = new MapRegistry();
        for (WeaponSpecAPI baseSpec : baseSpecs) {
            registry.put(baseSpec.getWeaponId(), baseSpec);
        }
        UnlockedWeaponSpecs.useRegistry(registry);
        UnlockedWeaponSpecs.useCopier((baseSpec, copyId) -> TestWeaponSpec.weapon(copyId).name(baseSpec.getWeaponName())
                .type(baseSpec.getType()).size(baseSpec.getSize()).build());
        UnlockedWeaponIndex.useStorage(new UnlockedWeaponIndexTest.MemoryStorage());
        ItemTypes.register(UnlockedWeaponSupport.INSTANCE);
        UnlockedWeaponDefinitions.register(new JSONArray());
        return registry;
    }

    static UnlockedWeapon weapon(ItemStore store, String baseWeaponId, String weaponUid) {
        UnlockedWeapon weapon = (UnlockedWeapon) store.add(new ItemData(UnlockedWeaponDefinitions.COMMON_ID, 1L));
        weapon.bind(baseWeaponId, weaponUid);
        return weapon;
    }
}
