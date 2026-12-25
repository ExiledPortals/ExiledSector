package exiledsector.items.unlocked;

import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.ui.inspect.CodexModifierTable;
import exiledsector.items.unlocked.spec.SpecRequirements;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class UnlockedModifierCodex {

    private UnlockedModifierCodex() {
    }

    public static <S> List<CodexModifierTable.Row> rows(UnlockedModifierPool<S> pool, String conditionKeyPrefix) {
        List<CodexModifierTable.Row> rows = new ArrayList<>();
        for (List<PoolEntry> entries : List.of(pool.prefixes(), pool.suffixes())) {
            for (PoolEntry entry : entries) {
                rows.add(new CodexModifierTable.Row(entry.modifier().id(), requirementText(pool.requirements(entry.modifier().id()), conditionKeyPrefix)));
            }
        }
        return rows;
    }

    public static StyledText requirementText(SpecRequirements<?> requirements, String conditionKeyPrefix) {
        if (requirements.isEmpty()) {
            return Translation.styled(conditionKeyPrefix + "any");
        }
        List<String> parts = new ArrayList<>();
        for (SpecRequirements.Requirement<?> requirement : requirements.requirements()) {
            String conditionName = Translation.text(conditionKeyPrefix + requirement.condition().name());
            parts.add(requirement.negated() ? Translation.msg(conditionKeyPrefix + "not").arg("condition", conditionName).text() : conditionName);
        }
        String joined = String.join(Translation.text(conditionKeyPrefix + "separator"), parts);
        return StyledText.of(joined.substring(0, 1).toUpperCase(Locale.ROOT) + joined.substring(1));
    }
}
