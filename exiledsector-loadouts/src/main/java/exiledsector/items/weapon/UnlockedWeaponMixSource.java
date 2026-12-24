package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageType;
import exiledsector.items.unlocked.UnlockedItemLines;
import exiledsector.items.unlocked.UnlockedItemLoan;
import exiledsector.skills.skilleffect.DamageMixPreview;
import exiledsector.skills.skilleffect.WeaponMixContext;
import exiledsector.skills.skilleffect.WeaponMixSource;

public enum UnlockedWeaponMixSource implements WeaponMixSource {

    INSTANCE;

    @Override
    public void contribute(WeaponMixContext context, DamageMixPreview mix) {
        String weaponUid = UnlockedWeaponSpecs.uidOf(context.spec().getWeaponId());
        UnlockedWeapon weapon = weaponUid == null ? null : UnlockedItemLoan.ownedByUid(UnlockedWeapon.class, weaponUid);
        if (weapon == null) {
            return;
        }
        for (UnlockedItemLines.Line line : UnlockedItemLines.of(weapon)) {
            if (line.effect() instanceof UnlockedWeaponModifier modifier) {
                contribute(modifier, line.value(), mix);
            }
        }
    }

    static void contribute(UnlockedWeaponModifier modifier, float percent, DamageMixPreview mix) {
        switch (modifier) {
            case UNLOCKED_WEAPON_DAMAGE_TO_EMP_CONVERSION_PERCENT -> mix.convertToEmp(null, Math.min(1f, percent / 100f));
            case UNLOCKED_WEAPON_DAMAGE_TO_ENERGY_CONVERSION_PERCENT -> convertPartly(DamageType.ENERGY, percent, mix);
            case UNLOCKED_WEAPON_DAMAGE_TO_FRAGMENTATION_CONVERSION_PERCENT -> convertPartly(DamageType.FRAGMENTATION, percent, mix);
            case UNLOCKED_WEAPON_DAMAGE_TO_HIGH_EXPLOSIVE_CONVERSION_PERCENT -> convertPartly(DamageType.HIGH_EXPLOSIVE, percent, mix);
            case UNLOCKED_WEAPON_DAMAGE_TO_KINETIC_CONVERSION_PERCENT -> convertPartly(DamageType.KINETIC, percent, mix);
            case UNLOCKED_WEAPON_ADDED_ENERGY_DAMAGE_PERCENT -> mix.gainDamage(DamageType.ENERGY, percent / 100f);
            case UNLOCKED_WEAPON_ADDED_FRAGMENTATION_DAMAGE_PERCENT -> mix.gainDamage(DamageType.FRAGMENTATION, percent / 100f);
            case UNLOCKED_WEAPON_ADDED_HIGH_EXPLOSIVE_DAMAGE_PERCENT -> mix.gainDamage(DamageType.HIGH_EXPLOSIVE, percent / 100f);
            case UNLOCKED_WEAPON_ADDED_KINETIC_DAMAGE_PERCENT -> mix.gainDamage(DamageType.KINETIC, percent / 100f);
            case UNLOCKED_WEAPON_ADDED_EMP_DAMAGE_PERCENT -> mix.gainEmp(percent / 100f);
            case UNLOCKED_WEAPON_DAMAGE_PERCENT -> increaseEveryType(percent, mix);
            case UNLOCKED_WEAPON_BEAM_HARD_FLUX_PERCENT -> mix.addBeamHardFlux(percent);
            default -> {
            }
        }
    }

    private static void increaseEveryType(float percent, DamageMixPreview mix) {
        for (DamageType type : DamageType.values()) {
            mix.increase(type, percent);
        }
    }

    private static void convertPartly(DamageType convertedTo, float percent, DamageMixPreview mix) {
        if (percent < UnlockedWeaponModifier.FULL_CONVERSION_PERCENT) {
            mix.convert(null, convertedTo, percent / 100f);
        }
    }
}
