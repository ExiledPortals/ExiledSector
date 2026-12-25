package exiledsector.ui.refit.filter;

import com.fs.starfarer.api.combat.DamageType;
import exiledsector.skills.skilleffect.damage.DamageMix;

import java.util.EnumSet;
import java.util.Set;

enum DamageFilter {

    KINETIC(DamageType.KINETIC, "graphics/ui/icons/damagetype_kinetic.png"),
    HIGH_EXPLOSIVE(DamageType.HIGH_EXPLOSIVE, "graphics/ui/icons/damagetype_high_explosive.png"),
    ENERGY(DamageType.ENERGY, "graphics/ui/icons/damagetype_energy.png"),
    FRAGMENTATION(DamageType.FRAGMENTATION, "graphics/ui/icons/damagetype_fragmentation.png"),
    EMP(null, "graphics/exiledSector/ui/picker_filter_emp.png");

    static final float MIN_DAMAGE_SHARE = 0.25f;

    private final DamageType damageType;
    private final String iconPath;

    DamageFilter(DamageType damageType, String iconPath) {
        this.damageType = damageType;
        this.iconPath = iconPath;
    }

    String iconPath() {
        return iconPath;
    }

    String messageKey() {
        return "pickerFilters.damage." + name();
    }

    static Set<DamageFilter> dealtBy(DamageMix mix) {
        Set<DamageFilter> dealt = EnumSet.noneOf(DamageFilter.class);
        for (DamageFilter filter : values()) {
            boolean dealtByMix = filter.damageType == null ? mix.emp() > 0f : mix.share(filter.damageType) >= MIN_DAMAGE_SHARE;
            if (dealtByMix) {
                dealt.add(filter);
            }
        }
        return dealt;
    }

    static DamageFilter of(DamageType type) {
        for (DamageFilter filter : values()) {
            if (type != null && filter.damageType == type) {
                return filter;
            }
        }
        return null;
    }
}
