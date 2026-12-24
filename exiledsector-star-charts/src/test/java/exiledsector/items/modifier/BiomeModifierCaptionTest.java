package exiledsector.items.modifier;

import exiledsector.charts.loot.BiomeModifiers;
import exiledsector.i18n.StyledText;
import exiledsector.items.HullItemType;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemDefinition;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BiomeModifierCaptionTest {

    private static final Modifier PLATED_FRAME = new Modifier("plated_frame", ModifierSlot.PREFIX,
            List.of(ModifierLine.range("ARMOR_PERCENT", 5f, 10f), ModifierLine.range("HULL_PERCENT", 3f, 6f)));
    private static final Modifier FORTITUDE = Modifier.single(ModifierSlot.SUFFIX, ModifierLine.range("HULL_MULT", 4f, 6f));
    private static final ItemDefinition FRAME = TestItemDefinition.definition("frame", HullItemType.BRIDGE).name("Frame")
            .prefixes(PLATED_FRAME).suffixes(FORTITUDE).build();

    @BeforeEach
    void register() {
        ItemDefinitions.register(List.of(FRAME));
    }

    @Test
    void aBiomesModifierNamesTheBiomeInItsCaptionWhenExpanded() {
        String abyssalHeader = BiomeModifiers.HEADER_KEY_PREFIX + "abyssal_rift";
        RolledModifier fortitude = RolledModifier.single(ModifierSlot.SUFFIX, new RolledLine("HULL_MULT", 5f));
        ModifierSources.reserve(fortitude.modifierId(), "biome:abyssal_rift", List.of(), abyssalHeader);
        ModifierSources.reserve("plated_frame", "biome:abyssal_rift", List.of(), abyssalHeader);
        RolledModifier platedFrame = new RolledModifier("plated_frame", ModifierSlot.PREFIX,
                List.of(new RolledLine("ARMOR_PERCENT", 7f), new RolledLine("HULL_PERCENT", 4f)));
        Item item = Item.create("frame_1", "frame", 1L, List.of(platedFrame, fortitude));

        List<SlottedLine> expanded = item.slottedEffectLines(true, null);
        List<StyledText> collapsed = item.effectLines(false);

        assertEquals(List.of(true, false, false, true, false), expanded.stream().map(SlottedLine::caption).toList());
        assertEquals("Prefix, Abyssal", expanded.get(0).text().plain());
        assertEquals("Suffix, Abyssal", expanded.get(3).text().plain());
        assertTrue(expanded.get(4).text().plain().contains("(4%-6%)"));
        assertEquals(3, collapsed.size());
        assertTrue(collapsed.stream().noneMatch(line -> line.plain().contains("Abyssal")));
    }
}
