package exiledsector.items.weapon;

import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.unlocked.UnlockedModifierCodex;
import exiledsector.ui.inspect.CodexModifierPage;
import exiledsector.ui.inspect.CodexModifierTable;

import java.util.List;

public final class WeaponModifierCodex {

    static final String CONDITION_KEY_PREFIX = "unlockedWeapon.condition.";
    public static final CodexModifierPage PAGE = new CodexModifierPage("exiledSector_unlockedWeaponModifiers", "unlockedWeapon.codex.title",
            ItemDefinition.FALLBACK_ICON, ItemType.WEAPON, WeaponModifierCodex::rows);

    private WeaponModifierCodex() {
    }

    static List<CodexModifierTable.Row> rows() {
        return UnlockedModifierCodex.rows(WeaponModifierPool.POOL, CONDITION_KEY_PREFIX);
    }
}
