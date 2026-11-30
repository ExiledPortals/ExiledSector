package exiledsector.items;

import exiledsector.i18n.StyledText;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledLine;
import exiledsector.modifiers.ModifierLine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemRollRangeTest {

    private static final Pattern ROLL_RANGE = Pattern.compile(" \\(([^()]+)-([^()]+)\\)");

    @AfterEach
    void tearDown() {
        ItemDefinitions.clear();
        ItemModifiers.clear();
    }

    @Test
    void everyShippedRollRangeFollowsTheValueThatRollsAndNeverRepeatsOneNumber() throws Exception {
        ItemFixtures.registerShippedItems();
        List<String> wrongRanges = new ArrayList<>();
        for (ItemDefinition definition : ItemDefinitions.all()) {
            for (PoolEntry entry : definition.pool()) {
                for (ModifierLine line : entry.modifier().lines()) {
                    if (line.isScaled()) {
                        continue;
                    }
                    RolledLine rolled = new RolledLine(line.effectName(), line.boundFarthestFromZero());
                    if (rolled.effect(ItemEffects.SKILL_EFFECTS) == null) {
                        continue;
                    }
                    StyledText shown = rolled.description(ItemEffects.SKILL_EFFECTS, line);
                    Matcher range = ROLL_RANGE.matcher(shown.plain());
                    boolean hasRange = range.find();
                    if (hasRange && range.group(1).equals(range.group(2))) {
                        wrongRanges.add(definition.id() + " " + line.effectName() + ": " + shown.plain());
                    }
                    if (hasRange != line.canVary()) {
                        wrongRanges.add(definition.id() + " " + line.effectName() + " range shown " + hasRange + ": " + shown.plain());
                    }
                }
            }
        }

        assertEquals(List.of(), wrongRanges);
    }

    @Test
    void aRangeSkipsAFixedNumberBeforeTheRolledValue() throws Exception {
        ItemFixtures.registerShippedItems();
        ModifierLine moteDamage = ModifierLine.range("STARDUST_MOTE_DAMAGE_FLAT", 150f, 250f);

        String shown = new RolledLine("STARDUST_MOTE_DAMAGE_FLAT", 200f).description(ItemEffects.SKILL_EFFECTS, moteDamage).plain();

        assertTrue(shown.startsWith("Every 2 seconds"), shown);
        assertTrue(shown.contains("dealing 200 (150-250) energy damage"), shown);
    }
}
