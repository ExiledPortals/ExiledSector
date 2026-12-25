package exiledsector.ui.refit.filter;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.skilleffect.damage.WeaponMixes;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

final class WingEntry implements PickerEntry {

    private final FighterWingSpecAPI spec;
    private final MutableShipStatsAPI shipStats;
    private final Set<DamageFilter> dealt;

    WingEntry(FighterWingSpecAPI spec, MutableShipStatsAPI shipStats) {
        this.spec = spec;
        this.shipStats = shipStats;
        this.dealt = dealtBy(spec.getVariant());
    }

    static Set<DamageFilter> dealtBy(ShipVariantAPI variant) {
        Set<DamageFilter> dealtByWing = EnumSet.noneOf(DamageFilter.class);
        if (variant == null) {
            return dealtByWing;
        }
        for (String slotId : variant.getFittedWeaponSlots()) {
            WeaponSpecAPI weaponSpec = variant.getWeaponSpec(slotId);
            if (weaponSpec == null) {
                continue;
            }
            DamageFilter damageFilter = DamageFilter.of(weaponSpec.getDamageType());
            if (damageFilter != null) {
                dealtByWing.add(damageFilter);
            }
            if (WeaponMixes.baseEmp(weaponSpec) > 0f) {
                dealtByWing.add(DamageFilter.EMP);
            }
        }
        return dealtByWing;
    }

    @Override
    public String name() {
        return spec.getWingName();
    }

    @Override
    public List<String> designNames() {
        List<String> designNames = new ArrayList<>(2);
        ShipVariantAPI variant = spec.getVariant();
        if (variant != null && variant.getHullSpec() != null && variant.getHullSpec().getManufacturer() != null) {
            designNames.add(variant.getHullSpec().getManufacturer());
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
        return false;
    }

    @Override
    public float stat(FilterStat stat) {
        return switch (stat) {
            case WING_RANGE -> spec.getRange();
            case REFIT_TIME -> spec.getRefitTime();
            case WING_SIZE -> spec.getNumFighters();
            default -> 0f;
        };
    }

    @Override
    public float sortValue(SortKey key) {
        return switch (key) {
            case OP -> spec.getOpCost(shipStats);
            case RANGE -> spec.getRange();
            case REFIT_TIME -> spec.getRefitTime();
            case WING_SIZE -> spec.getNumFighters();
            default -> 0f;
        };
    }
}
