package exiledsector.items;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import exiledsector.i18n.Catalogue;
import exiledsector.i18n.I18n;
import exiledsector.i18n.StyledText;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.SlottedLine;
import exiledsector.modifiers.ModifierSlot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.awt.Color;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ItemTooltipTest {

    @AfterEach
    void tearDown() {
        ItemDefinitions.clear();
    }

    @Test
    void theTooltipListsEachRolledLineWithoutAKindLine() throws Exception {
        HullItemRows.registerMilitary();
        Item item = TestItems.withLines("socketable_1", HullItemRows.MILITARY, 1L,
                List.of(new RolledLine("BEAM_WEAPON_DAMAGE_PERCENT", 12f), new RolledLine("REMOVED_EFFECT", 3f)));

        List<String> lines = item.tooltipLines().stream().map(StyledText::plain).toList();

        assertEquals("Military-grade Bridge", item.name());
        assertEquals(List.of("12% increased beam weapon damage."), lines);
    }

    @Test
    void expandedEffectLinesShowTheRollRangeInBracketsAfterTheValue() throws Exception {
        HullItemRows.registerMilitary();
        Item item = TestItems.withLines("socketable_4", HullItemRows.MILITARY, 1L,
                List.of(new RolledLine("BEAM_WEAPON_DAMAGE_PERCENT", 12f), new RolledLine("SHIELD_DAMAGE_TAKEN_MULT", -12f),
                        new RolledLine("REMOVED_EFFECT", 3f)));

        List<StyledText> expanded = item.effectLines(true);

        assertEquals(List.of("Prefix", "12% (10%-15%) increased beam weapon damage.", "Suffix", "12% (10%-15%) less damage taken by shields."),
                expanded.stream().map(StyledText::plain).toList());
        assertEquals("<good>12%</good> (10%-15%) less damage taken by shields.", expanded.get(3).toMarkup());
        assertEquals(List.of("12% increased beam weapon damage.", "12% less damage taken by shields."),
                item.effectLines(false).stream().map(StyledText::plain).toList());
    }

    @Test
    void slottedEffectLinesCaptionEachExplicitAsPrefixOrSuffix() throws Exception {
        HullItemRows.registerMilitary();
        Item item = TestItems.withLines("socketable_6", HullItemRows.MILITARY, 1L,
                List.of(new RolledLine("BEAM_WEAPON_DAMAGE_PERCENT", 12f), new RolledLine("SHIELD_DAMAGE_TAKEN_MULT", -12f)));

        List<SlottedLine> lines = item.slottedEffectLines(true, null);

        assertEquals(List.of(true, false, true, false), lines.stream().map(SlottedLine::caption).toList());
        assertEquals(List.of(ModifierSlot.PREFIX, ModifierSlot.PREFIX, ModifierSlot.SUFFIX, ModifierSlot.SUFFIX),
                lines.stream().map(SlottedLine::slot).toList());
        assertEquals(List.of("Prefix", "Suffix"), lines.stream().filter(SlottedLine::caption).map(line -> line.text().plain()).toList());
        assertEquals(item.effectLines(true).stream().map(StyledText::plain).toList(),
                lines.stream().map(line -> line.inlineText().plain()).toList());
    }

    @Test
    void anEffectNoLongerInItsPoolOrWithAFixedValueShowsNoRange() throws Exception {
        ItemDefinitions.register(new org.json.JSONArray().put(HullItemRows.row("fixed", "bridge", "HULL_MULT:5:5")));
        Item item = TestItems.withLines("socketable_5", "fixed", 1L,
                List.of(new RolledLine("HULL_MULT", 5f), new RolledLine("ARMOR_PERCENT", 7f)));

        assertEquals(List.of("Prefix", "5% more hull points.", "Suffix", "7% increased armor."),
                item.effectLines(true).stream().map(StyledText::plain).toList());
    }

    @Test
    void aUniqueItemNeverCaptionsItsModifiersAsPrefixesOrSuffixes() throws Exception {
        ItemDefinitions.register(new org.json.JSONArray().put(HullItemRows.row("unique_plating", "bridge", "HULL_MULT:5:5", "ARMOR_PERCENT:7:7")
                .put("unique", "true")));
        Item item = TestItems.withLines("socketable_8", "unique_plating", 1L,
                List.of(new RolledLine("HULL_MULT", 5f), new RolledLine("ARMOR_PERCENT", 7f)));

        List<String> expanded = item.effectLines(true).stream().map(StyledText::plain).toList();

        assertTrue(expanded.contains("5% more hull points."), expanded.toString());
        assertFalse(expanded.contains("Prefix") || expanded.contains("Suffix"), expanded.toString());
    }

    @Test
    void onAKnownHullSizeTheTooltipShowsOnlyThatSizesValue() throws Exception {
        ItemDefinitions.register(new org.json.JSONArray().put(HullItemRows.row("plating", "bridge", "ARMOR_FLAT:5/10/15/20")));
        Item item = TestItems.withLines("socketable_6", "plating", 1L, List.of(new RolledLine("ARMOR_FLAT", 5f)));

        List<String> onCapital = writtenParagraphs(item, HullSize.CAPITAL_SHIP, List::of, true);
        List<String> withoutShip = writtenParagraphs(item, null, List::of, true);

        assertTrue(onCapital.stream().anyMatch(text -> text.contains("20")), onCapital.toString());
        assertTrue(onCapital.stream().noneMatch(text -> text.contains("5/10/15/20")), onCapital.toString());
        assertTrue(withoutShip.stream().anyMatch(text -> text.contains("5/10/15/20")), withoutShip.toString());
    }

    @Test
    void theFooterIsBuiltWithTheGameTextCatalogue() {
        I18n.install(new Catalogue("zh_CN", Map.of()), new Catalogue("en", Map.of()));

        List<String> paragraphs = writtenParagraphs(null, null, () -> List.of(StyledText.of("footer in " + I18n.locale())), true);

        assertTrue(paragraphs.contains("footer in en"), paragraphs.toString());
    }

    @Test
    void theExpandedCargoTooltipCaptionsEachExplicitAsPrefixOrSuffixAndTheCompactOneDoesNot() throws Exception {
        HullItemRows.registerMilitary();
        Item item = TestItems.withLines("socketable_7", HullItemRows.MILITARY, 1L,
                List.of(new RolledLine("BEAM_WEAPON_DAMAGE_PERCENT", 12f), new RolledLine("SHIELD_DAMAGE_TAKEN_MULT", -12f)));
        String prefixCaption = I18n.forGameText(() -> exiledsector.i18n.Translation.text(Item.captionSlotKey(ModifierSlot.PREFIX)));
        String suffixCaption = I18n.forGameText(() -> exiledsector.i18n.Translation.text(Item.captionSlotKey(ModifierSlot.SUFFIX)));

        List<String> expanded = writtenParagraphs(item, null, List::of, true);
        List<String> compact = writtenParagraphs(item, null, List::of, false);

        int prefixLine = expanded.indexOf(prefixCaption);
        int beamLine = expanded.indexOf("12% (10%-15%) increased beam weapon damage.");
        int suffixLine = expanded.indexOf(suffixCaption);
        int shieldLine = expanded.indexOf("12% (10%-15%) less damage taken by shields.");
        assertTrue(prefixLine >= 0 && prefixLine < beamLine && beamLine < suffixLine && suffixLine < shieldLine, expanded.toString());
        assertTrue(compact.contains("12% increased beam weapon damage."), compact.toString());
        assertFalse(compact.contains(prefixCaption) || compact.contains(suffixCaption), compact.toString());
    }

    private static List<String> writtenParagraphs(Item item, HullSize hullSize, Supplier<List<StyledText>> footer, boolean expanded) {
        TooltipMakerAPI tooltip = mock(TooltipMakerAPI.class);
        when(tooltip.addPara(anyString(), anyFloat(), (Color) any(), (Color) any(), any(String[].class))).thenReturn(mock(LabelAPI.class));
        when(tooltip.beginSubTooltip(anyFloat())).thenReturn(tooltip);
        UIComponentAPI placed = mock(UIComponentAPI.class, RETURNS_DEEP_STUBS);
        when(tooltip.addCustomDoNotSetPosition(any())).thenReturn(placed);
        try (MockedStatic<Global> globalMock = Mockito.mockStatic(Global.class)) {
            globalMock.when(Global::getSettings).thenReturn(mock(SettingsAPI.class));
            ItemTooltip.write(tooltip, item, hullSize, footer, expanded);
        }
        ArgumentCaptor<String> paragraphs = ArgumentCaptor.forClass(String.class);
        verify(tooltip, atLeastOnce()).addPara(eq("%s"), anyFloat(), (Color) any(), (Color) any(), paragraphs.capture());
        return paragraphs.getAllValues();
    }

    @Test
    void effectsWhereLessIsBetterAreColouredLikeTheTreeColoursThem() {
        RolledLine upkeep = new RolledLine("SHIELD_UPKEEP_MULT", -25f);
        RolledLine beam = new RolledLine("BEAM_WEAPON_DAMAGE_PERCENT", 12f);

        assertEquals(upkeep.effect().description(-25f).inverted(), upkeep.description());
        assertEquals(beam.effect().description(12f), beam.description());
    }

    @Test
    void theDescriptionIsTheOnlyLineAboveTheEffects() throws Exception {
        ItemDefinitions.register(new org.json.JSONArray().put(HullItemRows.row("described", "bridge", "HULL_MULT:4:6")
                .put("description", "Pulled from a Domain-era warship.")));
        Item item = TestItems.withLines("socketable_3", "described", 1L, List.of());

        List<String> lines = item.tooltipLines().stream().map(StyledText::plain).toList();

        assertEquals(List.of("Pulled from a Domain-era warship."), lines);
    }

    @Test
    void anItemWhoseDefinitionIsGoneKeepsItsEffectsButShowsAsUnrecognised() {
        Item item = TestItems.withLines("socketable_2", "removed_mod_item", 1L,
                List.of(new RolledLine("BEAM_WEAPON_DAMAGE_PERCENT", 12f)));

        assertEquals("Unrecognised hull item", item.name());
        assertEquals(ItemDefinition.FALLBACK_ICON, item.iconPath());
        assertEquals(1, item.tooltipLines().size());
    }
}
