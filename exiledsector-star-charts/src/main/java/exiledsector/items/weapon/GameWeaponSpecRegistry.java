package exiledsector.items.weapon;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.List;
import java.util.Map;

final class GameWeaponSpecRegistry implements WeaponSpecRegistry {

    static final String WEAPON_TABLE_CLASS = "com.fs.starfarer.loading.Q";

    private Map<String, Object> specsById;

    @Override
    public WeaponSpecAPI find(String weaponId) {
        return weaponId != null && specsById().get(weaponId) instanceof WeaponSpecAPI spec ? spec : null;
    }

    @Override
    public void put(String weaponId, WeaponSpecAPI spec) {
        specsById().put(weaponId, spec);
    }

    private Map<String, Object> specsById() {
        if (specsById == null) {
            specsById = locateTable();
        }
        return specsById;
    }

    // java:S1181: MethodHandle.invoke declares Throwable; any failure means this game build keeps its weapons elsewhere
    @SuppressWarnings("java:S1181")
    private static Map<String, Object> locateTable() {
        List<WeaponSpecAPI> knownSpecs = Global.getSettings().getAllWeaponSpecs();
        if (knownSpecs.isEmpty()) {
            throw new IllegalStateException("the game has no weapon specs to find its weapon table by");
        }
        WeaponSpecAPI anchorSpec = knownSpecs.get(0);
        try {
            Class<?> tableClass = Class.forName(WEAPON_TABLE_CLASS, false, anchorSpec.getClass().getClassLoader());
            return castTable(SpecFields.staticMapHolding(tableClass, anchorSpec.getWeaponId(), anchorSpec));
        } catch (Throwable e) {
            throw new IllegalStateException("the game's weapon table could not be read", e);
        }
    }

    // unchecked: the game's table maps weapon ids to weapon specs, and only weapon specs are put into it
    @SuppressWarnings("unchecked")
    private static Map<String, Object> castTable(Object table) {
        if (!(table instanceof Map<?, ?>)) {
            throw new IllegalStateException(WEAPON_TABLE_CLASS + " holds no table of weapon specs by id");
        }
        return (Map<String, Object>) table;
    }
}
