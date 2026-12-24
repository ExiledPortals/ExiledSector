package exiledsector.items.crafting;

import java.util.List;

public enum CorruptionOutcome {

    NOTHING,
    IMPLICIT_REPLACED,
    VALUES_RANDOMISED,
    MODIFIERS_RANDOMISED,
    INNATE,
    IMPLICIT_ADDED,
    BECAME_RARE,
    TIER_RAISED,
    MODIFIERS_EXPANDED,
    NODE_ADDED,
    TWO_IMPLICITS,
    BECAME_UNIQUE,
    DESTROYED;

    public static final List<CorruptionOutcome> NANOSWARM_OUTCOMES = List.of(NOTHING, IMPLICIT_REPLACED, VALUES_RANDOMISED, MODIFIERS_RANDOMISED);
    public static final List<CorruptionOutcome> TWICE_CORRUPTION_OUTCOMES = List.of(DESTROYED, TWO_IMPLICITS, VALUES_RANDOMISED, BECAME_RARE,
            BECAME_UNIQUE);
}
