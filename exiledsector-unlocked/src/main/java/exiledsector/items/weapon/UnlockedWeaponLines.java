package exiledsector.items.weapon;

import exiledsector.items.modifier.SlottedRoll;
import exiledsector.modifiers.ModifierEffect;
import exiledsector.modifiers.ModifierEffects;
import exiledsector.modifiers.ScaleContext;

import java.util.ArrayList;
import java.util.List;

final class UnlockedWeaponLines {

    record Line(SlottedRoll roll, ModifierEffect effect, float value) {
    }

    private UnlockedWeaponLines() {
    }

    static List<Line> of(UnlockedWeapon weapon) {
        ModifierEffects effects = weapon.modifierEffects();
        ScaleContext context = weapon.scaleContext(null);
        List<Line> lines = new ArrayList<>();
        for (SlottedRoll slottedRoll : weapon.rolls()) {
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
