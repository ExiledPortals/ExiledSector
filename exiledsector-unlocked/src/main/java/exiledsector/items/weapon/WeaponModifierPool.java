package exiledsector.items.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.items.ItemDefinition;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.unlocked.SpecRequirements;
import exiledsector.items.unlocked.UnlockedModifierPool;
import exiledsector.modifiers.Modifier;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.List;

public final class WeaponModifierPool {

    public static final String PATH = ExiledSector.configPath("weapon_modifiers.csv");
    static final UnlockedModifierPool<WeaponSpecAPI> POOL = new UnlockedModifierPool<>(new UnlockedModifierPool.Shape<>(ModifierScope.WEAPON, PATH,
            List.of(WeaponCondition.values()), "weapon", UnlockedWeaponDefinitions.COMMON_ID, UnlockedWeaponDefinitions.RARE_ID,
            UnlockedWeaponSpecs::baseSpec));

    private WeaponModifierPool() {
    }

    public static void load() {
        POOL.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        POOL.register(rows);
    }

    public static SpecRequirements<WeaponSpecAPI> requirements(String modifierId) {
        return POOL.requirements(modifierId);
    }

    public static boolean canRoll(Modifier modifier, WeaponSpecAPI baseSpec) {
        return POOL.canRoll(modifier, baseSpec);
    }

    public static boolean canRollImplicit(Modifier implicit, WeaponSpecAPI baseSpec) {
        return POOL.canRollImplicit(implicit, baseSpec);
    }

    public static List<PoolEntry> prefixes() {
        return POOL.prefixes();
    }

    public static List<PoolEntry> suffixes() {
        return POOL.suffixes();
    }

    public static ItemDefinition forBaseWeapon(ItemDefinition definition, String baseWeaponId) {
        return POOL.forBase(definition, baseWeaponId);
    }
}
