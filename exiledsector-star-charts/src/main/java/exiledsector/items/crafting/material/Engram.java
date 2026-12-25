package exiledsector.items.crafting.material;

import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemEffects;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemType;
import exiledsector.items.crafting.CraftingContext;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.GrantedModifiers;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierExclusivity;
import exiledsector.items.modifier.ModifierPool;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.ModifierEffects;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.items.modifier.TierRange;
import exiledsector.skills.tags.TagWeights;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

public record Engram(String itemId, String englishName, Map<ItemType, String> modifierIds, int minTier, float weight, Color color)
        implements CraftingMaterialFamily {

    static final Color DEFAULT_COLOR = new Color(120, 225, 210);
    static final String DESCRIPTION_KEY = "chart.engram.description";
    static final String LOCKED_CLASH_KEY = "chart.engram.lockedClash";
    static final String SLOT_KEY_PREFIX = "chart.engram.slot.";
    static final String TYPE_LABEL_KEY_PREFIX = "chart.engram.forType.";

    public Engram {
        EnumMap<ItemType, String> orderedIds = new EnumMap<>(ItemType.class);
        orderedIds.putAll(modifierIds);
        modifierIds = Collections.unmodifiableMap(orderedIds);
        weight = Math.max(0f, weight);
        color = color == null ? DEFAULT_COLOR : color;
    }

    @Override
    public String key() {
        return itemId;
    }

    @Override
    public MaterialTier tier() {
        return MaterialTier.RARE;
    }

    @Override
    public boolean growable() {
        return false;
    }

    @Override
    public int feedstockCost() {
        return 0;
    }

    @Override
    public boolean appliesTo(ItemType type) {
        return type != null && modifierIds.containsKey(type);
    }

    public boolean appliesToSection(HullItemType hullItemType) {
        return hullItemType.isSection() && appliesTo(ItemType.HULL_ITEM);
    }

    public Set<ItemType> itemTypes() {
        return modifierIds.keySet();
    }

    public String modifierId(ItemType type) {
        return type == null ? null : modifierIds.get(type);
    }

    public Modifier modifierFor(ItemType type) {
        String modifierId = modifierId(type);
        return modifierId == null ? null : ItemModifiers.get(modifierId);
    }

    public ModifierSlot slot() {
        return modifierIds.values().stream().map(ItemModifiers::get).filter(Objects::nonNull).map(Modifier::slot).findFirst().orElse(null);
    }

    public boolean dropsAt(int tier) {
        return tier >= minTier && weight > 0f;
    }

    @Override
    public boolean canUse(Item item, CraftingContext context) {
        ItemDefinition definition = item == null ? null : item.definition();
        if (definition == null || !appliesTo(definition.type()) || !GrantedModifiers.canGrant(definition, modifierId(definition.type()))) {
            return false;
        }
        Modifier granted = modifierFor(definition.type());
        return granted != null && !lockedClash(item, granted) && !keptClash(item, granted, context.inhibitedSlots());
    }

    @Override
    public boolean addsModifiers() {
        return true;
    }

    @Override
    public boolean respectsInhibitors() {
        return true;
    }

    @Override
    public boolean wouldChange(Item item, RolledModifier rolled) {
        return true;
    }

    @Override
    public String refusalNoticeKey(Item item) {
        return item != null && item.definition() != null && lockedClash(item, modifierFor(item.definition().type())) ? LOCKED_CLASH_KEY : null;
    }

    static RolledModifier lockedModifier(Item item) {
        return item.explicits().stream().filter(RolledModifier::immutable).findFirst().orElse(null);
    }

    public static List<RolledModifier> keptModifiers(Item item, Set<ModifierSlot> inhibited) {
        return item.explicits().stream().filter(rolled -> rolled.immutable() || inhibited.contains(rolled.slot())).toList();
    }

    public static boolean keptClash(Item item, Modifier granted, Set<ModifierSlot> inhibited) {
        List<RolledModifier> others = keptModifiers(item, inhibited).stream().filter(rolled -> !rolled.modifierId().equals(granted.id())).toList();
        Set<String> grantedEffects = granted.effectNames();
        ItemDefinition definition = item.definition();
        AffixLayout.Limits limits = AffixLayout.limits(definition);
        long grantedSide = others.stream().filter(rolled -> rolled.slot() == granted.slot()).count();
        return grantedSide >= limits.maxPerSide() || others.size() >= limits.maxModifiers()
                || others.stream().anyMatch(rolled -> rolled.sharesEffectWith(grantedEffects))
                || ModifierExclusivity.clashes(granted.id(), others.stream().map(RolledModifier::modifierId).toList());
    }

    static boolean lockedClash(Item item, Modifier granted) {
        RolledModifier locked = item == null || granted == null ? null : lockedModifier(item);
        if (locked == null || locked.modifierId().equals(granted.id())) {
            return false;
        }
        boolean sharesEffect = locked.sharesEffectWith(granted.effectNames());
        boolean sideFull = locked.slot() == granted.slot() && AffixLayout.limits(item.definition()).maxPerSide() < 2;
        return sharesEffect || sideFull || ModifierExclusivity.clashes(granted.id(), List.of(locked.modifierId()));
    }

    @Override
    public Item use(Item item, CraftingContext context, Random random) {
        if (!canUse(item, context)) {
            return null;
        }
        item.replaceExplicits(reroll(item.definition(), modifierFor(item.definition().type()), keptModifiers(item, context.inhibitedSlots()),
                AffixLayout.limits(item.definition()), context.tagWeights(), random));
        item.refreezeName();
        return item;
    }

    static List<RolledModifier> reroll(ItemDefinition definition, Modifier granted, List<RolledModifier> kept, AffixLayout.Limits limits,
                                       TagWeights tagWeights, Random random) {
        List<RolledModifier> prefixes = new ArrayList<>();
        List<RolledModifier> suffixes = new ArrayList<>();
        RolledModifier grantedRoll = kept.stream().filter(rolled -> rolled.modifierId().equals(granted.id())).findFirst()
                .orElseGet(() -> RolledModifier.roll(granted, random));
        (granted.slot() == ModifierSlot.PREFIX ? prefixes : suffixes).add(grantedRoll);
        Set<String> takenIds = new HashSet<>(List.of(granted.id()));
        Set<String> takenEffects = granted.effectNames();
        for (RolledModifier keptModifier : kept) {
            if (keptModifier.modifierId().equals(granted.id())) {
                continue;
            }
            (keptModifier.slot() == ModifierSlot.PREFIX ? prefixes : suffixes).add(keptModifier);
            takenIds.add(keptModifier.modifierId());
            takenEffects.addAll(keptModifier.effectNames());
        }
        int othersLeft = limits.maxModifiers() - prefixes.size() - suffixes.size();
        othersLeft -= draw(candidates(definition, definition.prefixes(), takenIds, takenEffects),
                Math.min(limits.maxPerSide() - prefixes.size(), othersLeft), tagWeights, random, takenIds, prefixes);
        draw(candidates(definition, definition.suffixes(), takenIds, takenEffects), Math.min(limits.maxPerSide() - suffixes.size(), othersLeft),
                tagWeights, random, takenIds, suffixes);
        List<RolledModifier> rerolled = new ArrayList<>(prefixes);
        rerolled.addAll(suffixes);
        return rerolled;
    }

    private static List<PoolEntry> candidates(ItemDefinition definition, List<PoolEntry> side, Set<String> takenIds, Set<String> takenEffects) {
        return AffixLayout.rollableAt(definition.type(), side, TierRange.NO_TIER).stream()
                .filter(entry -> !takenIds.contains(entry.modifier().id()))
                .filter(entry -> !ModifierExclusivity.clashes(entry.modifier().id(), takenIds))
                .filter(entry -> !entry.modifier().sharesEffectWith(takenEffects))
                .toList();
    }

    private static int draw(List<PoolEntry> pool, int count, TagWeights tagWeights, Random random, Set<String> takenIds,
                            List<RolledModifier> drawn) {
        return ModifierPool.draw(pool, count, takenIds, tagWeights, random, entry -> {
            drawn.add(RolledModifier.roll(entry.modifier(), random));
            takenIds.add(entry.modifier().id());
        });
    }

    @Override
    public StyledText description() {
        return Translation.msg(DESCRIPTION_KEY).arg("modifier", modifierName()).arg("slot", slotText()).styled();
    }

    String modifierName() {
        return modifierIds.values().stream().map(ItemModifiers::name).filter(Objects::nonNull).findFirst()
                .orElseGet(() -> modifierIds.values().stream().findFirst().orElse(""));
    }

    String slotText() {
        ModifierSlot slot = slot();
        return slot == null ? "" : Translation.text(SLOT_KEY_PREFIX + slot.name().toLowerCase(Locale.ROOT));
    }

    @Override
    public List<StyledText> grantedLines() {
        List<StyledText> paragraphs = new ArrayList<>();
        modifierIds.keySet().forEach(type -> {
            List<StyledText> effectLines = effectLines(type);
            if (!effectLines.isEmpty()) {
                StyledText label = StyledText.of(Translation.text(TYPE_LABEL_KEY_PREFIX + type.id()) + " ");
                paragraphs.add(label.append(StyledText.join(StyledText.of(" "), effectLines)));
            }
        });
        return paragraphs;
    }

    List<StyledText> effectLines(ItemType type) {
        Modifier granted = modifierFor(type);
        if (granted == null) {
            return List.of();
        }
        ModifierEffects effects = ItemEffects.forType(type);
        List<StyledText> lines = new ArrayList<>();
        for (ModifierLine line : granted.lines()) {
            StyledText lineText = new RolledLine(line.effectName(), line.boundFarthestFromZero()).rangeDescription(effects, line);
            if (lineText != null) {
                lines.add(lineText);
            }
        }
        return lines;
    }
}
