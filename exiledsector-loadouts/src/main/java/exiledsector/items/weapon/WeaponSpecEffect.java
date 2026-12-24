package exiledsector.items.weapon;

import exiledsector.modifiers.ModifierEffect;

public interface WeaponSpecEffect extends ModifierEffect {

    void applyTo(WeaponSpecEdit edit, float magnitude);
}
