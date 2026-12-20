package exiledsector.modifiers;

import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import exiledsector.i18n.NumberText;
import exiledsector.i18n.StyledText;
import exiledsector.items.modifier.RolledLine;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeaponSizeLineTest {

    private static final ModifierEffect RANGE = new ModifierEffect() {
        @Override
        public String name() {
            return "TEST_RANGE_FLAT";
        }

        @Override
        public StyledText description(float magnitude) {
            return StyledText.parse("<good>+" + NumberText.format(magnitude) + "</good> to range.");
        }
    };
    private static final ModifierEffects EFFECTS = effectName -> RANGE.name().equals(effectName) ? RANGE : null;

    @Test
    void threeRangesRollOnePositionThatEachWeaponSizeScales() {
        ModifierLine line = ModifierLine.parse("TEST_RANGE_FLAT:40-60/80-120/120-180").line();

        assertTrue(line.scalesWithWeaponSize());
        assertFalse(line.scalesWithHullSize());
        assertTrue(line.canVary());
        assertEquals(40f, line.valueFor(0f, ScaleContext.ofWeaponSize(WeaponSize.SMALL)));
        assertEquals(120f, line.valueFor(100f, ScaleContext.ofWeaponSize(WeaponSize.MEDIUM)));
        assertEquals(150f, line.valueFor(50f, ScaleContext.ofWeaponSize(WeaponSize.LARGE)));
        assertTrue(line.listsEveryValueFor(ScaleContext.NONE));
        assertFalse(line.listsEveryValueFor(ScaleContext.ofWeaponSize(WeaponSize.SMALL)));
    }

    @Test
    void threeSingleValuesAreFixedAtEachSize() {
        ModifierLine line = ModifierLine.parse("TEST_RANGE_FLAT:1/2/3").line();

        assertTrue(line.scalesWithWeaponSize());
        assertEquals(2f, line.valueFor(0f, ScaleContext.ofWeaponSize(WeaponSize.MEDIUM)));
        assertEquals(3f, line.valueFor(0f, ScaleContext.ofWeaponSize(WeaponSize.LARGE)));
        assertEquals(List.of(1f, 2f, 3f), line.scaledValues());
    }

    @Test
    void fourValuesStillMeanHullSizesAndBrokenSizesAreRefused() {
        assertTrue(ModifierLine.parse("TEST_RANGE_FLAT:1/2/3/4").line().scalesWithHullSize());
        assertThrows(IllegalArgumentException.class, () -> ModifierLine.parse("TEST_RANGE_FLAT:1/x/3"));
    }

    @Test
    void theCodexShowsEverySizeWhenTheyDifferAndOneRangeWhenTheyMatch() {
        ModifierLine perSize = ModifierLine.parse("TEST_RANGE_FLAT:40-60/80-120/120-180").line();
        ModifierLine plain = ModifierLine.parse("TEST_RANGE_FLAT:5:10").line();
        RolledLine rolled = new RolledLine(RANGE.name(), 50f);

        assertEquals("+40-60/80-120/120-180 to range.", rolled.rangeDescription(EFFECTS, perSize).plain());
        assertEquals("+5 to +10 to range.", rolled.rangeDescription(EFFECTS, plain).plain());
        assertEquals("+1/2/3 to range.", rolled.rangeDescription(EFFECTS, ModifierLine.parse("TEST_RANGE_FLAT:1/2/3").line()).plain());
    }
}
