package exiledsector.items.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.data.CsvRows;

import java.util.ArrayList;
import java.util.List;

public record WeaponRequirements(List<Requirement> requirements) {

    public static final WeaponRequirements NONE = new WeaponRequirements(List.of());
    static final String NEGATION = "not ";

    public record Requirement(WeaponCondition condition, boolean negated) {

        public boolean holdsFor(WeaponSpecAPI spec) {
            return condition.holdsFor(spec) != negated;
        }
    }

    public WeaponRequirements {
        requirements = List.copyOf(requirements);
    }

    public static WeaponRequirements parse(String requirementsText) {
        List<Requirement> parsed = new ArrayList<>();
        for (String entry : CsvRows.entries(requirementsText)) {
            boolean negated = entry.startsWith(NEGATION);
            String conditionId = negated ? entry.substring(NEGATION.length()).trim() : entry;
            WeaponCondition condition = WeaponCondition.byIdOrNull(conditionId);
            if (condition == null) {
                throw new IllegalArgumentException("requires \"" + conditionId + "\", which is not a weapon condition; expected "
                        + String.join(", ", WeaponCondition.ids()) + ", each optionally after \"not\"");
            }
            parsed.add(new Requirement(condition, negated));
        }
        return parsed.isEmpty() ? NONE : new WeaponRequirements(parsed);
    }

    public boolean allow(WeaponSpecAPI baseSpec) {
        if (baseSpec == null) {
            return false;
        }
        for (Requirement requirement : requirements) {
            if (!requirement.holdsFor(baseSpec)) {
                return false;
            }
        }
        return true;
    }
}
