package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.DamageType;
import exiledsector.skills.skilleffect.damage.DamageMixPreview;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.damage.WeaponMixContext;
import exiledsector.skills.skilleffect.damage.WeaponMixSource;

import java.util.Map;

public enum DamageTypePreview implements WeaponMixSource {

    INSTANCE;

    @Override
    public void contribute(WeaponMixContext context, DamageMixPreview mix) {
        for (Map.Entry<DamageType, String> percentKey : DamageTypeListener.PERCENT_KEYS.entrySet()) {
            mix.increase(percentKey.getKey(), context.magnitude(percentKey.getValue()));
        }
        mix.more(DamageType.FRAGMENTATION, SkillEffectSupport.multFrom(context.magnitude(DamageTypeListener.FRAGMENTATION_MORE_PERCENT_KEY)));
        mix.increaseEmp(context.magnitude(EmpDamageListener.EMP_INCREASED_PERCENT_KEY));
        mix.moreEmp(SkillEffectSupport.multFrom(context.magnitude(EmpDamageListener.EMP_MORE_PERCENT_KEY)));
    }
}
