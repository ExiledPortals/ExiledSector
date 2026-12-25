package exiledsector.items.subroutine;

import exiledsector.ExiledSector;
import exiledsector.items.modifier.CorruptionImplicitPool;
import exiledsector.items.modifier.CorruptionTier;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import org.apache.log4j.Logger;

import java.util.List;

public final class SubroutineImplicits {

    public static final String DATA_PATH = ExiledSector.configPath("subroutine_corruption_implicits.csv");
    public static final String IMPLICIT_COLUMN = CorruptionImplicitPool.IMPLICIT_COLUMN;
    private static final CorruptionImplicitPool CORRUPTION_POOL = new CorruptionImplicitPool(DATA_PATH, ModifierScope.SUBROUTINE,
            Logger.getLogger(SubroutineImplicits.class));

    private SubroutineImplicits() {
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
