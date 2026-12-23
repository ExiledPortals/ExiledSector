package exiledsector.ui.refit;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.DamageMix;
import exiledsector.skills.skilleffect.WeaponMixes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class DamageSplitText {

    static final String DAMAGE_ROW = "Damage";
    static final String DPS_ROW = "Damage / second";
    static final String SUSTAINED_DPS_ROW = "Damage / second (sustained)";
    static final String SHORT_SUSTAINED_DPS_ROW = "D/s (sustained)";
    static final String EMP_ROW = "EMP damage";
    static final String EMP_DPS_ROW = "EMP DPS";
    static final String DAMAGE_TYPE_ROW = "Damage type";
    static final Set<String> DPS_ROWS = Set.of(DPS_ROW, SUSTAINED_DPS_ROW, SHORT_SUSTAINED_DPS_ROW);
    static final float SHARE_TOLERANCE = 0.005f;
    static final float SMALLEST_SHOWN = 0.5f;
    static final float FULL_PERCENT = 100f;
    private static final Pattern SHOT_COUNT = Pattern.compile("x\\d+\\s*$");
    private static final DamageType[] DAMAGE_TYPES = DamageType.values();

    private record Portion(String typeName, float amount) {
    }

    private DamageSplitText() {
    }

    static boolean changesDamage(WeaponSpecAPI spec, DamageMix mix) {
        return converts(spec, mix) || spec.isBeam() && mix.beamHardFluxPercent() > 0f;
    }

    static StatGrid.StatRow fluxTypeRow(WeaponSpecAPI spec, DamageMix mix) {
        return new StatGrid.StatRow(Translation.text("weaponTooltip.fluxType"), fluxType(spec, mix));
    }

    static boolean converts(WeaponSpecAPI spec, DamageMix mix) {
        float baseDamage = WeaponMixes.baseDamage(spec);
        if (baseDamage <= 0f) {
            return false;
        }
        if (mix.share(spec.getDamageType()) < 1f - SHARE_TOLERANCE) {
            return true;
        }
        float baseEmpShare = WeaponMixes.baseEmp(spec) / baseDamage;
        float mixedEmpShare = mix.totalDamage() > 0f ? mix.emp() / mix.totalDamage() : Float.MAX_VALUE;
        return Math.abs(mixedEmpShare - baseEmpShare) > SHARE_TOLERANCE * Math.max(1f, baseEmpShare);
    }

    static Set<String> replacedRows(Map<String, String> shownValues) {
        Set<String> replaced = new HashSet<>(DPS_ROWS);
        replaced.add(EMP_ROW);
        replaced.add(EMP_DPS_ROW);
        if (numeric(shownValues.get(DAMAGE_ROW))) {
            replaced.add(DAMAGE_ROW);
        }
        return replaced;
    }

    static List<StatGrid.StatRow> rows(WeaponSpecAPI spec, DamageMix mix, Map<String, String> shownValues) {
        List<StatGrid.StatRow> rows = new ArrayList<>();
        WeaponAPI.DerivedWeaponStatsAPI derived = spec.getDerivedStats();
        float baseDamage = WeaponMixes.baseDamage(spec);
        String shownDamage = shownValues.get(DAMAGE_ROW);
        if (numeric(shownDamage)) {
            float shotScale = spec.isBeam() ? derived.getBurstDamage() / baseDamage : 1f;
            String shotCount = shotCountOf(shownDamage);
            for (Portion portion : portions(spec, mix, shotScale)) {
                rows.add(new StatGrid.StatRow(Translation.msg("weaponTooltip.typeDamage").arg("type", portion.typeName()).text(),
                        amount(portion.amount()) + shotCount));
            }
        }
        boolean sustainedShown = shownValues.containsKey(SUSTAINED_DPS_ROW) || shownValues.containsKey(SHORT_SUSTAINED_DPS_ROW);
        if (sustainedShown || shownValues.containsKey(DPS_ROW)) {
            float dpsScale = derived.getDps() / baseDamage;
            float sustainedScale = derived.getSustainedDps() / baseDamage;
            String nameKey = sustainedShown ? "weaponTooltip.typeSustainedDps" : "weaponTooltip.typeDps";
            for (Portion portion : portions(spec, mix, dpsScale)) {
                String dps = amount(portion.amount());
                String value = sustainedShown ? dps + " (" + amount(portion.amount() * sustainedScale / dpsScale) + ")" : dps;
                rows.add(new StatGrid.StatRow(Translation.msg(nameKey).arg("type", portion.typeName()).text(), value));
            }
        }
        return rows;
    }

    private static String fluxType(WeaponSpecAPI spec, DamageMix mix) {
        if (mix.totalDamage() < SMALLEST_SHOWN && mix.emp() >= SMALLEST_SHOWN) {
            return Translation.text("weaponTooltip.empOnly");
        }
        float hardFluxPercent = spec.isBeam() ? mix.beamHardFluxPercent() : FULL_PERCENT;
        if (hardFluxPercent >= FULL_PERCENT) {
            return Translation.text("weaponTooltip.hardFlux");
        }
        if (hardFluxPercent <= 0f) {
            return Translation.text("weaponTooltip.softFluxOnly");
        }
        return Translation.msg("weaponTooltip.hardAndSoftFlux").arg("hard", amount(hardFluxPercent))
                .arg("soft", amount(FULL_PERCENT - hardFluxPercent)).text();
    }

    private static List<Portion> portions(WeaponSpecAPI spec, DamageMix mix, float scale) {
        List<Portion> portions = new ArrayList<>(DAMAGE_TYPES.length + 1);
        DamageType weaponType = spec.getDamageType();
        addPortion(portions, weaponType.getDisplayName(), mix.damage(weaponType) * scale);
        for (DamageType type : DAMAGE_TYPES) {
            if (type != weaponType) {
                addPortion(portions, type.getDisplayName(), mix.damage(type) * scale);
            }
        }
        addPortion(portions, Translation.text("weaponTooltip.emp"), mix.emp() * scale);
        return portions;
    }

    private static void addPortion(List<Portion> portions, String typeName, float amount) {
        if (amount >= SMALLEST_SHOWN) {
            portions.add(new Portion(typeName, amount));
        }
    }

    private static boolean numeric(String shownValue) {
        return shownValue != null && !shownValue.isEmpty() && Character.isDigit(shownValue.charAt(0));
    }

    private static String shotCountOf(String shownDamage) {
        Matcher shotCount = SHOT_COUNT.matcher(shownDamage);
        return shotCount.find() ? " " + shotCount.group().trim() : "";
    }

    private static String amount(float value) {
        return Misc.getRoundedValueMaxOneAfterDecimal(value);
    }
}
