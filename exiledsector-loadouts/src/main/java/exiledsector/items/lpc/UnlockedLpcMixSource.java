package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.DamageType;
import exiledsector.items.unlocked.UnlockedItemLines;
import exiledsector.items.unlocked.UnlockedItemLoan;
import exiledsector.skills.skilleffect.DamageMixPreview;
import exiledsector.skills.skilleffect.WeaponMixContext;
import exiledsector.skills.skilleffect.WeaponMixSource;

public enum UnlockedLpcMixSource implements WeaponMixSource {

    INSTANCE;

    @Override
    public void contribute(WeaponMixContext context, DamageMixPreview mix) {
        if (context.wing() == null) {
            return;
        }
        String lpcUid = UnlockedLpcSpecs.uidOf(context.wing().getId());
        UnlockedLpc lpc = lpcUid == null ? null : UnlockedItemLoan.ownedByUid(UnlockedLpc.class, lpcUid);
        if (lpc == null) {
            return;
        }
        for (UnlockedItemLines.Line line : UnlockedItemLines.of(lpc)) {
            if (line.effect() instanceof UnlockedLpcModifier modifier) {
                contribute(modifier, line.value(), mix);
            }
        }
    }

    static void contribute(UnlockedLpcModifier modifier, float percent, DamageMixPreview mix) {
        float share = Math.min(1f, percent / 100f);
        switch (modifier) {
            case UNLOCKED_LPC_DAMAGE_TO_EMP_CONVERSION_PERCENT -> mix.convertToEmp(null, share);
            case UNLOCKED_LPC_DAMAGE_TO_ENERGY_CONVERSION_PERCENT -> mix.convert(null, DamageType.ENERGY, share);
            case UNLOCKED_LPC_DAMAGE_TO_FRAGMENTATION_CONVERSION_PERCENT -> mix.convert(null, DamageType.FRAGMENTATION, share);
            case UNLOCKED_LPC_DAMAGE_TO_HIGH_EXPLOSIVE_CONVERSION_PERCENT -> mix.convert(null, DamageType.HIGH_EXPLOSIVE, share);
            case UNLOCKED_LPC_DAMAGE_TO_KINETIC_CONVERSION_PERCENT -> mix.convert(null, DamageType.KINETIC, share);
            case UNLOCKED_LPC_ADDED_FRAGMENTATION_DAMAGE_PERCENT -> mix.gainDamage(DamageType.FRAGMENTATION, percent / 100f);
            case UNLOCKED_LPC_ADDED_EMP_DAMAGE_PERCENT -> mix.gainEmp(percent / 100f);
            case UNLOCKED_LPC_WEAPON_DAMAGE_PERCENT -> increaseEveryType(percent, mix);
            default -> {
            }
        }
    }

    private static void increaseEveryType(float percent, DamageMixPreview mix) {
        for (DamageType type : DamageType.values()) {
            mix.increase(type, percent);
        }
    }
}
