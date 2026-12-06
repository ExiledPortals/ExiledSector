package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import exiledsector.skills.ShipFacts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LowBaseArmorBonusTest {

    private static final DefenseSkillEffect EFFECT = DefenseSkillEffect.ARMOR_FLAT_FOR_LOW_BASE_ARMOR;

    private static ShipHullSpecAPI hull(HullSize hullSize, float baseArmor, boolean phase) {
        ShipHullSpecAPI hull = mock(ShipHullSpecAPI.class);
        when(hull.getHullSize()).thenReturn(hullSize);
        when(hull.getArmorRating()).thenReturn(baseArmor);
        when(hull.isPhase()).thenReturn(phase);
        return hull;
    }

    private static String blockReason(ShipHullSpecAPI hull) {
        return EFFECT.blockAllocationReason(ShipFacts.of(hull, hullModId -> false, hullModId -> false), hull.getShieldType());
    }

    private static float cutoff(HullSize hullSize) {
        return Float.parseFloat(LowBaseArmorBonus.cutoff(hullSize));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = HullSize.class, names = {"FRIGATE", "DESTROYER", "CRUISER", "CAPITAL_SHIP"})
    void theBonusShrinksInAStraightLineFromNoBaseArmorToTheCutoff(HullSize hullSize) {
        float bonusWithNoArmor = LowBaseArmorBonus.bonus(hullSize, 0f);
        float bonusAtCutoff = LowBaseArmorBonus.bonus(hullSize, cutoff(hullSize));

        assertTrue(bonusWithNoArmor > bonusAtCutoff);
        assertTrue(bonusAtCutoff > 0f);
        assertEquals((bonusWithNoArmor + bonusAtCutoff) / 2f, LowBaseArmorBonus.bonus(hullSize, cutoff(hullSize) / 2f), 1e-3f);
    }

    @Test
    void hullsAboveTheCutoffOrWithoutAShipHullSizeGetNothing() {
        assertEquals(0f, LowBaseArmorBonus.bonus(HullSize.DESTROYER, cutoff(HullSize.DESTROYER) + 1f));
        assertEquals(0f, LowBaseArmorBonus.bonus(HullSize.FIGHTER, 0f));
        assertEquals(0f, LowBaseArmorBonus.bonus(null, 0f));
    }

    @Test
    void onlyNonPhaseHullsAtOrBelowTheCutoffCanAllocateIt() {
        assertNull(blockReason(hull(HullSize.DESTROYER, cutoff(HullSize.DESTROYER), false)));
        assertNotNull(blockReason(hull(HullSize.DESTROYER, cutoff(HullSize.DESTROYER) + 1f, false)));
        assertNotNull(blockReason(hull(HullSize.FRIGATE, 100f, true)));
    }

    private static float appliedArmor(ShipHullSpecAPI hull, float magnitude) {
        HullSize hullSize = hull.getHullSize();
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getHullSize()).thenReturn(hullSize);
        when(variant.getHullSpec()).thenReturn(hull);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        StatBonus armor = new StatBonus();
        when(stats.getVariant()).thenReturn(variant);
        when(stats.getArmorBonus()).thenReturn(armor);
        EFFECT.apply(stats, "citadel", magnitude);
        return armor.getFlatBonus();
    }

    @Test
    void theEffectAddsTheScaledBonusAsFlatArmor() {
        assertEquals(LowBaseArmorBonus.bonus(HullSize.CRUISER, 450f) * 0.5f, appliedArmor(hull(HullSize.CRUISER, 450f, false), 0.5f), 1e-3f);
    }

    @Test
    void aPhaseHullGetsNoArmorEvenIfTheNodeWasAllocatedSomehow() {
        assertEquals(0f, appliedArmor(hull(HullSize.FRIGATE, 100f, true), 1f));
    }
}
