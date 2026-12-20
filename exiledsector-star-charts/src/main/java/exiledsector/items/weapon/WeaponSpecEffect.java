package exiledsector.items.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.modifiers.ModifierEffect;

public interface WeaponSpecEffect extends ModifierEffect {

    void applyTo(WeaponSpecAPI spec, float magnitude);
}
