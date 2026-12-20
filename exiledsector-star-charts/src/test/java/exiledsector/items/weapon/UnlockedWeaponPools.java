package exiledsector.items.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.i18n.StyledText;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemEffects;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.modifiers.ModifierEffect;
import exiledsector.modifiers.ModifierEffects;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

final class UnlockedWeaponPools {

    static final String BASE_WEAPON = "lightmortar";
    static final String OTHER_BASE_WEAPON = "hellbore";
    static final String UNIQUE = "unique_lightmortar";
    static final String OTHER_UNIQUE = "unique_lightmortar_second";
    static final String FOREIGN_UNIQUE = "unique_hellbore";
    static final String UNIQUE_LINE = "TEST_WEAPON_UNIQUE";
    static final String IMPLICIT_LINE = "TEST_WEAPON_IMPLICIT";
    static final List<String> PREFIX_LINES = List.of("TEST_WEAPON_DAMAGE", "TEST_WEAPON_RANGE", "TEST_WEAPON_RATE");
    static final List<String> SUFFIX_LINES = List.of("TEST_WEAPON_FLUX", "TEST_WEAPON_AMMO", "TEST_WEAPON_SPEED");

    record AppliedLine(String specId, String effectName, float magnitude) {
    }

    static final class RecordingEffects implements ModifierEffects {

        final List<AppliedLine> applied = new ArrayList<>();

        @Override
        public ModifierEffect byName(String effectName) {
            boolean known = Stream.of(PREFIX_LINES, SUFFIX_LINES, List.of(UNIQUE_LINE, IMPLICIT_LINE)).anyMatch(lines -> lines.contains(effectName));
            return known ? new RecordingSpecEffect(effectName, applied) : null;
        }
    }

    private record RecordingSpecEffect(String name, List<AppliedLine> applied) implements WeaponSpecEffect {

        @Override
        public StyledText description(float magnitude) {
            return StyledText.of(name);
        }

        @Override
        public void applyTo(WeaponSpecAPI spec, float magnitude) {
            applied.add(new AppliedLine(spec.getWeaponId(), name, magnitude));
        }
    }

    private UnlockedWeaponPools() {
    }

    static RecordingEffects install() throws JSONException {
        RecordingEffects effects = new RecordingEffects();
        ItemEffects.register(ItemType.WEAPON, effects);
        UnlockedWeaponDefinitions.register(new JSONArray().put(uniqueRow(UNIQUE, BASE_WEAPON)).put(uniqueRow(OTHER_UNIQUE, BASE_WEAPON))
                .put(uniqueRow(FOREIGN_UNIQUE, OTHER_BASE_WEAPON)));
        List<ItemDefinition> definitions = ItemDefinitions.ofType(ItemType.WEAPON).stream()
                .map(definition -> definition.unique() ? definition : withPools(definition)).toList();
        ItemDefinitions.registerOwnType(ItemType.WEAPON, definitions);
        return effects;
    }

    static void withoutUniques() {
        List<ItemDefinition> rolledOnly = ItemDefinitions.ofType(ItemType.WEAPON).stream().filter(definition -> !definition.unique()).toList();
        ItemDefinitions.registerOwnType(ItemType.WEAPON, rolledOnly);
    }

    private static JSONObject uniqueRow(String definitionId, String baseWeaponId) throws JSONException {
        return new JSONObject().put("id", definitionId).put("name", "Test Unique").put("base_weapon", baseWeaponId).put("icon", "")
                .put("description", "").put("lines", UNIQUE_LINE + ":5:10").put("source", "").put("rarity", "1");
    }

    private static ItemDefinition withPools(ItemDefinition definition) {
        return new ItemDefinition(definition.id(), null, definition.name(), definition.icon(), definition.rarity(), false, definition.description(),
                pool(ModifierSlot.PREFIX, PREFIX_LINES), pool(ModifierSlot.SUFFIX, SUFFIX_LINES), definition.unlock(), ItemType.WEAPON, null, List.of(),
                ItemDefinition.NO_SOCKET_LIMIT);
    }

    private static List<PoolEntry> pool(ModifierSlot slot, List<String> lines) {
        return lines.stream().map(line -> PoolEntry.of(slot, line, 1f, 10f, 1f)).toList();
    }

    static RolledModifier prefix(int index) {
        return rolled(ModifierSlot.PREFIX, PREFIX_LINES.get(index));
    }

    static RolledModifier suffix(int index) {
        return rolled(ModifierSlot.SUFFIX, SUFFIX_LINES.get(index));
    }

    private static RolledModifier rolled(ModifierSlot slot, String line) {
        return new RolledModifier(line, slot, List.of(new RolledLine(line, 5f)));
    }

    static UnlockedWeapon weapon(ItemStore store, String definitionId, String weaponUid, RolledModifier... modifiers) {
        UnlockedWeapon weapon = (UnlockedWeapon) store.add(new ItemData(definitionId, 1L));
        String uniqueBase = UnlockedWeaponDefinitions.uniqueBaseWeaponId(definitionId);
        weapon.bind(uniqueBase != null ? uniqueBase : BASE_WEAPON, weaponUid);
        if (uniqueBase == null) {
            weapon.replaceExplicits(List.of(modifiers));
        }
        UnlockedWeaponSpecs.track(weapon);
        return weapon;
    }
}
