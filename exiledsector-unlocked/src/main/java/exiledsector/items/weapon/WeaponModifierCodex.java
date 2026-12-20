package exiledsector.items.weapon;

import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.ui.inspect.CodexModifierPage;
import exiledsector.ui.inspect.CodexModifierTable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class WeaponModifierCodex {

    public static final CodexModifierPage PAGE = new CodexModifierPage("exiledSector_unlockedWeaponModifiers", "unlockedWeapon.codex.title",
            ItemDefinition.FALLBACK_ICON, ItemType.WEAPON, WeaponModifierCodex::rows);

    private WeaponModifierCodex() {
    }

    static List<CodexModifierTable.Row> rows() {
        List<CodexModifierTable.Row> rows = new ArrayList<>();
        for (List<PoolEntry> pool : List.of(WeaponModifierPool.prefixes(), WeaponModifierPool.suffixes())) {
            for (PoolEntry entry : pool) {
                rows.add(new CodexModifierTable.Row(entry.modifier().id(), requirementText(WeaponModifierPool.requirements(entry.modifier().id()))));
            }
        }
        return rows;
    }

    static StyledText requirementText(WeaponRequirements requirements) {
        if (requirements.requirements().isEmpty()) {
            return Translation.styled("unlockedWeapon.condition.any");
        }
        List<String> parts = new ArrayList<>();
        for (WeaponRequirements.Requirement requirement : requirements.requirements()) {
            String conditionName = Translation.text("unlockedWeapon.condition." + requirement.condition().name());
            parts.add(requirement.negated() ? Translation.msg("unlockedWeapon.condition.not").arg("condition", conditionName).text() : conditionName);
        }
        String joined = String.join(Translation.text("unlockedWeapon.condition.separator"), parts);
        return StyledText.of(joined.substring(0, 1).toUpperCase(Locale.ROOT) + joined.substring(1));
    }
}
