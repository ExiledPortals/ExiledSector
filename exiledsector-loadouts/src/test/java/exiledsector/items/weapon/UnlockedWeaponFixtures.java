package exiledsector.items.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypes;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.unlocked.UnlockedFixtures;
import exiledsector.items.unlocked.UnlockedItemIndex;
import exiledsector.items.unlocked.UnlockedItemIndexTest;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.List;

public final class UnlockedWeaponFixtures {

    private UnlockedWeaponFixtures() {
    }

    public static UnlockedFixtures.MapRegistry<WeaponSpecAPI> install(WeaponSpecAPI... baseSpecs) throws JSONException {
        UnlockedFixtures.MapRegistry<WeaponSpecAPI> registry = new UnlockedFixtures.MapRegistry<>();
        for (WeaponSpecAPI baseSpec : baseSpecs) {
            registry.put(baseSpec.getWeaponId(), baseSpec);
        }
        UnlockedWeaponSpecs.useRegistry(registry);
        UnlockedWeaponSpecs.useCopier((baseSpec, copyId) -> TestWeaponSpec.weapon(copyId).name(baseSpec.getWeaponName())
                .type(baseSpec.getType()).size(baseSpec.getSize()).build());
        UnlockedItemIndex.useStorage(new UnlockedItemIndexTest.MemoryStorage());
        ItemTypes.register(UnlockedWeapons.SUPPORT);
        UnlockedWeapons.DEFINITIONS.register(new JSONArray());
        return registry;
    }

    public static UnlockedFixtures.MapRegistry<WeaponSpecAPI> installDroppable(WeaponSpecAPI... baseSpecs) throws JSONException {
        UnlockedFixtures.MapRegistry<WeaponSpecAPI> registry = install(baseSpecs);
        ItemDefinitions.registerOwnType(ItemType.WEAPON, List.of(droppable(UnlockedWeapons.COMMON_ID),
                droppable(UnlockedWeapons.RARE_ID)));
        return registry;
    }

    private static ItemDefinition droppable(String definitionId) {
        return TestItemDefinition.definition(definitionId).type(ItemType.WEAPON)
                .prefixes(Modifier.single(ModifierSlot.PREFIX, ModifierLine.range("HULL_MULT", 5f, 10f)))
                .suffixes(Modifier.single(ModifierSlot.SUFFIX, ModifierLine.range("HULL_PERCENT", 5f, 10f)))
                .build();
    }

    public static UnlockedWeapon unique(ItemStore store, String uniqueId, String baseWeaponId, String weaponUid) {
        UnlockedWeapon weapon = (UnlockedWeapon) store.add(new ItemData(uniqueId, 1L));
        weapon.bind(baseWeaponId, weaponUid);
        return weapon;
    }

    public static UnlockedWeapon weapon(ItemStore store, String baseWeaponId, String weaponUid) {
        UnlockedWeapon weapon = (UnlockedWeapon) store.add(new ItemData(UnlockedWeapons.COMMON_ID, 1L));
        weapon.bind(baseWeaponId, weaponUid);
        return weapon;
    }
}
