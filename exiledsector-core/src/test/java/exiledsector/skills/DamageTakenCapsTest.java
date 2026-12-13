package exiledsector.skills;

import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.scar.ScarSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageTakenCapsTest {

    private static final float TOLERANCE = 1e-3f;
    private static final float CAPPED_FACTOR = 1f - DamageTakenCaps.MAX_REDUCTION_PERCENT / 100f;

    @Test
    void lessEmpScarsMultiplyWithTheTreesEmpMultipliersTowardTheCap() {
        Map<SkillEffect, Float> totals = new LinkedHashMap<>();
        totals.put(DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT, -70f);
        totals.put(ScarSkillEffect.SCAR_EMP_DAMAGE_TAKEN_MULT, -50f);

        Map<SkillEffect, Float> capped = DamageTakenCaps.capped(totals, DamageTakenCaps.reachedBy(totals));

        float factor = (1f + capped.get(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT) / 100f) * 0.3f * 0.5f;
        assertEquals(CAPPED_FACTOR, factor, TOLERANCE);
    }

    @Test
    void lessEmpScarsUnderTheCapNeedNoCorrection() {
        Map<SkillEffect, Float> totals = new LinkedHashMap<>();
        totals.put(DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT, -25f);
        totals.put(ScarSkillEffect.SCAR_EMP_DAMAGE_TAKEN_MULT, -50f);

        assertTrue(DamageTakenCaps.reachedBy(totals).caps().isEmpty());
    }

    @Test
    void lessDamageTakenMultipliesWithTheTreesHullArmorAndShieldReductionsTowardTheCap() {
        Map<SkillEffect, Float> totals = new LinkedHashMap<>();
        totals.put(DefenseSkillEffect.DAMAGE_TAKEN_MULT, -50f);
        totals.put(DefenseSkillEffect.HULL_DAMAGE_TAKEN_PERCENT, -70f);
        totals.put(DefenseSkillEffect.ARMOR_DAMAGE_TAKEN_PERCENT, -30f);

        DamageTakenCaps.Reached reached = DamageTakenCaps.reachedBy(totals);
        Map<SkillEffect, Float> capped = DamageTakenCaps.capped(totals, reached);

        assertEquals(1, reached.caps().size());
        assertEquals("hull", reached.caps().get(0).engineStat());
        assertEquals(CAPPED_FACTOR, (1f + capped.get(DefenseSkillEffect.HULL_DAMAGE_TAKEN_PERCENT) / 100f) * 0.5f, TOLERANCE);
    }

    @Test
    void lessDamageTypeScarsMultiplyWithTheTreesReductionsOnBothSides() {
        Map<SkillEffect, Float> totals = new LinkedHashMap<>();
        totals.put(DefenseSkillEffect.KINETIC_DAMAGE_TAKEN_PERCENT, -60f);
        totals.put(ScarSkillEffect.SCAR_KINETIC_DAMAGE_TAKEN_MULT, -60f);

        Map<SkillEffect, Float> capped = DamageTakenCaps.capped(totals, DamageTakenCaps.reachedBy(totals));

        float bothSides = capped.get(DefenseSkillEffect.KINETIC_DAMAGE_TAKEN_PERCENT);
        float armorHullSide = capped.getOrDefault(DefenseSkillEffect.KINETIC_ARMOR_HULL_DAMAGE_TAKEN_PERCENT, 0f);
        assertEquals(CAPPED_FACTOR, (1f + bothSides / 100f) * 0.4f, TOLERANCE);
        assertEquals(CAPPED_FACTOR, (1f + (bothSides + armorHullSide) / 100f) * 0.4f, TOLERANCE);
    }
}
