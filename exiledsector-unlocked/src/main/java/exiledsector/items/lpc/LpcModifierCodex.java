package exiledsector.items.lpc;

import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.unlocked.UnlockedModifierCodex;
import exiledsector.ui.inspect.CodexModifierPage;
import exiledsector.ui.inspect.CodexModifierTable;

import java.util.List;

public final class LpcModifierCodex {

    static final String CONDITION_KEY_PREFIX = "unlockedLpc.condition.";
    public static final CodexModifierPage PAGE = new CodexModifierPage("exiledSector_unlockedLpcModifiers", "unlockedLpc.codex.title",
            ItemDefinition.FALLBACK_ICON, ItemType.LPC, LpcModifierCodex::rows);

    private LpcModifierCodex() {
    }

    static List<CodexModifierTable.Row> rows() {
        return UnlockedModifierCodex.rows(LpcModifierPool.POOL, CONDITION_KEY_PREFIX);
    }
}
