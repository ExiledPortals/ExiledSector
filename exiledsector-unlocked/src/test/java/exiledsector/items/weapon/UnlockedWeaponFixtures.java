package exiledsector.items.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypes;
import exiledsector.items.unlocked.SpecRegistry;
import exiledsector.items.unlocked.UnlockedItemIndex;
import exiledsector.items.unlocked.UnlockedItemIndexTest;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UnlockedWeaponFixtures {

    public static final class MapRegistry implements SpecRegistry<WeaponSpecAPI> {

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
        UnlockedItemIndex.useStorage(new UnlockedItemIndexTest.MemoryStorage());
        ItemTypes.register(UnlockedWeaponSupport.INSTANCE);
        UnlockedWeaponDefinitions.register(new JSONArray());
        return registry;
    }

    public static MapRegistry installDroppable(WeaponSpecAPI... baseSpecs) throws JSONException {
        MapRegistry registry = install(baseSpecs);
        ItemDefinitions.registerOwnType(ItemType.WEAPON, List.of(droppable(UnlockedWeaponDefinitions.COMMON_ID),
                droppable(UnlockedWeaponDefinitions.RARE_ID)));
        return registry;
    }

    private static ItemDefinition droppable(String definitionId) {
        return TestItemDefinition.definition(definitionId).type(ItemType.WEAPON)
                .prefixes(Modifier.single(ModifierSlot.PREFIX, ModifierLine.range("HULL_MULT", 5f, 10f)))
                .suffixes(Modifier.single(ModifierSlot.SUFFIX, ModifierLine.range("HULL_PERCENT", 5f, 10f)))
                .build();
    }

    public static UnlockedWeapon weapon(ItemStore store, String baseWeaponId, String weaponUid) {
        UnlockedWeapon weapon = (UnlockedWeapon) store.add(new ItemData(UnlockedWeaponDefinitions.COMMON_ID, 1L));
        weapon.bind(baseWeaponId, weaponUid);
        return weapon;
    }
}
