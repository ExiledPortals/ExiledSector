package exiledsector.ui.refit;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.damage.DamageMix;
import exiledsector.skills.skilleffect.damage.WeaponMixes;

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

    private record Portion(String typeName, float base, float changed) {
    }

    private static final class ChangedValueText {

        private final StringBuilder text = new StringBuilder();
        private final List<StatGrid.Highlight> highlights = new ArrayList<>();

        ChangedValueText value(float base, float changed) {
            String baseText = amount(base);
            String changedText = amount(changed);
            text.append(baseText);
            if (!changedText.equals(baseText)) {
                String bracket = "(" + changedText + ")";
                text.append(' ').append(bracket);
                highlights.add(new StatGrid.Highlight(bracket, changed > base ? Misc.getPositiveHighlightColor() : Misc.getNegativeHighlightColor()));
            }
            return this;
        }

        ChangedValueText plain(String more) {
            text.append(more);
            return this;
        }

        StatGrid.StatRow row(String name) {
            return new StatGrid.StatRow(name, text.toString(), List.copyOf(highlights));
        }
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

    static List<StatGrid.StatRow> rows(WeaponSpecAPI spec, DamageMix mix, float fireRateMult, Map<String, String> shownValues) {
        List<StatGrid.StatRow> rows = new ArrayList<>();
        WeaponAPI.DerivedWeaponStatsAPI derived = spec.getDerivedStats();
        float baseDamage = WeaponMixes.baseDamage(spec);
        List<Portion> portions = portions(spec, mix);
        String shownDamage = shownValues.get(DAMAGE_ROW);
        if (numeric(shownDamage)) {
            float shotScale = spec.isBeam() ? derived.getBurstDamage() / baseDamage : 1f;
            String shotCount = shotCountOf(shownDamage);
            for (Portion portion : shownPortions(portions, shotScale)) {
                ChangedValueText value = new ChangedValueText().value(portion.base() * shotScale, portion.changed() * shotScale).plain(shotCount);
                rows.add(value.row(Translation.msg("weaponTooltip.typeDamage").arg("type", portion.typeName()).text()));
            }
        }
        boolean sustainedShown = shownValues.containsKey(SUSTAINED_DPS_ROW) || shownValues.containsKey(SHORT_SUSTAINED_DPS_ROW);
        if (sustainedShown || shownValues.containsKey(DPS_ROW)) {
            float dpsScale = derived.getDps() / baseDamage;
            float sustainedScale = derived.getSustainedDps() / baseDamage;
            String nameKey = sustainedShown ? "weaponTooltip.typeSustainedDps" : "weaponTooltip.typeDps";
            for (Portion portion : shownPortions(portions, dpsScale)) {
                ChangedValueText value = new ChangedValueText().value(portion.base() * dpsScale, portion.changed() * dpsScale * fireRateMult);
                if (sustainedShown) {
                    value.plain(" (").value(portion.base() * sustainedScale, portion.changed() * sustainedScale * fireRateMult).plain(")");
                }
                rows.add(value.row(Translation.msg(nameKey).arg("type", portion.typeName()).text()));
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

    private static List<Portion> portions(WeaponSpecAPI spec, DamageMix mix) {
        List<Portion> portions = new ArrayList<>(DAMAGE_TYPES.length + 1);
        DamageType weaponType = spec.getDamageType();
        portions.add(new Portion(weaponType.getDisplayName(), WeaponMixes.baseDamage(spec), mix.damage(weaponType)));
        for (DamageType type : DAMAGE_TYPES) {
            if (type != weaponType) {
                portions.add(new Portion(type.getDisplayName(), 0f, mix.damage(type)));
            }
        }
        portions.add(new Portion(Translation.text("weaponTooltip.emp"), WeaponMixes.baseEmp(spec), mix.emp()));
        return portions;
    }

    private static List<Portion> shownPortions(List<Portion> portions, float scale) {
        return portions.stream().filter(portion -> Math.max(portion.base(), portion.changed()) * scale >= SMALLEST_SHOWN).toList();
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
