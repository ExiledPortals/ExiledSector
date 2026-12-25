package exiledsector.items;

import exiledsector.i18n.StyledText;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.ModifierSlot;

import java.util.ArrayList;
import java.util.List;

public final class TestItems {

    private TestItems() {
    }

    public static Item withLines(String id, String definitionId, long seed, List<RolledLine> lines) {
        return Item.create(id, definitionId, seed, explicits(ItemDefinitions.get(definitionId), lines));
    }

    public static List<RolledModifier> explicits(ItemDefinition definition, List<RolledLine> lines) {
        List<RolledModifier> modifiers = new ArrayList<>(lines.size());
        for (RolledLine line : lines) {
            PoolEntry entry = definition == null ? null : poolEntry(definition, line.effectName());
            modifiers.add(RolledModifier.single(entry == null ? ModifierSlot.SUFFIX : entry.slot(), line));
        }
        return definition == null ? modifiers : definition.withCurrentIds(modifiers);
    }

    public static List<StyledText> tooltipLines(Item item) {
        List<StyledText> lines = new ArrayList<>(item.headerLines());
        lines.addAll(item.implicitLines(false));
        lines.addAll(item.effectLines(false));
        return lines;
    }

    public static PoolEntry poolEntry(ItemDefinition definition, String effectName) {
        PoolEntry hybridEntry = null;
        for (PoolEntry entry : definition.pool()) {
            if (entry.isSingle() && entry.effectName().equals(effectName)) {
                return entry;
            }
            if (hybridEntry == null && listsLine(entry, effectName)) {
                hybridEntry = entry;
            }
        }
        return hybridEntry;
    }

    public static boolean isPrefix(ItemDefinition definition, String effectName) {
        return definition.prefixes().stream().anyMatch(entry -> listsLine(entry, effectName));
    }

    public static boolean isSuffix(ItemDefinition definition, String effectName) {
        return definition.suffixes().stream().anyMatch(entry -> listsLine(entry, effectName));
    }

    private static boolean listsLine(PoolEntry entry, String effectName) {
        return entry.modifier().line(effectName) != null;
    }
}
