package exiledsector.items.unlocked.spec;

import exiledsector.data.CsvRows;

import java.util.ArrayList;
import java.util.List;

public record SpecRequirements<S>(List<Requirement<S>> requirements) {

    static final String NEGATION = "not ";

    public record Requirement<S>(SpecCondition<S> condition, boolean negated) {

        public boolean holdsFor(S spec) {
            return condition.holdsFor(spec) != negated;
        }
    }

    public SpecRequirements {
        requirements = List.copyOf(requirements);
    }

    public static <S> SpecRequirements<S> none() {
        return new SpecRequirements<>(List.of());
    }

    public static <S> SpecRequirements<S> parse(String requirementsText, List<? extends SpecCondition<S>> conditions, String conditionNoun) {
        List<Requirement<S>> parsed = new ArrayList<>();
        for (String entry : CsvRows.entries(requirementsText)) {
            boolean negated = entry.startsWith(NEGATION);
            String conditionId = negated ? entry.substring(NEGATION.length()).trim() : entry;
            SpecCondition<S> condition = conditions.stream().filter(candidate -> candidate.id().equals(conditionId)).findFirst().orElse(null);
            if (condition == null) {
                throw new IllegalArgumentException("requires \"" + conditionId + "\", which is not a " + conditionNoun + " condition; expected "
                        + String.join(", ", conditions.stream().map(SpecCondition::id).toList()) + ", each optionally after \"not\"");
            }
            parsed.add(new Requirement<>(condition, negated));
        }
        return new SpecRequirements<>(parsed);
    }

    public boolean isEmpty() {
        return requirements.isEmpty();
    }

    public boolean allow(S baseSpec) {
        if (baseSpec == null) {
            return false;
        }
        for (Requirement<S> requirement : requirements) {
            if (!requirement.holdsFor(baseSpec)) {
                return false;
            }
        }
        return true;
    }
}
