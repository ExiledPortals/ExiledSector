package exiledsector.ui.node;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.i18n.NumberText;
import exiledsector.i18n.Translation;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.weapon.HardlightFocus;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.ui.tooltip.TooltipTable;
import exiledsector.ui.tooltip.TooltipTable.Row;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class HardlightFocusTooltipTable {

    private HardlightFocusTooltipTable() {
    }

    static boolean appliesTo(SkillType type) {
        return typePercentPerStep(type) > 0f;
    }

    private static float typePercentPerStep(SkillType type) {
        float percentPerStep = 0f;
        if (type != null) {
            for (SkillTypeEffect effect : type.getEffects()) {
                if (effect.effect() == WeaponSkillEffect.HARDLIGHT_FOCUS_BEAM_DAMAGE_MULT) {
                    percentPerStep += effect.magnitude();
                }
            }
        }
        return percentPerStep;
    }

    static List<TooltipTable> forType(SkillType type, FleetMemberAPI fleetMember) {
        if (!appliesTo(type) || fleetMember == null || fleetMember.getVariant() == null) {
            return List.of();
        }
        List<WeaponSpecAPI> beams = fittedBeams(fleetMember.getVariant());
        if (beams.isEmpty()) {
            return List.of();
        }
        float shipPercentPerStep = HardlightFocus.shipPercentPerStep(fleetMember.getStats());
        float percentPerStep = shipPercentPerStep > 0f ? shipPercentPerStep : typePercentPerStep(type);
        beams.sort(Comparator.comparingDouble((WeaponSpecAPI beam) -> -HardlightFocus.damagePercent(beam, percentPerStep))
                .thenComparing(WeaponSpecAPI::getWeaponName));
        List<Row> rows = new ArrayList<>();
        for (WeaponSpecAPI beam : beams) {
            rows.add(Row.of(false, beam.getWeaponName(), NumberText.format(Math.round(HardlightFocus.excessRange(beam))),
                    NumberText.format(Math.round(HardlightFocus.damagePercent(beam, percentPerStep) * 10f) / 10f) + "%"));
        }
        return List.of(new TooltipTable(Translation.text("ui.tables.fittedBeams"),
                List.of(Translation.text("ui.tables.weapon"), Translation.text("ui.tables.rangeCut"), Translation.text("ui.tables.moreDamage")), rows));
    }

    static List<WeaponSpecAPI> fittedBeams(ShipVariantAPI variant) {
        Map<String, WeaponSpecAPI> byId = new LinkedHashMap<>();
        for (String slotId : variant.getFittedWeaponSlots()) {
            WeaponSpecAPI weapon = variant.getWeaponSpec(slotId);
            if (weapon != null && weapon.isBeam()) {
                byId.putIfAbsent(weapon.getWeaponId(), weapon);
            }
        }
        return new ArrayList<>(byId.values());
    }
}
