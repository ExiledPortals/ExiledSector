package exiledsector.items.lpc;

import com.fs.starfarer.api.loading.FighterWingSpecAPI;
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

public final class LpcModifierPool {

    public static final String PATH = ExiledSector.configPath("lpc_modifiers.csv");
    static final UnlockedModifierPool<FighterWingSpecAPI> POOL = new UnlockedModifierPool<>(new UnlockedModifierPool.Shape<>(ModifierScope.LPC, PATH,
            List.of(WingCondition.values()), "wing", UnlockedLpcDefinitions.COMMON_ID, UnlockedLpcDefinitions.RARE_ID, UnlockedLpcSpecs::baseSpec));

    private LpcModifierPool() {
    }

    public static void load() {
        POOL.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        POOL.register(rows);
    }

    public static SpecRequirements<FighterWingSpecAPI> requirements(String modifierId) {
        return POOL.requirements(modifierId);
    }

    public static boolean canRoll(Modifier modifier, FighterWingSpecAPI baseSpec) {
        return POOL.canRoll(modifier, baseSpec);
    }

    public static boolean canRollImplicit(Modifier implicit, FighterWingSpecAPI baseSpec) {
        return POOL.canRollImplicit(implicit, baseSpec);
    }

    public static List<PoolEntry> prefixes() {
        return POOL.prefixes();
    }

    public static List<PoolEntry> suffixes() {
        return POOL.suffixes();
    }

    public static ItemDefinition forBaseWing(ItemDefinition definition, String baseWingId) {
        return POOL.forBase(definition, baseWingId);
    }
}
