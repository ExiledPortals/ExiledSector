package exiledsector.items;

import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.TierRange;

import java.util.List;

public record ItemTraits(int tier, int quantity, CorruptionOutcome corruption, List<RolledModifier> implicits, boolean mirrored,
                         CorruptionOutcome twiceCorruption, String baseSpecId) {

    public static final int LOWEST_TIER = 1;
    public static final int HIGHEST_DROP_TIER = 15;
    public static final int HIGHEST_TIER = HIGHEST_DROP_TIER + 1;

    public static int clampTier(int tier) {
        return Math.max(LOWEST_TIER, Math.min(HIGHEST_TIER, tier));
    }

    public ItemTraits {
        implicits = implicits == null ? null : List.copyOf(implicits);
        baseSpecId = baseSpecId == null || baseSpecId.isEmpty() ? null : baseSpecId;
    }

    public ItemTraits(int tier, int quantity, CorruptionOutcome corruption, List<RolledModifier> implicits, boolean mirrored,
                      CorruptionOutcome twiceCorruption) {
        this(tier, quantity, corruption, implicits, mirrored, twiceCorruption, null);
    }

    public ItemTraits(int tier, int quantity, CorruptionOutcome corruption, List<RolledModifier> implicits, boolean mirrored) {
        this(tier, quantity, corruption, implicits, mirrored, null);
    }

    public ItemTraits(int tier, int quantity, CorruptionOutcome corruption, List<RolledModifier> implicits) {
        this(tier, quantity, corruption, implicits, false);
    }

    public static ItemTraits ofTier(int tier) {
        return new ItemTraits(tier, 0, null, null);
    }

    public static ItemTraits ofBaseSpec(String baseSpecId) {
        return new ItemTraits(TierRange.NO_TIER, 0, null, null, false, null, baseSpecId);
    }

    public ItemTraits withBaseSpecId(String replacementBaseSpecId) {
        return new ItemTraits(tier, quantity, corruption, implicits, mirrored, twiceCorruption, replacementBaseSpecId);
    }
}
