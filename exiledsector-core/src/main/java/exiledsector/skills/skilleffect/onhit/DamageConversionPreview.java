package exiledsector.skills.skilleffect.onhit;

import exiledsector.skills.skilleffect.damage.DamageMixPreview;
import exiledsector.skills.skilleffect.damage.WeaponMixContext;
import exiledsector.skills.skilleffect.damage.WeaponMixSource;

public enum DamageConversionPreview implements WeaponMixSource {

    INSTANCE;

    @Override
    public void contribute(WeaponMixContext context, DamageMixPreview mix) {
        DamageConversion conversion = DamageConversion.first(context.spec().isBeam(), context.slot(), context.spec().getDamageType(),
                OnHitSkillEffect.damageConversions(), context::magnitude);
        if (conversion == null) {
            return;
        }
        if (conversion.toEmp()) {
            mix.convertToEmp(conversion.fromType(), conversion.share());
        } else {
            mix.convert(conversion.fromType(), conversion.toType(), conversion.share());
        }
    }
}
