package exiledsector.items.unlocked;

import exiledsector.items.modifier.SlottedRoll;
import exiledsector.modifiers.ModifierEffect;
import exiledsector.modifiers.ModifierEffects;
import exiledsector.modifiers.ScaleContext;

import java.util.ArrayList;
import java.util.List;

public final class UnlockedItemLines {

    public record Line(SlottedRoll roll, ModifierEffect effect, float value) {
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
                lines.add(new Line(slottedRoll, effect, value));
            }
        }
        return lines;
    }
}
