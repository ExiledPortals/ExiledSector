package exiledsector.items.unlocked;

import exiledsector.items.modifier.SlottedRoll;
import exiledsector.items.modifier.ModifierEffect;
import exiledsector.items.modifier.ModifierEffects;
import exiledsector.items.modifier.ScaleContext;

import java.util.ArrayList;
import java.util.List;

public final class UnlockedItemLines {

    public record Line(ModifierEffect effect, float value) {
    }

    public record ModifierLine<M>(M modifier, float value) {
    }

    private UnlockedItemLines() {
    }

    public static List<Line> of(UnlockedItem item) {
        ModifierEffects effects = item.modifierEffects();
        ScaleContext context = item.scaleContext(null);
        List<Line> lines = new ArrayList<>();
        for (SlottedRoll slottedRoll : item.rolls()) {
            ModifierEffect effect = slottedRoll.roll().effect(effects);
            if (effect != null) {
                float rolledMagnitude = slottedRoll.roll().magnitude();
                float value = slottedRoll.line() == null ? rolledMagnitude : slottedRoll.line().valueFor(rolledMagnitude, context);
                lines.add(new Line(effect, value));
            }
        }
        return lines;
    }

    public static <M> List<ModifierLine<M>> of(UnlockedItem item, Class<M> modifierClass) {
        List<ModifierLine<M>> lines = new ArrayList<>();
        for (Line line : of(item)) {
            if (modifierClass.isInstance(line.effect())) {
                lines.add(new ModifierLine<>(modifierClass.cast(line.effect()), line.value()));
            }
        }
        return lines;
    }
}
