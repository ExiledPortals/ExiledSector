package exiledsector.ui.refit.filter;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.skilleffect.DamageMix;
import exiledsector.skills.skilleffect.WeaponMixContext;
import exiledsector.skills.skilleffect.WeaponMixes;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.ToDoubleFunction;

final class WeaponEntry implements PickerEntry {

    private final WeaponSpecAPI spec;
    private final PickerContext context;
    private final ToDoubleFunction<WeaponSpecAPI> rangeOf;
    private final DamageMix mix;
    private final Set<DamageFilter> dealt;
    private float range = Float.NaN;

    WeaponEntry(WeaponSpecAPI spec, PickerContext context, ToDoubleFunction<WeaponSpecAPI> rangeOf) {
        this.spec = spec;
        this.context = context;
        this.rangeOf = rangeOf;
        this.mix = WeaponMixes.of(new WeaponMixContext(context.shipStats(), spec, context.slot()));
        Set<DamageFilter> dealtByMix = DamageFilter.dealtBy(mix);
        DamageFilter specType = DamageFilter.of(spec.getDamageType());
        if (dealtByMix.isEmpty() && specType != null) {
            dealtByMix.add(specType);
        }
        this.dealt = dealtByMix;
    }

    @Override
    public String name() {
        return spec.getWeaponName();
    }

    @Override
    public List<String> designNames() {
        List<String> designNames = new ArrayList<>(2);
        if (spec.getManufacturer() != null) {
            designNames.add(spec.getManufacturer());
        }
        if (spec.getSourceMod() != null) {
            designNames.add(spec.getSourceMod().getName());
        }
        return designNames;
    }

    @Override
    public Set<DamageFilter> dealt() {
        return dealt;
    }

    @Override
    public boolean has(WeaponTrait trait) {
        return switch (trait) {
            case BEAM -> spec.isBeam();
            case POINT_DEFENSE -> spec.getAIHints().contains(WeaponAPI.AIHints.PD) || spec.getAIHints().contains(WeaponAPI.AIHints.PD_ALSO);
            case AMMO -> spec.usesAmmo();
        };
    }

    @Override
    public float stat(FilterStat stat) {
        return switch (stat) {
            case RANGE -> range();
            case DPS -> dps();
            case DAMAGE -> mix.totalDamage();
            case EFFICIENCY -> efficiency();
            default -> 0f;
        };
    }

    @Override
    public float sortValue(SortKey key) {
        return switch (key) {
            case OP -> spec.getOrdnancePointCost(context.characterStats(), context.shipStats());
            case RANGE -> range();
            case DAMAGE -> mix.totalDamage();
            case DPS -> dps();
            case EFFICIENCY -> efficiency();
            default -> 0f;
        };
    }

    float range() {
        if (Float.isNaN(range)) {
            range = (float) rangeOf.applyAsDouble(spec);
        }
        return range;
    }

    float dps() {
        return spec.getDerivedStats().getSustainedDps() * damageScale() * fireRateMult();
    }

    float efficiency() {
        float fluxPerDamage = spec.getDerivedStats().getFluxPerDam();
        float baseDamage = WeaponMixes.baseDamage(spec);
        if (Float.isNaN(fluxPerDamage) || mix.totalDamage() <= 0f || baseDamage <= 0f) {
            return 0f;
        }
        float fluxPerShot = fluxPerDamage * baseDamage * fluxCostMult();
        return fluxPerShot <= 0f ? Float.POSITIVE_INFINITY : mix.totalDamage() / fluxPerShot;
    }

    private float damageScale() {
        float baseDamage = WeaponMixes.baseDamage(spec);
        return baseDamage > 0f ? mix.totalDamage() / baseDamage : 1f;
    }

    private float fireRateMult() {
        MutableShipStatsAPI shipStats = context.shipStats();
        if (shipStats == null || spec.isBeam()) {
            return 1f;
        }
        return switch (spec.getType()) {
            case BALLISTIC -> shipStats.getBallisticRoFMult().getModifiedValue();
            case ENERGY -> shipStats.getEnergyRoFMult().getModifiedValue();
            case MISSILE -> shipStats.getMissileRoFMult().getModifiedValue();
            default -> 1f;
        };
    }

    private float fluxCostMult() {
        MutableShipStatsAPI shipStats = context.shipStats();
        if (shipStats == null) {
            return 1f;
        }
        float categoryMult = switch (spec.getType()) {
            case BALLISTIC -> shipStats.getBallisticWeaponFluxCostMod().computeEffective(1f);
            case ENERGY -> shipStats.getEnergyWeaponFluxCostMod().computeEffective(1f);
            case MISSILE -> shipStats.getMissileWeaponFluxCostMod().computeEffective(1f);
            default -> 1f;
        };
        float beamMult = spec.isBeam() ? shipStats.getBeamWeaponFluxCostMult().getModifiedValue() : 1f;
        return categoryMult * beamMult;
    }
}
