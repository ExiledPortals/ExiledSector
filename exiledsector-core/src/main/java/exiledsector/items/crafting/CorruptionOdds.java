package exiledsector.items.crafting;

import java.util.ArrayList;
import java.util.List;

public record CorruptionOdds(List<FixedChance> fixedChances, List<CorruptionOutcome> sharedOutcomes) {

    public record FixedChance(CorruptionOutcome outcome, float chance) {
    }

    public CorruptionOdds {
        fixedChances = List.copyOf(fixedChances);
        sharedOutcomes = List.copyOf(sharedOutcomes);
    }

    public static CorruptionOdds shared(List<CorruptionOutcome> outcomes) {
        return new CorruptionOdds(List.of(), outcomes);
    }

    public CorruptionOdds withFixedChance(CorruptionOutcome outcome, float chance) {
        if (!(chance > 0f)) {
            return this;
        }
        List<FixedChance> chances = new ArrayList<>(fixedChances);
        chances.add(new FixedChance(outcome, chance));
        return new CorruptionOdds(chances, sharedOutcomes);
    }
}
