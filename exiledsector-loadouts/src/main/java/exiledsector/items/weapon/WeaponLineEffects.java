package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.i18n.StyledText;
import exiledsector.items.modifier.ModifierEffect;
import exiledsector.items.modifier.ModifierEffects;

import java.util.List;

final class WeaponLineEffects implements ModifierEffects {

    private final ModifierEffects effects;
    private final WeaponSpecAPI weaponSpec;
    private final MutableShipStatsAPI shipStats;

    WeaponLineEffects(ModifierEffects effects, WeaponSpecAPI weaponSpec, MutableShipStatsAPI shipStats) {
        this.effects = effects;
        this.weaponSpec = weaponSpec;
        this.shipStats = shipStats;
    }

    @Override
    public ModifierEffect byName(String effectName) {
        ModifierEffect effect = effects.byName(effectName);
        return effect instanceof UnlockedWeaponModifier weaponModifier ? new OnWeapon(weaponModifier) : effect;
    }

    @Override
    public boolean canRoll(String effectName) {
        return effects.canRoll(effectName);
    }

    private final class OnWeapon implements ModifierEffect {

        private final UnlockedWeaponModifier weaponModifier;

        private OnWeapon(UnlockedWeaponModifier weaponModifier) {
            this.weaponModifier = weaponModifier;
        }

        @Override
        public String name() {
            return weaponModifier.name();
        }

        @Override
        public StyledText description(float magnitude) {
            return weaponModifier.descriptionOn(magnitude, weaponSpec, shipStats);
        }

        @Override
        public boolean invertsDescriptionColours() {
            return weaponModifier.invertsDescriptionColours();
        }

        @Override
        public String detailTitle() {
            return weaponModifier.detailTitle();
        }

        @Override
        public List<StyledText> detailLines() {
            return weaponModifier.detailLines();
        }
    }
}
