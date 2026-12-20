package exiledsector.items.lpc;

import exiledsector.ExiledSector;
import exiledsector.items.modifier.CorruptionImplicitPool;
import exiledsector.items.modifier.CorruptionTier;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import org.apache.log4j.Logger;

import java.util.List;

public final class UnlockedLpcImplicits {

    public static final String DATA_PATH = ExiledSector.configPath("unlocked_lpc_corruption_implicits.csv");
    private static final CorruptionImplicitPool CORRUPTION_POOL = new CorruptionImplicitPool(DATA_PATH, ModifierScope.LPC,
            Logger.getLogger(UnlockedLpcImplicits.class));

    private UnlockedLpcImplicits() {
    }

    public static void load() {
        CORRUPTION_POOL.load();
    }

    public static List<Modifier> corruptionPool() {
        return CORRUPTION_POOL.implicits();
    }

    public static CorruptionTier tierOf(String modifierId) {
        return CORRUPTION_POOL.tierOf(modifierId);
    }

    public static Modifier byId(String modifierId) {
        return CORRUPTION_POOL.byId(modifierId);
    }

    public static ModifierLine line(String effectName) {
        return CORRUPTION_POOL.line(effectName);
    }
}
