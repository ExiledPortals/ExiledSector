package exiledsector.items.modifier;

import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

public final class RolledModifier {

    private final String modifierId;
    private final ModifierSlot slot;
    private final List<RolledLine> lines;
    private final boolean immutable;
    private final boolean overcharged;
    private final boolean warped;
    private final boolean grafted;

    public RolledModifier(String modifierId, ModifierSlot slot, List<RolledLine> lines) {
        this(modifierId, slot, lines, ModifierFlags.NONE);
    }

    public RolledModifier(String modifierId, ModifierSlot slot, List<RolledLine> lines, ModifierFlags flags) {
        this.modifierId = modifierId;
        this.slot = slot;
        this.lines = new ArrayList<>(lines);
        this.immutable = flags.immutable();
        this.overcharged = flags.overcharged();
        this.warped = flags.warped();
        this.grafted = flags.grafted();
    }

    public static RolledModifier single(ModifierSlot slot, RolledLine line) {
        return new RolledModifier(line.effectName(), slot, List.of(line));
    }

    public static RolledModifier roll(Modifier modifier, Random random) {
        List<RolledLine> rolledLines = new ArrayList<>(modifier.lines().size());
        for (ModifierLine line : modifier.lines()) {
            rolledLines.add(new RolledLine(line.effectName(), line.roll(random)));
        }
        return new RolledModifier(modifier.id(), modifier.slot(), rolledLines);
    }

    public static List<RolledLine> lines(List<RolledModifier> modifiers) {
        List<RolledLine> flattened = new ArrayList<>();
        modifiers.forEach(modifier -> flattened.addAll(modifier.lines()));
        return flattened;
    }

    public static List<RolledModifier> withCurrentLineEffects(List<RolledModifier> modifiers) {
        return withEach(modifiers, modifier -> modifier.withCurrentLineEffect(ItemModifiers.get(modifier.modifierId())));
    }

    public static List<RolledModifier> withEach(List<RolledModifier> modifiers, UnaryOperator<RolledModifier> update) {
        List<RolledModifier> updated = null;
        for (int index = 0; index < modifiers.size(); index++) {
            RolledModifier modifier = modifiers.get(index);
            RolledModifier updatedModifier = update.apply(modifier);
            if (updatedModifier != modifier) {
                if (updated == null) {
                    updated = new ArrayList<>(modifiers);
                }
                updated.set(index, updatedModifier);
            }
        }
        return updated == null ? modifiers : updated;
    }

    RolledModifier withCurrentLineEffect(Modifier currentModifier) {
        if (currentModifier == null || currentModifier.lines().size() != 1 || lines().size() != 1) {
            return this;
        }
        RolledLine savedLine = lines.get(0);
        String currentEffectName = currentModifier.line().effectName();
        return savedLine.effectName().equals(currentEffectName) ? this
                : withLines(List.of(new RolledLine(currentEffectName, savedLine.magnitude())));
    }

    public static Set<String> effectNames(List<RolledModifier> modifiers) {
        Set<String> effectNames = new LinkedHashSet<>();
        modifiers.forEach(modifier -> effectNames.addAll(modifier.effectNames()));
        return effectNames;
    }

    private Object readResolve() {
        String currentId = ModifierIdAliases.currentId(modifierId);
        return Objects.equals(currentId, modifierId) ? this : withModifierId(currentId);
    }

    public String modifierId() {
        return modifierId;
    }

    public ModifierSlot slot() {
        return slot;
    }

    public List<RolledLine> lines() {
        return lines == null ? List.of() : Collections.unmodifiableList(lines);
    }

    public ModifierFlags flags() {
        return new ModifierFlags(immutable, overcharged, warped, grafted);
    }

    public boolean immutable() {
        return immutable;
    }

    public RolledModifier asImmutable() {
        return withFlags(flags().asImmutable());
    }

    public boolean overcharged() {
        return overcharged;
    }

    public RolledModifier overchargedWith(List<RolledLine> overchargedLines) {
        return new RolledModifier(modifierId, slot, overchargedLines, flags().asOvercharged());
    }

    public boolean warped() {
        return warped;
    }

    public RolledModifier asWarped() {
        return withFlags(flags().asWarped());
    }

    public boolean grafted() {
        return grafted;
    }

    public RolledModifier asGrafted() {
        return withFlags(flags().asGrafted());
    }

    public RolledModifier withModifierId(String currentId) {
        return new RolledModifier(currentId, slot, lines(), flags());
    }

    public RolledModifier inSlot(ModifierSlot currentSlot) {
        return currentSlot == slot ? this : new RolledModifier(modifierId, currentSlot, lines(), flags());
    }

    public Set<String> effectNames() {
        Set<String> effectNames = new LinkedHashSet<>();
        lines().forEach(line -> effectNames.add(line.effectName()));
        return effectNames;
    }

    public boolean sharesEffectWith(Set<String> effectNames) {
        return lines().stream().anyMatch(line -> effectNames.contains(line.effectName()));
    }

    public RolledModifier withLines(List<RolledLine> replacementLines) {
        return new RolledModifier(modifierId, slot, replacementLines, flags());
    }

    private RolledModifier withFlags(ModifierFlags changedFlags) {
        return new RolledModifier(modifierId, slot, lines(), changedFlags);
    }

    public RolledModifier mapLines(UnaryOperator<RolledLine> lineMapper) {
        List<RolledLine> mappedLines = new ArrayList<>(lines.size());
        for (RolledLine line : lines) {
            mappedLines.add(lineMapper.apply(line));
        }
        return withLines(mappedLines);
    }

    public RolledModifier rerolled(Function<String, ModifierLine> lineDefinitions, Random random) {
        RolledModifier rerolled = mapLines(line -> {
            ModifierLine lineDefinition = lineDefinitions.apply(line.effectName());
            return lineDefinition == null ? line : new RolledLine(line.effectName(), lineDefinition.roll(random));
        });
        return rerolled.withFlags(flags().withoutOvercharge());
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof RolledModifier rolled && Objects.equals(modifierId, rolled.modifierId) && slot == rolled.slot
                && lines().equals(rolled.lines()) && flags().equals(rolled.flags());
    }

    @Override
    public int hashCode() {
        return Objects.hash(modifierId, slot, lines(), flags());
    }

    @Override
    public String toString() {
        return slot + " " + modifierId + lines();
    }
}
