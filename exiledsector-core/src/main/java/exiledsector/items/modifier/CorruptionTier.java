package exiledsector.items.modifier;

import exiledsector.modifiers.Modifier;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Random;

public enum CorruptionTier {

    FIRST(1, 70f, 1f),
    SECOND(2, 25f, 1.5f),
    THIRD(3, 5f, 2f);

    public static final List<CorruptionTier> RAISED = List.of(SECOND, THIRD);
    static final String GENERATED_ID_INFIX = "_TIER_";
    static final String OVERRIDE_COLUMN_PREFIX = "tier_";
    public static final String FIRST_TIER_COLUMN = "first_tier";

    private final int number;
    private final float weight;
    private final float multiplier;

    CorruptionTier(int number, float weight, float multiplier) {
        this.number = number;
        this.weight = weight;
        this.multiplier = multiplier;
    }

    public int number() {
        return number;
    }

    public float weight() {
        return weight;
    }

    public float multiplier() {
        return multiplier;
    }

    public String overrideColumn() {
        return OVERRIDE_COLUMN_PREFIX + number;
    }

    public String generatedId(String baseModifierId) {
        return baseModifierId + GENERATED_ID_INFIX + number;
    }

    public Modifier scaled(Modifier base) {
        return scaledFrom(FIRST, base);
    }

    public Modifier scaledFrom(CorruptionTier baseTier, Modifier base) {
        if (this == baseTier) {
            return base;
        }
        float factor = multiplier / baseTier.multiplier;
        return new Modifier(generatedId(base.id()), base.slot(), base.lines().stream().map(line -> line.scaledBy(factor)).toList(), base.tags(),
                base.tagless());
    }

    public List<CorruptionTier> above() {
        return Arrays.stream(values()).filter(tier -> tier.number > number).toList();
    }

    public static CorruptionTier byNumberOrNull(String text) {
        String trimmed = text == null ? "" : text.trim();
        if (trimmed.isEmpty()) {
            return FIRST;
        }
        return Arrays.stream(values()).filter(tier -> String.valueOf(tier.number).equals(trimmed)).findFirst().orElse(null);
    }

    public static CorruptionTier roll(Collection<CorruptionTier> available, Random random) {
        float total = 0f;
        for (CorruptionTier tier : values()) {
            if (available.contains(tier)) {
                total += tier.weight;
            }
        }
        if (!(total > 0f)) {
            return null;
        }
        float roll = random.nextFloat() * total;
        CorruptionTier picked = null;
        for (CorruptionTier tier : values()) {
            if (available.contains(tier)) {
                picked = tier;
                roll -= tier.weight;
                if (roll < 0f) {
                    break;
                }
            }
        }
        return picked;
    }
}
