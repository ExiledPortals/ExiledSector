package exiledsector.items.modifier;

import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemEffects;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.modifiers.TierRange;
import exiledsector.skills.tags.TagWeights;
import exiledsector.skills.tags.ThemeTags;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record PoolEntry(Modifier modifier, float weight, TierRange tiers) {

    private static final String TIER_MARK = "t";
    private static final Pattern TIER_RANGE = Pattern.compile("t(\\d+)(?:(\\+)|-(\\d+))?");

    public PoolEntry {
        tiers = tiers == null ? TierRange.ANY : tiers;
    }

    public PoolEntry(Modifier modifier, float weight) {
        this(modifier, weight, TierRange.ANY);
    }

    public static PoolEntry of(ModifierSlot slot, String effectName, float min, float max, float weight) {
        return new PoolEntry(Modifier.single(slot, ModifierLine.range(effectName, min, max)), weight);
    }

    public static PoolEntry parse(String entryText, ModifierSlot slot, ModifierScope scope) {
        if (ItemModifiers.isReference(entryText)) {
            return parseReference(entryText, slot, scope);
        }
        ModifierLine.Parsed parsed = ModifierLine.parse(entryText);
        float weight = parseWeight(parsed.trailingField(), entryText);
        String effectName = ItemDefinition.currentEffectName(parsed.line().effectName(), ItemEffects.forType(scope == null ? null : scope.itemType()));
        if (effectName == null) {
            return null;
        }
        Modifier modifier = Modifier.single(slot, parsed.line().named(effectName));
        ItemModifiers.rejectMismatchedSizes(modifier, scope == null ? Set.of() : Set.of(scope));
        return new PoolEntry(modifier, weight);
    }

    private static PoolEntry parseReference(String entryText, ModifierSlot slot, ModifierScope scope) {
        ModifierReference reference = ModifierReference.parse(entryText);
        if (!reference.hasShape(true, true)) {
            throw new IllegalArgumentException("entry \"" + entryText + "\" is not @MODIFIER_ID, @MODIFIER_ID:weight, @MODIFIER_ID:tMIN-MAX "
                    + "or @MODIFIER_ID:weight:tMIN-MAX");
        }
        Modifier referencedModifier = ItemModifiers.referenced(reference.id(), slot, scope);
        float weight = parseWeight(reference.weightText(), entryText);
        TierRange tiers = reference.tierText() != null ? parseTierRange(reference.tierText(), entryText) : TierRange.ANY;
        return new PoolEntry(referencedModifier, weight, tiers);
    }

    public static boolean isTierRangeText(String fieldText) {
        return fieldText != null && fieldText.trim().startsWith(TIER_MARK);
    }

    public static TierRange parseTierRange(String fieldText, String entryText) {
        Matcher tierMatch = TIER_RANGE.matcher(fieldText.trim());
        if (!tierMatch.matches()) {
            throw new IllegalArgumentException("entry \"" + entryText + "\" has the tier range \"" + fieldText.trim()
                    + "\"; write it as tN, tN-M or tN+");
        }
        int minTier = Integer.parseInt(tierMatch.group(1));
        if (tierMatch.group(2) != null) {
            return TierRange.atLeast(minTier);
        }
        int maxTier = tierMatch.group(3) == null ? minTier : Integer.parseInt(tierMatch.group(3));
        return TierRange.between(minTier, maxTier);
    }

    private static float parseWeight(String weightText, String entryText) {
        float weight = weightText == null ? 1f : ModifierLine.parseNumber(weightText, entryText);
        if (!(weight > 0f)) {
            throw new IllegalArgumentException("entry \"" + entryText + "\" needs a weight above zero");
        }
        return weight;
    }

    public PoolEntry withTiers(TierRange allowedTiers) {
        return new PoolEntry(modifier, weight, allowedTiers);
    }

    public boolean rollsAtTier(int tier) {
        return tiers.allows(tier) && modifier.rollsAtTier(tier);
    }

    public float biasedWeight(TagWeights tagWeights) {
        if (!tagWeights.hasSources()) {
            return weight;
        }
        return tagWeights.weight(weight, ThemeTags.allWithAncestors(modifier.tags()));
    }

    public boolean isSingle() {
        return !modifier.isHybrid();
    }

    public boolean hasLine(String effectName) {
        return modifier.line(effectName) != null;
    }

    public ModifierLine line() {
        return modifier.line();
    }

    public ModifierSlot slot() {
        return modifier.slot();
    }

    public String effectName() {
        return line().effectName();
    }
}
