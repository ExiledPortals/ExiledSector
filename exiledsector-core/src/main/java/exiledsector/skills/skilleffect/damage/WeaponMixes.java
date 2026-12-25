package exiledsector.skills.skilleffect.damage;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.skills.skilleffect.onhit.BeamHardFluxPreview;
import exiledsector.skills.skilleffect.onhit.DamageConversionPreview;
import exiledsector.skills.skilleffect.weapon.DamageTypePreview;
import exiledsector.skills.skilleffect.WeaponTypeStats;

import java.util.ArrayList;
import java.util.List;

public final class WeaponMixes {

    private static final List<WeaponMixSource> CORE_SOURCES = List.of(DamageConversionPreview.INSTANCE, DamageTypePreview.INSTANCE,
            BeamHardFluxPreview.INSTANCE);
    private static final DomainContributions<WeaponMixSource> DOMAIN_SOURCES = new DomainContributions<>(ExiledSectorDomain::weaponMixSources);

    private WeaponMixes() {
    }

    public static DamageMix of(WeaponMixContext context) {
        return of(context, DOMAIN_SOURCES.all());
    }

    public static float baseDamage(WeaponSpecAPI spec) {
        WeaponAPI.DerivedWeaponStatsAPI derived = spec.getDerivedStats();
        return spec.isBeam() ? derived.getDps() : derived.getDamagePerShot();
    }

    public static float baseEmp(WeaponSpecAPI spec) {
        WeaponAPI.DerivedWeaponStatsAPI derived = spec.getDerivedStats();
        return spec.isBeam() ? derived.getEmpPerSecond() : derived.getEmpPerShot();
    }

    public static float fireRateMult(MutableShipStatsAPI shipStats, WeaponSpecAPI spec) {
        if (shipStats == null || spec.isBeam()) {
            return 1f;
        }
        MutableStat rateOfFire = WeaponTypeStats.rateOfFire(shipStats, spec.getType());
        return rateOfFire == null ? 1f : rateOfFire.getModifiedValue();
    }

    static DamageMix of(WeaponMixContext context, List<WeaponMixSource> domainSources) {
        WeaponSpecAPI spec = context.spec();
        DamageMixPreview preview = new DamageMixPreview(spec.getDamageType(), baseDamage(spec), baseEmp(spec));
        for (WeaponMixSource source : CORE_SOURCES) {
            source.contribute(context, preview);
        }
        for (WeaponMixSource source : domainSources) {
            source.contribute(context, preview);
        }
        List<MutableStat> damageStats = damageStats(context.shipStats(), spec);
        return preview.mix(genericPool(damageStats), damageMult(damageStats));
    }

    static List<MutableStat> damageStats(MutableShipStatsAPI shipStats, WeaponSpecAPI spec) {
        List<MutableStat> damageStats = new ArrayList<>(2);
        if (shipStats == null) {
            return damageStats;
        }
        MutableStat categoryStat = WeaponTypeStats.damage(shipStats, spec.getType());
        if (categoryStat != null) {
            damageStats.add(categoryStat);
        }
        if (spec.isBeam()) {
            damageStats.add(shipStats.getBeamWeaponDamageMult());
        }
        return damageStats;
    }

    private static float genericPool(List<MutableStat> damageStats) {
        float pool = 1f;
        for (MutableStat damageStat : damageStats) {
            pool += HitScaling.genericPool(damageStat) - 1f;
        }
        return pool;
    }

    private static float damageMult(List<MutableStat> damageStats) {
        float mult = 1f;
        for (MutableStat damageStat : damageStats) {
            mult *= damageStat.getModifiedValue();
        }
        return mult;
    }
}
