package exiledsector.items.weapon;

import exiledsector.items.modifier.ModifierEffect;

public interface WeaponSpecEffect extends ModifierEffect {

    void applyTo(WeaponSpecEdit edit, float magnitude);
}
