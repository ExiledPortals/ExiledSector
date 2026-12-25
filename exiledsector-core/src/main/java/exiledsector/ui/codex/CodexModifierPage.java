package exiledsector.ui.codex;

import exiledsector.items.ItemType;

import java.util.List;
import java.util.function.Supplier;

public record CodexModifierPage(String entryId, String titleKey, String icon, ItemType itemType, Supplier<List<CodexModifierTable.Row>> rows) {
}
