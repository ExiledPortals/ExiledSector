package exiledsector.items;

import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.ModifierLine;
import org.junit.jupiter.api.Test;

import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemRollRangeTest {

    private static final Pattern ROLL_RANGE = Pattern.compile(" \\(([^()]+)-([^()]+)\\)");

    @Test
    void aRangeSkipsAFixedNumberBeforeTheRolledValue() throws Exception {
        ItemFixtures.registerShippedItems();
        ModifierLine moteDamage = ModifierLine.range("STARDUST_MOTE_DAMAGE_FLAT", 150f, 250f);

        String shown = new RolledLine("STARDUST_MOTE_DAMAGE_FLAT", 200f).description(ItemEffects.SKILL_EFFECTS, moteDamage).plain();

        String beforeTheRolledValue = shown.substring(0, shown.indexOf("dealing"));
        assertTrue(beforeTheRolledValue.contains("seconds") && !beforeTheRolledValue.contains("("), shown);
        assertTrue(shown.contains("dealing 200 (150-250) energy damage"), shown);
    }
}
