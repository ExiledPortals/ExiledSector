package exiledsector.items.unlocked;

import exiledsector.ui.inspect.CodexModifierPage;

public record UnlockedFamily(UnlockedCatalogue catalogue, PrivateFitting<?> fitting, UnlockedItemSupport support, UnlockedDataRules dataRules,
                             CodexModifierPage codexPage, UnlockedModifierEffects effects, Runnable itemLoader) {
}
